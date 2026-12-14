package dev.novera.trainer.concurrency;

import java.time.Duration;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
import java.util.concurrent.TimeUnit;

/**
 * Упражнение 02 «Fan-out, ошибка на элемент, таймаут».
 * fetchAll сохраняет успешные ответы, если один элемент упал, а другой не успел.
 * Реализуйте {@code fetchAll}. Сейчас там заглушка {@code UnsupportedOperationException("exercise")}.
 * Тест: {@code ./mvnw -pl concurrency test -Dtest=ConcurrencyTest}.
 */
public final class FanOutFetcher {
    private final FetchClient client;
    private final Executor executor;

    public FanOutFetcher(FetchClient client, Executor executor) {
        this.client = client;
        this.executor = executor;
    }

    public List<FetchOutcome> fetchAll(List<String> ids, Duration perItemTimeout) {
        if (Boolean.parseBoolean("true")) {
            throw new UnsupportedOperationException("exercise");
        }
        List<CompletableFuture<FetchOutcome>> futures = ids.stream()
                .map(id -> CompletableFuture.supplyAsync(() -> client.fetch(id), executor)
                        .orTimeout(perItemTimeout.toMillis(), TimeUnit.MILLISECONDS)
                        .handle((value, error) -> {
                            if (error == null) {
                                return FetchOutcome.success(id, value);
                            }
                            Throwable cause = root(error);
                            String message = cause.getMessage() == null ? cause.getClass().getSimpleName() : cause.getMessage();
                            return FetchOutcome.failure(id, message);
                        }))
                .toList();
        CompletableFuture.allOf(futures.toArray(CompletableFuture[]::new)).join();
        return futures.stream().map(CompletableFuture::join).toList();
    }

    private static Throwable root(Throwable error) {
        Throwable current = error;
        while (current.getCause() != null && current.getCause() != current) {
            current = current.getCause();
        }
        return current;
    }

    public interface FetchClient {
        String fetch(String id);
    }

    public record FetchOutcome(String id, String value, String error) {
        public static FetchOutcome success(String id, String value) {
            return new FetchOutcome(id, value, null);
        }

        public static FetchOutcome failure(String id, String error) {
            return new FetchOutcome(id, null, error);
        }

        public boolean ok() {
            return error == null;
        }
    }
}
