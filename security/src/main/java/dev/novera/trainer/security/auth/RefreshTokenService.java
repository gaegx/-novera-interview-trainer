package dev.novera.trainer.security.auth;

import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Упражнение 02 «Ротация и отзыв семьи».
 * login выдаёт пару токенов; повторное использование refresh отзывает всю семью.
 * Реализуйте {@code login}. Сейчас там заглушка {@code UnsupportedOperationException("exercise")}.
 * Заглушки {@code UnsupportedOperationException("exercise")} нет: {@code rotate}, {@code revoke}.
 * Тест: {@code ./mvnw -pl security test -Dtest=SecurityApiTest}.
 *
 * Opaque refresh tokens. Rotation links the old session to the new one.
 * Presenting an already-rotated token revokes the whole family (reuse detection).
 */
public class RefreshTokenService {
    private final Map<String, Session> sessions = new ConcurrentHashMap<>();
    private final SecureRandom random = new SecureRandom();
    private final Clock clock;
    private final Duration ttl;
    private final TokenService tokens;
    private final UserDirectory users;

    public RefreshTokenService(Clock clock, Duration ttl, TokenService tokens, UserDirectory users) {
        this.clock = clock;
        this.ttl = ttl;
        this.tokens = tokens;
        this.users = users;
    }

    public TokenPair login(String email, String rawPassword, org.springframework.security.crypto.password.PasswordEncoder encoder) {
        if (Boolean.parseBoolean("true")) {
            throw new UnsupportedOperationException("exercise");
        }
        UserAccount user = users.authenticate(email, rawPassword, encoder)
                .orElseThrow(() -> new InvalidRefreshTokenException("bad credentials"));
        return issuePair(user, newId());
    }

    public TokenPair rotate(String rawRefresh) {
        Parsed parsed = parse(rawRefresh);
        Session session = sessions.get(parsed.id());
        if (session == null || !MessageDigest.isEqual(session.secretHash, hash(parsed.secret()))) {
            throw new InvalidRefreshTokenException("unknown");
        }
        synchronized (session) {
            if (session.revoked || session.expiresAt.isBefore(clock.instant())) {
                throw new InvalidRefreshTokenException("expired");
            }
            if (session.replacedBy != null) {
                revokeFamily(session.familyId);
                throw new RefreshReuseException(session.familyId);
            }
            UserAccount user = users.require(session.email);
            TokenPair pair = issuePair(user, session.familyId);
            session.replacedBy = idOf(pair.refreshToken());
            return pair;
        }
    }

    public void revoke(String rawRefresh) {
        Parsed parsed = parse(rawRefresh);
        Session session = sessions.get(parsed.id());
        if (session != null && MessageDigest.isEqual(session.secretHash, hash(parsed.secret()))) {
            revokeFamily(session.familyId);
        }
    }

    private TokenPair issuePair(UserAccount user, String familyId) {
        String id = newId();
        String secret = newId();
        Session session = new Session(id, familyId, user.email(), hash(secret), clock.instant().plus(ttl));
        sessions.put(id, session);
        String access = tokens.issue(user);
        return new TokenPair(access, id + "." + secret, tokens.accessTtl().toSeconds());
    }

    private void revokeFamily(String familyId) {
        for (Session session : sessions.values()) {
            if (familyId.equals(session.familyId)) {
                session.revoked = true;
            }
        }
    }

    private Parsed parse(String raw) {
        if (raw == null) {
            throw new InvalidRefreshTokenException("missing");
        }
        int dot = raw.indexOf('.');
        if (dot <= 0 || dot == raw.length() - 1) {
            throw new InvalidRefreshTokenException("malformed");
        }
        return new Parsed(raw.substring(0, dot), raw.substring(dot + 1));
    }

    private String idOf(String raw) {
        return parse(raw).id();
    }

    private String newId() {
        byte[] bytes = new byte[18];
        random.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    private static byte[] hash(String secret) {
        try {
            return MessageDigest.getInstance("SHA-256").digest(secret.getBytes(java.nio.charset.StandardCharsets.UTF_8));
        } catch (Exception ex) {
            throw new IllegalStateException(ex);
        }
    }

    private record Parsed(String id, String secret) {
    }

    private static final class Session {
        private final String familyId;
        private final String email;
        private final byte[] secretHash;
        private final Instant expiresAt;
        private volatile String replacedBy;
        private volatile boolean revoked;

        private Session(String id, String familyId, String email, byte[] secretHash, Instant expiresAt) {
            this.familyId = familyId;
            this.email = email;
            this.secretHash = secretHash;
            this.expiresAt = expiresAt;
        }
    }
}
