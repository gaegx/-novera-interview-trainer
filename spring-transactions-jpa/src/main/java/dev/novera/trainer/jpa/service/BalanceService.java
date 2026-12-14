package dev.novera.trainer.jpa.service;

import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.stereotype.Service;

/**
 * Упражнение 06 «@Version и повтор».
 * deposit повторяет оба зачисления при оптимистической блокировке и не держит ретрай внутри одной транзакции.
 * Реализуйте {@code deposit}. Сейчас там заглушка {@code UnsupportedOperationException("exercise")}.
 * Тест: {@code ./mvnw -pl spring-transactions-jpa test -Dtest=JpaBehaviorTest}.
 */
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
