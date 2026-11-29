package dev.postula.integrations.infojobs;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.client.RestClientException;

import dev.postula.applications.ExternalApplication;
import dev.postula.applications.ExternalImporter;
import dev.postula.common.BusinessRuleException;
import dev.postula.config.Secrets;

/** Conectar la cuenta de InfoJobs (OAuth2) y traer las inscripciones. */
@Service
public class InfoJobsSyncService {

    static final String PROVIDER = "infojobs";
    private static final Duration STATE_TTL = Duration.ofMinutes(10);
    private static final Logger log = LoggerFactory.getLogger(InfoJobsSyncService.class);

    private final InfoJobsAccountClient client;
    private final IntegrationConnectionRepository connections;
    private final ExternalImporter importer;
    private final Secrets secrets;
    private final Clock clock;

    public InfoJobsSyncService(InfoJobsAccountClient client, IntegrationConnectionRepository connections,
            ExternalImporter importer, Secrets secrets, Clock clock) {
        this.client = client;
        this.connections = connections;
        this.importer = importer;
        this.secrets = secrets;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public Status status(UUID userId) {
        var conn = connections.findById(key(userId));
        return new Status(client.isConfigured(), conn.isPresent(),
                conn.map(IntegrationConnection::getLastSyncAt).orElse(null));
    }

    public String authorizeUrl(UUID userId) {
        requireConfigured();
        return client.authorizeUrl(secrets.signState(userId, clock.instant().plus(STATE_TTL)));
    }

    /** noRollbackFor: si el token ya no vale, borramos la conexión aunque lancemos el error al usuario. */
    @Transactional(noRollbackFor = BusinessRuleException.class)
    public ExternalImporter.Summary connect(UUID userId, String code, String state) {
        requireConfigured();
        if (!secrets.verifyState(state, userId, clock.instant())) {
            throw new BusinessRuleException("El enlace de conexión ha caducado o no es válido. Vuelve a intentarlo.");
        }
        InfoJobsAccountClient.Tokens tokens;
        try {
            tokens = client.exchangeCode(code);
        } catch (RestClientException | IllegalStateException e) {
            log.warn("InfoJobs rechazó el código: {}", e.toString());
            throw new BusinessRuleException("InfoJobs no ha aceptado la autorización. Vuelve a intentarlo.");
        }
        IntegrationConnection conn = connections.findById(key(userId))
                .orElseGet(() -> new IntegrationConnection(userId, PROVIDER, clock.instant()));
        store(conn, tokens);
        // con id asignado, save() hace merge y devuelve OTRA instancia: hay que seguir con la gestionada
        conn = connections.save(conn);
        return syncWith(userId, conn);
    }

    @Transactional(noRollbackFor = BusinessRuleException.class)
    public ExternalImporter.Summary sync(UUID userId) {
        IntegrationConnection conn = connections.findById(key(userId))
                .orElseThrow(() -> new BusinessRuleException("Primero conecta tu cuenta de InfoJobs"));
        return syncWith(userId, conn);
    }

    @Transactional
    public void disconnect(UUID userId) {
        connections.deleteById(key(userId));
    }

    private ExternalImporter.Summary syncWith(UUID userId, IntegrationConnection conn) {
        String accessToken = validAccessToken(userId, conn);
        List<ExternalApplication> apps;
        try {
            apps = client.listApplications(accessToken).stream()
                    .map(a -> InfoJobsApplicationMapper.map(a, clock.getZone()))
                    .filter(a -> a.externalId() != null)
                    .toList();
        } catch (RestClientException e) {
            log.warn("Error leyendo inscripciones de InfoJobs: {}", e.toString());
            throw new BusinessRuleException("InfoJobs no responde ahora mismo. Prueba en un rato.");
        }
        ExternalImporter.Summary summary = importer.importAll(userId, apps);
        conn.markSynced(clock.instant());
        return summary;
    }

    /** Renueva el token si ha caducado; si no se puede, hay que volver a conectar. */
    private String validAccessToken(UUID userId, IntegrationConnection conn) {
        if (conn.getExpiresAt().isAfter(clock.instant().plusSeconds(60))) {
            return secrets.decrypt(conn.getAccessTokenEncrypted());
        }
        if (conn.getRefreshTokenEncrypted() == null) {
            throw reconnect(userId);
        }
        try {
            var tokens = client.refresh(secrets.decrypt(conn.getRefreshTokenEncrypted()));
            store(conn, tokens);
            return tokens.accessToken();
        } catch (RestClientException | IllegalStateException e) {
            throw reconnect(userId);
        }
    }

    private BusinessRuleException reconnect(UUID userId) {
        connections.deleteById(key(userId));
        return new BusinessRuleException("La sesión de InfoJobs ha caducado. Vuelve a conectar tu cuenta.");
    }

    private void store(IntegrationConnection conn, InfoJobsAccountClient.Tokens t) {
        conn.storeTokens(secrets.encrypt(t.accessToken()),
                t.refreshToken() == null ? null : secrets.encrypt(t.refreshToken()),
                clock.instant().plusSeconds(t.expiresInSeconds()));
    }

    private void requireConfigured() {
        if (!client.isConfigured()) {
            throw new BusinessRuleException(
                    "InfoJobs no está configurado en el servidor (faltan INFOJOBS_CLIENT_ID e INFOJOBS_CLIENT_SECRET)");
        }
    }

    private static IntegrationConnection.Key key(UUID userId) {
        return new IntegrationConnection.Key(userId, PROVIDER);
    }

    public record Status(boolean configured, boolean connected, Instant lastSyncAt) {
    }
}
