package dev.postula.integrations;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;

import org.junit.jupiter.api.Test;

import dev.postula.applications.Modality;

class JobPostingParserTest {

    private static String page(String jsonLd) {
        return """
                <html><head>
                <title>Oferta - Portal</title>
                <script type="application/ld+json">%s</script>
                </head><body></body></html>
                """.formatted(jsonLd);
    }

    @Test
    void leeUnJobPostingCompleto() {
        String html = page("""
                {
                  "@context": "https://schema.org",
                  "@type": "JobPosting",
                  "title": "Desarrollador/a Frontend React",
                  "datePosted": "2026-11-18T09:30:00+01:00",
                  "description": "<p>Buscamos <b>frontend</b> con React.</p><ul><li>TypeScript</li></ul>",
                  "hiringOrganization": { "@type": "Organization", "name": "Acme Tech" },
                  "jobLocation": { "@type": "Place", "address": {
                      "addressLocality": "Barcelona", "addressRegion": "Cataluña", "addressCountry": "ES" } },
                  "baseSalary": { "@type": "MonetaryAmount", "currency": "EUR",
                      "value": { "@type": "QuantitativeValue", "minValue": 26000, "maxValue": 32000, "unitText": "YEAR" } },
                  "identifier": { "@type": "PropertyValue", "value": "of-123" }
                }
                """);

        JobDraft d = JobPostingParser.parse(html, "https://www.infojobs.net/barcelona/frontend/of-123");

        assertThat(d.source()).isEqualTo("InfoJobs");
        assertThat(d.position()).isEqualTo("Desarrollador/a Frontend React");
        assertThat(d.company()).isEqualTo("Acme Tech");
        assertThat(d.location()).isEqualTo("Barcelona, Cataluña");
        assertThat(d.salaryMin()).isEqualTo(26000);
        assertThat(d.salaryMax()).isEqualTo(32000);
        assertThat(d.publishedAt()).isEqualTo(LocalDate.of(2026, 11, 18));
        assertThat(d.externalId()).isEqualTo("of-123");
        assertThat(d.description()).contains("Buscamos frontend con React.").doesNotContain("<");
    }

    @Test
    void encuentraElJobPostingDentroDeGraphYConvierteSalarioMensual() {
        String html = page("""
                { "@context": "https://schema.org", "@graph": [
                    { "@type": "WebPage", "name": "Empleo" },
                    { "@type": ["JobPosting"], "title": "Backend Java",
                      "hiringOrganization": "Startup SL",
                      "jobLocationType": "TELECOMMUTE",
                      "baseSalary": { "value": { "value": 2000, "unitText": "MONTH" } } }
                ] }
                """);

        JobDraft d = JobPostingParser.parse(html, "https://careers.startup.es/jobs/42");

        assertThat(d.position()).isEqualTo("Backend Java");
        assertThat(d.company()).isEqualTo("Startup SL");
        assertThat(d.modality()).isEqualTo(Modality.REMOTE);
        assertThat(d.salaryMin()).isEqualTo(24000);
        assertThat(d.salaryMax()).isEqualTo(24000);
        assertThat(d.source()).isEqualTo("Web de la empresa");
    }

    @Test
    void ignoraJsonLdRotoYUsaOpenGraph() {
        String html = """
                <html><head>
                <script type="application/ld+json">{ esto no es json </script>
                <meta property="og:title" content="Técnico Helpdesk N1">
                <meta property="og:site_name" content="Sosmatic">
                <meta name="description" content="Soporte a usuarios en catalán y castellano.">
                <title>Ignorado</title>
                </head></html>
                """;

        JobDraft d = JobPostingParser.parse(html, "https://www.linkedin.com/jobs/view/1");

        assertThat(d.source()).isEqualTo("LinkedIn");
        assertThat(d.position()).isEqualTo("Técnico Helpdesk N1");
        assertThat(d.company()).isEqualTo("Sosmatic");
        assertThat(d.description()).isEqualTo("Soporte a usuarios en catalán y castellano.");
        assertThat(d.salaryMin()).isNull();
    }

    @Test
    void variasUbicacionesSeUnen() {
        String html = page("""
                { "@type": "JobPosting", "title": "QA",
                  "jobLocation": [
                    { "address": { "addressLocality": "Madrid" } },
                    { "address": { "addressLocality": "Barcelona" } } ] }
                """);

        assertThat(JobPostingParser.parse(html, "https://example.com").location()).isEqualTo("Madrid / Barcelona");
    }

    @Test
    void sinJsonLdAdivinaPorElTituloDeLinkedIn() {
        String html = "<html><head><meta property=\"og:title\" content=\"Holaluz hiring Frontend Developer in Barcelona\"></head></html>";

        JobDraft d = JobPostingParser.parse(html, "https://www.linkedin.com/jobs/view/1");

        assertThat(d.company()).isEqualTo("Holaluz");
        assertThat(d.position()).isEqualTo("Frontend Developer");
        assertThat(d.location()).isEqualTo("Barcelona");
    }

    @Test
    void sinJsonLdTituloConBarras() {
        String html = "<html><head><title>Programador Junior Java | EDISA | LinkedIn</title></head></html>";

        JobDraft d = JobPostingParser.parse(html, "https://www.linkedin.com/jobs/view/2");

        assertThat(d.position()).isEqualTo("Programador Junior Java");
        assertThat(d.company()).isEqualTo("EDISA");
    }

    @Test
    void recortaDescripcionesLargas() {
        String longText = "a".repeat(5000);
        assertThat(JobPostingParser.cleanDescription(longText)).hasSizeLessThanOrEqualTo(1501).endsWith("…");
    }
}
