package dev.postula.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.charset.StandardCharsets;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.AbstractMockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import dev.postula.TestcontainersConfiguration;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Pruebas de extremo a extremo de la API contra un PostgreSQL real (Testcontainers):
 * seguridad, validación, reglas de negocio, aislamiento entre usuarios, CSV y calendario.
 */
@SpringBootTest
@Import(TestcontainersConfiguration.class)
class ApiIntegrationTest {

    private static final JsonMapper JSON = JsonMapper.builder().build();

    @Autowired
    WebApplicationContext context;

    MockMvc mvc;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
    }

    // ---------- helpers ----------

    private String register() throws Exception {
        String email = "user-" + UUID.randomUUID() + "@test.dev";
        String body = """
                {"email":"%s","name":"Alex","password":"contraseña-segura"}""".formatted(email);
        String res = mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        return JSON.readTree(res).get("token").asString();
    }

    private static <B extends AbstractMockHttpServletRequestBuilder<B>> B auth(B req, String token) {
        return req.header("Authorization", "Bearer " + token);
    }

    private JsonNode createApplication(String token, String json) throws Exception {
        String res = mvc.perform(auth(post("/api/applications"), token)
                        .contentType(MediaType.APPLICATION_JSON).content(json))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        return JSON.readTree(res);
    }

    private void changeStatus(String token, String id, String status, int expectedHttp) throws Exception {
        mvc.perform(auth(post("/api/applications/{id}/status", id), token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"" + status + "\"}"))
                .andExpect(status().is(expectedHttp));
    }

    // ---------- autenticación ----------

    @Test
    void sinTokenDevuelve401() throws Exception {
        mvc.perform(get("/api/applications")).andExpect(status().isUnauthorized());
    }

    @Test
    void tokenFalsificadoDevuelve401() throws Exception {
        String forged = "eyJhbGciOiJIUzI1NiJ9.eyJzdWIiOiIxMjMifQ.firma-falsa";
        mvc.perform(auth(get("/api/applications"), forged)).andExpect(status().isUnauthorized());
    }

    @Test
    void registroLoginYPerfil() throws Exception {
        String email = "login-" + UUID.randomUUID() + "@test.dev";
        mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + email + "\",\"name\":\"Alex\",\"password\":\"12345678\"}"))
                .andExpect(status().isCreated());

        // el email se normaliza: mayúsculas no importan
        String res = mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + email.toUpperCase() + "\",\"password\":\"12345678\"}"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        String token = JSON.readTree(res).get("token").asString();

        mvc.perform(auth(get("/api/auth/me"), token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value(email))
                .andExpect(jsonPath("$.name").value("Alex"));
    }

    @Test
    void contraseñaIncorrectaDevuelve401SinDecirSiElEmailExiste() throws Exception {
        mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"no-existe@test.dev\",\"password\":\"loquesea1\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.detail").value("Email o contraseña incorrectos"));
    }

    @Test
    void emailDuplicadoDevuelve409() throws Exception {
        String email = "dup-" + UUID.randomUUID() + "@test.dev";
        String body = "{\"email\":\"" + email + "\",\"name\":\"A\",\"password\":\"12345678\"}";
        mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isCreated());
        mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isConflict());
    }

    // ---------- candidaturas ----------

    @Test
    void validacionDevuelve400ConLosCamposErroneos() throws Exception {
        String token = register();
        mvc.perform(auth(post("/api/applications"), token).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"company\":\"\",\"position\":\"Dev\",\"salaryMin\":40000,\"salaryMax\":30000}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.company").exists())
                .andExpect(jsonPath("$.errors.salaryRangeValid").exists());
    }

    @Test
    void cicloDeVidaCompletoConHistorial() throws Exception {
        String token = register();
        JsonNode created = createApplication(token, """
                {"company":"EDISA","position":"Programador Junior","location":"Barcelona","modality":"HYBRID"}""");
        String id = created.get("id").asString();
        assertThat(created.get("status").asString()).isEqualTo("SAVED");

        changeStatus(token, id, "APPLIED", 200);
        changeStatus(token, id, "INTERVIEW", 200);
        changeStatus(token, id, "SAVED", 422); // no se puede volver atrás

        mvc.perform(auth(get("/api/applications/{id}", id), token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("INTERVIEW"))
                .andExpect(jsonPath("$.appliedAt").isNotEmpty())
                .andExpect(jsonPath("$.history.length()").value(3))
                .andExpect(jsonPath("$.history[2].from").value("APPLIED"))
                .andExpect(jsonPath("$.allowedNext").isArray());

        mvc.perform(auth(put("/api/applications/{id}", id), token).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"company\":\"EDISA\",\"position\":\"Programador Junior Java\",\"notes\":\"Llamar a RRHH\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.position").value("Programador Junior Java"))
                .andExpect(jsonPath("$.status").value("INTERVIEW")); // editar no toca el estado

        mvc.perform(auth(delete("/api/applications/{id}", id), token)).andExpect(status().isNoContent());
        mvc.perform(auth(get("/api/applications/{id}", id), token)).andExpect(status().isNotFound());
    }

    @Test
    void unUsuarioNoVeNiTocaLasCandidaturasDeOtro() throws Exception {
        String alice = register();
        String bob = register();
        String id = createApplication(alice, "{\"company\":\"Secreta\",\"position\":\"Dev\"}").get("id").asString();

        mvc.perform(auth(get("/api/applications/{id}", id), bob)).andExpect(status().isNotFound());
        changeStatus(bob, id, "APPLIED", 404);
        mvc.perform(auth(delete("/api/applications/{id}", id), bob)).andExpect(status().isNotFound());
        mvc.perform(auth(get("/api/applications"), bob))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalItems").value(0));
    }

    @Test
    void filtraPorEstadoYTextoYPagina() throws Exception {
        String token = register();
        createApplication(token, "{\"company\":\"Mercadona Tech\",\"position\":\"Frontend\",\"status\":\"APPLIED\"}");
        createApplication(token, "{\"company\":\"Glovo\",\"position\":\"Backend\",\"status\":\"APPLIED\"}");
        createApplication(token, "{\"company\":\"Wallapop\",\"position\":\"Frontend\"}");

        mvc.perform(auth(get("/api/applications").param("status", "APPLIED").param("q", "front"), token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalItems").value(1))
                .andExpect(jsonPath("$.items[0].company").value("Mercadona Tech"));

        mvc.perform(auth(get("/api/applications").param("size", "2"), token))
                .andExpect(jsonPath("$.items.length()").value(2))
                .andExpect(jsonPath("$.totalPages").value(2));

        // los comodines de LIKE se escapan: "%" no lo encuentra todo
        mvc.perform(auth(get("/api/applications").param("q", "%"), token))
                .andExpect(jsonPath("$.totalItems").value(0));
    }

    @Test
    void estadisticas() throws Exception {
        String token = register();
        String a = createApplication(token, "{\"company\":\"A\",\"position\":\"Dev\",\"status\":\"APPLIED\"}")
                .get("id").asString();
        createApplication(token, "{\"company\":\"B\",\"position\":\"Dev\",\"status\":\"APPLIED\"}");
        changeStatus(token, a, "INTERVIEW", 200);

        mvc.perform(auth(get("/api/stats"), token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total").value(2))
                .andExpect(jsonPath("$.applied").value(2))
                .andExpect(jsonPath("$.responseRate").value(0.5))
                .andExpect(jsonPath("$.byStatus.INTERVIEW").value(1))
                .andExpect(jsonPath("$.weekly.length()").value(12))
                .andExpect(jsonPath("$.bySource[0].source").value("Sin portal"));
    }

    @Test
    void elPortalSeDeduceDelEnlaceYSeFiltraPorEl() throws Exception {
        String token = register();
        JsonNode a = createApplication(token,
                "{\"company\":\"EDISA\",\"position\":\"Dev\",\"url\":\"https://www.infojobs.net/barcelona/dev/of-1\"}");
        assertThat(a.get("source").asString()).isEqualTo("InfoJobs");
        createApplication(token, "{\"company\":\"Glovo\",\"position\":\"Dev\",\"source\":\"LinkedIn\"}");
        createApplication(token, "{\"company\":\"Propia\",\"position\":\"Dev\",\"url\":\"https://careers.propia.es/1\"}");

        mvc.perform(auth(get("/api/applications/sources"), token))
                .andExpect(jsonPath("$.length()").value(3))
                .andExpect(jsonPath("$[0]").value("InfoJobs"));
        mvc.perform(auth(get("/api/applications").param("source", "linkedin"), token))
                .andExpect(jsonPath("$.totalItems").value(1))
                .andExpect(jsonPath("$.items[0].company").value("Glovo"));
    }

    // ---------- CSV y calendario ----------

    @Test
    void importaCsvConErroresPorFilaYLoExporta() throws Exception {
        String token = register();
        String csv = """
                empresa,puesto,estado,fecha_envio,modalidad,salario_min
                Condis,Operario almacén,Enviada,21/11/2026,presencial,"18.000 €"
                Bon Preu,Dependiente,APPLIED,2026-11-21,,
                ,Sin empresa,Enviada,,,
                Sosmatic,Helpdesk N1,Volando,,,
                """;
        var file = new MockMultipartFile("file", "ofertas.csv", "text/csv",
                ("﻿" + csv).getBytes(StandardCharsets.UTF_8));

        mvc.perform(auth(multipart("/api/applications/import").file(file), token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.imported").value(2))
                .andExpect(jsonPath("$.errors.length()").value(2))
                .andExpect(jsonPath("$.errors[0]").value(org.hamcrest.Matchers.startsWith("Fila 4")))
                .andExpect(jsonPath("$.errors[1]").value(org.hamcrest.Matchers.containsString("Volando")));

        String exported = mvc.perform(auth(get("/api/applications/export.csv"), token))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        assertThat(exported).startsWith("﻿empresa,puesto").contains("Condis").contains("2026-11-21")
                .contains("ONSITE").contains("18000");
    }

    @Test
    void calendarioIcsConLosSeguimientos() throws Exception {
        String token = register();
        createApplication(token,
                "{\"company\":\"Glovo, S.L.\",\"position\":\"Backend\",\"status\":\"APPLIED\",\"followUpAt\":\"2026-12-01\"}");
        createApplication(token, "{\"company\":\"Guardada\",\"position\":\"Sin enviar\"}");

        String ics = mvc.perform(auth(get("/api/applications/calendar.ics"), token))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);

        assertThat(ics).startsWith("BEGIN:VCALENDAR\r\n").endsWith("END:VCALENDAR\r\n")
                .contains("DTSTART;VALUE=DATE:20261201")
                .contains("Glovo\\, S.L.") // las comas se escapan según RFC 5545
                .doesNotContain("Sin enviar");
        assertThat(ics.split("BEGIN:VEVENT", -1)).hasSize(2);
    }

    @Test
    void importarDesdeEnlaceBloqueaRedInterna() throws Exception {
        String token = register();
        mvc.perform(auth(post("/api/jobs/import-url"), token).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"url\":\"http://169.254.169.254/latest/meta-data/\"}"))
                .andExpect(status().is(422));
    }

    @Test
    void mismaOfertaDosVecesDa409ConElIdExistente() throws Exception {
        String token = register();
        String body = "{\"company\":\"Glovo\",\"position\":\"Dev\",\"url\":\"https://www.infojobs.net/x/of-123\"}";
        String id = createApplication(token, body).get("id").asString();

        mvc.perform(auth(post("/api/applications"), token).contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.existingId").value(id));
    }

    @Test
    void leeUnaOfertaDesdeElHtmlQueMandaElNavegador() throws Exception {
        String token = register();
        String html = "<html><head><script type=\\\"application/ld+json\\\">"
                + "{\\\"@type\\\":\\\"JobPosting\\\",\\\"title\\\":\\\"Frontend React\\\","
                + "\\\"hiringOrganization\\\":{\\\"name\\\":\\\"Holaluz\\\"}}</script></head></html>";
        mvc.perform(auth(post("/api/jobs/parse-html"), token).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"url\":\"https://www.linkedin.com/jobs/view/1\",\"html\":\"" + html + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.source").value("LinkedIn"))
                .andExpect(jsonPath("$.company").value("Holaluz"))
                .andExpect(jsonPath("$.position").value("Frontend React"));

        mvc.perform(auth(post("/api/jobs/parse-html"), token).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"url\":\"file:///etc/passwd\",\"html\":\"<html></html>\"}"))
                .andExpect(status().is(422));
    }

    @Test
    void docsYHealthSonPublicos() throws Exception {
        mvc.perform(get("/actuator/health")).andExpect(status().isOk());
        mvc.perform(get("/v3/api-docs")).andExpect(status().isOk())
                .andExpect(jsonPath("$.info.title").value("Postula API"));
    }
}
