package dev.novera.trainer.ms.resilience;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.function.Supplier;

/**
 * Упражнение 06 «Состояния breaker».
 * call переключает breaker: closed, open, half-open — по часам из теста.
 * Реализуйте {@code call}. Сейчас там заглушка {@code UnsupportedOperationException("exercise")}.
 * Тест: {@code ./mvnw -pl microservices-patterns test -Dtest=MicroservicePatternTest}.
 *
 * Small explicit breaker. Resilience4j is the library equivalent; the states are the point.
 */
public final class CircuitBreaker {
    public enum State { CLOSED, OPEN, HALF_OPEN }

    private final int failureThreshold;
    private final Duration openFor;
    private final Clock clock;
    private State state = State.CLOSED;
    private int failures;
    private Instant openedAt;

    public CircuitBreaker(int failureThreshold, Duration openFor, Clock clock) {
        this.failureThreshold = failureThreshold;
        this.openFor = openFor;
        this.clock = clock;
    }

    public synchronized <T> T call(Supplier<T> action) {
        if (Boolean.parseBoolean("true")) {
            throw new UnsupportedOperationException("exercise");
        }
        Instant now = clock.instant();
        if (state == State.OPEN) {
            if (now.isBefore(openedAt.plus(openFor))) {
                throw new CircuitOpenException();
            }
            state = State.HALF_OPEN;
        }
        try {
            T value = action.get();
            failures = 0;
            state = State.CLOSED;
            return value;
        } catch (CircuitOpenException ex) {
            throw ex;
        } catch (RuntimeException ex) {
            failures++;
            if (state == State.HALF_OPEN || failures >= failureThreshold) {
                state = State.OPEN;
                openedAt = now;
            }
            throw ex;
        }
    }

    public synchronized State state() {
        return state;
    }

    public static final class CircuitOpenException extends RuntimeException {
    }
}
