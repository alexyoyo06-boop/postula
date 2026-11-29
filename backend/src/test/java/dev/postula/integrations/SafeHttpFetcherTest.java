package dev.postula.integrations;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.net.InetAddress;
import java.net.URI;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import dev.postula.common.BusinessRuleException;

/** El importador de enlaces no debe poder usarse para llegar a la red interna (SSRF). */
class SafeHttpFetcherTest {

    @ParameterizedTest
    @ValueSource(strings = {
            "127.0.0.1", "10.0.0.5", "172.16.3.4", "192.168.1.1", "169.254.169.254", // metadata cloud
            "100.64.0.1", "0.0.0.0", "::1", "fd00::1", "fe80::1", "224.0.0.1" })
    void bloqueaDireccionesInternas(String ip) throws Exception {
        assertThat(SafeHttpFetcher.isPublic(InetAddress.getByName(ip))).isFalse();
    }

    @ParameterizedTest
    @ValueSource(strings = { "8.8.8.8", "151.101.1.69", "2606:4700:4700::1111" })
    void permiteDireccionesPublicas(String ip) throws Exception {
        assertThat(SafeHttpFetcher.isPublic(InetAddress.getByName(ip))).isTrue();
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "file:///etc/passwd", "ftp://example.com/x", "gopher://example.com",
            "http://example.com:8080/", "http://user:pass@example.com/", "no es una url" })
    void rechazaEsquemasPuertosYCredenciales(String url) {
        assertThatThrownBy(() -> SafeHttpFetcher.parse(url)).isInstanceOf(BusinessRuleException.class);
    }

    @ParameterizedTest
    @ValueSource(strings = { "http://localhost/", "http://127.0.0.1/admin", "http://[::1]/" })
    void rechazaHostsQueResuelvenALoopback(String url) {
        URI uri = SafeHttpFetcher.parse(url);
        assertThatThrownBy(() -> SafeHttpFetcher.assertPublic(uri)).isInstanceOf(BusinessRuleException.class);
    }
}
