package dev.novera.trainer.kata;

import java.time.Duration;
import java.time.Instant;

/**
 * Упражнение 01 «Token bucket».
 * tryAcquire пополняет бакет по часам и не выдаёт больше ёмкости.
 * Реализуйте {@code tryAcquire}. Сейчас там заглушка {@code UnsupportedOperationException("exercise")}.
 * Тест: {@code ./mvnw -pl system-design-katas test -Dtest=KataTest}.
 *
 * Token bucket with an explicit clock so tests do not sleep.
 */
public final class TokenBucket {
    private final long capacity;
    private final double refillPerSecond;
    private double tokens;
    private Instant last;

    public TokenBucket(long capacity, double refillPerSecond) {
        if (capacity <= 0 || refillPerSecond <= 0) {
            throw new IllegalArgumentException("rate");
        }
        this.capacity = capacity;
        this.refillPerSecond = refillPerSecond;
        this.tokens = capacity;
    }

    public synchronized boolean tryAcquire(long requested, Instant now) {
        if (Boolean.parseBoolean("true")) {
            throw new UnsupportedOperationException("exercise");
        }
        if (requested <= 0 || requested > capacity) {
            throw new IllegalArgumentException("requested");
        }
        refill(now);
        if (tokens + 1e-9 < requested) {
            return false;
        }
        tokens -= requested;
        return true;
    }

    private void refill(Instant now) {
        if (last == null) {
            last = now;
            return;
        }
        double elapsed = Duration.between(last, now).toNanos() / 1_000_000_000d;
        if (elapsed > 0) {
            tokens = Math.min(capacity, tokens + elapsed * refillPerSecond);
            last = now;
        }
    }
}
