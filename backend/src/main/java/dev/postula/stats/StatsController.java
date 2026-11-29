package dev.postula.stats;

import java.time.Clock;
import java.time.LocalDate;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import dev.postula.applications.JobApplicationRepository;
import dev.postula.config.CurrentUser;
import dev.postula.stats.StatsCalculator.Stats;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

@RestController
@Tag(name = "Estadísticas")
public class StatsController {

    private final JobApplicationRepository repo;
    private final Clock clock;

    public StatsController(JobApplicationRepository repo, Clock clock) {
        this.repo = repo;
        this.clock = clock;
    }

    @GetMapping("/api/stats")
    @Transactional(readOnly = true)
    @Operation(summary = "Tasa de respuesta, entrevistas, tiempos y actividad semanal")
    public Stats stats(@AuthenticationPrincipal Jwt jwt) {
        return StatsCalculator.compute(repo.findAllWithHistory(CurrentUser.id(jwt)), LocalDate.now(clock),
                clock.getZone());
    }
}
