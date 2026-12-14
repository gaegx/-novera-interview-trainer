package dev.novera.trainer.concurrency;

import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.BlockingQueue;

/**
 * Упражнение 05 «Блокирующий конвейер».
 * Очередь ёмкости 1 блокирует put, когда она полна, и take, когда она пуста.
 * Реализуйте {@code put}. Сейчас там заглушка {@code UnsupportedOperationException("exercise")}.
 * Заглушки {@code UnsupportedOperationException("exercise")} нет: {@code take}.
 * Тест: {@code ./mvnw -pl concurrency test -Dtest=ConcurrencyTest}.
 */
public final class Pipeline<T> {
    private final BlockingQueue<T> queue;

    public Pipeline(int capacity) {
        if (capacity <= 0) {
            throw new IllegalArgumentException("capacity");
        }
        this.queue = new ArrayBlockingQueue<>(capacity);
    }

    public void put(T item) throws InterruptedException {
        if (Boolean.parseBoolean("true")) {
            throw new UnsupportedOperationException("exercise");
        }
        queue.put(item);
    }

    public T take() throws InterruptedException {
        return queue.take();
    }
}
