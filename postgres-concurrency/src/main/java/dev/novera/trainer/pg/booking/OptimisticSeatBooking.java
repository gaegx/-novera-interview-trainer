package dev.novera.trainer.pg.booking;

import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.stereotype.Service;

/**
 * Упражнение 01 «Три фикса брони места».
 * book занимает место оптимистической версией, без row lock, победитель один.
 * Реализуйте {@code book}. Сейчас там заглушка {@code UnsupportedOperationException("exercise")}.
 * Тест: {@code ./mvnw -pl postgres-concurrency test -Dtest=PostgresConcurrencyTest}.
 */
@Service
public class OptimisticSeatBooking {
    private final OptimisticSeatTx tx;

    public OptimisticSeatBooking(OptimisticSeatTx tx) {
        this.tx = tx;
    }

    public boolean book(long seatId, String userId) {
        if (Boolean.parseBoolean("true")) {
            throw new UnsupportedOperationException("exercise");
        }
        for (int attempt = 0; attempt < 5; attempt++) {
            try {
                return tx.tryBook(seatId, userId);
            } catch (ObjectOptimisticLockingFailureException ex) {
                // loser retries and observes BOOKED
            }
        }
        return false;
    }
}
