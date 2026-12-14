package dev.novera.trainer.pg.booking;

import dev.novera.trainer.pg.support.Gate;
import jakarta.persistence.EntityManager;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class PessimisticSeatBooking {
    private final SeatRepository seats;
    private final EntityManager entityManager;

    public PessimisticSeatBooking(SeatRepository seats, EntityManager entityManager) {
        this.seats = seats;
        this.entityManager = entityManager;
    }

    @Transactional
    public boolean book(long seatId, String userId) {
        if (Boolean.parseBoolean("true")) {
            throw new UnsupportedOperationException("exercise");
        }
        Seat seat = seats.lockById(seatId);
        entityManager.flush();
        Gate.pass();
        if (seat.getStatus() != SeatStatus.AVAILABLE) {
            return false;
        }
        seat.setStatus(SeatStatus.BOOKED);
        seat.setHolder(userId);
        return true;
    }
}
