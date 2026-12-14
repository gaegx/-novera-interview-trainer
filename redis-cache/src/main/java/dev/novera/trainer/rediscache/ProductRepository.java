package dev.novera.trainer.rediscache;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

public class ProductRepository {
    private final Map<Long, Product> rows = new ConcurrentHashMap<>();
    private final AtomicInteger loads = new AtomicInteger();

    public ProductRepository() {
        rows.put(1L, new Product(1, "seat", 100));
    }

    public Product load(long id) {
        loads.incrementAndGet();
        try {
            Thread.sleep(150);
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
        }
        return rows.get(id);
    }

    public void save(Product product) {
        rows.put(product.id(), product);
    }

    public int loads() {
        return loads.get();
    }

    public void resetLoads() {
        loads.set(0);
    }
}
