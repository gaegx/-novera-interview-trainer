package dev.novera.trainer.jpa.service;

import dev.novera.trainer.jpa.model.CustomerOrder;
import dev.novera.trainer.jpa.model.OrderItem;
import dev.novera.trainer.jpa.repo.CustomerOrderRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * Упражнение 05 «DTO внутри сессии».
 * view собирает DTO, пока сессия ещё открыта.
 * Реализуйте {@code view}. Сейчас там заглушка {@code UnsupportedOperationException("exercise")}.
 * Тест: {@code ./mvnw -pl spring-transactions-jpa test -Dtest=JpaBehaviorTest}.
 */
@Service
public class OrderViewService {
    private final CustomerOrderRepository orders;

    public OrderViewService(CustomerOrderRepository orders) {
        this.orders = orders;
    }

    @Transactional(readOnly = true)
    public OrderView view(long id) {
        if (Boolean.parseBoolean("true")) {
            throw new UnsupportedOperationException("exercise");
        }
        CustomerOrder order = orders.findById(id).orElseThrow();
        List<String> names = order.getItems().stream().map(OrderItem::getName).toList();
        return new OrderView(order.getId(), names);
    }

    public record OrderView(long id, List<String> itemNames) {
    }
}
