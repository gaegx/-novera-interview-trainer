package dev.novera.trainer.pg.booking;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface SeatRepository extends JpaRepository<Seat, Long> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select s from Seat s where s.id = :id")
    Seat lockById(@Param("id") long id);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("update Seat s set s.status = dev.novera.trainer.pg.booking.SeatStatus.BOOKED, s.holder = :holder where s.id = :id and s.status = dev.novera.trainer.pg.booking.SeatStatus.AVAILABLE")
    int claimAvailable(@Param("id") long id, @Param("holder") String holder);
}
