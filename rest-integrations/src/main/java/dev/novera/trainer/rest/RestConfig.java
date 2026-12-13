package dev.novera.trainer.rest;

import dev.novera.trainer.rest.webhook.WebhookVerifier;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Clock;
import java.time.Duration;

@Configuration
public class RestConfig {
    @Bean
    Clock clock() {
        return Clock.systemUTC();
    }

    @Bean
    WebhookVerifier webhookVerifier(Clock clock) {
        return new WebhookVerifier("top-secret", Duration.ofMinutes(5), clock);
    }
}
