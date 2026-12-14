package dev.novera.trainer.jpa;

import dev.novera.trainer.jpa.model.BankAccount;
import dev.novera.trainer.jpa.model.CustomerOrder;
import dev.novera.trainer.jpa.model.LedgerAccount;
import dev.novera.trainer.jpa.repo.AuditEventRepository;
import dev.novera.trainer.jpa.repo.BankAccountRepository;
import dev.novera.trainer.jpa.repo.CustomerOrderRepository;
import dev.novera.trainer.jpa.repo.LedgerAccountRepository;
import dev.novera.trainer.jpa.repo.PaymentRepository;
import dev.novera.trainer.jpa.repo.PlacedOrderRepository;
import dev.novera.trainer.jpa.service.BalanceService;
import dev.novera.trainer.jpa.service.CatalogQuery;
import dev.novera.trainer.jpa.service.InsufficientFundsException;
import dev.novera.trainer.jpa.service.OrderPlacementService;
import dev.novera.trainer.jpa.service.OrderViewService;
import dev.novera.trainer.jpa.service.PaymentService;
import dev.novera.trainer.jpa.service.TransferService;
import dev.novera.trainer.jpa.support.Interleave;
import jakarta.persistence.EntityManagerFactory;
import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.PostgreSQLContainer;

import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
class JpaBehaviorTest {

    static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:16-alpine");

    static {
        POSTGRES.start();
    }

    @DynamicPropertySource
    static void datasource(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        registry.add("spring.datasource.username", POSTGRES::getUsername);
        registry.add("spring.datasource.password", POSTGRES::getPassword);
    }

    @Autowired OrderPlacementService placement;
    @Autowired PlacedOrderRepository placedOrders;
    @Autowired TransferService transfers;
    @Autowired LedgerAccountRepository ledgers;
    @Autowired PaymentService payments;
    @Autowired PaymentRepository paymentRepository;
    @Autowired AuditEventRepository audits;
    @Autowired CatalogQuery catalog;
    @Autowired CustomerOrderRepository customerOrders;
    @Autowired OrderViewService views;
    @Autowired BalanceService balances;
    @Autowired BankAccountRepository bankAccounts;
    @Autowired EntityManagerFactory entityManagerFactory;

    @BeforeEach
    void clean() {
        customerOrders.deleteAll();
        placedOrders.deleteAll();
        ledgers.deleteAll();
        paymentRepository.deleteAll();
        audits.deleteAll();
        bankAccounts.deleteAll();
        Interleave.disarm();
    }

    @Test
    void negativePlaceRollsBackBecauseTheTransactionIsOnTheProxy() {
        assertThatThrownBy(() -> placement.place("bad", -5)).isInstanceOf(IllegalStateException.class);
        assertThat(placedOrders.countBySku("bad")).isZero();
        placement.place("ok", 10);
        assertThat(placedOrders.countBySku("ok")).isEqualTo(1);
    }

    @Test
    void checkedExceptionRollsBack() throws Exception {
        LedgerAccount account = ledgers.save(new LedgerAccount(100));
        assertThatThrownBy(() -> transfers.withdraw(account.getId(), 150)).isInstanceOf(InsufficientFundsException.class);
        assertThat(ledgers.findById(account.getId()).orElseThrow().getBalance()).isEqualTo(100);
        transfers.withdraw(account.getId(), 40);
        assertThat(ledgers.findById(account.getId()).orElseThrow().getBalance()).isEqualTo(60);
    }

    @Test
    void requiresNewKeepsTheAuditWhenThePaymentRollsBack() {
        assertThatThrownBy(() -> payments.pay("ref-1", 20)).isInstanceOf(IllegalStateException.class);
        assertThat(paymentRepository.countByRef("ref-1")).isZero();
        assertThat(audits.countByRef("ref-1")).isEqualTo(1);
    }

    @Test
    void catalogLoadsItemsWithoutAnNPlusOne() {
        for (int i = 0; i < 3; i++) {
            CustomerOrder order = new CustomerOrder("c" + i);
            order.addItem("a" + i);
            order.addItem("b" + i);
            customerOrders.save(order);
        }
        Statistics statistics = entityManagerFactory.unwrap(SessionFactory.class).getStatistics();
        statistics.setStatisticsEnabled(true);
        statistics.clear();
        var names = catalog.itemNamesByOrder();
        assertThat(names).hasSize(3);
        assertThat(names.values()).allSatisfy(items -> assertThat(items).hasSize(2));
        assertThat(statistics.getPrepareStatementCount()).isLessThanOrEqualTo(2);
    }

    @Test
    void viewMapsItemsInsideTheTransaction() {
        CustomerOrder order = new CustomerOrder("v");
        order.addItem("alpha");
        order.addItem("beta");
        long id = customerOrders.save(order).getId();
        OrderViewService.OrderView view = views.view(id);
        assertThat(view.itemNames()).containsExactly("alpha", "beta");
    }

    @Test
    void optimisticRetryAppliesBothDeposits() throws Exception {
        long id = bankAccounts.save(new BankAccount(100)).getId();
        Interleave.arm(2);
        ExecutorService executor = Executors.newFixedThreadPool(2, runnable -> {
            Thread thread = new Thread(runnable);
            thread.setDaemon(true);
            return thread;
        });
        try {
            Future<?> first = executor.submit(() -> balances.deposit(id, 10));
            Future<?> second = executor.submit(() -> balances.deposit(id, 15));
            first.get(10, TimeUnit.SECONDS);
            second.get(10, TimeUnit.SECONDS);
        } finally {
            executor.shutdownNow();
            Interleave.disarm();
        }
        assertThat(bankAccounts.findById(id).orElseThrow().getBalance()).isEqualTo(125);
    }
}
