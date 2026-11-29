package dev.postula.applications;

import java.util.EnumSet;
import java.util.Set;

/**
 * Ciclo de vida de una candidatura. Cada estado declara a qué estados puede pasar,
 * así las reglas viven en un único sitio y se pueden testear sin base de datos.
 */
public enum ApplicationStatus {

    SAVED("Guardada"),
    APPLIED("Enviada"),
    INTERVIEW("Entrevista"),
    TECHNICAL_TEST("Prueba técnica"),
    OFFER("Oferta"),
    ACCEPTED("Aceptada"),
    REJECTED("Rechazada"),
    WITHDRAWN("Descartada");

    private final String label;

    ApplicationStatus(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }

    public Set<ApplicationStatus> allowedNext() {
        return switch (this) {
            case SAVED -> EnumSet.of(APPLIED, WITHDRAWN);
            case APPLIED -> EnumSet.of(INTERVIEW, TECHNICAL_TEST, OFFER, REJECTED, WITHDRAWN);
            case INTERVIEW -> EnumSet.of(INTERVIEW, TECHNICAL_TEST, OFFER, REJECTED, WITHDRAWN);
            case TECHNICAL_TEST -> EnumSet.of(INTERVIEW, OFFER, REJECTED, WITHDRAWN);
            case OFFER -> EnumSet.of(ACCEPTED, REJECTED, WITHDRAWN);
            case ACCEPTED, REJECTED, WITHDRAWN -> EnumSet.noneOf(ApplicationStatus.class);
        };
    }

    /** INTERVIEW -> INTERVIEW es válido: representa otra ronda de entrevistas. */
    public boolean canTransitionTo(ApplicationStatus next) {
        return allowedNext().contains(next);
    }

    public boolean isTerminal() {
        return allowedNext().isEmpty();
    }

    /** La empresa ha contestado (para bien o para mal). */
    public boolean isCompanyResponse() {
        return this == INTERVIEW || this == TECHNICAL_TEST || this == OFFER || this == ACCEPTED || this == REJECTED;
    }

    /** Se ha llegado al menos a una entrevista o prueba. */
    public boolean isInterviewOrBeyond() {
        return this == INTERVIEW || this == TECHNICAL_TEST || this == OFFER || this == ACCEPTED;
    }

    /** Estados en los que tiene sentido un recordatorio de seguimiento. */
    public boolean awaitsCompany() {
        return this == APPLIED || this == INTERVIEW || this == TECHNICAL_TEST;
    }
}
