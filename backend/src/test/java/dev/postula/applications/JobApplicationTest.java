package dev.postula.applications;

import static dev.postula.applications.ApplicationStatus.*;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import dev.postula.common.BusinessRuleException;

class JobApplicationTest {

    private static final Instant NOW = Instant.parse("2026-11-23T10:00:00Z");
    private static final LocalDate TODAY = LocalDate.of(2026, 11, 23);

    private JobApplication app(ApplicationStatus status) {
        return new JobApplication(UUID.randomUUID(), "ACME", "Frontend Junior", status, NOW);
    }

    @Test
    void enviarFijaFechaDeEnvioYRecordatorio() {
        JobApplication a = app(SAVED);

        a.changeStatus(APPLIED, null, NOW, TODAY, 7);

        assertThat(a.getStatus()).isEqualTo(APPLIED);
        assertThat(a.getAppliedAt()).isEqualTo(TODAY);
        assertThat(a.getFollowUpAt()).isEqualTo(TODAY.plusDays(7));
    }

    @Test
    void noSobrescribeLaFechaDeEnvioSiYaExistia() {
        JobApplication a = app(SAVED);
        LocalDate earlier = TODAY.minusDays(3);
        a.updateDetails("ACME", "Frontend Junior", null, null, null, null, null, null, earlier, null, null, NOW);

        a.changeStatus(APPLIED, null, NOW, TODAY, 7);

        assertThat(a.getAppliedAt()).isEqualTo(earlier);
    }

    @Test
    void cerrarLaCandidaturaQuitaElRecordatorio() {
        JobApplication a = app(APPLIED);
        a.changeStatus(INTERVIEW, null, NOW, TODAY, 7);

        a.changeStatus(REJECTED, "No siguen con el proceso", NOW, TODAY, 7);

        assertThat(a.getFollowUpAt()).isNull();
        assertThat(a.needsFollowUp(TODAY.plusYears(1))).isFalse();
    }

    @Test
    void guardaCadaCambioEnElHistorial() {
        JobApplication a = app(SAVED);
        a.changeStatus(APPLIED, null, NOW, TODAY, 7);
        a.changeStatus(INTERVIEW, "Primera ronda", NOW, TODAY, 7);
        a.changeStatus(INTERVIEW, "Segunda ronda con el CTO", NOW, TODAY, 7);

        assertThat(a.getHistory())
                .extracting(StatusChange::getFromStatus, StatusChange::getToStatus)
                .containsExactly(
                        org.assertj.core.groups.Tuple.tuple(null, SAVED),
                        org.assertj.core.groups.Tuple.tuple(SAVED, APPLIED),
                        org.assertj.core.groups.Tuple.tuple(APPLIED, INTERVIEW),
                        org.assertj.core.groups.Tuple.tuple(INTERVIEW, INTERVIEW));
        assertThat(a.getHistory().get(3).getNote()).isEqualTo("Segunda ronda con el CTO");
    }

    @Test
    void rechazaTransicionesNoPermitidas() {
        JobApplication a = app(SAVED);

        assertThatThrownBy(() -> a.changeStatus(OFFER, null, NOW, TODAY, 7))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("Guardada")
                .hasMessageContaining("Oferta");
        assertThat(a.getStatus()).isEqualTo(SAVED);
        assertThat(a.getHistory()).hasSize(1);
    }

    @ParameterizedTest
    @EnumSource(value = ApplicationStatus.class, names = { "ACCEPTED", "REJECTED", "WITHDRAWN" })
    void losEstadosFinalesNoTienenSalida(ApplicationStatus terminal) {
        assertThat(terminal.isTerminal()).isTrue();
        for (ApplicationStatus next : ApplicationStatus.values()) {
            assertThat(terminal.canTransitionTo(next)).isFalse();
        }
    }

    @Test
    void todoEstadoNoFinalPuedeDescartarse() {
        for (ApplicationStatus s : ApplicationStatus.values()) {
            if (!s.isTerminal()) {
                assertThat(s.canTransitionTo(WITHDRAWN)).as(s.name()).isTrue();
            }
        }
    }

    @Test
    void necesitaSeguimientoSoloSiElRecordatorioHaVencido() {
        JobApplication a = app(SAVED);
        a.changeStatus(APPLIED, null, NOW, TODAY, 7);

        assertThat(a.needsFollowUp(TODAY.plusDays(6))).isFalse();
        assertThat(a.needsFollowUp(TODAY.plusDays(7))).isTrue();
        assertThat(a.needsFollowUp(TODAY.plusDays(30))).isTrue();
    }

    @Test
    void validaElRangoSalarial() {
        JobApplication a = app(SAVED);
        assertThatThrownBy(() -> a.updateDetails("ACME", "Dev", null, null, null, null, 40000, 30000, null, null, null, NOW))
                .isInstanceOf(BusinessRuleException.class);
    }
}
