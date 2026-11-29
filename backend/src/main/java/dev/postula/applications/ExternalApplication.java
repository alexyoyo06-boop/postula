package dev.postula.applications;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

/**
 * Candidatura tal como la describe un portal externo (InfoJobs, LinkedIn...).
 * {@code steps} son los cambios de estado posteriores al envío, en orden cronológico.
 */
public record ExternalApplication(
        String source,
        String externalId,
        String company,
        String position,
        String url,
        String location,
        LocalDate appliedAt,
        Instant appliedInstant,
        List<Step> steps) {

    public record Step(ApplicationStatus status, Instant at, String note) {
    }

    /** Estado final que resulta de aplicar todos los pasos. */
    public ApplicationStatus finalStatus() {
        return steps.isEmpty() ? ApplicationStatus.APPLIED : steps.getLast().status();
    }
}
