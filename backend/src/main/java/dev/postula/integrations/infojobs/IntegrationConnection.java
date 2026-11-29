package dev.postula.integrations.infojobs;

import java.io.Serializable;
import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

/** Cuenta de un portal conectada por un usuario. Los tokens se guardan ya cifrados. */
@Entity
@Table(name = "integration_connections")
public class IntegrationConnection {

    @EmbeddedId
    private Key key;

    @Column(name = "access_token", nullable = false)
    private String accessTokenEncrypted;

    @Column(name = "refresh_token")
    private String refreshTokenEncrypted;

    @Column(name = "expires_at", nullable = false)
    private Instant expiresAt;

    @Column(name = "connected_at", nullable = false)
    private Instant connectedAt;

    @Column(name = "last_sync_at")
    private Instant lastSyncAt;

    protected IntegrationConnection() {
    }

    public IntegrationConnection(UUID userId, String provider, Instant now) {
        this.key = new Key(userId, provider);
        this.connectedAt = now;
    }

    public void storeTokens(String accessEncrypted, String refreshEncrypted, Instant expiresAt) {
        this.accessTokenEncrypted = accessEncrypted;
        if (refreshEncrypted != null) {
            this.refreshTokenEncrypted = refreshEncrypted;
        }
        this.expiresAt = expiresAt;
    }

    public void markSynced(Instant at) {
        this.lastSyncAt = at;
    }

    public Key getKey() { return key; }
    public String getAccessTokenEncrypted() { return accessTokenEncrypted; }
    public String getRefreshTokenEncrypted() { return refreshTokenEncrypted; }
    public Instant getExpiresAt() { return expiresAt; }
    public Instant getConnectedAt() { return connectedAt; }
    public Instant getLastSyncAt() { return lastSyncAt; }

    @Embeddable
    public record Key(@Column(name = "user_id") UUID userId, @Column(name = "provider") String provider)
            implements Serializable {
    }
}
