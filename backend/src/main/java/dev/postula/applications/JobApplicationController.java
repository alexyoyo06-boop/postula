package dev.postula.applications;

import java.io.IOException;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import dev.postula.applications.ApplicationDtos.ApplicationDetail;
import dev.postula.applications.ApplicationDtos.ApplicationRequest;
import dev.postula.applications.ApplicationDtos.ApplicationSummary;
import dev.postula.applications.ApplicationDtos.ImportResult;
import dev.postula.applications.ApplicationDtos.PageResponse;
import dev.postula.applications.ApplicationDtos.StatusChangeRequest;
import dev.postula.config.CurrentUser;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/applications")
@Tag(name = "Candidaturas")
public class JobApplicationController {

    private final JobApplicationService service;
    private final CsvService csv;
    private final CalendarService calendar;

    public JobApplicationController(JobApplicationService service, CsvService csv, CalendarService calendar) {
        this.service = service;
        this.csv = csv;
        this.calendar = calendar;
    }

    @GetMapping
    @Operation(summary = "Listar candidaturas con filtros y paginación")
    public PageResponse<ApplicationSummary> list(@AuthenticationPrincipal Jwt jwt,
            @RequestParam(required = false) Set<ApplicationStatus> status,
            @RequestParam(required = false) Modality modality,
            @RequestParam(required = false) String source,
            @RequestParam(required = false) String q,
            @PageableDefault(size = 20, sort = "updatedAt", direction = Sort.Direction.DESC) Pageable pageable) {
        return service.list(CurrentUser.id(jwt), status, modality, source, q, pageable);
    }

    @GetMapping("/sources")
    @Operation(summary = "Portales que usa el usuario (para las pestañas)")
    public List<String> sources(@AuthenticationPrincipal Jwt jwt) {
        return service.sources(CurrentUser.id(jwt));
    }

    @GetMapping("/{id}")
    @Operation(summary = "Detalle con historial de estados")
    public ApplicationDetail get(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id) {
        return service.get(CurrentUser.id(jwt), id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Crear candidatura")
    public ApplicationDetail create(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody ApplicationRequest req) {
        return service.create(CurrentUser.id(jwt), req);
    }

    @PutMapping("/{id}")
    @Operation(summary = "Editar datos (el estado se cambia con POST /{id}/status)")
    public ApplicationDetail update(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id,
            @Valid @RequestBody ApplicationRequest req) {
        return service.update(CurrentUser.id(jwt), id, req);
    }

    @PostMapping("/{id}/status")
    @Operation(summary = "Cambiar de estado (valida la transición y la guarda en el historial)")
    public ApplicationDetail changeStatus(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id,
            @Valid @RequestBody StatusChangeRequest req) {
        return service.changeStatus(CurrentUser.id(jwt), id, req);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Borrar candidatura")
    public void delete(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id) {
        service.delete(CurrentUser.id(jwt), id);
    }

    @GetMapping("/follow-ups")
    @Operation(summary = "Candidaturas a las que toca hacer seguimiento hoy o antes")
    public List<ApplicationSummary> followUps(@AuthenticationPrincipal Jwt jwt) {
        return service.followUps(CurrentUser.id(jwt));
    }

    @GetMapping(value = "/export.csv", produces = "text/csv")
    @Operation(summary = "Exportar a CSV")
    public ResponseEntity<String> exportCsv(@AuthenticationPrincipal Jwt jwt) {
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"postula.csv\"")
                .contentType(new MediaType("text", "csv", java.nio.charset.StandardCharsets.UTF_8))
                .body("﻿" + csv.export(CurrentUser.id(jwt))); // BOM: Excel detecta UTF-8
    }

    @PostMapping(value = "/import", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @Operation(summary = "Importar desde CSV (columnas: empresa, puesto, estado, fecha_envio...)")
    public ImportResult importCsv(@AuthenticationPrincipal Jwt jwt, @RequestPart("file") MultipartFile file)
            throws IOException {
        return csv.importCsv(CurrentUser.id(jwt), file.getInputStream());
    }

    @GetMapping(value = "/calendar.ics", produces = "text/calendar")
    @Operation(summary = "Recordatorios de seguimiento en formato iCalendar (Google Calendar, Outlook...)")
    public ResponseEntity<String> calendar(@AuthenticationPrincipal Jwt jwt) {
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"postula.ics\"")
                .contentType(new MediaType("text", "calendar", java.nio.charset.StandardCharsets.UTF_8))
                .body(calendar.followUpCalendar(CurrentUser.id(jwt)));
    }
}
