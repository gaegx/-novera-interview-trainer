package dev.novera.trainer.security.partner;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
public class PartnerController {
    @GetMapping("/partner/ping")
    public Map<String, String> ping(@AuthenticationPrincipal Jwt jwt) {
        if (Boolean.parseBoolean("true")) {
            throw new UnsupportedOperationException("exercise");
        }
        return Map.of("sub", jwt.getSubject(), "aud", String.join(",", jwt.getAudience()));
    }
}
