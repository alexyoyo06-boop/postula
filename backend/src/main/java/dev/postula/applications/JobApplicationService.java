package dev.postula.applications;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Stream;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import dev.postula.applications.ApplicationDtos.ApplicationDetail;
import dev.postula.applications.ApplicationDtos.ApplicationRequest;
import dev.postula.applications.ApplicationDtos.ApplicationSummary;
import dev.postula.applications.ApplicationDtos.PageResponse;
import dev.postula.applications.ApplicationDtos.StatusChangeRequest;
import dev.postula.common.DuplicateApplicationException;
import dev.postula.common.NotFoundException;

@Service
public class JobApplicationService {

    private final JobApplicationRepository repo;
    private final Clock clock;
    private final int followUpDays;

    public JobApplicationService(JobApplicationRepository repo, Clock clock,
            @Value("${postula.follow-up.default-days}") int followUpDays) {
        this.repo = repo;
        this.clock = clock;
        this.followUpDays = followUpDays;
    }

    @Transactional(readOnly = true)
    public PageResponse<ApplicationSummary> list(UUID userId, Set<ApplicationStatus> statuses, Modality modality,
            String source, String query, Pageable pageable) {
        List<Specification<JobApplication>> filters = Stream.of(
                ApplicationSpecs.ownedBy(userId),
                ApplicationSpecs.statusIn(statuses),
                ApplicationSpecs.modality(modality),
                ApplicationSpecs.source(source),
                ApplicationSpecs.text(query))
                .filter(Objects::nonNull)
                .toList();
        Page<JobApplication> page = repo.findAll(Specification.allOf(filters), pageable);
        LocalDate today = today();
        return new PageResponse<>(
                page.getContent().stream().map(a -> ApplicationSummary.from(a, today)).toList(),
                page.getNumber(), page.getSize(), page.getTotalElements(), page.getTotalPages());
    }

    @Transactional(readOnly = true)
    public ApplicationDetail get(UUID userId, UUID id) {
        return ApplicationDetail.from(find(userId, id), today());
    }

    @Transactional
    public ApplicationDetail create(UUID userId, ApplicationRequest req) {
        String url = blankToNull(req.url());
        if (url != null) {
            repo.findFirstByUserIdAndUrl(userId, url).ifPresent(existing -> {
                throw new DuplicateApplicationException(existing.getId());
            });
        }
        JobApplication app = newApplication(userId, req);
        return ApplicationDetail.from(repo.save(app), today());
    }

    /** Usado también por la importación CSV y por "importar desde enlace". */
    JobApplication newApplication(UUID userId, ApplicationRequest req) {
        ApplicationStatus status = req.status() != null ? req.status() : ApplicationStatus.SAVED;
        Instant now = clock.instant();
        LocalDate today = today();
        JobApplication app = new JobApplication(userId, req.company().trim(), req.position().trim(), status, now);

        LocalDate appliedAt = req.appliedAt();
        if (appliedAt == null && status != ApplicationStatus.SAVED && status != ApplicationStatus.WITHDRAWN) {
            appliedAt = today;
        }
        LocalDate followUpAt = req.followUpAt();
        if (followUpAt == null && status.awaitsCompany()) {
            LocalDate base = appliedAt != null ? appliedAt : today;
            followUpAt = base.plusDays(followUpDays);
        }
        app.updateDetails(app.getCompany(), app.getPosition(), blankToNull(req.url()), blankToNull(req.location()),
                sourceOf(req), req.modality(), req.salaryMin(), req.salaryMax(), appliedAt, followUpAt, blankToNull(req.notes()), now);
        return app;
    }

    @Transactional
    public ApplicationDetail update(UUID userId, UUID id, ApplicationRequest req) {
        JobApplication app = find(userId, id);
        app.updateDetails(req.company().trim(), req.position().trim(), blankToNull(req.url()),
                blankToNull(req.location()), sourceOf(req), req.modality(), req.salaryMin(), req.salaryMax(), req.appliedAt(),
                req.followUpAt(), blankToNull(req.notes()), clock.instant());
        return ApplicationDetail.from(app, today());
    }

    @Transactional
    public ApplicationDetail changeStatus(UUID userId, UUID id, StatusChangeRequest req) {
        JobApplication app = find(userId, id);
        app.changeStatus(req.status(), blankToNull(req.note()), clock.instant(), today(), followUpDays);
        return ApplicationDetail.from(app, today());
    }

    @Transactional
    public void delete(UUID userId, UUID id) {
        repo.delete(find(userId, id));
    }

    @Transactional(readOnly = true)
    public List<ApplicationSummary> followUps(UUID userId) {
        LocalDate today = today();
        return repo.findAllByUserIdOrderByCreatedAtDesc(userId).stream()
                .filter(a -> a.needsFollowUp(today))
                .map(a -> ApplicationSummary.from(a, today))
                .toList();
    }

    private JobApplication find(UUID userId, UUID id) {
        return repo.findByIdAndUserId(id, userId)
                .orElseThrow(() -> new NotFoundException("Candidatura no encontrada"));
    }

    private LocalDate today() {
        return LocalDate.now(clock);
    }

    /** Si no se indica el portal pero hay enlace, se deduce del dominio (infojobs.net -> InfoJobs). */
    static String sourceOf(ApplicationRequest req) {
        String explicit = blankToNull(req.source());
        if (explicit != null) {
            return explicit;
        }
        String url = blankToNull(req.url());
        return url == null ? null : Sources.fromUrl(url);
    }

    @Transactional(readOnly = true)
    public List<String> sources(UUID userId) {
        return repo.findDistinctSources(userId);
    }

    static String blankToNull(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }
}
