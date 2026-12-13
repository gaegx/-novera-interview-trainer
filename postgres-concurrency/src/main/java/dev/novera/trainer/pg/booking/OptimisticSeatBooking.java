package dev.novera.trainer.pg.booking;

import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.stereotype.Service;

@Service
public class OptimisticSeatBooking {
    private final OptimisticSeatTx tx;

    public OptimisticSeatBooking(OptimisticSeatTx tx) {
        this.tx = tx;
    }

    public boolean book(long seatId, String userId) {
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
