package dev.novera.trainer.pg.booking;

import dev.novera.trainer.pg.support.Gate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Упражнение 01 «Три фикса брони места».
 * book занимает место одним условным UPDATE, победитель один.
 * Реализуйте {@code book}. Сейчас там заглушка {@code UnsupportedOperationException("exercise")}.
 * Тест: {@code ./mvnw -pl postgres-concurrency test -Dtest=PostgresConcurrencyTest}.
 */
@Service
public class AtomicSeatBooking {
    private final SeatRepository seats;

    public AtomicSeatBooking(SeatRepository seats) {
        this.seats = seats;
    }

    @Transactional
    public boolean book(long seatId, String userId) {
        if (Boolean.parseBoolean("true")) {
            throw new UnsupportedOperationException("exercise");
        }
        Gate.pass();
        return seats.claimAvailable(seatId, userId) == 1;
    }
}
