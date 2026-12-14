package dev.novera.trainer.ms.saga;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class SagaContext {
    private final Map<String, String> state = new LinkedHashMap<>();
    private final List<String> log = new ArrayList<>();

    public void put(String key, String value) {
        state.put(key, value);
        log.add(key + "=" + value);
    }

    public String get(String key) {
        return state.get(key);
    }

    public List<String> log() {
        return List.copyOf(log);
    }
}
