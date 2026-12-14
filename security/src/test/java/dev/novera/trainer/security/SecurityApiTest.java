package dev.novera.trainer.security;

import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.OctetSequenceKey;
import com.nimbusds.jose.jwk.source.ImmutableJWKSet;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.test.web.servlet.MockMvc;

import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class SecurityApiTest {

    private static final String SECRET = "0123456789abcdef0123456789abcdef";

    @Autowired
    MockMvc mockMvc;

    @Autowired
    JwtEncoder appJwtEncoder;

    @Test
    void loginIssuesJwtThatPassesAudienceAndRoleChecks() throws Exception {
        String access = login("ada@novera.dev");
        mockMvc.perform(get("/api/orders/10").header("Authorization", "Bearer " + access))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(10))
                .andExpect(jsonPath("$.ownerId").value(1));
        mockMvc.perform(get("/api/admin/reports").header("Authorization", "Bearer " + access))
                .andExpect(status().isForbidden());

        String admin = login("admin@novera.dev");
        mockMvc.perform(get("/api/admin/reports").header("Authorization", "Bearer " + admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ok"));
        mockMvc.perform(get("/api/orders/11").header("Authorization", "Bearer " + admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.ownerId").value(2));
    }

    @Test
    void abacDeniesForeignOrder() throws Exception {
        String access = login("ada@novera.dev");
        mockMvc.perform(get("/api/orders/11").header("Authorization", "Bearer " + access))
                .andExpect(status().isForbidden());
    }

    @Test
    void missingExpiredBadSignatureAndWrongAudienceAreRejected() throws Exception {
        mockMvc.perform(get("/api/orders/10"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(get("/api/orders/10").header("Authorization", "Bearer " + token(Map.of(
                        "exp", Instant.now().minus(Duration.ofMinutes(5)),
                        "aud", List.of("novera-api")))))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(get("/api/orders/10").header("Authorization", "Bearer " + token(Map.of(
                        "exp", Instant.now().plus(Duration.ofMinutes(5)),
                        "aud", List.of("other-api")))))
                .andExpect(status().isUnauthorized());

        SecretKey other = new SecretKeySpec("ffffffffffffffffffffffffffffffff".getBytes(StandardCharsets.UTF_8), "HmacSHA256");
        OctetSequenceKey forgedKey = new OctetSequenceKey.Builder(other).algorithm(JWSAlgorithm.HS256).keyID("forged").build();
        JwtEncoder forged = new NimbusJwtEncoder(new ImmutableJWKSet<>(new JWKSet(forgedKey)));
        JwsHeader forgedHeader = JwsHeader.with(MacAlgorithm.HS256).keyId("forged").build();
        String badSig = forged.encode(JwtEncoderParameters.from(forgedHeader, baseClaims(Instant.now().plus(Duration.ofMinutes(5)), List.of("novera-api")))).getTokenValue();
        mockMvc.perform(get("/api/orders/10").header("Authorization", "Bearer " + badSig))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void refreshRotatesAndReuseRevokesTheFamily() throws Exception {
        Tokens first = tokens("ada@novera.dev");
        String rotatedBody = mockMvc.perform(post("/api/auth/refresh")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"refreshToken\":\"" + first.refresh + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken").isNotEmpty())
                .andReturn().getResponse().getContentAsString();
        String secondRefresh = Jsons.text(rotatedBody, "refreshToken");
        String secondAccess = Jsons.text(rotatedBody, "accessToken");

        mockMvc.perform(get("/api/orders/10").header("Authorization", "Bearer " + secondAccess))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/auth/refresh")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"refreshToken\":\"" + first.refresh + "\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error").value("refresh_reuse"));

        mockMvc.perform(post("/api/auth/refresh")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"refreshToken\":\"" + secondRefresh + "\"}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void logoutRevokesRefresh() throws Exception {
        Tokens issued = tokens("ben@novera.dev");
        mockMvc.perform(post("/api/auth/logout")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"refreshToken\":\"" + issued.refresh + "\"}"))
                .andExpect(status().isNoContent());
        mockMvc.perform(post("/api/auth/refresh")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"refreshToken\":\"" + issued.refresh + "\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error").value("invalid_refresh"));
    }

    @Test
    void badPasswordIs401() throws Exception {
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"ada@novera.dev\",\"password\":\"nope\"}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void corsAllowsAppOriginAndRejectsOthers() throws Exception {
        String access = login("ada@novera.dev");
        mockMvc.perform(options("/api/orders/10")
                        .header("Origin", "https://app.novera.test")
                        .header("Access-Control-Request-Method", "GET")
                        .header("Access-Control-Request-Headers", "Authorization"))
                .andExpect(status().isOk())
                .andExpect(header().string("Access-Control-Allow-Origin", "https://app.novera.test"));

        mockMvc.perform(get("/api/orders/10")
                        .header("Origin", "https://evil.test")
                        .header("Authorization", "Bearer " + access))
                .andExpect(status().isForbidden())
                .andExpect(header().doesNotExist("Access-Control-Allow-Origin"));

        mockMvc.perform(get("/api/orders/10")
                        .header("Origin", "https://app.novera.test")
                        .header("Authorization", "Bearer " + access))
                .andExpect(header().string("Access-Control-Allow-Origin", "https://app.novera.test"));
    }

    @Test
    void browserPostRequiresCsrfAndApiLoginDoesNot() throws Exception {
        mockMvc.perform(post("/browser/profile").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/browser/profile").with(csrf()).contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.updated").value("true"));
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"ada@novera.dev\",\"password\":\"password\"}"))
                .andExpect(status().isOk());
    }

    private String login(String email) throws Exception {
        return tokens(email).access;
    }

    private Tokens tokens(String email) throws Exception {
        String body = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + email + "\",\"password\":\"password\"}"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return new Tokens(Jsons.text(body, "accessToken"), Jsons.text(body, "refreshToken"));
    }

    private String token(Map<String, Object> overrides) {
        Instant exp = (Instant) overrides.get("exp");
        @SuppressWarnings("unchecked")
        List<String> aud = (List<String>) overrides.get("aud");
        JwsHeader header = JwsHeader.with(MacAlgorithm.HS256).keyId("app").build();
        return appJwtEncoder.encode(JwtEncoderParameters.from(header, baseClaims(exp, aud))).getTokenValue();
    }

    private static JwtClaimsSet baseClaims(Instant exp, List<String> audience) {
        return JwtClaimsSet.builder()
                .issuer("https://auth.novera.test")
                .audience(audience)
                .subject("ada@novera.dev")
                .issuedAt(exp.minus(Duration.ofMinutes(20)))
                .expiresAt(exp)
                .claim("uid", 1L)
                .claim("roles", List.of("USER"))
                .build();
    }

    private record Tokens(String access, String refresh) {
    }
}
