package dev.postula.integrations;

import java.util.List;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import dev.postula.integrations.JobSearchService.ProviderStatus;
import dev.postula.integrations.JobSearchService.SearchResult;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

@RestController
@RequestMapping("/api/jobs")
@Tag(name = "Portales de empleo")
public class JobsController {

    private final JobSearchService search;
    private final SafeHttpFetcher fetcher;

    public JobsController(JobSearchService search, SafeHttpFetcher fetcher) {
        this.search = search;
        this.fetcher = fetcher;
    }

    @GetMapping("/providers")
    @Operation(summary = "Portales disponibles y si tienen credenciales configuradas")
    public List<ProviderStatus> providers() {
        return search.providers();
    }

    @GetMapping("/search")
    @Operation(summary = "Buscar ofertas en todos los portales configurados a la vez")
    public SearchResult search(@RequestParam @NotBlank @Size(max = 100) String q,
            @RequestParam(required = false) @Size(max = 100) String where) {
        return search.search(q.trim(), where);
    }

    @PostMapping("/import-url")
    @Operation(summary = "Leer una oferta desde su enlace (InfoJobs, LinkedIn, Indeed, web de empresa...)")
    public JobDraft importUrl(@Valid @RequestBody ImportUrlRequest req) {
        SafeHttpFetcher.Page page = fetcher.fetch(req.url());
        return JobPostingParser.parse(page.html(), page.finalUrl());
    }

    @PostMapping("/parse-html")
    @Operation(summary = "Leer una oferta a partir del HTML que envía el botón del navegador "
            + "(sirve para páginas que solo se ven con sesión iniciada, como LinkedIn)")
    public JobDraft parseHtml(@Valid @RequestBody ParseHtmlRequest req) {
        // aquí no se descarga nada (el HTML lo manda el navegador): basta con que sea un enlace http(s)
        java.net.URI uri;
        try {
            uri = java.net.URI.create(req.url().trim());
        } catch (IllegalArgumentException e) {
            throw new dev.postula.common.BusinessRuleException("El enlace no es válido");
        }
        if (uri.getScheme() == null || !uri.getScheme().matches("(?i)https?") || uri.getHost() == null) {
            throw new dev.postula.common.BusinessRuleException("Solo se admiten enlaces http o https");
        }
        return JobPostingParser.parse(req.html(), req.url());
    }

    public record ImportUrlRequest(@NotBlank @Size(max = 2000) String url) {
    }

    public record ParseHtmlRequest(@NotBlank @Size(max = 2000) String url,
            @NotBlank @Size(max = 1_000_000) String html) {
    }
}
