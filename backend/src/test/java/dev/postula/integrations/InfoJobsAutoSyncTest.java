package dev.postula.integrations;

import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.Test;

import dev.postula.common.BusinessRuleException;
import dev.postula.integrations.infojobs.InfoJobsAccountClient;
import dev.postula.integrations.infojobs.InfoJobsAutoSync;
import dev.postula.integrations.infojobs.InfoJobsSyncService;
import dev.postula.integrations.infojobs.IntegrationConnection;
import dev.postula.integrations.infojobs.IntegrationConnectionRepository;

class InfoJobsAutoSyncTest {

    private final IntegrationConnectionRepository repo = mock(IntegrationConnectionRepository.class);
    private final InfoJobsSyncService sync = mock(InfoJobsSyncService.class);
    private final InfoJobsAccountClient client = mock(InfoJobsAccountClient.class);
    private final InfoJobsAutoSync auto = new InfoJobsAutoSync(repo, sync, client);

    @Test
    void sincronizaATodosAunqueUnoFalle() {
        UUID ana = UUID.randomUUID();
        UUID beto = UUID.randomUUID();
        when(client.isConfigured()).thenReturn(true);
        when(repo.findAllByKeyProvider("infojobs")).thenReturn(List.of(
                new IntegrationConnection(ana, "infojobs", Instant.now()),
                new IntegrationConnection(beto, "infojobs", Instant.now())));
        doThrow(new BusinessRuleException("token caducado")).when(sync).sync(ana);

        auto.syncAll();

        verify(sync).sync(ana);
        verify(sync).sync(beto); // el fallo de Ana no para a Beto
    }

    @Test
    void sinCredencialesNoHaceNada() {
        when(client.isConfigured()).thenReturn(false);

        auto.syncAll();

        verify(repo, never()).findAllByKeyProvider("infojobs");
    }
}
