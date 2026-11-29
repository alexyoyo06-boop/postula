package dev.postula.applications;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

public final class ApplicationDtos {

    private ApplicationDtos() {
    }

    public record ApplicationRequest(
            @NotBlank @Size(max = 150) String company,
            @NotBlank @Size(max = 150) String position,
            @Size(max = 500) String url,
            @Size(max = 150) String location,
            @Size(max = 50) String source,
            Modality modality,
            ApplicationStatus status,
            @PositiveOrZero Integer salaryMin,
            @PositiveOrZero Integer salaryMax,
            LocalDate appliedAt,
            LocalDate followUpAt,
            @Size(max = 10_000) String notes) {

        @AssertTrue(message = "El salario mínimo no puede ser mayor que el máximo")
        boolean isSalaryRangeValid() {
            return salaryMin == null || salaryMax == null || salaryMin <= salaryMax;
        }
    }

    public record StatusChangeRequest(@NotNull ApplicationStatus status, @Size(max = 500) String note) {
    }

    public record ApplicationSummary(
            UUID id, String company, String position, String location, String source, Modality modality,
            ApplicationStatus status, Integer salaryMin, Integer salaryMax,
            LocalDate appliedAt, LocalDate followUpAt, boolean needsFollowUp, Instant updatedAt) {

        static ApplicationSummary from(JobApplication a, LocalDate today) {
            return new ApplicationSummary(a.getId(), a.getCompany(), a.getPosition(), a.getLocation(),
                    a.getSource(), a.getModality(), a.getStatus(), a.getSalaryMin(), a.getSalaryMax(), a.getAppliedAt(),
                    a.getFollowUpAt(), a.needsFollowUp(today), a.getUpdatedAt());
        }
    }

    public record ApplicationDetail(
            UUID id, String company, String position, String url, String location, String source,
            Modality modality, ApplicationStatus status, Set<ApplicationStatus> allowedNext, Integer salaryMin, Integer salaryMax,
            LocalDate appliedAt, LocalDate followUpAt, boolean needsFollowUp, String notes,
            Instant createdAt, Instant updatedAt, List<HistoryEntry> history) {

        static ApplicationDetail from(JobApplication a, LocalDate today) {
            return new ApplicationDetail(a.getId(), a.getCompany(), a.getPosition(), a.getUrl(), a.getLocation(),
                    a.getSource(), a.getModality(), a.getStatus(), a.getStatus().allowedNext(), a.getSalaryMin(),
                    a.getSalaryMax(), a.getAppliedAt(), a.getFollowUpAt(), a.needsFollowUp(today), a.getNotes(),
                    a.getCreatedAt(), a.getUpdatedAt(),
                    a.getHistory().stream().map(HistoryEntry::from).toList());
        }
    }

    public record HistoryEntry(ApplicationStatus from, ApplicationStatus to, String note, Instant at) {
        static HistoryEntry from(StatusChange c) {
            return new HistoryEntry(c.getFromStatus(), c.getToStatus(), c.getNote(), c.getChangedAt());
        }
    }

    public record PageResponse<T>(List<T> items, int page, int size, long totalItems, int totalPages) {
    }

    public record ImportResult(int imported, List<String> errors) {
    }
}
