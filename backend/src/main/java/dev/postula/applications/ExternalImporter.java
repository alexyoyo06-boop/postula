package dev.postula.applications;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import dev.postula.common.BusinessRuleException;

/**
 * Mete en Postula candidaturas que vienen de otro portal. Es idempotente: se identifica cada una por
 * (usuario, portal, id externo), así que sincronizar dos veces no duplica nada; solo avanza el estado
 * si el portal trae novedades y la transición es válida.
 */
@Service
public class ExternalImporter {

    /** Candidaturas sin movimiento desde hace más de esto no generan recordatorio (evita avisos de golpe). */
    static final int STALE_DAYS = 30;

    private final JobApplicationRepository repo;
    private final Clock clock;
    private final int followUpDays;

    public ExternalImporter(JobApplicationRepository repo, Clock clock,
            @Value("${postula.follow-up.default-days}") int followUpDays) {
        this.repo = repo;
        this.clock = clock;
        this.followUpDays = followUpDays;
    }

    @Transactional
    public Summary importAll(UUID userId, List<ExternalApplication> incoming) {
        int created = 0;
        int updated = 0;
        int unchanged = 0;
        for (ExternalApplication ext : incoming) {
            Optional<JobApplication> existing = ext.externalId() == null ? Optional.empty()
                    : repo.findByUserIdAndSourceAndExternalId(userId, ext.source(), ext.externalId());
            if (existing.isEmpty()) {
                repo.save(create(userId, ext));
                created++;
            } else if (advance(existing.get(), ext)) {
                updated++;
            } else {
                unchanged++;
            }
        }
        return new Summary(created, updated, unchanged);
    }

    JobApplication create(UUID userId, ExternalApplication ext) {
        Instant appliedInstant = ext.appliedInstant() != null ? ext.appliedInstant() : clock.instant();
        LocalDate appliedOn = ext.appliedAt() != null ? ext.appliedAt() : LocalDate.ofInstant(appliedInstant, clock.getZone());

        JobApplication a = new JobApplication(userId, ext.company(), ext.position(), ApplicationStatus.SAVED, appliedInstant);
        a.updateDetails(ext.company(), ext.position(), ext.url(), ext.location(), ext.source(), null, null, null,
                appliedOn, null, null, appliedInstant);
        a.linkExternal(ext.externalId());
        a.changeStatus(ApplicationStatus.APPLIED, "Importada desde " + ext.source(), appliedInstant, appliedOn, followUpDays);

        LocalDate lastActivity = appliedOn;
        for (ExternalApplication.Step step : ext.steps()) {
            LocalDate day = LocalDate.ofInstant(step.at(), clock.getZone());
            try {
                a.changeStatus(step.status(), step.note(), step.at(), day, followUpDays);
                lastActivity = day;
            } catch (BusinessRuleException ignored) {
                // el portal a veces repite o salta estados: nos quedamos con los pasos válidos
            }
        }
        if (lastActivity.isBefore(LocalDate.now(clock).minusDays(STALE_DAYS)) && a.getFollowUpAt() != null) {
            a.updateDetails(a.getCompany(), a.getPosition(), a.getUrl(), a.getLocation(), a.getSource(),
                    a.getModality(), a.getSalaryMin(), a.getSalaryMax(), a.getAppliedAt(), null, a.getNotes(),
                    appliedInstant);
        }
        return a;
    }

    /** Si el portal trae un estado más avanzado y la transición es válida, se aplica. */
    private boolean advance(JobApplication a, ExternalApplication ext) {
        ApplicationStatus target = ext.finalStatus();
        if (target == a.getStatus() || !a.getStatus().canTransitionTo(target)) {
            return false;
        }
        Instant now = clock.instant();
        a.changeStatus(target, "Actualizado desde " + ext.source(), now, LocalDate.now(clock), followUpDays);
        return true;
    }

    public record Summary(int created, int updated, int unchanged) {
    }
}
