package dev.postula.integrations;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;

import org.junit.jupiter.api.Test;

import dev.postula.applications.Modality;
import tools.jackson.databind.json.JsonMapper;

/** Respuestas reales (recortadas) de las APIs de Adzuna e InfoJobs. */
class ProviderParsingTest {

    private final JsonMapper json = JsonMapper.builder().build();

    @Test
    void adzuna() {
        var body = json.readTree("""
                { "count": 1, "results": [ {
                    "id": "4821", "title": "<strong>React</strong> Developer",
                    "company": { "display_name": "Acme" },
                    "location": { "display_name": "Barcelona, Cataluña" },
                    "salary_min": 28000.0, "salary_max": 34000.0,
                    "created": "2026-11-20T08:00:00Z",
                    "redirect_url": "https://www.adzuna.es/details/4821",
                    "description": "Proyecto <b>Next.js</b>" } ] }
                """);

        var jobs = AdzunaProvider.parse(body);

        assertThat(jobs).singleElement().satisfies(j -> {
            assertThat(j.position()).isEqualTo("React Developer");
            assertThat(j.company()).isEqualTo("Acme");
            assertThat(j.salaryMin()).isEqualTo(28000);
            assertThat(j.publishedAt()).isEqualTo(LocalDate.of(2026, 11, 20));
            assertThat(j.description()).isEqualTo("Proyecto Next.js");
        });
    }

    @Test
    void infojobs() {
        var body = json.readTree("""
                { "totalResults": 1, "offers": [ {
                    "id": "abc123", "title": "Programador Junior Java",
                    "province": { "id": 9, "value": "Barcelona" }, "city": "Sant Cugat del Vallès",
                    "link": "https://www.infojobs.net/sant-cugat/programador/of-iabc123",
                    "author": { "name": "EDISA" },
                    "teleworking": { "value": "Híbrido" },
                    "salaryMin": { "value": "24.000 €" }, "salaryMax": { "value": "" },
                    "published": "2026-11-19T10:15:00.000Z" } ] }
                """);

        var jobs = InfoJobsProvider.parse(body);

        assertThat(jobs).singleElement().satisfies(j -> {
            assertThat(j.company()).isEqualTo("EDISA");
            assertThat(j.location()).isEqualTo("Sant Cugat del Vallès, Barcelona");
            assertThat(j.modality()).isEqualTo(Modality.HYBRID);
            assertThat(j.salaryMin()).isEqualTo(24000);
            assertThat(j.salaryMax()).isNull();
        });
    }

    @Test
    void claveDeProvinciaDeInfoJobs() {
        assertThat(InfoJobsProvider.provinceKey("A Coruña")).isEqualTo("a-coruna");
        assertThat(InfoJobsProvider.provinceKey(" Barcelona ")).isEqualTo("barcelona");
    }
}
