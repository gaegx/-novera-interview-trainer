package dev.novera.trainer.kafkatrainer;

import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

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
