package dev.novera.trainer.rest;

import com.github.tomakehurst.wiremock.WireMockServer;
import dev.novera.trainer.rest.client.CatalogClient;
import dev.novera.trainer.rest.webhook.WebhookVerifier;
import io.github.resilience4j.circuitbreaker.CallNotPermittedException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.testcontainers.containers.PostgreSQLContainer;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.get;
import static com.github.tomakehurst.wiremock.client.WireMock.getRequestedFor;
import static com.github.tomakehurst.wiremock.client.WireMock.ok;
import static com.github.tomakehurst.wiremock.client.WireMock.serverError;
import static com.github.tomakehurst.wiremock.client.WireMock.urlEqualTo;
import static com.github.tomakehurst.wiremock.core.WireMockConfiguration.options;
import static com.github.tomakehurst.wiremock.stubbing.Scenario.STARTED;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class RestIntegrationTest {

    static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:16-alpine");

    static {
        POSTGRES.start();
    }

    @DynamicPropertySource
    static void props(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        registry.add("spring.datasource.username", POSTGRES::getUsername);
        registry.add("spring.datasource.password", POSTGRES::getPassword);
    }

    @Autowired MockMvc mockMvc;

    @Test
    void idempotencyReplaysConflictsAndCollapsesConcurrentCalls() throws Exception {
        String body = "{\"amount\":1250,\"currency\":\"USD\",\"recipient\":\"shop\"}";
        String first = mockMvc.perform(post("/api/payments").header("Idempotency-Key", "k1")
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        String second = mockMvc.perform(post("/api/payments").header("Idempotency-Key", "k1")
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        assertThat(second).contains(idOf(first));
        mockMvc.perform(post("/api/payments").header("Idempotency-Key", "k1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"amount\":1,\"currency\":\"USD\",\"recipient\":\"other\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.type").value("https://novera.local/errors/idempotency-conflict"));

        ExecutorService executor = Executors.newFixedThreadPool(8);
        List<Future<String>> futures = new ArrayList<>();
        String concurrent = "{\"amount\":9,\"currency\":\"EUR\",\"recipient\":\"race\"}";
        for (int i = 0; i < 8; i++) {
            futures.add(executor.submit(() -> mockMvc.perform(post("/api/payments").header("Idempotency-Key", "race")
                    .contentType(MediaType.APPLICATION_JSON).content(concurrent)).andReturn().getResponse().getContentAsString()));
        }
        String id = null;
        for (Future<String> future : futures) {
            String json = future.get();
            String current = idOf(json);
            if (id == null) {
                id = current;
            }
            assertThat(current).isEqualTo(id);
        }
        executor.shutdownNow();
    }

    @Test
    void missingPaymentAndValidationUseProblemDetail() throws Exception {
        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get("/api/payments/999"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.type").value("https://novera.local/errors/not-found"))
                .andExpect(jsonPath("$.title").value("Payment not found"));
        mockMvc.perform(post("/api/payments").header("Idempotency-Key", "bad")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"amount\":0,\"currency\":\"\",\"recipient\":\"\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.amount").exists());
    }

    @Test
    void catalogClientRetriesTimesOutAndOpensTheBreaker() {
        WireMockServer server = new WireMockServer(options().dynamicPort());
        server.start();
        try {
            server.stubFor(get(urlEqualTo("/products/sku")).inScenario("retry")
                    .whenScenarioStateIs(STARTED)
                    .willReturn(serverError())
                    .willSetStateTo("once"));
            server.stubFor(get(urlEqualTo("/products/sku")).inScenario("retry")
                    .whenScenarioStateIs("once")
                    .willReturn(serverError())
                    .willSetStateTo("twice"));
            server.stubFor(get(urlEqualTo("/products/sku")).inScenario("retry")
                    .whenScenarioStateIs("twice")
                    .willReturn(ok("{\"sku\":\"sku\"}")));
            CatalogClient client = new CatalogClient(server.baseUrl(), Duration.ofSeconds(3));
            assertThat(client.getProduct("sku")).contains("sku");
            server.verify(3, getRequestedFor(urlEqualTo("/products/sku")));
        } finally {
            server.stop();
        }

        WireMockServer slow = new WireMockServer(options().dynamicPort());
        slow.start();
        try {
            slow.stubFor(get(urlEqualTo("/products/slow")).willReturn(aResponse().withFixedDelay(3000).withBody("late")));
            CatalogClient client = new CatalogClient(slow.baseUrl());
            long started = System.nanoTime();
            assertThatThrownBy(() -> client.getProduct("slow")).hasRootCauseInstanceOf(java.util.concurrent.TimeoutException.class);
            assertThat(Duration.ofNanos(System.nanoTime() - started)).isLessThan(Duration.ofSeconds(1));
        } finally {
            slow.stop();
        }

        WireMockServer failing = new WireMockServer(options().dynamicPort());
        failing.start();
        try {
            failing.stubFor(get(urlEqualTo("/products/x")).willReturn(serverError()));
            CatalogClient client = new CatalogClient(failing.baseUrl());
            int guard = 0;
            boolean opened = false;
            while (guard++ < 8 && !opened) {
                int before = failing.getAllServeEvents().size();
                try {
                    client.getProduct("x");
                } catch (CallNotPermittedException ex) {
                    assertThat(failing.getAllServeEvents()).hasSize(before);
                    opened = true;
                } catch (RuntimeException ignored) {
                    assertThat(failing.getAllServeEvents().size()).isGreaterThan(before);
                }
            }
            assertThat(opened).isTrue();
        } finally {
            failing.stop();
        }
    }

    @Test
    void webhookRejectsBadSignatureAndStaleTimestamp() throws Exception {
        Clock clock = Clock.fixed(Instant.parse("2026-05-01T00:00:00Z"), ZoneOffset.UTC);
        WebhookVerifier verifier = new WebhookVerifier("top-secret", Duration.ofMinutes(5), clock);
        String body = "{\"id\":1}";
        String ts = Long.toString(clock.instant().getEpochSecond());
        verifier.verify(ts, body, sign(ts, body));
        assertThatThrownBy(() -> verifier.verify(ts, body, sign(ts, body).replace('a', 'b')))
                .isInstanceOf(WebhookVerifier.WebhookSignatureException.class);
        assertThatThrownBy(() -> verifier.verify(ts, body + "x", sign(ts, body)))
                .isInstanceOf(WebhookVerifier.WebhookSignatureException.class);
        assertThatThrownBy(() -> verifier.verify(Long.toString(clock.instant().minus(Duration.ofMinutes(10)).getEpochSecond()), body, "00"))
                .isInstanceOf(WebhookVerifier.WebhookSignatureException.class);

        mockMvc.perform(post("/api/webhooks/billing")
                        .header("X-Timestamp", Long.toString(Instant.now().getEpochSecond()))
                        .header("X-Signature", "00")
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isUnauthorized());
        String now = Long.toString(Instant.now().getEpochSecond());
        mockMvc.perform(post("/api/webhooks/billing")
                        .header("X-Timestamp", now)
                        .header("X-Signature", sign(now, body))
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isOk());
    }

    private static String sign(String timestamp, String body) throws Exception {
        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec("top-secret".getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
        return HexFormat.of().formatHex(mac.doFinal((timestamp + "." + body).getBytes(StandardCharsets.UTF_8)));
    }

    private static String idOf(String json) {
        int at = json.indexOf("\"id\":");
        int end = json.indexOf(',', at);
        return json.substring(at, end);
    }
}
