package dev.novera.trainer.security.browser;

import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
public class BrowserController {
    @PostMapping("/browser/profile")
    public Map<String, String> updateProfile() {
        return Map.of("updated", "true");
    }
}
