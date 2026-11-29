package dev.postula.applications;

import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;

import dev.postula.common.BusinessRuleException;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;

/**
 * Una candidatura. El estado solo cambia a través de {@link #changeStatus}, que aplica las reglas
 * de {@link ApplicationStatus} y deja rastro en el historial.
 */
@Entity
@Table(name = "job_applications")
public class JobApplication {

    @Id
    private UUID id;

    @Column(name = "user_id", nullable = false, updatable = false)
    private UUID userId;

    @Column(nullable = false)
    private String company;

    @Column(nullable = false)
    private String position;

    private String url;
    private String location;

    /** Portal del que viene: "InfoJobs", "LinkedIn", "Web de la empresa"... */
    private String source;

    /** Id de la candidatura en el portal de origen; permite volver a sincronizar sin duplicar. */
    @Column(name = "external_id")
    private String externalId;

    @Enumerated(EnumType.STRING)
    private Modality modality;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private ApplicationStatus status;

    @Column(name = "salary_min")
    private Integer salaryMin;

    @Column(name = "salary_max")
    private Integer salaryMax;

    @Column(name = "applied_at")
    private LocalDate appliedAt;

    @Column(name = "follow_up_at")
    private LocalDate followUpAt;

    private String notes;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @OneToMany(mappedBy = "application", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("changedAt ASC")
    private List<StatusChange> history = new ArrayList<>();

    protected JobApplication() {
    }

    public JobApplication(UUID userId, String company, String position, ApplicationStatus initialStatus, Instant now) {
        this.id = UUID.randomUUID();
        this.userId = userId;
        this.company = company;
        this.position = position;
        this.status = initialStatus;
        this.createdAt = now;
        this.updatedAt = now;
        this.history.add(new StatusChange(this, null, initialStatus, null, now));
    }

    /**
     * Cambia de estado si la transición está permitida.
     * Al enviarla se fija la fecha de envío y un recordatorio; al cerrarla se quita el recordatorio.
     */
    public void changeStatus(ApplicationStatus next, String note, Instant now, LocalDate today, int followUpDays) {
        if (!status.canTransitionTo(next)) {
            throw new BusinessRuleException(
                    "No se puede pasar de \"" + status.label() + "\" a \"" + next.label() + "\"");
        }
        ApplicationStatus previous = this.status;
        this.status = next;
        if (next == ApplicationStatus.APPLIED && appliedAt == null) {
            appliedAt = today;
        }
        if (next.awaitsCompany()) {
            followUpAt = today.plusDays(followUpDays);
        } else {
            followUpAt = null;
        }
        history.add(new StatusChange(this, previous, next, note, now));
        touch(now);
    }

    public void updateDetails(String company, String position, String url, String location, String source,
            Modality modality, Integer salaryMin, Integer salaryMax, LocalDate appliedAt, LocalDate followUpAt,
            String notes, Instant now) {
        if (salaryMin != null && salaryMax != null && salaryMin > salaryMax) {
            throw new BusinessRuleException("El salario mínimo no puede ser mayor que el máximo");
        }
        this.company = company;
        this.position = position;
        this.url = url;
        this.location = location;
        this.source = source;
        this.modality = modality;
        this.salaryMin = salaryMin;
        this.salaryMax = salaryMax;
        this.appliedAt = appliedAt;
        this.followUpAt = followUpAt;
        this.notes = notes;
        touch(now);
    }

    void linkExternal(String externalId) {
        this.externalId = externalId;
    }

    public boolean needsFollowUp(LocalDate today) {
        return status.awaitsCompany() && followUpAt != null && !followUpAt.isAfter(today);
    }

    private void touch(Instant now) {
        this.updatedAt = now;
    }

    public UUID getId() { return id; }
    public UUID getUserId() { return userId; }
    public String getCompany() { return company; }
    public String getPosition() { return position; }
    public String getUrl() { return url; }
    public String getLocation() { return location; }
    public String getSource() { return source; }
    public String getExternalId() { return externalId; }
    public Modality getModality() { return modality; }
    public ApplicationStatus getStatus() { return status; }
    public Integer getSalaryMin() { return salaryMin; }
    public Integer getSalaryMax() { return salaryMax; }
    public LocalDate getAppliedAt() { return appliedAt; }
    public LocalDate getFollowUpAt() { return followUpAt; }
    public String getNotes() { return notes; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
    public List<StatusChange> getHistory() { return Collections.unmodifiableList(history); }
}
