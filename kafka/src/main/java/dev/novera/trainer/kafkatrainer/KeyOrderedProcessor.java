package dev.novera.trainer.kafkatrainer;

import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Упражнение 04 «Порядок по ключу».
 * submit выполняет действия одного ключа по порядку и пускает разные ключи параллельно.
 * Реализуйте {@code submit}. Сейчас там заглушка {@code UnsupportedOperationException("exercise")}.
 * Тест: {@code ./mvnw -pl kafka test -Dtest=KafkaTrainerTest}.
 */
public final class KeyOrderedProcessor {
    private final ConcurrentHashMap<String, ExecutorService> lanes = new ConcurrentHashMap<>();

    public void submit(String key, Runnable action) {
        if (Boolean.parseBoolean("true")) {
            throw new UnsupportedOperationException("exercise");
        }
        lanes.computeIfAbsent(key, ignored -> Executors.newSingleThreadExecutor(runnable -> {
            Thread thread = new Thread(runnable);
            thread.setDaemon(true);
            return thread;
        })).execute(action);
    }
}
