package dev.novera.trainer.algorithms.design;

import java.util.ArrayList;
import java.util.List;

/**
 * Кольцевой буфер фиксированной ёмкости с перезаписью самого старого элемента.
 * <p>
 * {@code offer} всегда записывает значение. Если буфер полон, самый старый элемент выбрасывается.
 * {@code poll} снимает самый старый и возвращает {@code null}, если буфер пуст.
 * {@code null} класть нельзя. Буфер не потокобезопасен: это структура на массиве и двух индексах.
 * <p>
 * Пример, ёмкость 3: {@code offer 1,2,3,4} → содержимое от старого к новому {@code [2,3,4]}.
 * <p>
 * Ограничения: ёмкость от 1, до 10<sup>5</sup> операций.
 * <p>
 * Цель: массив и индексы по модулю, каждая операция O(1), память O(ёмкость).
 */
public final class RingBuffer<T> {
    private final Object[] data;
    private int head;
    private int size;

    public RingBuffer(int capacity) {
        this.data = new Object[Math.max(capacity, 1)];
        throw new UnsupportedOperationException("exercise");
    }

    public void offer(T value) {
        throw new UnsupportedOperationException("exercise");
    }

    @SuppressWarnings("unchecked")
    public T poll() {
        throw new UnsupportedOperationException("exercise");
    }

    public int size() {
        throw new UnsupportedOperationException("exercise");
    }

    @SuppressWarnings("unchecked")
    public List<T> toList() {
        throw new UnsupportedOperationException("exercise");
    }
}
