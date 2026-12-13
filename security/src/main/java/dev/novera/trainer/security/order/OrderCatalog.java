package dev.novera.trainer.security.order;

import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.Optional;

@Component
public class OrderCatalog {
    private final Map<Long, Long> ownerByOrder = Map.of(10L, 1L, 11L, 2L);

    public Optional<Long> ownerOf(long orderId) {
        return Optional.ofNullable(ownerByOrder.get(orderId));
    }

    public Optional<OrderView> find(long orderId) {
        return ownerOf(orderId).map(owner -> new OrderView(orderId, owner, "NEW"));
    }

    public record OrderView(long id, long ownerId, String status) {
    }
}
