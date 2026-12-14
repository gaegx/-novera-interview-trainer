package dev.novera.trainer.codereview.support;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

/** Точка встречи потоков внутри перевода. В тесте гонки её не убирайте. */
public final class Gate {
    private static volatile CountDownLatch arrived;
    private static volatile CountDownLatch release;

    private Gate() {
    }

    public static void arm(int parties) {
        arrived = new CountDownLatch(parties);
        release = new CountDownLatch(1);
    }

    public static void disarm() {
        release();
        arrived = null;
        release = null;
    }

    public static boolean awaitArrival(long millis) throws InterruptedException {
        CountDownLatch latch = arrived;
        return latch != null && latch.await(millis, TimeUnit.MILLISECONDS);
    }

    public static void release() {
        CountDownLatch latch = release;
        if (latch != null) {
            latch.countDown();
        }
    }

    public static void pass() {
        CountDownLatch arrivals = arrived;
        CountDownLatch go = release;
        if (arrivals == null || go == null) {
            return;
        }
        arrivals.countDown();
        try {
            if (!go.await(8, TimeUnit.SECONDS)) {
                throw new IllegalStateException("gate release timed out");
            }
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(ex);
        }
    }
}
