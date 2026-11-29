package dev.postula.stats;

import static dev.postula.applications.ApplicationStatus.*;
import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.Test;

import dev.postula.applications.ApplicationStatus;
import dev.postula.applications.JobApplication;
import dev.postula.stats.StatsCalculator.Stats;

class StatsCalculatorTest {

    private static final ZoneId ZONE = ZoneOffset.UTC;
    private static final LocalDate TODAY = LocalDate.of(2026, 11, 23); // lunes
    private static final UUID USER = UUID.randomUUID();

    /** Crea una candidatura enviada en {@code appliedOn} y le aplica cambios de estado en los días indicados. */
    private static JobApplication applied(LocalDate appliedOn, Object... statusAndDay) {
        JobApplication a = new JobApplication(USER, "ACME", "Dev", SAVED, at(appliedOn));
        a.changeStatus(APPLIED, null, at(appliedOn), appliedOn, 7);
        for (int i = 0; i < statusAndDay.length; i += 2) {
            LocalDate day = (LocalDate) statusAndDay[i + 1];
            a.changeStatus((ApplicationStatus) statusAndDay[i], null, at(day), day, 7);
        }
        return a;
    }

    private static Instant at(LocalDate d) {
        return d.atTime(12, 0).toInstant(ZoneOffset.UTC);
    }

    @Test
    void sinCandidaturasTodoEsCero() {
        Stats s = StatsCalculator.compute(List.of(), TODAY, ZONE);

        assertThat(s.total()).isZero();
        assertThat(s.responseRate()).isZero();
        assertThat(s.avgDaysToFirstResponse()).isNull();
        assertThat(s.weekly()).hasSize(StatsCalculator.WEEKS).allMatch(w -> w.count() == 0);
    }

    @Test
    void calculaTasasSobreLasEnviadas() {
        LocalDate d = TODAY.minusDays(20);
        List<JobApplication> apps = List.of(
                applied(d, INTERVIEW, d.plusDays(4), OFFER, d.plusDays(10)), // respuesta, entrevista, oferta
                applied(d, REJECTED, d.plusDays(2)),                       // respuesta
                applied(d),                                                // sin respuesta
                applied(d),                                                // sin respuesta
                new JobApplication(USER, "Otra", "Dev", SAVED, at(d)));   // guardada: no cuenta

        Stats s = StatsCalculator.compute(apps, TODAY, ZONE);

        assertThat(s.total()).isEqualTo(5);
        assertThat(s.applied()).isEqualTo(4);
        assertThat(s.responseRate()).isEqualTo(0.5);
        assertThat(s.interviewRate()).isEqualTo(0.25);
        assertThat(s.offerRate()).isEqualTo(0.25);
        assertThat(s.avgDaysToFirstResponse()).isEqualTo(3.0); // (4 + 2) / 2
        assertThat(s.byStatus().get(OFFER)).isEqualTo(1);
        assertThat(s.byStatus().get(SAVED)).isEqualTo(1);
    }

    @Test
    void comparaLaTasaDeRespuestaPorPortal() {
        LocalDate d = TODAY.minusDays(20);
        JobApplication linkedin1 = applied(d, INTERVIEW, d.plusDays(3));
        JobApplication linkedin2 = applied(d);
        JobApplication infojobs = applied(d, REJECTED, d.plusDays(1));
        for (JobApplication a : List.of(linkedin1, linkedin2)) {
            a.updateDetails("ACME", "Dev", null, null, "LinkedIn", null, null, null, a.getAppliedAt(), null, null, at(d));
        }
        infojobs.updateDetails("ACME", "Dev", null, null, "InfoJobs", null, null, null, d, null, null, at(d));

        var bySource = StatsCalculator.compute(List.of(linkedin1, linkedin2, infojobs), TODAY, ZONE).bySource();

        assertThat(bySource).extracting(StatsCalculator.SourceStats::source).containsExactly("LinkedIn", "InfoJobs");
        assertThat(bySource.get(0).responseRate()).isEqualTo(0.5);
        assertThat(bySource.get(1).responseRate()).isEqualTo(1.0);
    }

    @Test
    void retirarseNoCuentaComoRespuestaDeLaEmpresa() {
        LocalDate d = TODAY.minusDays(5);
        Stats s = StatsCalculator.compute(List.of(applied(d, WITHDRAWN, d.plusDays(1))), TODAY, ZONE);

        assertThat(s.responseRate()).isZero();
    }

    @Test
    void cuentaSeguimientosPendientes() {
        List<JobApplication> apps = List.of(
                applied(TODAY.minusDays(10)), // recordatorio vencido hace 3 días
                applied(TODAY.minusDays(2))); // aún no toca

        assertThat(StatsCalculator.compute(apps, TODAY, ZONE).pendingFollowUps()).isEqualTo(1);
    }

    @Test
    void agrupaPorSemanasDeLunesADomingo() {
        List<JobApplication> apps = List.of(
                applied(TODAY),                 // esta semana
                applied(TODAY.minusDays(1)),    // domingo: semana anterior
                applied(TODAY.minusDays(7)),    // lunes anterior: semana anterior
                applied(TODAY.minusWeeks(20))); // fuera de la ventana

        var weekly = StatsCalculator.weekly(apps, TODAY);

        assertThat(weekly.getLast().weekStart()).isEqualTo(TODAY);
        assertThat(weekly.getLast().count()).isEqualTo(1);
        assertThat(weekly.get(weekly.size() - 2).count()).isEqualTo(2);
        assertThat(weekly.stream().mapToInt(StatsCalculator.WeekCount::count).sum()).isEqualTo(3);
    }
}
