package dev.postula.config;

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.Base64;
import java.util.UUID;

import javax.crypto.Cipher;
import javax.crypto.Mac;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * Criptografía de la app, con claves derivadas del secreto del servidor (una por uso):
 * <ul>
 *   <li>{@link #encrypt}/{@link #decrypt}: AES-256-GCM para guardar tokens de terceros en la BD.</li>
 *   <li>{@link #signState}/{@link #verifyState}: parámetro "state" de OAuth firmado con HMAC-SHA256,
 *       ligado al usuario y con caducidad (evita CSRF en el flujo de conexión).</li>
 * </ul>
 */
@Component
public class Secrets {

    private static final int IV_BYTES = 12;
    private static final int TAG_BITS = 128;

    private final SecretKeySpec aesKey;
    private final SecretKeySpec hmacKey;
    private final SecureRandom random = new SecureRandom();

    public Secrets(@Value("${postula.jwt.secret}") String masterSecret) {
        this.aesKey = new SecretKeySpec(derive(masterSecret, "postula/token-encryption"), "AES");
        this.hmacKey = new SecretKeySpec(derive(masterSecret, "postula/oauth-state"), "HmacSHA256");
    }

    public String encrypt(String plain) {
        try {
            byte[] iv = new byte[IV_BYTES];
            random.nextBytes(iv);
            Cipher c = Cipher.getInstance("AES/GCM/NoPadding");
            c.init(Cipher.ENCRYPT_MODE, aesKey, new GCMParameterSpec(TAG_BITS, iv));
            byte[] ct = c.doFinal(plain.getBytes(StandardCharsets.UTF_8));
            return Base64.getEncoder().encodeToString(ByteBuffer.allocate(iv.length + ct.length).put(iv).put(ct).array());
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("No se ha podido cifrar", e);
        }
    }

    public String decrypt(String encoded) {
        try {
            byte[] all = Base64.getDecoder().decode(encoded);
            Cipher c = Cipher.getInstance("AES/GCM/NoPadding");
            c.init(Cipher.DECRYPT_MODE, aesKey, new GCMParameterSpec(TAG_BITS, all, 0, IV_BYTES));
            return new String(c.doFinal(all, IV_BYTES, all.length - IV_BYTES), StandardCharsets.UTF_8);
        } catch (GeneralSecurityException | IllegalArgumentException e) {
            throw new IllegalStateException("No se ha podido descifrar", e);
        }
    }

    /** "userId.expiraEnEpoch.nonce.firma" */
    public String signState(UUID userId, Instant expiresAt) {
        byte[] nonce = new byte[12];
        random.nextBytes(nonce);
        String payload = userId + "." + expiresAt.getEpochSecond() + "." + b64(nonce);
        return payload + "." + b64(hmac(payload));
    }

    /** Válido solo si la firma cuadra, no ha caducado y pertenece a este usuario. */
    public boolean verifyState(String state, UUID userId, Instant now) {
        if (state == null) {
            return false;
        }
        int lastDot = state.lastIndexOf('.');
        if (lastDot < 0) {
            return false;
        }
        String payload = state.substring(0, lastDot);
        byte[] given;
        try {
            given = Base64.getUrlDecoder().decode(state.substring(lastDot + 1));
        } catch (IllegalArgumentException e) {
            return false;
        }
        if (!MessageDigest.isEqual(given, hmac(payload))) {
            return false;
        }
        String[] parts = payload.split("\\.");
        if (parts.length != 3 || !parts[0].equals(userId.toString())) {
            return false;
        }
        try {
            return Instant.ofEpochSecond(Long.parseLong(parts[1])).isAfter(now);
        } catch (NumberFormatException e) {
            return false;
        }
    }

    private byte[] hmac(String data) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(hmacKey);
            return mac.doFinal(data.getBytes(StandardCharsets.UTF_8));
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException(e);
        }
    }

    /** HKDF simplificado: HMAC-SHA256(secreto, etiqueta) → 32 bytes distintos para cada uso. */
    private static byte[] derive(String secret, String label) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            return mac.doFinal(label.getBytes(StandardCharsets.UTF_8));
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException(e);
        }
    }

    private static String b64(byte[] b) {
        return Base64.getUrlEncoder().withoutPadding().encodeToString(b);
    }
}
