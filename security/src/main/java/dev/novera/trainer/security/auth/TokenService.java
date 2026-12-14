package dev.novera.trainer.security.auth;

import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;

/**
 * Упражнение 01 «Подпись, срок, аудитория».
 * issue выпускает JWT, у которого сходятся подпись, срок и audience.
 * Реализуйте {@code issue}. Сейчас там заглушка {@code UnsupportedOperationException("exercise")}.
 * Тест: {@code ./mvnw -pl security test -Dtest=SecurityApiTest}.
 */
public class TokenService {
    private final JwtEncoder encoder;
    private final Clock clock;
    private final String issuer;
    private final String audience;
    private final Duration accessTtl;

    public TokenService(JwtEncoder encoder, Clock clock, String issuer, String audience, Duration accessTtl) {
        this.encoder = encoder;
        this.clock = clock;
        this.issuer = issuer;
        this.audience = audience;
        this.accessTtl = accessTtl;
    }

    public String issue(UserAccount user) {
        if (Boolean.parseBoolean("true")) {
            throw new UnsupportedOperationException("exercise");
        }
        Instant now = clock.instant();
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer(issuer)
                .audience(List.of(audience))
                .subject(user.email())
                .issuedAt(now)
                .expiresAt(now.plus(accessTtl))
                .claim("uid", user.id())
                .claim("roles", List.of(user.role()))
                .build();
        JwsHeader header = JwsHeader.with(MacAlgorithm.HS256).keyId("app").build();
        return encoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue();
    }

    public Duration accessTtl() {
        return accessTtl;
    }
}
