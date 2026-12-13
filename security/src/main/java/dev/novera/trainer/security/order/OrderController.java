package dev.novera.trainer.security.order;

import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.util.Map;

@RestController
public class OrderController {
    private final OrderCatalog catalog;

    public OrderController(OrderCatalog catalog) {
        this.catalog = catalog;
    }

    @GetMapping("/api/orders/{id}")
    @AuthorizeOrder
    public OrderCatalog.OrderView get(@PathVariable long id) {
        return catalog.find(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
    }

    @GetMapping("/api/admin/reports")
    @PreAuthorize("hasRole('ADMIN')")
    public Map<String, String> report() {
        return Map.of("status", "ok");
    }
}
