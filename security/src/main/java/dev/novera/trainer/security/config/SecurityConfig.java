package dev.novera.trainer.security.config;

import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.OctetSequenceKey;
import com.nimbusds.jose.jwk.source.ImmutableJWKSet;
import dev.novera.trainer.security.auth.AudienceValidator;
import dev.novera.trainer.security.auth.RefreshTokenService;
import dev.novera.trainer.security.auth.TokenService;
import dev.novera.trainer.security.auth.UserDirectory;
import dev.novera.trainer.security.downstream.ClientCredentialsProvider;
import dev.novera.trainer.security.downstream.DownstreamGateway;
import dev.novera.trainer.security.order.AuthorizeOrder;
import dev.novera.trainer.security.order.OrderAuthorizationManager;
import org.springframework.aop.Advisor;
import org.springframework.aop.support.annotation.AnnotationMatchingPointcut;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Role;
import org.springframework.beans.factory.config.BeanDefinition;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpMethod;
import org.springframework.security.authorization.method.AuthorizationInterceptorsOrder;
import org.springframework.security.authorization.method.AuthorizationManagerBeforeMethodInterceptor;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtIssuerValidator;
import org.springframework.security.oauth2.jwt.JwtTimestampValidator;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import com.nimbusds.jose.JWSAlgorithm;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.oauth2.server.resource.authentication.JwtGrantedAuthoritiesConverter;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.web.client.RestClient;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.util.List;

/**
 * В этом классе несколько упражнений.
 *
 * Упражнение 03 «Resource server и тестовый JWKS».
 * partnerJwtDecoder собирает resource server на локальном JWKS.
 * Заглушки {@code UnsupportedOperationException("exercise")} нет: {@code partnerJwtDecoder}.
 *
 * Упражнение 05 «CORS и CSRF».
 * Свой origin https://app.novera.test получает Allow-Origin, чужой — отказ. POST /browser/profile требует CSRF, логин API — нет.
 * Заглушки {@code UnsupportedOperationException("exercise")} нет: {@code corsConfigurationSource}, {@code browserChain}, {@code apiChain}.
 *
 * Тест: {@code ./mvnw -pl security test -Dtest=PartnerJwksTest}.
 * Тест: {@code ./mvnw -pl security test -Dtest=SecurityApiTest}.
 */
@Configuration
@EnableMethodSecurity
public class SecurityConfig {

    @Bean
    @ConditionalOnMissingBean(Clock.class)
    Clock clock() {
        return Clock.systemUTC();
    }

    @Bean
    PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    JwtEncoder appJwtEncoder(@Value("${trainer.jwt.secret}") String secret) {
        SecretKey key = new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256");
        OctetSequenceKey jwk = new OctetSequenceKey.Builder(key)
                .algorithm(JWSAlgorithm.HS256)
                .keyID("app")
                .build();
        return new NimbusJwtEncoder(new ImmutableJWKSet<>(new JWKSet(jwk)));
    }

    @Bean
    JwtDecoder appJwtDecoder(@Value("${trainer.jwt.secret}") String secret,
                             @Value("${trainer.jwt.issuer}") String issuer,
                             @Value("${trainer.jwt.audience}") String audience) {
        SecretKey key = new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256");
        NimbusJwtDecoder decoder = NimbusJwtDecoder.withSecretKey(key).build();
        decoder.setJwtValidator(validators(issuer, audience));
        return decoder;
    }

    @Bean
    JwtDecoder partnerJwtDecoder(@Value("${trainer.partner.jwks-uri}") String jwksUri,
                                 @Value("${trainer.partner.issuer}") String issuer,
                                 @Value("${trainer.partner.audience}") String audience) {
        NimbusJwtDecoder decoder = NimbusJwtDecoder.withJwkSetUri(jwksUri).build();
        decoder.setJwtValidator(validators(issuer, audience));
        return decoder;
    }

    @Bean
    TokenService tokenService(JwtEncoder appJwtEncoder,
                              Clock clock,
                              @Value("${trainer.jwt.issuer}") String issuer,
                              @Value("${trainer.jwt.audience}") String audience,
                              @Value("${trainer.jwt.access-ttl}") Duration accessTtl) {
        return new TokenService(appJwtEncoder, clock, issuer, audience, accessTtl);
    }

    @Bean
    RefreshTokenService refreshTokenService(Clock clock,
                                            @Value("${trainer.jwt.refresh-ttl}") Duration refreshTtl,
                                            TokenService tokenService,
                                            UserDirectory users) {
        return new RefreshTokenService(clock, refreshTtl, tokenService, users);
    }

    @Bean
    ClientCredentialsProvider clientCredentialsProvider(Clock clock,
                                                         @Value("${trainer.downstream.token-url}") String tokenUrl,
                                                         @Value("${trainer.downstream.client-id}") String clientId,
                                                         @Value("${trainer.downstream.client-secret}") String clientSecret,
                                                         @Value("${trainer.downstream.scope}") String scope) {
        return new ClientCredentialsProvider(RestClient.create(), clock, tokenUrl, clientId, clientSecret, scope);
    }

    @Bean
    DownstreamGateway downstreamGateway(ClientCredentialsProvider provider,
                                        @Value("${trainer.downstream.api-base-url}") String apiBaseUrl) {
        return new DownstreamGateway(RestClient.create(), provider, apiBaseUrl);
    }

    @Bean
    JwtAuthenticationConverter jwtAuthenticationConverter() {
        JwtGrantedAuthoritiesConverter roles = new JwtGrantedAuthoritiesConverter();
        roles.setAuthoritiesClaimName("roles");
        roles.setAuthorityPrefix("ROLE_");
        JwtAuthenticationConverter converter = new JwtAuthenticationConverter();
        converter.setJwtGrantedAuthoritiesConverter(roles);
        return converter;
    }

    @Bean
    @Order(1)
    SecurityFilterChain partnerChain(HttpSecurity http, JwtDecoder partnerJwtDecoder) throws Exception {
        return http
                .securityMatcher("/partner/**")
                .csrf(AbstractHttpConfigurer::disable)
                .cors(Customizer.withDefaults())
                .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> auth.anyRequest().authenticated())
                .oauth2ResourceServer(oauth -> oauth.jwt(jwt -> jwt.decoder(partnerJwtDecoder)))
                .build();
    }

    @Bean
    @Order(2)
    SecurityFilterChain browserChain(HttpSecurity http) throws Exception {
        return http
                .securityMatcher("/browser/**")
                .cors(Customizer.withDefaults())
                .csrf(Customizer.withDefaults())
                .authorizeHttpRequests(auth -> auth.anyRequest().permitAll())
                .build();
    }

    @Bean
    @Order(3)
    SecurityFilterChain apiChain(HttpSecurity http,
                                 JwtDecoder appJwtDecoder,
                                 JwtAuthenticationConverter jwtAuthenticationConverter) throws Exception {
        return http
                .csrf(AbstractHttpConfigurer::disable)
                .cors(Customizer.withDefaults())
                .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers(HttpMethod.POST, "/api/auth/login", "/api/auth/refresh", "/api/auth/logout").permitAll()
                        .anyRequest().authenticated())
                .oauth2ResourceServer(oauth -> oauth.jwt(jwt -> jwt
                        .decoder(appJwtDecoder)
                        .jwtAuthenticationConverter(jwtAuthenticationConverter)))
                .build();
    }

    @Bean
    CorsConfigurationSource corsConfigurationSource() {
        CorsConfiguration config = new CorsConfiguration();
        config.setAllowedOrigins(List.of("https://app.novera.test"));
        config.setAllowedMethods(List.of("GET", "POST", "PUT", "DELETE", "OPTIONS"));
        config.setAllowedHeaders(List.of("Authorization", "Content-Type", "X-Request-Id", "X-XSRF-TOKEN"));
        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", config);
        return source;
    }

    @Bean
    @Role(BeanDefinition.ROLE_INFRASTRUCTURE)
    static Advisor orderAuthorization(OrderAuthorizationManager manager) {
        AuthorizationManagerBeforeMethodInterceptor interceptor = new AuthorizationManagerBeforeMethodInterceptor(
                new AnnotationMatchingPointcut(null, AuthorizeOrder.class, true),
                manager);
        interceptor.setOrder(AuthorizationInterceptorsOrder.PRE_AUTHORIZE.getOrder());
        return interceptor;
    }

    private static OAuth2TokenValidator<Jwt> validators(String issuer, String audience) {
        return new DelegatingOAuth2TokenValidator<>(
                new JwtTimestampValidator(Duration.ZERO),
                new JwtIssuerValidator(issuer),
                new AudienceValidator(audience));
    }
}
