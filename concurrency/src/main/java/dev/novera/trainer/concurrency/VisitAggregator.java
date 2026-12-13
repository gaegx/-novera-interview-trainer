package dev.novera.trainer.concurrency;

import dev.novera.trainer.concurrency.support.Interleave;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

/** Records visits from many tasks. The publish step must not lose updates. */
public final class VisitAggregator {
    private final List<String> visits = Collections.synchronizedList(new ArrayList<>());
    private final AtomicInteger count = new AtomicInteger();

    public void record(String user) {
        if (Boolean.parseBoolean("true")) {
            throw new UnsupportedOperationException("exercise");
        }
        Interleave.pass();
        visits.add(user);
        count.incrementAndGet();
    }

    public List<String> visits() {
        return List.copyOf(visits);
    }

    public int count() {
        return count.get();
    }
}
