package dev.novera.trainer.pg.booking;

import dev.novera.trainer.pg.support.Gate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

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
