package dev.novera.trainer.security.auth;

import jakarta.validation.constraints.NotBlank;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
public class AuthController {
    private final RefreshTokenService refreshTokens;
    private final PasswordEncoder passwordEncoder;

    public AuthController(RefreshTokenService refreshTokens, PasswordEncoder passwordEncoder) {
        this.refreshTokens = refreshTokens;
        this.passwordEncoder = passwordEncoder;
    }

    @PostMapping("/api/auth/login")
    public ResponseEntity<?> login(@RequestBody LoginRequest request) {
        try {
            return ResponseEntity.ok(body(refreshTokens.login(request.email(), request.password(), passwordEncoder)));
        } catch (InvalidRefreshTokenException ex) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of("error", "invalid_credentials"));
        }
    }

    @PostMapping("/api/auth/refresh")
    public ResponseEntity<?> refresh(@RequestBody RefreshRequest request) {
        try {
            return ResponseEntity.ok(body(refreshTokens.rotate(request.refreshToken())));
        } catch (RefreshReuseException ex) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of("error", "refresh_reuse"));
        } catch (InvalidRefreshTokenException ex) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of("error", "invalid_refresh"));
        }
    }

    @PostMapping("/api/auth/logout")
    public ResponseEntity<Void> logout(@RequestBody RefreshRequest request) {
        refreshTokens.revoke(request.refreshToken());
        return ResponseEntity.noContent().build();
    }

    private static Map<String, Object> body(TokenPair pair) {
        return Map.of(
                "accessToken", pair.accessToken(),
                "refreshToken", pair.refreshToken(),
                "tokenType", "Bearer",
                "expiresIn", pair.expiresInSeconds());
    }

    public record LoginRequest(@NotBlank String email, @NotBlank String password) {
    }

    public record RefreshRequest(String refreshToken) {
    }
}
