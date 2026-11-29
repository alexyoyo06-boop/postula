package dev.postula.applications;

import java.util.Collection;
import java.util.Locale;
import java.util.UUID;

import org.springframework.data.jpa.domain.Specification;

/** Filtros combinables para el listado. Cada uno es opcional. */
final class ApplicationSpecs {

    private ApplicationSpecs() {
    }

    static Specification<JobApplication> ownedBy(UUID userId) {
        return (root, q, cb) -> cb.equal(root.get("userId"), userId);
    }

    static Specification<JobApplication> statusIn(Collection<ApplicationStatus> statuses) {
        if (statuses == null || statuses.isEmpty()) {
            return null;
        }
        return (root, q, cb) -> root.get("status").in(statuses);
    }

    static Specification<JobApplication> modality(Modality modality) {
        if (modality == null) {
            return null;
        }
        return (root, q, cb) -> cb.equal(root.get("modality"), modality);
    }

    static Specification<JobApplication> source(String source) {
        if (source == null || source.isBlank()) {
            return null;
        }
        return (root, q, cb) -> cb.equal(cb.lower(root.get("source")), source.trim().toLowerCase(Locale.ROOT));
    }

    /** Búsqueda libre en empresa, puesto y ubicación, sin distinguir mayúsculas. */
    static Specification<JobApplication> text(String query) {
        if (query == null || query.isBlank()) {
            return null;
        }
        String pattern = "%" + escapeLike(query.trim().toLowerCase(Locale.ROOT)) + "%";
        return (root, q, cb) -> cb.or(
                cb.like(cb.lower(root.get("company")), pattern, '\\'),
                cb.like(cb.lower(root.get("position")), pattern, '\\'),
                cb.like(cb.lower(root.get("location")), pattern, '\\'));
    }

    static String escapeLike(String s) {
        return s.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
    }
}
