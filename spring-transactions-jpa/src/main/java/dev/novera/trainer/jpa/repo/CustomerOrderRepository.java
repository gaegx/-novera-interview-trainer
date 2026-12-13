package dev.novera.trainer.jpa.repo;

import dev.novera.trainer.jpa.model.AuditEvent;
import dev.novera.trainer.jpa.model.BankAccount;
import dev.novera.trainer.jpa.model.CustomerOrder;
import dev.novera.trainer.jpa.model.LedgerAccount;
import dev.novera.trainer.jpa.model.Payment;
import dev.novera.trainer.jpa.model.PlacedOrder;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;

public interface CustomerOrderRepository extends JpaRepository<CustomerOrder, Long> {
    @Query("select distinct o from CustomerOrder o left join fetch o.items")
    List<CustomerOrder> findAllWithItems();
}

