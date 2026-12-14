package dev.novera.trainer.concurrency;

import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.BlockingQueue;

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
