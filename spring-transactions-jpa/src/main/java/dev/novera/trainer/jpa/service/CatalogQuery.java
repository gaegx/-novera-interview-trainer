package dev.novera.trainer.jpa.service;

import dev.novera.trainer.jpa.model.CustomerOrder;
import dev.novera.trainer.jpa.model.OrderItem;
import dev.novera.trainer.jpa.repo.CustomerOrderRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Упражнение 04 «Счётчик запросов».
 * itemNamesByOrder загружает позиции заказа без N+1.
 * Реализуйте {@code itemNamesByOrder}. Сейчас там заглушка {@code UnsupportedOperationException("exercise")}.
 * Тест: {@code ./mvnw -pl spring-transactions-jpa test -Dtest=JpaBehaviorTest}.
 */
@Service
public class CatalogQuery {
    private final CustomerOrderRepository orders;

    public CatalogQuery(CustomerOrderRepository orders) {
        this.orders = orders;
    }

    @Transactional(readOnly = true)
    public Map<Long, List<String>> itemNamesByOrder() {
        if (Boolean.parseBoolean("true")) {
            throw new UnsupportedOperationException("exercise");
        }
        Map<Long, List<String>> names = new LinkedHashMap<>();
        for (CustomerOrder order : orders.findAllWithItems()) {
            names.put(order.getId(), order.getItems().stream().map(OrderItem::getName).distinct().toList());
        }
        return names;
    }
}
