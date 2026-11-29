package dev.postula.integrations;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;

import org.junit.jupiter.api.Test;

class JobSearchServiceTest {

    private static JobDraft job(String source, String title) {
        return new JobDraft(source, null, "ACME", title, "https://x", null, null, null, null, null, null);
    }

    private static JobSearchProvider provider(String name, boolean configured) {
        JobSearchProvider p = mock(JobSearchProvider.class);
        when(p.name()).thenReturn(name);
        when(p.isConfigured()).thenReturn(configured);
        return p;
    }

    @Test
    void juntaResultadosDeVariosPortales() {
        JobSearchProvider a = provider("A", true);
        JobSearchProvider b = provider("B", true);
        when(a.search("react", "Barcelona")).thenReturn(List.of(job("A", "Frontend")));
        when(b.search("react", "Barcelona")).thenReturn(List.of(job("B", "React dev"), job("B", "Next.js dev")));

        var result = new JobSearchService(List.of(a, b)).search("react", "Barcelona");

        assertThat(result.jobs()).extracting(JobDraft::position)
                .containsExactlyInAnyOrder("Frontend", "React dev", "Next.js dev");
        assertThat(result.providers()).allMatch(JobSearchService.ProviderOutcome::ok);
    }

    @Test
    void unPortalQueFallaNoRompeLaBusqueda() {
        JobSearchProvider ok = provider("Bueno", true);
        JobSearchProvider broken = provider("Roto", true);
        when(ok.search(any(), any())).thenReturn(List.of(job("Bueno", "Dev")));
        when(broken.search(any(), any())).thenThrow(new IllegalStateException("HTTP 500"));

        var result = new JobSearchService(List.of(ok, broken)).search("java", null);

        assertThat(result.jobs()).hasSize(1);
        assertThat(result.providers())
                .filteredOn(o -> o.name().equals("Roto"))
                .singleElement()
                .satisfies(o -> {
                    assertThat(o.ok()).isFalse();
                    assertThat(o.error()).contains("Roto");
                });
    }

    @Test
    void noConsultaPortalesSinCredenciales() {
        JobSearchProvider unconfigured = provider("SinClaves", false);

        var result = new JobSearchService(List.of(unconfigured)).search("java", null);

        verify(unconfigured, never()).search(any(), any());
        assertThat(result.jobs()).isEmpty();
        assertThat(result.providers()).isEmpty();
    }
}
