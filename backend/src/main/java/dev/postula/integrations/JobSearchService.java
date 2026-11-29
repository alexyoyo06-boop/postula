package dev.postula.integrations;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import jakarta.annotation.PreDestroy;

/**
 * Consulta todos los portales configurados a la vez (hilos virtuales) y junta los resultados.
 * Si un portal falla o tarda demasiado, los demás siguen: se devuelve su error en lugar de romper la búsqueda.
 */
@Service
public class JobSearchService {

    private static final Logger log = LoggerFactory.getLogger(JobSearchService.class);
    static final Duration TIMEOUT = Duration.ofSeconds(8);

    private final List<JobSearchProvider> providers;
    private final ExecutorService executor = Executors.newVirtualThreadPerTaskExecutor();

    public JobSearchService(List<JobSearchProvider> providers) {
        this.providers = providers;
    }

    public List<ProviderStatus> providers() {
        return providers.stream().map(p -> new ProviderStatus(p.name(), p.isConfigured())).toList();
    }

    public SearchResult search(String query, String location) {
        List<JobSearchProvider> active = providers.stream().filter(JobSearchProvider::isConfigured).toList();
        List<CompletableFuture<ProviderResult>> futures = active.stream()
                .map(p -> CompletableFuture.supplyAsync(() -> run(p, query, location), executor)
                        .completeOnTimeout(new ProviderResult(p.name(), List.of(), "No ha respondido a tiempo"),
                                TIMEOUT.toMillis(), TimeUnit.MILLISECONDS))
                .toList();

        List<JobDraft> jobs = new ArrayList<>();
        List<ProviderOutcome> outcomes = new ArrayList<>();
        for (CompletableFuture<ProviderResult> f : futures) {
            ProviderResult r = f.join();
            jobs.addAll(r.jobs());
            outcomes.add(new ProviderOutcome(r.provider(), r.error() == null, r.error()));
        }
        return new SearchResult(jobs, outcomes);
    }

    private ProviderResult run(JobSearchProvider p, String query, String location) {
        try {
            return new ProviderResult(p.name(), p.search(query, location), null);
        } catch (RuntimeException e) {
            log.warn("Error buscando en {}: {}", p.name(), e.toString());
            return new ProviderResult(p.name(), List.of(), "Error al consultar " + p.name());
        }
    }

    @PreDestroy
    void shutdown() {
        executor.shutdownNow();
    }

    record ProviderResult(String provider, List<JobDraft> jobs, String error) {
    }

    public record ProviderStatus(String name, boolean configured) {
    }

    public record ProviderOutcome(String name, boolean ok, String error) {
    }

    public record SearchResult(List<JobDraft> jobs, List<ProviderOutcome> providers) {
    }
}
