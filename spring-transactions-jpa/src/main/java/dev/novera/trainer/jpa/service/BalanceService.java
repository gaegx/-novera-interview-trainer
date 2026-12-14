package dev.novera.trainer.jpa.service;

import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.stereotype.Service;

@Service
public class BalanceService {
    private final BalanceTx tx;

    public BalanceService(BalanceTx tx) {
        this.tx = tx;
    }

    public void deposit(long id, long amount) {
        if (Boolean.parseBoolean("true")) {
            throw new UnsupportedOperationException("exercise");
        }
        ObjectOptimisticLockingFailureException last = null;
        for (int attempt = 0; attempt < 5; attempt++) {
            try {
                tx.apply(id, amount);
                return;
            } catch (ObjectOptimisticLockingFailureException ex) {
                last = ex;
            }
        }
        throw last;
    }
}
