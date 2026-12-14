package dev.novera.trainer.algorithms.design;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class LruCacheTest {

    @Test
    void evictsLeastRecentlyUsedAndUpdatesOnGet() {
        LruCache<Integer, String> cache = new LruCache<>(2);
        cache.put(1, "a");
        cache.put(2, "b");
        assertThat(cache.get(1)).isEqualTo("a");
        cache.put(3, "c");
        assertThat(cache.contains(2)).isFalse();
        assertThat(cache.contains(1)).isTrue();
        assertThat(cache.contains(3)).isTrue();
        assertThat(cache.eldestToNewest()).containsExactly(1, 3);
        assertThat(cache.get(9)).isNull();
    }

    @Test
    void putExistingRefreshesOrderAndCapacityOne() {
        LruCache<Integer, String> cache = new LruCache<>(2);
        cache.put(1, "a");
        cache.put(2, "b");
        cache.put(1, "aa");
        cache.put(3, "c");
        assertThat(cache.contains(2)).isFalse();
        assertThat(cache.eldestToNewest()).containsExactly(1, 3);
        assertThat(cache.get(1)).isEqualTo("aa");
        assertThat(cache.eldestToNewest()).containsExactly(3, 1);

        LruCache<Integer, String> tiny = new LruCache<>(1);
        tiny.put(1, "a");
        tiny.put(2, "b");
        assertThat(tiny.size()).isEqualTo(1);
        assertThat(tiny.contains(1)).isFalse();
        assertThatThrownBy(() -> new LruCache<Integer, String>(0)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void concurrentPutsNeverExceedCapacity() throws Exception {
        LruCache<Integer, Integer> cache = new LruCache<>(50);
        ExecutorService pool = Executors.newFixedThreadPool(8);
        try {
            List<Future<?>> tasks = new ArrayList<>();
            for (int thread = 0; thread < 8; thread++) {
                int base = thread * 1000;
                tasks.add(pool.submit(() -> {
                    for (int i = 0; i < 1000; i++) {
                        cache.put(base + i, i);
                        cache.get(base + (i / 2));
                    }
                }));
            }
            for (Future<?> task : tasks) {
                task.get(10, TimeUnit.SECONDS);
            }
        } finally {
            pool.shutdownNow();
        }
        assertThat(cache.size()).isLessThanOrEqualTo(50);
        assertThat(cache.size()).isPositive();
    }
}

class RingBufferTest {

    @Test
    void overwritesOldestAndPollsInOrder() {
        RingBuffer<Integer> buffer = new RingBuffer<>(3);
        buffer.offer(1);
        buffer.offer(2);
        buffer.offer(3);
        buffer.offer(4);
        assertThat(buffer.toList()).containsExactly(2, 3, 4);
        assertThat(buffer.poll()).isEqualTo(2);
        buffer.offer(5);
        assertThat(buffer.toList()).containsExactly(3, 4, 5);
        assertThat(buffer.size()).isEqualTo(3);
    }

    @Test
    void emptyPollCapacityOneAndNullRejected() {
        RingBuffer<String> buffer = new RingBuffer<>(1);
        assertThat(buffer.poll()).isNull();
        buffer.offer("a");
        buffer.offer("b");
        assertThat(buffer.poll()).isEqualTo("b");
        assertThat(buffer.poll()).isNull();
        assertThat(buffer.toList()).isEmpty();
        assertThatThrownBy(() -> buffer.offer(null)).isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> new RingBuffer<Integer>(0)).isInstanceOf(IllegalArgumentException.class);
    }
}

class BoundedBlockingQueueTest {

    @Test
    void fifoAndBlocksWhenFullOrEmpty() throws Exception {
        BoundedBlockingQueue<Integer> queue = new BoundedBlockingQueue<>(1);
        queue.put(1);
        Thread producer = new Thread(() -> {
            try {
                queue.put(2);
            } catch (InterruptedException ex) {
                Thread.currentThread().interrupt();
            }
        });
        producer.start();
        Thread.sleep(80);
        assertThat(producer.isAlive()).isTrue();
        assertThat(queue.take()).isEqualTo(1);
        producer.join(1000);
        assertThat(producer.isAlive()).isFalse();
        assertThat(queue.take()).isEqualTo(2);
        assertThat(queue.size()).isZero();
    }

    @Test
    void takeWaitsUntilPutAndInterruptUnblocks() throws Exception {
        BoundedBlockingQueue<Integer> queue = new BoundedBlockingQueue<>(2);
        Thread consumer = new Thread(() -> {
            try {
                queue.take();
            } catch (InterruptedException ex) {
                Thread.currentThread().interrupt();
            }
        });
        consumer.start();
        Thread.sleep(50);
        assertThat(consumer.isAlive()).isTrue();
        consumer.interrupt();
        consumer.join(1000);
        assertThat(consumer.isAlive()).isFalse();

        queue.put(1);
        queue.put(2);
        assertThat(queue.take()).isEqualTo(1);
        assertThat(queue.take()).isEqualTo(2);
        assertThatThrownBy(() -> queue.put(null)).isInstanceOf(NullPointerException.class);
    }

    @Test
    void manyProducersAndConsumersDeliverEachItemOnce() throws Exception {
        BoundedBlockingQueue<Integer> queue = new BoundedBlockingQueue<>(2);
        int producers = 4;
        int each = 50;
        ExecutorService pool = Executors.newFixedThreadPool(producers * 2);
        List<Integer> received = new java.util.concurrent.CopyOnWriteArrayList<>();
        CountDownLatch done = new CountDownLatch(producers * each);
        try {
            for (int id = 0; id < producers; id++) {
                int base = id * each;
                pool.submit(() -> {
                    for (int i = 0; i < each; i++) {
                        try {
                            queue.put(base + i);
                        } catch (InterruptedException ex) {
                            Thread.currentThread().interrupt();
                            return;
                        }
                    }
                });
            }
            for (int id = 0; id < producers; id++) {
                pool.submit(() -> {
                    for (int i = 0; i < each; i++) {
                        try {
                            received.add(queue.take());
                            done.countDown();
                        } catch (InterruptedException ex) {
                            Thread.currentThread().interrupt();
                            return;
                        }
                    }
                });
            }
            assertThat(done.await(10, TimeUnit.SECONDS)).isTrue();
        } finally {
            pool.shutdownNow();
        }
        assertThat(received).hasSize(producers * each);
        assertThat(received).doesNotHaveDuplicates();
    }
}
