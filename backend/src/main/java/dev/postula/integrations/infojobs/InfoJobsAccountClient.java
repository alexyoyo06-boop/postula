package dev.postula.integrations.infojobs;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestClient;
import org.springframework.web.util.UriComponentsBuilder;

import tools.jackson.databind.JsonNode;

/**
 * Cliente OAuth2 de InfoJobs para leer las inscripciones del candidato.
 * Documentación: developer.infojobs.net → "User OAuth2" y "application-list-5".
 */
@Component
public class InfoJobsAccountClient {

    static final String SCOPE = "MY_APPLICATIONS";
    static final int PAGE_SIZE = 30;
    static final int MAX_PAGES = 20;

    private final RestClient api;
    private final RestClient oauth;
    private final String authorizeUrl;
    private final String tokenPath;
    private final String clientId;
    private final String clientSecret;
    private final String redirectUri;

    public InfoJobsAccountClient(RestClient.Builder builder,
            @Value("${postula.integrations.infojobs.base-url:https://api.infojobs.net}") String apiBase,
            @Value("${postula.integrations.infojobs.oauth-base-url:https://www.infojobs.net}") String oauthBase,
            @Value("${postula.integrations.infojobs.client-id:}") String clientId,
            @Value("${postula.integrations.infojobs.client-secret:}") String clientSecret,
            @Value("${postula.integrations.infojobs.redirect-uri:http://localhost:3000/conectar/infojobs}") String redirectUri) {
        this.api = builder.clone().baseUrl(apiBase).build();
        this.oauth = builder.clone().baseUrl(oauthBase).build();
        this.authorizeUrl = oauthBase + "/api/oauth/user-authorize/index.xhtml";
        this.tokenPath = "/oauth/authorize";
        this.clientId = clientId;
        this.clientSecret = clientSecret;
        this.redirectUri = redirectUri;
    }

    public boolean isConfigured() {
        return !clientId.isBlank() && !clientSecret.isBlank();
    }

    public String authorizeUrl(String state) {
        return UriComponentsBuilder.fromUriString(authorizeUrl)
                .queryParam("scope", SCOPE)
                .queryParam("client_id", clientId)
                .queryParam("redirect_uri", redirectUri)
                .queryParam("response_type", "code")
                .queryParam("state", state)
                .encode()
                .toUriString();
    }

    public Tokens exchangeCode(String code) {
        MultiValueMap<String, String> form = baseForm("authorization_code");
        form.add("code", code);
        return tokenRequest(form);
    }

    public Tokens refresh(String refreshToken) {
        MultiValueMap<String, String> form = baseForm("refresh_token");
        form.add("refresh_token", refreshToken);
        return tokenRequest(form);
    }

    /** Todas las inscripciones, paginando (con un tope para no hacer cientos de peticiones). */
    public List<JsonNode> listApplications(String accessToken) {
        List<JsonNode> all = new ArrayList<>();
        for (int page = 1; page <= MAX_PAGES; page++) {
            final int p = page;
            JsonNode body = api.get()
                    .uri(u -> u.path("/api/5/application")
                            .queryParam("pageSize", PAGE_SIZE)
                            .queryParam("page", p)
                            .queryParam("order", "application-date")
                            .build())
                    .header(HttpHeaders.AUTHORIZATION, basic() + ",Bearer " + accessToken)
                    .retrieve()
                    .body(JsonNode.class);
            if (body == null || !body.has("applications")) {
                break;
            }
            JsonNode apps = body.get("applications");
            apps.forEach(all::add);
            int total = body.path("totalFound").asInt(0);
            if (apps.size() < PAGE_SIZE || all.size() >= total) {
                break;
            }
        }
        return all;
    }

    private MultiValueMap<String, String> baseForm(String grantType) {
        MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
        form.add("grant_type", grantType);
        form.add("client_id", clientId);
        form.add("client_secret", clientSecret);
        form.add("redirect_uri", redirectUri);
        return form;
    }

    private Tokens tokenRequest(MultiValueMap<String, String> form) {
        JsonNode body = oauth.post()
                .uri(tokenPath)
                .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                .body(form)
                .retrieve()
                .body(JsonNode.class);
        if (body == null || !body.has("access_token")) {
            throw new IllegalStateException("InfoJobs no ha devuelto un token");
        }
        return new Tokens(body.get("access_token").asString(),
                body.has("refresh_token") ? body.get("refresh_token").asString() : null,
                body.path("expires_in").asLong(3600));
    }

    private String basic() {
        return "Basic " + Base64.getEncoder()
                .encodeToString((clientId + ":" + clientSecret).getBytes(StandardCharsets.UTF_8));
    }

    public record Tokens(String accessToken, String refreshToken, long expiresInSeconds) {
    }
}
