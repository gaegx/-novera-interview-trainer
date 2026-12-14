package dev.novera.trainer.codereview.transfer;

import dev.novera.trainer.codereview.CodeReviewApplication;
import dev.novera.trainer.codereview.support.Gate;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.PostgreSQLContainer;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(classes = CodeReviewApplication.class)
class TransferReviewTest {

    private static final String LOCAL = System.getenv("TRAINER_PG_URL");
    static final PostgreSQLContainer<?> POSTGRES = LOCAL == null ? new PostgreSQLContainer<>("postgres:16-alpine") : null;

    static {
        if (POSTGRES != null) {
            POSTGRES.start();
        }
    }

    @DynamicPropertySource
    static void datasource(DynamicPropertyRegistry registry) {
        if (LOCAL != null) {
            registry.add("spring.datasource.url", () -> LOCAL);
            registry.add("spring.datasource.username", () -> System.getenv().getOrDefault("TRAINER_PG_USER", "trainer"));
            registry.add("spring.datasource.password", () -> System.getenv().getOrDefault("TRAINER_PG_PASSWORD", "trainer"));
        } else {
            registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
            registry.add("spring.datasource.username", POSTGRES::getUsername);
            registry.add("spring.datasource.password", POSTGRES::getPassword);
        }
    }

    @Autowired TransferService transfers;
    @Autowired AccountRepository accounts;
    @Autowired TransferRepository rows;
    @Autowired JdbcTemplate jdbc;

    @BeforeEach
    void clean() {
        Gate.disarm();
        jdbc.execute("delete from review_idempotency");
        jdbc.execute("delete from review_transfer");
        jdbc.execute("delete from review_account");
    }

    @AfterEach
    void disarm() {
        Gate.disarm();
    }

    @Test
    void moneyKeepsScaleOfTwo() {
        Account from = accounts.save(new Account("Ann", "4111111111111111", new BigDecimal("0.30")));
        Account to = accounts.save(new Account("Bob", "5500000000000004", new BigDecimal("0.00")));
        transfers.transfer(from.getId(), to.getId(), new BigDecimal("0.20"), "money-1");
        assertThat(accounts.findById(from.getId()).orElseThrow().getBalance()).isEqualByComparingTo("0.10");
        assertThat(accounts.findById(to.getId()).orElseThrow().getBalance()).isEqualByComparingTo("0.20");
    }

    @Test
    void sameIdempotencyKeyDoesNotDebitTwice() {
        Account from = accounts.save(new Account("Ann", "4111111111111111", new BigDecimal("100.00")));
        Account to = accounts.save(new Account("Bob", "5500000000000004", new BigDecimal("0.00")));
        TransferReceipt first = transfers.transfer(from.getId(), to.getId(), new BigDecimal("15.00"), "key-1");
        TransferReceipt second = transfers.transfer(from.getId(), to.getId(), new BigDecimal("15.00"), "key-1");
        assertThat(first.replay()).isFalse();
        assertThat(second.replay()).isTrue();
        assertThat(second.id()).isEqualTo(first.id());
        assertThat(accounts.findById(from.getId()).orElseThrow().getBalance()).isEqualByComparingTo("85.00");
        assertThat(accounts.findById(to.getId()).orElseThrow().getBalance()).isEqualByComparingTo("15.00");
        assertThat(rows.count()).isEqualTo(1);
    }

    @Test
    void concurrentDebitsDoNotLoseAnUpdate() throws Exception {
        Account from = accounts.save(new Account("Ann", "4111111111111111", new BigDecimal("100.00")));
        Account left = accounts.save(new Account("Bob", "5500000000000004", new BigDecimal("0.00")));
        Account right = accounts.save(new Account("Cid", "4000000000000002", new BigDecimal("0.00")));
        Gate.arm(2);
        ExecutorService pool = Executors.newFixedThreadPool(2);
        try {
            List<Future<TransferReceipt>> futures = new ArrayList<>();
            futures.add(pool.submit(() -> transfers.transfer(from.getId(), left.getId(), new BigDecimal("40.00"), "c-1")));
            futures.add(pool.submit(() -> transfers.transfer(from.getId(), right.getId(), new BigDecimal("40.00"), "c-2")));
            assertThat(Gate.awaitArrival(3000)).isTrue();
            Gate.release();
            for (Future<TransferReceipt> future : futures) {
                assertThat(future.get(8, TimeUnit.SECONDS).replay()).isFalse();
            }
        } finally {
            pool.shutdownNow();
            Gate.disarm();
        }
        assertThat(accounts.findById(from.getId()).orElseThrow().getBalance()).isEqualByComparingTo("20.00");
        assertThat(accounts.findById(left.getId()).orElseThrow().getBalance()).isEqualByComparingTo("40.00");
        assertThat(accounts.findById(right.getId()).orElseThrow().getBalance()).isEqualByComparingTo("40.00");
    }
}
