package dev.novera.trainer.concurrency;

import dev.novera.trainer.concurrency.support.Interleave;

import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;

public final class LoadingCache<K, V> {
    private final ConcurrentHashMap<K, V> values = new ConcurrentHashMap<>();

    public V get(K key, Function<K, V> loader) {
        Interleave.pass();
        return values.computeIfAbsent(key, loader);
    }
}
