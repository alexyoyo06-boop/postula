package dev.postula.integrations;

import java.io.IOException;
import java.io.InputStream;
import java.net.Inet4Address;
import java.net.Inet6Address;
import java.net.InetAddress;
import java.net.URI;
import java.net.UnknownHostException;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Locale;

import org.springframework.stereotype.Component;

import dev.postula.common.BusinessRuleException;

/**
 * Descarga páginas que indica el usuario sin abrir la puerta a SSRF:
 * solo http/https, puertos estándar, nada de IPs privadas/loopback/link-local (169.254.169.254, etc.),
 * redirecciones seguidas a mano y validadas una a una, timeout y límite de tamaño.
 */
@Component
public class SafeHttpFetcher {

    static final int MAX_BYTES = 2 * 1024 * 1024;
    static final int MAX_REDIRECTS = 4;
    private static final String USER_AGENT =
            "Mozilla/5.0 (compatible; PostulaBot/1.0)";

    private final HttpClient client = HttpClient.newBuilder()
            .followRedirects(HttpClient.Redirect.NEVER)
            .connectTimeout(Duration.ofSeconds(5))
            .build();

    public Page fetch(String rawUrl) {
        URI uri = parse(rawUrl);
        for (int hop = 0; hop <= MAX_REDIRECTS; hop++) {
            assertPublic(uri);
            HttpResponse<InputStream> res = send(uri);
            int code = res.statusCode();
            if (code >= 300 && code < 400) {
                String location = res.headers().firstValue("location")
                        .orElseThrow(() -> new BusinessRuleException("Redirección sin destino"));
                closeQuietly(res.body());
                uri = parse(uri.resolve(location).toString());
                continue;
            }
            if (code >= 400) {
                closeQuietly(res.body());
                throw new BusinessRuleException("La página respondió con un error " + code
                        + (code == 403 || code == 401 ? " (puede que necesite iniciar sesión)" : ""));
            }
            return new Page(uri.toString(), readLimited(res.body()));
        }
        throw new BusinessRuleException("Demasiadas redirecciones");
    }

    static URI parse(String raw) {
        URI uri;
        try {
            uri = URI.create(raw.trim());
        } catch (IllegalArgumentException e) {
            throw new BusinessRuleException("El enlace no es válido");
        }
        String scheme = uri.getScheme() == null ? "" : uri.getScheme().toLowerCase(Locale.ROOT);
        if (!scheme.equals("http") && !scheme.equals("https")) {
            throw new BusinessRuleException("Solo se admiten enlaces http o https");
        }
        if (uri.getHost() == null || uri.getUserInfo() != null) {
            throw new BusinessRuleException("El enlace no es válido");
        }
        int port = uri.getPort();
        if (port != -1 && port != 80 && port != 443) {
            throw new BusinessRuleException("Puerto no permitido");
        }
        return uri;
    }

    static void assertPublic(URI uri) {
        InetAddress[] addresses;
        try {
            addresses = InetAddress.getAllByName(uri.getHost());
        } catch (UnknownHostException e) {
            throw new BusinessRuleException("No se encuentra el dominio " + uri.getHost());
        }
        for (InetAddress a : addresses) {
            if (!isPublic(a)) {
                throw new BusinessRuleException("Dirección no permitida");
            }
        }
    }

    static boolean isPublic(InetAddress a) {
        if (a.isAnyLocalAddress() || a.isLoopbackAddress() || a.isLinkLocalAddress() || a.isSiteLocalAddress()
                || a.isMulticastAddress()) {
            return false;
        }
        byte[] b = a.getAddress();
        if (a instanceof Inet4Address) {
            int first = b[0] & 0xff;
            int second = b[1] & 0xff;
            boolean carrierNat = first == 100 && second >= 64 && second <= 127; // 100.64.0.0/10
            boolean reserved = first == 0 || first >= 240;
            return !carrierNat && !reserved;
        }
        if (a instanceof Inet6Address) {
            boolean uniqueLocal = (b[0] & 0xfe) == 0xfc; // fc00::/7
            return !uniqueLocal;
        }
        return false;
    }

    private HttpResponse<InputStream> send(URI uri) {
        HttpRequest req = HttpRequest.newBuilder(uri)
                .timeout(Duration.ofSeconds(8))
                .header("User-Agent", USER_AGENT)
                .header("Accept", "text/html,application/xhtml+xml")
                .header("Accept-Language", "es-ES,es;q=0.9,en;q=0.6")
                .GET().build();
        try {
            return client.send(req, HttpResponse.BodyHandlers.ofInputStream());
        } catch (IOException e) {
            throw new BusinessRuleException("No se ha podido abrir el enlace");
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new BusinessRuleException("Operación interrumpida");
        }
    }

    private static String readLimited(InputStream in) {
        try (in) {
            byte[] bytes = in.readNBytes(MAX_BYTES);
            return new String(bytes, StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new BusinessRuleException("No se ha podido leer la página");
        }
    }

    private static void closeQuietly(InputStream in) {
        try {
            in.close();
        } catch (IOException ignored) {
            // nada que hacer
        }
    }

    public record Page(String finalUrl, String html) {
    }
}
