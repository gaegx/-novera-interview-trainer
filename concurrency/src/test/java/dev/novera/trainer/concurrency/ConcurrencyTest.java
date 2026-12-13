package dev.novera.trainer.concurrency;

import dev.novera.trainer.concurrency.support.Interleave;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;

class ConcurrencyTest {

    @Test
    void visitsAreNotLostWhenTasksPassTheSameCheckpoint() throws Exception {
        VisitAggregator aggregator = new VisitAggregator();
        int threads = 8;
        Interleave.arm(threads);
        try {
            ExecutorService executor = daemon(threads);
            List<Future<?>> futures = new ArrayList<>();
            for (int i = 0; i < threads; i++) {
                String user = "u" + i;
                futures.add(executor.submit(() -> aggregator.record(user)));
            }
            for (Future<?> future : futures) {
                future.get(5, TimeUnit.SECONDS);
            }
            executor.shutdownNow();
            assertThat(aggregator.count()).isEqualTo(threads);
            assertThat(aggregator.visits()).hasSize(threads).containsAll(users(threads));
        } finally {
            Interleave.disarm();
        }
    }

    @Test
    void loadingCacheCallsTheLoaderOncePerKey() throws Exception {
        LoadingCache<String, String> cache = new LoadingCache<>();
        AtomicInteger loads = new AtomicInteger();
        int threads = 8;
        Interleave.arm(threads);
        try {
            ExecutorService executor = daemon(threads);
            List<Future<String>> futures = new ArrayList<>();
            for (int i = 0; i < threads; i++) {
                futures.add(executor.submit(() -> cache.get("k", key -> {
                    loads.incrementAndGet();
                    return "v";
                })));
            }
            for (Future<String> future : futures) {
                assertThat(future.get(5, TimeUnit.SECONDS)).isEqualTo("v");
            }
            executor.shutdownNow();
            assertThat(loads).hasValue(1);
        } finally {
            Interleave.disarm();
        }
    }

    @Test
    void fanOutKeepsSuccessesWhenOneItemFailsAndAnotherTimesOut() {
        FanOutFetcher fetcher = new FanOutFetcher(id -> switch (id) {
            case "ok" -> "value";
            case "bad" -> throw new IllegalStateException("boom");
            case "slow" -> {
                try {
                    Thread.sleep(5_000);
                } catch (InterruptedException ex) {
                    Thread.currentThread().interrupt();
                    throw new IllegalStateException("interrupted");
                }
                yield "late";
            }
            default -> id;
        }, Executors.newVirtualThreadPerTaskExecutor());

        long started = System.nanoTime();
        List<FanOutFetcher.FetchOutcome> outcomes = fetcher.fetchAll(List.of("ok", "bad", "slow"), Duration.ofMillis(200));
        assertThat(Duration.ofNanos(System.nanoTime() - started)).isLessThan(Duration.ofSeconds(2));
        assertThat(outcomes).extracting(FanOutFetcher.FetchOutcome::id).containsExactly("ok", "bad", "slow");
        assertThat(outcomes.get(0).ok()).isTrue();
        assertThat(outcomes.get(0).value()).isEqualTo("value");
        assertThat(outcomes.get(1).ok()).isFalse();
        assertThat(outcomes.get(1).error()).contains("boom");
        assertThat(outcomes.get(2).ok()).isFalse();
    }

    @Test
    void oppositeTransfersFinishAndConserveMoney() throws Exception {
        TransferService service = new TransferService();
        TransferService.Account left = new TransferService.Account(1, 100);
        TransferService.Account right = new TransferService.Account(2, 80);
        ExecutorService executor = daemon(2);
        CountDownLatch start = new CountDownLatch(1);
        Future<?> first = executor.submit(() -> {
            start.await();
            service.transfer(left, right, 30);
            return null;
        });
        Future<?> second = executor.submit(() -> {
            start.await();
            service.transfer(right, left, 10);
            return null;
        });
        start.countDown();
        first.get(3, TimeUnit.SECONDS);
        second.get(3, TimeUnit.SECONDS);
        executor.shutdownNow();
        assertThat(left.balance() + right.balance()).isEqualTo(180);
        assertThat(left.balance()).isEqualTo(80);
        assertThat(right.balance()).isEqualTo(100);
    }

    @Test
    void pipelineBlocksWhenFullOrEmptyAndDeliversEveryItem() throws Exception {
        Pipeline<String> pipeline = new Pipeline<>(1);
        pipeline.put("a");
        ExecutorService executor = daemon(2);
        Future<?> blockedPut = executor.submit(() -> {
            pipeline.put("b");
            return null;
        });
        Thread.sleep(150);
        assertThat(blockedPut.isDone()).isFalse();
        assertThat(pipeline.take()).isEqualTo("a");
        blockedPut.get(1, TimeUnit.SECONDS);
        assertThat(pipeline.take()).isEqualTo("b");

        Future<String> blockedTake = executor.submit(pipeline::take);
        Thread.sleep(150);
        assertThat(blockedTake.isDone()).isFalse();
        pipeline.put("c");
        assertThat(blockedTake.get(1, TimeUnit.SECONDS)).isEqualTo("c");

        Pipeline<Integer> bulk = new Pipeline<>(8);
        Set<Integer> seen = ConcurrentHashMap.newKeySet();
        Future<?> producers = executor.submit(() -> {
            for (int i = 0; i < 100; i++) {
                bulk.put(i);
            }
            return null;
        });
        List<Future<?>> consumers = new ArrayList<>();
        for (int c = 0; c < 2; c++) {
            consumers.add(executor.submit(() -> {
                for (int i = 0; i < 50; i++) {
                    seen.add(bulk.take());
                }
                return null;
            }));
        }
        producers.get(5, TimeUnit.SECONDS);
        for (Future<?> consumer : consumers) {
            consumer.get(5, TimeUnit.SECONDS);
        }
        executor.shutdownNow();
        assertThat(seen).hasSize(100);
    }

    @Test
    void tasksRunOnVirtualThreads() {
        assertThat(new TaskRunner().run(32)).containsOnly(true);
    }

    private static ExecutorService daemon(int threads) {
        return Executors.newFixedThreadPool(threads, runnable -> {
            Thread thread = new Thread(runnable);
            thread.setDaemon(true);
            return thread;
        });
    }

    private static List<String> users(int n) {
        List<String> users = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            users.add("u" + i);
        }
        return users;
    }
}
