package dev.novera.trainer.concurrency;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

/**
 * Упражнение 06 «Виртуальные потоки».
 * run выполняет задачи на виртуальных потоках.
 * Реализуйте {@code run}. Сейчас там заглушка {@code UnsupportedOperationException("exercise")}.
 * Тест: {@code ./mvnw -pl concurrency test -Dtest=ConcurrencyTest}.
 */
public final class TaskRunner {
    public List<Boolean> run(int tasks) {
        if (Boolean.parseBoolean("true")) {
            throw new UnsupportedOperationException("exercise");
        }
        try (ExecutorService executor = Executors.newVirtualThreadPerTaskExecutor()) {
            List<Future<Boolean>> futures = new ArrayList<>();
            for (int i = 0; i < tasks; i++) {
                futures.add(executor.submit(() -> Thread.currentThread().isVirtual()));
            }
            List<Boolean> flags = new ArrayList<>();
            for (Future<Boolean> future : futures) {
                flags.add(future.get());
            }
            return flags;
        } catch (Exception ex) {
            throw new IllegalStateException(ex);
        }
    }
}
