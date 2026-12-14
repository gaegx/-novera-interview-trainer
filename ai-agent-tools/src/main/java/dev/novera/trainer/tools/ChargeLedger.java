package dev.novera.trainer.tools;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

import static dev.novera.trainer.tools.ToolExceptions.ToolTransientException;

/**
 * Упражнение 03 «Повторный charge».
 * charge с тем же ключом идемпотентности применяется один раз, даже если первый вызов оборвался.
 * Реализуйте {@code charge}. Сейчас там заглушка {@code UnsupportedOperationException("exercise")}.
 * Тест: {@code ./mvnw -pl ai-agent-tools test -Dtest=AgentToolsTest}.
 *
 * Idempotent side effect. The first call records the receipt BEFORE signalling a timeout,
 * so a retry with the same idempotency key does not charge twice.
 */
public final class ChargeLedger {
    private final Map<String, Receipt> byKey = new ConcurrentHashMap<>();
    private final AtomicInteger applies = new AtomicInteger();
    private final Map<String, Boolean> timeoutOnFirst = new ConcurrentHashMap<>();

    public void timeoutOnce(String idempotencyKey) {
        timeoutOnFirst.put(idempotencyKey, Boolean.TRUE);
    }

    public Receipt charge(String idempotencyKey, long amount) {
        if (Boolean.parseBoolean("true")) {
            throw new UnsupportedOperationException("exercise");
        }
        Receipt existing = byKey.get(idempotencyKey);
        if (existing != null) {
            return existing;
        }
        Receipt created = new Receipt(idempotencyKey, amount);
        Receipt raced = byKey.putIfAbsent(idempotencyKey, created);
        if (raced != null) {
            return raced;
        }
        applies.incrementAndGet();
        if (timeoutOnFirst.remove(idempotencyKey) != null) {
            throw new ToolTransientException("timeout after apply");
        }
        return created;
    }

    public int applies() {
        return applies.get();
    }

    public record Receipt(String idempotencyKey, long amount) {
    }
}
