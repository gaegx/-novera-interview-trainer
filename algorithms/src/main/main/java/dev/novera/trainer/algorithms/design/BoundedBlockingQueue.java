package dev.novera.trainer.algorithms.design;

/**
 * Ограниченная блокирующая очередь на {@code wait}/{@code notify} (или {@code notifyAll}).
 * <p>
 * {@code put} ждёт, пока есть место. {@code take} ждёт, пока есть элемент. Порядок FIFO.
 * Проверку «полно / пусто» делайте в цикле {@code while}: после {@code wait} условие нужно перечитать.
 * {@code null} класть нельзя. {@link InterruptedException} пробрасывайте наружу и не глотайте.
 * <p>
 * Ограничения: ёмкость от 1.
 * <p>
 * Цель: один монитор, кольцевой массив, время ожидания не входит в сложность операции,
 * сама постановка и снятие — O(1).
 */
public final class BoundedBlockingQueue<T> {
    private final Object[] data;
    private final Object monitor = new Object();
    private int head;
    private int size;

    public BoundedBlockingQueue(int capacity) {
        if (capacity < 1) {
            throw new IllegalArgumentException("capacity");
        }
        this.data = new Object[capacity];
    }

    public void put(T value) throws InterruptedException {
        if (value == null) {
            throw new NullPointerException("value");
        }
        synchronized (monitor) {
            while (size == data.length) {
                monitor.wait();
            }
            data[(head + size) % data.length] = value;
            size++;
            monitor.notifyAll();
        }
    }

    @SuppressWarnings("unchecked")
    public T take() throws InterruptedException {
        synchronized (monitor) {
            while (size == 0) {
                monitor.wait();
            }
            T value = (T) data[head];
            data[head] = null;
            head = (head + 1) % data.length;
            size--;
            monitor.notifyAll();
            return value;
        }
    }

    public int size() {
        synchronized (monitor) {
            return size;
        }
    }
}
