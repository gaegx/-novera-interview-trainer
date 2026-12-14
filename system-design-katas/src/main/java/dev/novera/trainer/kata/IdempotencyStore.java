package dev.novera.trainer.kata;

import java.time.Duration;
import java.time.Instant;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Supplier;

/**
 * Упражнение 03 «Кэш идемпотентности».
 * execute выполняет действие один раз, пока не истечёт TTL, в том числе при параллельных вызовах.
 * Реализуйте {@code execute}. Сейчас там заглушка {@code UnsupportedOperationException("exercise")}.
 * Тест: {@code ./mvnw -pl system-design-katas test -Dtest=KataTest}.
 *
 * Caches a successful result for a key until the TTL, including under concurrent callers.
 */
public final class IdempotencyStore {
    private final ConcurrentHashMap<String, Object> locks = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<String, Entry> entries = new ConcurrentHashMap<>();

    public <T> T execute(String key, Duration ttl, Instant now, Supplier<T> action) {
        if (Boolean.parseBoolean("true")) {
            throw new UnsupportedOperationException("exercise");
        }
        Object lock = locks.computeIfAbsent(key, ignored -> new Object());
        synchronized (lock) {
            Entry current = entries.get(key);
            if (current != null && current.expiresAt.isAfter(now)) {
                @SuppressWarnings("unchecked")
                T cached = (T) current.value;
                return cached;
            }
            T value = action.get();
            entries.put(key, new Entry(value, now.plus(ttl)));
            return value;
        }
    }

    private record Entry(Object value, Instant expiresAt) {
    }
}
