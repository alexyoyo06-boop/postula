package dev.postula.integrations;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import org.junit.jupiter.api.Test;

import dev.postula.applications.ApplicationStatus;
import dev.postula.common.BusinessRuleException;
import dev.postula.integrations.infojobs.InfoJobsApplicationMapper;
import tools.jackson.databind.json.JsonMapper;

/** InfoJobs (API) y LinkedIn (exportación de datos) → candidaturas de Postula. */
class ExternalSourcesParsingTest {

    private static final ZoneId MADRID = ZoneId.of("Europe/Madrid");
    private final JsonMapper json = JsonMapper.builder().build();

    // ---------- InfoJobs ----------

    @Test
    void infojobsInscritoYConCvLeidoQuedaEnviada() {
        var app = json.readTree("""
                { "code": "app-1", "date": "2026-11-10T09:00:00.000+0000",
                  "rejected": false, "processClosed": false, "offerRemoved": false,
                  "cvReadEvent": { "date": "2026-11-12T10:00:00.000+0000", "description": "CV leído" },
                  "jobOffer": { "code": "of-1", "title": "Programador Junior Java", "company": "EDISA", "city": "Sant Cugat" } }
                """);

        var ext = InfoJobsApplicationMapper.map(app, MADRID);

        assertThat(ext.source()).isEqualTo("InfoJobs");
        assertThat(ext.externalId()).isEqualTo("app-1");
        assertThat(ext.company()).isEqualTo("EDISA");
        assertThat(ext.position()).isEqualTo("Programador Junior Java");
        assertThat(ext.location()).isEqualTo("Sant Cugat");
        assertThat(ext.appliedAt()).isEqualTo(LocalDate.of(2026, 11, 10));
        assertThat(ext.finalStatus()).isEqualTo(ApplicationStatus.APPLIED);
    }

    @Test
    void infojobsEnProcesoYLuegoDescartadaPasaPorEntrevista() {
        var app = json.readTree("""
                { "code": "app-2", "date": "2026-10-01T09:00:00.000+0000", "rejected": true,
                  "inProcessEvent": { "date": "2026-10-05T09:00:00.000+0000" },
                  "processClosedEvent": { "date": "2026-10-20T09:00:00.000+0000" },
                  "jobOffer": { "title": "Helpdesk", "company": "Sosmatic" } }
                """);

        var ext = InfoJobsApplicationMapper.map(app, MADRID);

        assertThat(ext.steps()).extracting(s -> s.status())
                .containsExactly(ApplicationStatus.INTERVIEW, ApplicationStatus.REJECTED);
        assertThat(ext.steps().get(1).note()).contains("descartada");
    }

    @Test
    void infojobsSinEmpresaVisible() {
        var app = json.readTree("""
                { "code": "app-3", "date": "2026-11-01T09:00:00.000+0000", "jobOffer": { "title": "Dev" } }
                """);

        assertThat(InfoJobsApplicationMapper.map(app, MADRID).company()).isEqualTo("Empresa confidencial");
    }

    // ---------- LinkedIn ----------

    private static final String LINKEDIN_CSV = """
            Application Date,Contact Email,Contact Phone Number,Company Name,Job Title,Job Url,Resume Name,Question And Answers
            "11/21/26, 3:24 PM",yo@example.com,,Holaluz,Frontend Developer React,https://www.linkedin.com/jobs/view/4012345678,cv.pdf,
            "11/18/26, 9:05 AM",yo@example.com,,Typeform,Frontend Developer,https://www.linkedin.com/jobs/view/4011111111/?refId=x,cv.pdf,
            ,,,,,,,
            """;

    @Test
    void linkedinCsv() {
        var apps = LinkedInExportParser.parse(LINKEDIN_CSV.getBytes(StandardCharsets.UTF_8), "Job Applications.csv", MADRID);

        assertThat(apps).hasSize(2);
        assertThat(apps.get(0).company()).isEqualTo("Holaluz");
        assertThat(apps.get(0).externalId()).isEqualTo("job-4012345678");
        assertThat(apps.get(0).appliedAt()).isEqualTo(LocalDate.of(2026, 11, 21));
        assertThat(apps.get(1).externalId()).isEqualTo("job-4011111111"); // ignora los parámetros de la URL
        assertThat(apps).allMatch(a -> a.source().equals("LinkedIn") && a.steps().isEmpty());
    }

    @Test
    void linkedinZipCompletoConVariosCsv() throws Exception {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (ZipOutputStream zip = new ZipOutputStream(bytes)) {
            zip.putNextEntry(new ZipEntry("Profile.csv"));
            zip.write("First Name\nAlex\n".getBytes(StandardCharsets.UTF_8));
            zip.putNextEntry(new ZipEntry("Jobs/Job Applications.csv"));
            zip.write(LINKEDIN_CSV.getBytes(StandardCharsets.UTF_8));
            zip.putNextEntry(new ZipEntry("Jobs/Job Applications_1.csv"));
            zip.write("""
                    Application Date,Company Name,Job Title,Job Url
                    "10/02/26, 11:00 AM",Glovo,Software Engineer Intern,https://www.linkedin.com/jobs/view/3999999999
                    """.getBytes(StandardCharsets.UTF_8));
        }

        var apps = LinkedInExportParser.parse(bytes.toByteArray(), "Basic_LinkedInDataExport.zip", MADRID);

        assertThat(apps).extracting(a -> a.company()).containsExactlyInAnyOrder("Holaluz", "Typeform", "Glovo");
    }

    @Test
    void linkedinZipSinSolicitudesDaUnErrorClaro() throws Exception {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (ZipOutputStream zip = new ZipOutputStream(bytes)) {
            zip.putNextEntry(new ZipEntry("Profile.csv"));
            zip.write("x".getBytes(StandardCharsets.UTF_8));
        }

        assertThatThrownBy(() -> LinkedInExportParser.parse(bytes.toByteArray(), "export.zip", MADRID))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("Solicitudes de empleo");
    }

    @Test
    void csvQueNoEsDeLinkedin() {
        byte[] other = "empresa,puesto\nA,B\n".getBytes(StandardCharsets.UTF_8);
        assertThatThrownBy(() -> LinkedInExportParser.parse(other, "x.csv", MADRID))
                .isInstanceOf(BusinessRuleException.class);
    }
}
