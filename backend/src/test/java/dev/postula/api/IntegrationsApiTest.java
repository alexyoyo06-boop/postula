package dev.postula.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.AbstractMockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import org.springframework.web.util.UriComponentsBuilder;

import dev.postula.TestcontainersConfiguration;
import dev.postula.integrations.infojobs.InfoJobsAccountClient;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Flujo completo de cuentas conectadas contra PostgreSQL real.
 * El cliente HTTP de InfoJobs se sustituye por un mock: probamos nuestro código, no su API.
 */
@SpringBootTest
@Import(TestcontainersConfiguration.class)
class IntegrationsApiTest {

    private static final JsonMapper JSON = JsonMapper.builder().build();

    @Autowired
    WebApplicationContext context;

    @Autowired
    JdbcTemplate jdbc;

    @MockitoBean
    InfoJobsAccountClient infojobs;

    MockMvc mvc;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        when(infojobs.isConfigured()).thenReturn(true);
        when(infojobs.authorizeUrl(anyString()))
                .thenAnswer(inv -> "https://www.infojobs.net/api/oauth/user-authorize/index.xhtml?state=" + inv.getArgument(0));
    }

    private String register() throws Exception {
        String body = "{\"email\":\"u-" + UUID.randomUUID() + "@test.dev\",\"name\":\"Alex\",\"password\":\"12345678\"}";
        String res = mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON).content(body))
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        return JSON.readTree(res).get("token").asString();
    }

    private static <B extends AbstractMockHttpServletRequestBuilder<B>> B auth(B req, String token) {
        return req.header("Authorization", "Bearer " + token);
    }

    private String stateFor(String token) throws Exception {
        String res = mvc.perform(auth(get("/api/integrations/infojobs/authorize"), token))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        String url = JSON.readTree(res).get("url").asString();
        return UriComponentsBuilder.fromUriString(url).build().getQueryParams().getFirst("state");
    }

    private JsonNode infojobsApp(String code, String company, boolean inProcess, boolean rejected) {
        return JSON.readTree("""
                { "code": "%s", "date": "2026-11-15T09:00:00.000+0000", "rejected": %s,
                  %s
                  "jobOffer": { "title": "Programador Junior", "company": "%s", "city": "Barcelona" } }
                """.formatted(code, rejected,
                inProcess ? "\"inProcessEvent\": { \"date\": \"2026-11-18T09:00:00.000+0000\" }," : "", company));
    }

    @Test
    void conectarInfoJobsImportaYSincronizarNoDuplica() throws Exception {
        String token = register();
        String state = stateFor(token);
        when(infojobs.exchangeCode("codigo-ok"))
                .thenReturn(new InfoJobsAccountClient.Tokens("access-secreto", "refresh-secreto", 43199));
        when(infojobs.listApplications("access-secreto"))
                .thenReturn(List.of(infojobsApp("a1", "EDISA", false, false), infojobsApp("a2", "Sosmatic", true, false)));

        mvc.perform(auth(post("/api/integrations/infojobs/connect"), token).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"code\":\"codigo-ok\",\"state\":\"" + state + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.created").value(2));

        mvc.perform(auth(get("/api/integrations/infojobs"), token))
                .andExpect(jsonPath("$.connected").value(true))
                .andExpect(jsonPath("$.lastSyncAt").isNotEmpty());

        // los tokens no se guardan en claro
        List<String> stored = jdbc.queryForList("select access_token from integration_connections", String.class);
        assertThat(stored).isNotEmpty().noneMatch(t -> t.contains("access-secreto"));

        // segunda sincronización: Sosmatic ha descartado, EDISA sin cambios → nada duplicado
        when(infojobs.listApplications("access-secreto"))
                .thenReturn(List.of(infojobsApp("a1", "EDISA", false, false), infojobsApp("a2", "Sosmatic", true, true)));
        mvc.perform(auth(post("/api/integrations/infojobs/sync"), token))
                .andExpect(jsonPath("$.created").value(0))
                .andExpect(jsonPath("$.updated").value(1))
                .andExpect(jsonPath("$.unchanged").value(1));

        mvc.perform(auth(get("/api/applications").param("source", "InfoJobs"), token))
                .andExpect(jsonPath("$.totalItems").value(2));
        mvc.perform(auth(get("/api/applications").param("status", "REJECTED"), token))
                .andExpect(jsonPath("$.items[0].company").value("Sosmatic"));

        mvc.perform(auth(delete("/api/integrations/infojobs"), token)).andExpect(status().isNoContent());
        mvc.perform(auth(get("/api/integrations/infojobs"), token)).andExpect(jsonPath("$.connected").value(false));
    }

    @Test
    void stateDeOtroUsuarioSeRechaza() throws Exception {
        String alice = register();
        String bob = register();
        String aliceState = stateFor(alice);

        mvc.perform(auth(post("/api/integrations/infojobs/connect"), bob).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"code\":\"x\",\"state\":\"" + aliceState + "\"}"))
                .andExpect(status().is(422));
    }

    @Test
    void sincronizarSinConectarAvisa() throws Exception {
        mvc.perform(auth(post("/api/integrations/infojobs/sync"), register()))
                .andExpect(status().is(422))
                .andExpect(jsonPath("$.detail").value("Primero conecta tu cuenta de InfoJobs"));
    }

    @Test
    void importarLinkedInDosVecesNoDuplica() throws Exception {
        String token = register();
        var file = new MockMultipartFile("file", "Job Applications.csv", "text/csv", """
                Application Date,Contact Email,Company Name,Job Title,Job Url
                "11/21/26, 3:24 PM",,Holaluz,Frontend Developer React,https://www.linkedin.com/jobs/view/4012345678
                "11/18/26, 9:05 AM",,Typeform,Frontend Developer,https://www.linkedin.com/jobs/view/4011111111
                """.getBytes(StandardCharsets.UTF_8));

        mvc.perform(auth(multipart("/api/integrations/linkedin/import").file(file), token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.created").value(2));
        mvc.perform(auth(multipart("/api/integrations/linkedin/import").file(file), token))
                .andExpect(jsonPath("$.created").value(0))
                .andExpect(jsonPath("$.unchanged").value(2));

        mvc.perform(auth(get("/api/applications").param("source", "LinkedIn"), token))
                .andExpect(jsonPath("$.totalItems").value(2))
                .andExpect(jsonPath("$.items[0].status").value("APPLIED"));
    }
}
