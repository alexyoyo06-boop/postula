package dev.postula.integrations;

import java.nio.charset.StandardCharsets;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.Locale;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import dev.postula.applications.Modality;
import tools.jackson.databind.JsonNode;

/**
 * API oficial de InfoJobs (el portal de empleo más usado en España).
 * Se registra una app en https://developer.infojobs.net → INFOJOBS_CLIENT_ID e INFOJOBS_CLIENT_SECRET.
 * La búsqueda de ofertas usa autenticación Basic con las credenciales de la app.
 */
@Component
public class InfoJobsProvider implements JobSearchProvider {

    private final RestClient http;
    private final String clientId;
    private final String clientSecret;

    public InfoJobsProvider(RestClient.Builder builder,
            @Value("${postula.integrations.infojobs.base-url:https://api.infojobs.net}") String baseUrl,
            @Value("${postula.integrations.infojobs.client-id:}") String clientId,
            @Value("${postula.integrations.infojobs.client-secret:}") String clientSecret) {
        this.http = builder.clone().baseUrl(baseUrl).build();
        this.clientId = clientId;
        this.clientSecret = clientSecret;
    }

    @Override
    public String name() {
        return "InfoJobs";
    }

    @Override
    public boolean isConfigured() {
        return !clientId.isBlank() && !clientSecret.isBlank();
    }

    @Override
    public List<JobDraft> search(String query, String location) {
        String basic = Base64.getEncoder()
                .encodeToString((clientId + ":" + clientSecret).getBytes(StandardCharsets.UTF_8));
        JsonNode body = http.get()
                .uri(u -> {
                    u.path("/api/9/offer").queryParam("q", query).queryParam("maxResults", 20);
                    if (location != null && !location.isBlank()) {
                        u.queryParam("province", provinceKey(location));
                    }
                    return u.build();
                })
                .header(HttpHeaders.AUTHORIZATION, "Basic " + basic)
                .retrieve()
                .body(JsonNode.class);
        return parse(body);
    }

    static List<JobDraft> parse(JsonNode body) {
        List<JobDraft> out = new ArrayList<>();
        if (body == null || !body.has("offers")) {
            return out;
        }
        for (JsonNode o : body.get("offers")) {
            String city = Json.text(o, "city");
            String province = Json.text(o, "province", "value");
            String location = city != null && province != null && !city.equalsIgnoreCase(province)
                    ? city + ", " + province
                    : (city != null ? city : province);
            out.add(new JobDraft(
                    "InfoJobs",
                    Json.text(o, "id"),
                    Json.text(o, "author", "name"),
                    Json.text(o, "title"),
                    Json.text(o, "link"),
                    location,
                    modality(Json.text(o, "teleworking", "value")),
                    Json.money(o.path("salaryMin").get("value")),
                    Json.money(o.path("salaryMax").get("value")),
                    Json.date(Json.text(o, "published")),
                    null));
        }
        return out;
    }

    static Modality modality(String teleworking) {
        if (teleworking == null) {
            return null;
        }
        String t = teleworking.toLowerCase(Locale.ROOT);
        if (t.contains("solo teletrabajo") || t.equals("teletrabajo")) return Modality.REMOTE;
        if (t.contains("híbrido") || t.contains("hibrido")) return Modality.HYBRID;
        if (t.contains("presencial")) return Modality.ONSITE;
        return null;
    }

    /** InfoJobs identifica las provincias por clave: "Barcelona" → "barcelona", "A Coruña" → "a-coruna". */
    static String provinceKey(String location) {
        String noAccents = Normalizer.normalize(location.trim(), Normalizer.Form.NFD).replaceAll("\\p{M}", "");
        return noAccents.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+", "-").replaceAll("(^-|-$)", "");
    }
}
