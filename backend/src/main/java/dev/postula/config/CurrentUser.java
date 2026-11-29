package dev.postula.config;

import java.util.UUID;

import org.springframework.security.oauth2.jwt.Jwt;

/** El "sub" del JWT es el id del usuario. */
public final class CurrentUser {

    private CurrentUser() {
    }

    public static UUID id(Jwt jwt) {
        return UUID.fromString(jwt.getSubject());
    }
}
