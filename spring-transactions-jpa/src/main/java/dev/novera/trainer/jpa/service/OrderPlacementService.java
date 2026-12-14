package dev.novera.trainer.jpa.service;

import dev.novera.trainer.jpa.model.PlacedOrder;
import dev.novera.trainer.jpa.repo.PlacedOrderRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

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
