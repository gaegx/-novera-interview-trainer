package dev.novera.trainer.security;

import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.RSASSASigner;
import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jose.jwk.gen.RSAKeyGenerator;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;

import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Date;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class PartnerJwksTest {

    private static HttpServer server;
    private static RSAKey signingKey;
    private static RSAKey otherKey;

    @Autowired
    MockMvc mockMvc;

    @DynamicPropertySource
    static void jwks(DynamicPropertyRegistry registry) throws Exception {
        signingKey = new RSAKeyGenerator(2048).keyID("partner-1").generate();
        otherKey = new RSAKeyGenerator(2048).keyID("partner-1").generate();
        JWKSet published = new JWKSet(signingKey.toPublicJWK());
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/jwks", exchange -> {
            byte[] body = published.toString().getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Content-Type", "application/json");
            exchange.sendResponseHeaders(200, body.length);
            exchange.getResponseBody().write(body);
            exchange.close();
        });
        server.start();
        registry.add("trainer.partner.jwks-uri", () -> "http://127.0.0.1:" + server.getAddress().getPort() + "/jwks");
    }

    @AfterAll
    static void stop() {
        if (server != null) {
            server.stop(0);
        }
    }

    @Test
    void resourceServerAcceptsJwksSignedTokenAndRejectsWrongKeyAudienceAndExpiry() throws Exception {
        mockMvc.perform(get("/partner/ping").header("Authorization", "Bearer " + sign(signingKey, "partner-api", Instant.now().plusSeconds(300))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.sub").value("svc-billing"))
                .andExpect(jsonPath("$.aud").value("partner-api"));

        mockMvc.perform(get("/partner/ping").header("Authorization", "Bearer " + sign(otherKey, "partner-api", Instant.now().plusSeconds(300))))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(get("/partner/ping").header("Authorization", "Bearer " + sign(signingKey, "wrong-api", Instant.now().plusSeconds(300))))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(get("/partner/ping").header("Authorization", "Bearer " + sign(signingKey, "partner-api", Instant.now().minusSeconds(120))))
                .andExpect(status().isUnauthorized());
    }

    private static String sign(RSAKey key, String audience, Instant exp) throws Exception {
        JWTClaimsSet claims = new JWTClaimsSet.Builder()
                .issuer("https://partner.novera.test")
                .audience(audience)
                .subject("svc-billing")
                .issueTime(Date.from(exp.minusSeconds(30)))
                .expirationTime(Date.from(exp))
                .build();
        SignedJWT jwt = new SignedJWT(new JWSHeader.Builder(JWSAlgorithm.RS256).keyID(key.getKeyID()).build(), claims);
        jwt.sign(new RSASSASigner(key));
        return jwt.serialize();
    }
}
