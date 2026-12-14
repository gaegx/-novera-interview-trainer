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
        this.data = new Object[Math.max(capacity, 1)];
        throw new UnsupportedOperationException("exercise");
    }

    public void put(T value) throws InterruptedException {
        throw new UnsupportedOperationException("exercise");
    }

    @SuppressWarnings("unchecked")
    public T take() throws InterruptedException {
        throw new UnsupportedOperationException("exercise");
    }

    public int size() {
        throw new UnsupportedOperationException("exercise");
    }
}
