package dev.postula.integrations;

import java.io.IOException;
import java.time.Clock;

import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import dev.postula.applications.ExternalImporter;
import dev.postula.config.CurrentUser;
import dev.postula.integrations.infojobs.InfoJobsSyncService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

@RestController
@RequestMapping("/api/integrations")
@Tag(name = "Cuentas conectadas")
public class IntegrationsController {

    private static final long MAX_UPLOAD = 20L * 1024 * 1024;

    private final InfoJobsSyncService infojobs;
    private final ExternalImporter importer;
    private final Clock clock;

    public IntegrationsController(InfoJobsSyncService infojobs, ExternalImporter importer, Clock clock) {
        this.infojobs = infojobs;
        this.importer = importer;
        this.clock = clock;
    }

    // ---------- InfoJobs (OAuth2) ----------

    @GetMapping("/infojobs")
    @Operation(summary = "¿Está InfoJobs configurado y conectado?")
    public InfoJobsSyncService.Status infojobsStatus(@AuthenticationPrincipal Jwt jwt) {
        return infojobs.status(CurrentUser.id(jwt));
    }

    @GetMapping("/infojobs/authorize")
    @Operation(summary = "URL a la que mandar al usuario para autorizar a Postula en InfoJobs")
    public AuthorizeResponse infojobsAuthorize(@AuthenticationPrincipal Jwt jwt) {
        return new AuthorizeResponse(infojobs.authorizeUrl(CurrentUser.id(jwt)));
    }

    @PostMapping("/infojobs/connect")
    @Operation(summary = "Completar la conexión con el código que devuelve InfoJobs y sincronizar")
    public ExternalImporter.Summary infojobsConnect(@AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody ConnectRequest req) {
        return infojobs.connect(CurrentUser.id(jwt), req.code(), req.state());
    }

    @PostMapping("/infojobs/sync")
    @Operation(summary = "Volver a traer las inscripciones de InfoJobs")
    public ExternalImporter.Summary infojobsSync(@AuthenticationPrincipal Jwt jwt) {
        return infojobs.sync(CurrentUser.id(jwt));
    }

    @DeleteMapping("/infojobs")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Desconectar InfoJobs (borra los tokens; las candidaturas se quedan)")
    public void infojobsDisconnect(@AuthenticationPrincipal Jwt jwt) {
        infojobs.disconnect(CurrentUser.id(jwt));
    }

    // ---------- LinkedIn (exportación de datos) ----------

    @PostMapping(value = "/linkedin/import", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @Operation(summary = "Importar solicitudes desde la exportación de datos de LinkedIn (ZIP o CSV)")
    public ExternalImporter.Summary linkedinImport(@AuthenticationPrincipal Jwt jwt,
            @RequestPart("file") MultipartFile file) throws IOException {
        if (file.getSize() > MAX_UPLOAD) {
            throw new dev.postula.common.BusinessRuleException("El archivo pesa demasiado (máx. 20 MB)");
        }
        var apps = LinkedInExportParser.parse(file.getBytes(), file.getOriginalFilename(), clock.getZone());
        return importer.importAll(CurrentUser.id(jwt), apps);
    }

    public record AuthorizeResponse(String url) {
    }

    public record ConnectRequest(@NotBlank @Size(max = 500) String code, @NotBlank @Size(max = 500) String state) {
    }
}
