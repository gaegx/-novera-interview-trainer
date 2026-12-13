package dev.novera.trainer.jpa.repo;

import dev.novera.trainer.jpa.model.AuditEvent;
import dev.novera.trainer.jpa.model.BankAccount;
import dev.novera.trainer.jpa.model.CustomerOrder;
import dev.novera.trainer.jpa.model.LedgerAccount;
import dev.novera.trainer.jpa.model.Payment;
import dev.novera.trainer.jpa.model.PlacedOrder;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PlacedOrderRepository extends JpaRepository<PlacedOrder, Long> {
    long countBySku(String sku);
}

