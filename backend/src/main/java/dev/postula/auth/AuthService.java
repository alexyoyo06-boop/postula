package dev.postula.auth;

import java.util.Locale;
import java.util.UUID;

import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import dev.postula.auth.AuthDtos.LoginRequest;
import dev.postula.auth.AuthDtos.RegisterRequest;
import dev.postula.auth.AuthDtos.TokenResponse;
import dev.postula.auth.AuthDtos.UserResponse;
import dev.postula.common.ConflictException;
import dev.postula.common.NotFoundException;

@Service
public class AuthService {

    private final UserRepository users;
    private final PasswordEncoder passwordEncoder;
    private final TokenService tokens;

    /**
     * Hash de una contraseña cualquiera. Si el email no existe comparamos contra él igualmente,
     * para que el tiempo de respuesta no revele qué cuentas existen.
     */
    private final String dummyHash;

    public AuthService(UserRepository users, PasswordEncoder passwordEncoder, TokenService tokens) {
        this.users = users;
        this.passwordEncoder = passwordEncoder;
        this.tokens = tokens;
        this.dummyHash = passwordEncoder.encode("timing-attack-dummy");
    }

    @Transactional
    public TokenResponse register(RegisterRequest req) {
        String email = normalize(req.email());
        if (users.existsByEmail(email)) {
            throw new ConflictException("Ya existe una cuenta con ese email");
        }
        User user = users.save(new User(email, req.name().trim(), passwordEncoder.encode(req.password())));
        return tokenFor(user);
    }

    @Transactional(readOnly = true)
    public TokenResponse login(LoginRequest req) {
        User user = users.findByEmail(normalize(req.email())).orElse(null);
        String hash = user != null ? user.getPasswordHash() : dummyHash;
        boolean matches = passwordEncoder.matches(req.password(), hash);
        if (user == null || !matches) {
            throw new BadCredentialsException("bad credentials");
        }
        return tokenFor(user);
    }

    @Transactional(readOnly = true)
    public UserResponse me(UUID userId) {
        return users.findById(userId).map(UserResponse::from)
                .orElseThrow(() -> new NotFoundException("Usuario no encontrado"));
    }

    private TokenResponse tokenFor(User user) {
        TokenService.IssuedToken t = tokens.issue(user);
        return new TokenResponse(t.value(), t.expiresAt(), UserResponse.from(user));
    }

    private static String normalize(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }
}
