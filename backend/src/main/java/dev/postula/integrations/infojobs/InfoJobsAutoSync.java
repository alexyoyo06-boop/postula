package dev.postula.integrations.infojobs;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Sincroniza en segundo plano las cuentas de InfoJobs conectadas, para que las candidaturas
 * aparezcan y se actualicen sin que el usuario haga nada. Cada usuario va en su propia transacción:
 * si uno falla (token caducado, InfoJobs caído...) los demás siguen.
 */
@Component
public class InfoJobsAutoSync {

    private static final Logger log = LoggerFactory.getLogger(InfoJobsAutoSync.class);

    private final IntegrationConnectionRepository connections;
    private final InfoJobsSyncService sync;
    private final InfoJobsAccountClient client;

    public InfoJobsAutoSync(IntegrationConnectionRepository connections, InfoJobsSyncService sync,
            InfoJobsAccountClient client) {
        this.connections = connections;
        this.sync = sync;
        this.client = client;
    }

    @Scheduled(initialDelayString = "${postula.integrations.infojobs.auto-sync-initial-delay:PT5M}",
            fixedDelayString = "${postula.integrations.infojobs.auto-sync-every:PT6H}")
    public void syncAll() {
        if (!client.isConfigured()) {
            return;
        }
        int ok = 0;
        int failed = 0;
        for (IntegrationConnection c : connections.findAllByKeyProvider(InfoJobsSyncService.PROVIDER)) {
            try {
                sync.sync(c.getKey().userId());
                ok++;
            } catch (RuntimeException e) {
                failed++;
                log.info("Sincronización automática de InfoJobs fallida para un usuario: {}", e.getMessage());
            }
        }
        if (ok + failed > 0) {
            log.info("InfoJobs sincronizado automáticamente: {} correctas, {} con error", ok, failed);
        }
    }
}
