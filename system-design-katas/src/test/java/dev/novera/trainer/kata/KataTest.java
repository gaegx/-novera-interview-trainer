package dev.novera.trainer.kata;

import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class KataTest {

    @Test
    void tokenBucketRefillsWithoutExceedingCapacity() {
        TokenBucket bucket = new TokenBucket(5, 0.5);
        Instant t0 = Instant.parse("2026-01-01T00:00:00Z");
        assertThat(bucket.tryAcquire(5, t0)).isTrue();
        assertThat(bucket.tryAcquire(1, t0)).isFalse();
        assertThat(bucket.tryAcquire(1, t0.plusSeconds(1))).isFalse();
        assertThat(bucket.tryAcquire(1, t0.plusSeconds(2))).isTrue();
        assertThat(bucket.tryAcquire(5, t0.plusSeconds(100))).isTrue();
        assertThat(bucket.tryAcquire(1, t0.plusSeconds(100))).isFalse();
        assertThatThrownBy(() -> bucket.tryAcquire(0, t0)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> bucket.tryAcquire(6, t0)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void ticketOfficeAllowsOneHolderPerSeatUnderContention() throws Exception {
        TicketOffice office = new TicketOffice(2);
        assertThat(office.book(1, "ada")).isTrue();
        assertThat(office.book(1, "ben")).isFalse();
        assertThat(office.holder(1)).contains("ada");
        assertThat(office.book(2, "ben")).isTrue();

        TicketOffice contested = new TicketOffice(1);
        ExecutorService executor = Executors.newFixedThreadPool(16, runnable -> {
            Thread thread = new Thread(runnable);
            thread.setDaemon(true);
            return thread;
        });
        List<Future<Boolean>> futures = new ArrayList<>();
        for (int i = 0; i < 16; i++) {
            String user = "u" + i;
            futures.add(executor.submit(() -> contested.book(1, user)));
        }
        int wins = 0;
        for (Future<Boolean> future : futures) {
            if (future.get()) {
                wins++;
            }
        }
        executor.shutdownNow();
        assertThat(wins).isEqualTo(1);
    }

    @Test
    void idempotencyStoreRunsTheActionOnceUntilTtl() throws Exception {
        IdempotencyStore store = new IdempotencyStore();
        AtomicInteger calls = new AtomicInteger();
        Instant now = Instant.parse("2026-02-01T00:00:00Z");
        assertThat(store.execute("k", Duration.ofSeconds(10), now, () -> {
            calls.incrementAndGet();
            return "r";
        })).isEqualTo("r");
        assertThat(store.execute("k", Duration.ofSeconds(10), now.plusSeconds(3), () -> {
            calls.incrementAndGet();
            return "other";
        })).isEqualTo("r");
        assertThat(calls).hasValue(1);
        assertThat(store.execute("k", Duration.ofSeconds(10), now.plusSeconds(11), () -> {
            calls.incrementAndGet();
            return "fresh";
        })).isEqualTo("fresh");

        AtomicInteger concurrent = new AtomicInteger();
        ExecutorService executor = Executors.newFixedThreadPool(8, runnable -> {
            Thread thread = new Thread(runnable);
            thread.setDaemon(true);
            return thread;
        });
        List<Future<String>> futures = new ArrayList<>();
        for (int i = 0; i < 8; i++) {
            futures.add(executor.submit(() -> store.execute("race", Duration.ofMinutes(1), now, () -> {
                concurrent.incrementAndGet();
                return "once";
            })));
        }
        for (Future<String> future : futures) {
            assertThat(future.get()).isEqualTo("once");
        }
        executor.shutdownNow();
        assertThat(concurrent).hasValue(1);
    }
}
