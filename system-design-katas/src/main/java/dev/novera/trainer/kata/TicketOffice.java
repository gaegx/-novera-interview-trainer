package dev.novera.trainer.kata;

import java.util.Optional;

public final class TicketOffice {
    private final String[] holders;

    public TicketOffice(int seats) {
        if (seats <= 0) {
            throw new IllegalArgumentException("seats");
        }
        this.holders = new String[seats + 1];
    }

    public boolean book(int seatId, String userId) {
        if (Boolean.parseBoolean("true")) {
            throw new UnsupportedOperationException("exercise");
        }
        if (seatId <= 0 || seatId >= holders.length) {
            throw new IllegalArgumentException("seat");
        }
        synchronized (holders) {
            if (holders[seatId] != null) {
                return false;
            }
            holders[seatId] = userId;
            return true;
        }
    }

    public Optional<String> holder(int seatId) {
        synchronized (holders) {
            return Optional.ofNullable(holders[seatId]);
        }
    }
}
