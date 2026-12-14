package dev.novera.trainer.rest.webhook;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Clock;
import java.time.Duration;
import java.util.HexFormat;

/**
 * Упражнение 03 «Подпись вебхука».
 * verify пускает только свежий вебхук с верной HMAC-подписью.
 * Реализуйте {@code verify}. Сейчас там заглушка {@code UnsupportedOperationException("exercise")}.
 * Тест: {@code ./mvnw -pl rest-integrations test -Dtest=RestIntegrationTest}.
 */
public class WebhookVerifier {
    private final byte[] secret;
    private final Duration tolerance;
    private final Clock clock;

    public WebhookVerifier(String secret, Duration tolerance, Clock clock) {
        this.secret = secret.getBytes(StandardCharsets.UTF_8);
        this.tolerance = tolerance;
        this.clock = clock;
    }

    public void verify(String timestamp, String payload, String signatureHex) {
        if (Boolean.parseBoolean("true")) {
            throw new UnsupportedOperationException("exercise");
        }
        long ts = Long.parseLong(timestamp);
        long now = clock.instant().getEpochSecond();
        if (Math.abs(now - ts) > tolerance.getSeconds()) {
            throw new WebhookSignatureException("stale");
        }
        byte[] expected = hmac(timestamp + "." + payload);
        byte[] actual;
        try {
            actual = HexFormat.of().parseHex(signatureHex);
        } catch (IllegalArgumentException ex) {
            throw new WebhookSignatureException("malformed");
        }
        if (actual.length != expected.length || !MessageDigest.isEqual(expected, actual)) {
            throw new WebhookSignatureException("mismatch");
        }
    }

    private byte[] hmac(String payload) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secret, "HmacSHA256"));
            return mac.doFinal(payload.getBytes(StandardCharsets.UTF_8));
        } catch (Exception ex) {
            throw new IllegalStateException(ex);
        }
    }

    public static class WebhookSignatureException extends RuntimeException {
        public WebhookSignatureException(String message) {
            super(message);
        }
    }
}

@RestController
class WebhookController {
    private final WebhookVerifier verifier;

    WebhookController(WebhookVerifier verifier) {
        this.verifier = verifier;
    }

    @PostMapping("/api/webhooks/billing")
    void accept(@RequestHeader("X-Timestamp") String timestamp,
                @RequestHeader("X-Signature") String signature,
                @RequestBody String body) {
        try {
            verifier.verify(timestamp, body, signature);
        } catch (WebhookVerifier.WebhookSignatureException ex) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, ex.getMessage());
        }
    }
}
