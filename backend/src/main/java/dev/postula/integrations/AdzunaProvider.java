package dev.postula.integrations;

import java.util.ArrayList;
import java.util.List;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import tools.jackson.databind.JsonNode;

/**
 * Adzuna agrega ofertas de cientos de portales y tiene API pública gratuita.
 * Claves en https://developer.adzuna.com → variables ADZUNA_APP_ID y ADZUNA_APP_KEY.
 */
@Component
public class AdzunaProvider implements JobSearchProvider {

    private final RestClient http;
    private final String appId;
    private final String appKey;
    private final String country;

    public AdzunaProvider(RestClient.Builder builder,
            @Value("${postula.integrations.adzuna.base-url:https://api.adzuna.com}") String baseUrl,
            @Value("${postula.integrations.adzuna.app-id:}") String appId,
            @Value("${postula.integrations.adzuna.app-key:}") String appKey,
            @Value("${postula.integrations.adzuna.country:es}") String country) {
        this.http = builder.clone().baseUrl(baseUrl).build();
        this.appId = appId;
        this.appKey = appKey;
        this.country = country;
    }

    @Override
    public String name() {
        return "Adzuna";
    }

    @Override
    public boolean isConfigured() {
        return !appId.isBlank() && !appKey.isBlank();
    }

    @Override
    public List<JobDraft> search(String query, String location) {
        JsonNode body = http.get()
                .uri(u -> {
                    u.path("/v1/api/jobs/{country}/search/1")
                            .queryParam("app_id", appId)
                            .queryParam("app_key", appKey)
                            .queryParam("results_per_page", 20)
                            .queryParam("what", query)
                            .queryParam("content-type", "application/json");
                    if (location != null && !location.isBlank()) {
                        u.queryParam("where", location);
                    }
                    return u.build(country);
                })
                .retrieve()
                .body(JsonNode.class);
        return parse(body);
    }

    static List<JobDraft> parse(JsonNode body) {
        List<JobDraft> out = new ArrayList<>();
        if (body == null || !body.has("results")) {
            return out;
        }
        for (JsonNode r : body.get("results")) {
            out.add(new JobDraft(
                    "Adzuna",
                    Json.text(r, "id"),
                    Json.text(r, "company", "display_name"),
                    Json.plain(Json.text(r, "title")),
                    Json.text(r, "redirect_url"),
                    Json.text(r, "location", "display_name"),
                    null,
                    Json.money(r.get("salary_min")),
                    Json.money(r.get("salary_max")),
                    Json.date(Json.text(r, "created")),
                    Json.plain(Json.text(r, "description"))));
        }
        return out;
    }
}
