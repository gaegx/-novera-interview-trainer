package dev.novera.trainer.algorithms.design;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Потокобезопасный LRU-кэш ограниченной ёмкости.
 * <p>
 * {@code get} возвращает значение и делает ключ самым свежим. {@code put} добавляет или обновляет ключ
 * и тоже делает его самым свежим. Когда размер становится больше ёмкости, вытесняется самый давно
 * не использованный ключ. Промах {@code get} возвращает {@code null} и порядок не меняет.
 * Ёмкость меньше 1 — {@link IllegalArgumentException}.
 * <p>
 * Пример при ёмкости 2: {@code put(1), put(2), get(1), put(3)} — ключ {@code 2} вытеснен, остаются {@code 1} и {@code 3}.
 * <p>
 * Ограничения: до 10<sup>5</sup> операций, ключи и значения не {@code null}.
 * <p>
 * Цель: {@link LinkedHashMap} в режиме {@code accessOrder} и синхронизация каждой операции.
 * {@code get} и {@code put} — O(1) в среднем. Размер никогда не превышает ёмкость, в том числе при гонке.
 */
public final class LruCache<K, V> {
    private final int capacity;
    private final Map<K, V> entries;

    public LruCache(int capacity) {
        if (capacity < 1) {
            throw new IllegalArgumentException("capacity");
        }
        this.capacity = capacity;
        this.entries = Collections.synchronizedMap(new LinkedHashMap<>(16, 0.75f, true) {
            @Override
            protected boolean removeEldestEntry(Map.Entry<K, V> eldest) {
                return size() > LruCache.this.capacity;
            }
        });
    }

    public V get(K key) {
        return entries.get(key);
    }

    public void put(K key, V value) {
        entries.put(key, value);
    }

    public int size() {
        return entries.size();
    }

    public boolean contains(K key) {
        return entries.containsKey(key);
    }

    /** От самого старого ключа к самому свежему. */
    public List<K> eldestToNewest() {
        synchronized (entries) {
            return new ArrayList<>(entries.keySet());
        }
    }
}
