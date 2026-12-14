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
        if (capacity < 1) {
            throw new IllegalArgumentException("capacity");
        }
        this.data = new Object[capacity];
    }

    public void offer(T value) {
        if (value == null) {
            throw new NullPointerException("value");
        }
        if (size == data.length) {
            head = (head + 1) % data.length;
            size--;
        }
        int tail = (head + size) % data.length;
        data[tail] = value;
        size++;
    }

    @SuppressWarnings("unchecked")
    public T poll() {
        if (size == 0) {
            return null;
        }
        T value = (T) data[head];
        data[head] = null;
        head = (head + 1) % data.length;
        size--;
        return value;
    }

    public int size() {
        return size;
    }

    @SuppressWarnings("unchecked")
    public List<T> toList() {
        List<T> values = new ArrayList<>(size);
        for (int offset = 0; offset < size; offset++) {
            values.add((T) data[(head + offset) % data.length]);
        }
        return values;
    }
}
