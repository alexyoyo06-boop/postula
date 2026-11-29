package dev.postula.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import java.util.UUID;

import org.junit.jupiter.api.Test;

class SecretsTest {

    private final Secrets secrets = new Secrets("un-secreto-de-pruebas-suficientemente-largo-123");
    private final Instant now = Instant.parse("2026-11-23T10:00:00Z");
    private final UUID user = UUID.randomUUID();

    @Test
    void cifraYDescifra() {
        String enc = secrets.encrypt("07d18fac-77ea-461f-9bfe-a5e9d98deb3d");

        assertThat(enc).doesNotContain("07d18fac");
        assertThat(secrets.decrypt(enc)).isEqualTo("07d18fac-77ea-461f-9bfe-a5e9d98deb3d");
    }

    @Test
    void elMismoTextoCifraDistintoCadaVez() {
        assertThat(secrets.encrypt("token")).isNotEqualTo(secrets.encrypt("token")); // IV aleatorio
    }

    @Test
    void detectaManipulacionDelCifrado() {
        byte[] raw = java.util.Base64.getDecoder().decode(secrets.encrypt("token"));
        raw[raw.length - 1] ^= 1; // un bit del tag GCM
        String tampered = java.util.Base64.getEncoder().encodeToString(raw);

        assertThatThrownBy(() -> secrets.decrypt(tampered)).isInstanceOf(IllegalStateException.class);
    }

    @Test
    void otroSecretoNoPuedeDescifrar() {
        Secrets other = new Secrets("otro-secreto-distinto-tambien-bastante-largo-456");
        String enc = secrets.encrypt("token");
        assertThatThrownBy(() -> other.decrypt(enc)).isInstanceOf(IllegalStateException.class);
    }

    @Test
    void stateValidoSoloParaSuUsuarioYAntesDeCaducar() {
        String state = secrets.signState(user, now.plusSeconds(600));

        assertThat(secrets.verifyState(state, user, now)).isTrue();
        assertThat(secrets.verifyState(state, UUID.randomUUID(), now)).isFalse();
        assertThat(secrets.verifyState(state, user, now.plusSeconds(601))).isFalse();
    }

    @Test
    void stateManipuladoNoVale() {
        String state = secrets.signState(user, now.plusSeconds(600));
        String otherUser = state.replace(user.toString(), UUID.randomUUID().toString());

        assertThat(secrets.verifyState(otherUser, user, now)).isFalse();
        assertThat(secrets.verifyState("basura", user, now)).isFalse();
        assertThat(secrets.verifyState(null, user, now)).isFalse();
    }
}
