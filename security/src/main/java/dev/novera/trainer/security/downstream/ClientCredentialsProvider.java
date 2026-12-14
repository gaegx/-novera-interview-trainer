package dev.novera.trainer.security.downstream;

import org.springframework.web.client.RestClient;

import java.time.Clock;
import java.time.Instant;
import java.util.Map;

/**
 * Упражнение 06 «Токен сервиса, не пользователя».
 * bearer берёт токен client-credentials для вызова другого сервиса и не пробрасывает токен пользователя.
 * Реализуйте {@code bearer}. Сейчас там заглушка {@code UnsupportedOperationException("exercise")}.
 * Тест: {@code ./mvnw -pl security test -Dtest=ClientCredentialsPropagationTest}.
 *
 * OAuth2 client-credentials token for service-to-service calls.
 * The caller's user access token is never forwarded.
 */
public class ClientCredentialsProvider {
    private final RestClient http;
    private final Clock clock;
    private final String tokenUrl;
    private final String clientId;
    private final String clientSecret;
    private final String scope;
    private Token cached;

    public ClientCredentialsProvider(RestClient http, Clock clock, String tokenUrl,
                                     String clientId, String clientSecret, String scope) {
        this.http = http;
        this.clock = clock;
        this.tokenUrl = tokenUrl;
        this.clientId = clientId;
        this.clientSecret = clientSecret;
        this.scope = scope;
    }

    public synchronized String bearer() {
        if (Boolean.parseBoolean("true")) {
            throw new UnsupportedOperationException("exercise");
        }
        Instant refreshAt = clock.instant().plusSeconds(30);
        if (cached == null || !cached.expiresAt.isAfter(refreshAt)) {
            cached = request();
        }
        return cached.value;
    }

    @SuppressWarnings("unchecked")
    private Token request() {
        Map<String, Object> body = http.post()
                .uri(tokenUrl)
                .header("Content-Type", "application/x-www-form-urlencoded")
                .body("grant_type=client_credentials&client_id=" + clientId + "&client_secret=" + clientSecret + "&scope=" + scope)
                .retrieve()
                .body(Map.class);
        if (body == null || body.get("access_token") == null) {
            throw new IllegalStateException("token endpoint returned no access_token");
        }
        long expiresIn = ((Number) body.getOrDefault("expires_in", 60)).longValue();
        return new Token(body.get("access_token").toString(), clock.instant().plusSeconds(expiresIn));
    }

    private record Token(String value, Instant expiresAt) {
    }
}
