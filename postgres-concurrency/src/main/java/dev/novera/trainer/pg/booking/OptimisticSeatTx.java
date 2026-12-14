package dev.novera.trainer.pg.booking;

import dev.novera.trainer.pg.support.Gate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class OptimisticSeatTx {
    private final SeatRepository seats;

    public OptimisticSeatTx(SeatRepository seats) {
        this.seats = seats;
    }

    @Transactional
    public boolean tryBook(long seatId, String userId) {
        Seat seat = seats.findById(seatId).orElseThrow();
        Gate.pass();
        if (seat.getStatus() != SeatStatus.AVAILABLE) {
            return false;
        }
        seat.setStatus(SeatStatus.BOOKED);
        seat.setHolder(userId);
        seats.saveAndFlush(seat);
        return true;
    }
}
