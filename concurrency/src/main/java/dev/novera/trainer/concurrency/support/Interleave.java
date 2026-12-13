package dev.novera.trainer.concurrency.support;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Test hook. {@code pass()} waits until {@code arm(n)} parties have arrived, then lets them all
 * continue. Further calls return immediately. When disarmed, {@code pass()} is a no-op.
 * Keep the call at the point the exercise README names.
 */
public final class Interleave {
    private static volatile CountDownLatch open;
    private static final AtomicInteger arrivals = new AtomicInteger();
    private static volatile int parties;

    private Interleave() {
    }

    public static void arm(int parties) {
        Interleave.parties = parties;
        arrivals.set(0);
        open = new CountDownLatch(1);
    }

    public static void disarm() {
        open = null;
        arrivals.set(0);
        parties = 0;
    }

    public static void pass() {
        CountDownLatch latch = open;
        int expected = parties;
        if (latch == null || expected <= 0) {
            return;
        }
        int seen = arrivals.incrementAndGet();
        if (seen == expected) {
            latch.countDown();
            return;
        }
        if (seen > expected) {
            return;
        }
        try {
            if (!latch.await(5, TimeUnit.SECONDS)) {
                throw new IllegalStateException("interleave timed out");
            }
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(ex);
        }
    }
}
