package dev.novera.trainer.jpa.service;

import dev.novera.trainer.jpa.model.PlacedOrder;
import dev.novera.trainer.jpa.repo.PlacedOrderRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Упражнение 01 «Self-invocation и откат».
 * place при отрицательной сумме не оставляет строку: транзакция должна идти через бин, не через this.
 * Реализуйте {@code place}. Сейчас там заглушка {@code UnsupportedOperationException("exercise")}.
 * Тест: {@code ./mvnw -pl spring-transactions-jpa test -Dtest=JpaBehaviorTest}.
 */
@Service
public class OrderPlacementService {
    private final PlacedOrderRepository orders;

    public OrderPlacementService(PlacedOrderRepository orders) {
        this.orders = orders;
    }

    @Transactional
    public void place(String sku, long amount) {
        if (Boolean.parseBoolean("true")) {
            throw new UnsupportedOperationException("exercise");
        }
        orders.save(new PlacedOrder(sku, amount));
        if (amount < 0) {
            throw new IllegalStateException("amount");
        }
    }
}
