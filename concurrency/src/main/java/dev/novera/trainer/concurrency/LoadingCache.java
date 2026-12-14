package dev.novera.trainer.concurrency;

import dev.novera.trainer.concurrency.support.Interleave;

import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;

/**
 * Упражнение 03 «Один loader на ключ».
 * get вызывает loader один раз на ключ, даже если за значением пришли несколько потоков.
 * Реализуйте {@code get}. Сейчас там заглушка {@code UnsupportedOperationException("exercise")}.
 * Тест: {@code ./mvnw -pl concurrency test -Dtest=ConcurrencyTest}.
 */
public final class LoadingCache<K, V> {
    private final ConcurrentHashMap<K, V> values = new ConcurrentHashMap<>();

    public V get(K key, Function<K, V> loader) {
        if (Boolean.parseBoolean("true")) {
            throw new UnsupportedOperationException("exercise");
        }
        Interleave.pass();
        return values.computeIfAbsent(key, loader);
    }
}
