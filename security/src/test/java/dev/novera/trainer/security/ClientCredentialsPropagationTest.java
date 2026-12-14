package dev.novera.trainer.security;

import com.github.tomakehurst.wiremock.WireMockServer;
import dev.novera.trainer.security.downstream.ClientCredentialsProvider;
import dev.novera.trainer.security.downstream.DownstreamGateway;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.web.client.RestClient;

import java.time.Duration;
import java.time.Instant;

import static com.github.tomakehurst.wiremock.client.WireMock.equalTo;
import static com.github.tomakehurst.wiremock.client.WireMock.get;
import static com.github.tomakehurst.wiremock.client.WireMock.getRequestedFor;
import static com.github.tomakehurst.wiremock.client.WireMock.okJson;
import static com.github.tomakehurst.wiremock.client.WireMock.post;
import static com.github.tomakehurst.wiremock.client.WireMock.postRequestedFor;
import static com.github.tomakehurst.wiremock.client.WireMock.urlEqualTo;
import static com.github.tomakehurst.wiremock.core.WireMockConfiguration.options;
import static org.assertj.core.api.Assertions.assertThat;

class ClientCredentialsPropagationTest {

    private final MutableClock clock = new MutableClock(Instant.parse("2026-01-01T00:00:00Z"));
    private WireMockServer server;

    @AfterEach
    void stop() {
        if (server != null) {
            server.stop();
        }
    }

    @Test
    void downstreamCallUsesClientCredentialsTokenNotTheUserTokenAndRefreshesAfterExpiry() {
        server = new WireMockServer(options().dynamicPort());
        server.start();
        server.stubFor(post(urlEqualTo("/oauth/token")).inScenario("tokens")
                .whenScenarioStateIs("Started")
                .willReturn(okJson("{\"access_token\":\"machine-a\",\"expires_in\":3600,\"token_type\":\"bearer\"}"))
                .willSetStateTo("rotated"));
        server.stubFor(post(urlEqualTo("/oauth/token")).inScenario("tokens")
                .whenScenarioStateIs("rotated")
                .willReturn(okJson("{\"access_token\":\"machine-b\",\"expires_in\":3600,\"token_type\":\"bearer\"}")));
        server.stubFor(get(urlEqualTo("/invoices/1")).willReturn(okJson("{\"id\":1}")));

        String base = "http://127.0.0.1:" + server.port();
        ClientCredentialsProvider provider = new ClientCredentialsProvider(
                RestClient.create(), clock, base + "/oauth/token", "trainer", "trainer-secret", "invoices.read");
        DownstreamGateway gateway = new DownstreamGateway(RestClient.create(), provider, base);

        assertThat(gateway.fetchInvoice("Bearer user-token")).contains("\"id\":1");
        assertThat(gateway.fetchInvoice("Bearer user-token")).contains("\"id\":1");
        server.verify(1, postRequestedFor(urlEqualTo("/oauth/token")));
        server.verify(2, getRequestedFor(urlEqualTo("/invoices/1"))
                .withHeader("Authorization", equalTo("Bearer machine-a")));

        clock.advance(Duration.ofSeconds(3600));
        assertThat(gateway.fetchInvoice("Bearer totally-different-user")).contains("\"id\":1");
        server.verify(2, postRequestedFor(urlEqualTo("/oauth/token")));
        server.verify(getRequestedFor(urlEqualTo("/invoices/1"))
                .withHeader("Authorization", equalTo("Bearer machine-b")));
    }
}
