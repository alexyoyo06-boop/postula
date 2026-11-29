package dev.postula.applications;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface JobApplicationRepository
        extends JpaRepository<JobApplication, UUID>, JpaSpecificationExecutor<JobApplication> {

    /** Siempre filtrado por usuario: una candidatura ajena se comporta como si no existiera (404). */
    Optional<JobApplication> findByIdAndUserId(UUID id, UUID userId);

    Optional<JobApplication> findFirstByUserIdAndUrl(UUID userId, String url);

    Optional<JobApplication> findByUserIdAndSourceAndExternalId(UUID userId, String source, String externalId);

    /** Carga el historial en la misma consulta para calcular estadísticas sin N+1. */
    @Query("select distinct a from JobApplication a left join fetch a.history where a.userId = :userId")
    List<JobApplication> findAllWithHistory(@Param("userId") UUID userId);

    List<JobApplication> findAllByUserIdOrderByCreatedAtDesc(UUID userId);

    @Query("select distinct a.source from JobApplication a where a.userId = :userId and a.source is not null order by a.source")
    List<String> findDistinctSources(@Param("userId") UUID userId);
}
