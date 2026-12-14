package dev.novera.trainer.rest.client;

import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.circuitbreaker.CircuitBreakerConfig;
import io.github.resilience4j.retry.Retry;
import io.github.resilience4j.retry.RetryConfig;
import io.github.resilience4j.timelimiter.TimeLimiter;
import io.github.resilience4j.timelimiter.TimeLimiterConfig;
import org.springframework.web.client.RestClient;

import java.time.Duration;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Упражнение 02 «Таймаут, ретраи, breaker».
 * getProduct ограничивает вызов таймаутом, повторяет сбои и открывает circuit breaker.
 * Реализуйте {@code getProduct}. Сейчас там заглушка {@code UnsupportedOperationException("exercise")}.
 * Тест: {@code ./mvnw -pl rest-integrations test -Dtest=RestIntegrationTest}.
 */
public class CatalogClient {
    private final RestClient http;
    private final Retry retry;
    private final CircuitBreaker circuitBreaker;
    private final TimeLimiter timeLimiter;
    private final ExecutorService executor = Executors.newVirtualThreadPerTaskExecutor();

    public CatalogClient(String baseUrl) {
        this(baseUrl, Duration.ofMillis(200));
    }

    public CatalogClient(String baseUrl, Duration timeout) {
        this.http = RestClient.builder().baseUrl(baseUrl).build();
        this.retry = Retry.of("catalog", RetryConfig.custom()
                .maxAttempts(3)
                .waitDuration(Duration.ofMillis(10))
                .retryExceptions(RemoteHttpException.class)
                .build());
        this.circuitBreaker = CircuitBreaker.of("catalog", CircuitBreakerConfig.custom()
                .slidingWindowSize(4)
                .minimumNumberOfCalls(4)
                .failureRateThreshold(50)
                .waitDurationInOpenState(Duration.ofSeconds(30))
                .build());
        this.timeLimiter = TimeLimiter.of(TimeLimiterConfig.custom().timeoutDuration(timeout).cancelRunningFuture(true).build());
    }

    public String getProduct(String sku) {
        if (Boolean.parseBoolean("true")) {
            throw new UnsupportedOperationException("exercise");
        }
        try {
            return circuitBreaker.executeCallable(() -> timeLimiter.executeFutureSupplier(() ->
                    CompletableFuture.supplyAsync(() -> retry.executeSupplier(() -> call(sku)), executor)));
        } catch (Exception ex) {
            if (ex instanceof RuntimeException runtime) {
                throw runtime;
            }
            throw new IllegalStateException(ex);
        }
    }

    private String call(String sku) {
        return http.get().uri("/products/{sku}", sku).retrieve().onStatus(status -> status.is5xxServerError(), (req, res) -> {
            throw new RemoteHttpException(res.getStatusCode().value());
        }).onStatus(status -> status.is4xxClientError(), (req, res) -> {
            throw new ClientHttpException(res.getStatusCode().value());
        }).body(String.class);
    }

    public static class RemoteHttpException extends RuntimeException {
        public RemoteHttpException(int status) {
            super("status " + status);
        }
    }

    public static class ClientHttpException extends RuntimeException {
        public ClientHttpException(int status) {
            super("status " + status);
        }
    }
}
