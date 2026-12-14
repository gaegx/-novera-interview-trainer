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
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest(classes = CodeReviewApplication.class)
class DailyLimitTransferTest {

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

    @Autowired DailyLimitTransfer limits;
    @Autowired AccountRepository accounts;
    @Autowired JdbcTemplate jdbc;

    @BeforeEach
    void clean() {
        Gate.disarm();
        jdbc.execute("delete from daily_key");
        jdbc.execute("delete from daily_transfer");
        jdbc.execute("delete from review_account");
    }

    @AfterEach
    void disarm() {
        Gate.disarm();
    }

    @Test
    void replayDoesNotSpendTheLimitAgainAndExactLimitIsAllowed() {
        Account from = accounts.save(new Account("Ann", "4111111111111111", new BigDecimal("1000.00")));
        Account to = accounts.save(new Account("Bob", "5500000000000004", new BigDecimal("0.00")));
        BigDecimal limit = new BigDecimal("100.00");
        var first = limits.transfer(from.getId(), to.getId(), new BigDecimal("40.00"), "d-1", limit);
        var replay = limits.transfer(from.getId(), to.getId(), new BigDecimal("40.00"), "d-1", limit);
        limits.transfer(from.getId(), to.getId(), new BigDecimal("60.00"), "d-2", limit);
        assertThat(replay.replay()).isTrue();
        assertThat(replay.id()).isEqualTo(first.id());
        assertThat(accounts.findById(from.getId()).orElseThrow().getBalance()).isEqualByComparingTo("900.00");
        assertThatThrownBy(() -> limits.transfer(from.getId(), to.getId(), new BigDecimal("0.01"), "d-3", limit))
                .isInstanceOf(DailyLimitExceededException.class);
        assertThat(accounts.findById(from.getId()).orElseThrow().getBalance()).isEqualByComparingTo("900.00");
    }

    @Test
    void concurrentTransfersCannotExceedTheLimitTogether() throws Exception {
        Account from = accounts.save(new Account("Ann", "4111111111111111", new BigDecimal("1000.00")));
        Account left = accounts.save(new Account("Bob", "5500000000000004", new BigDecimal("0.00")));
        Account right = accounts.save(new Account("Cid", "4000000000000002", new BigDecimal("0.00")));
        BigDecimal limit = new BigDecimal("100.00");
        Gate.arm(2);
        ExecutorService pool = Executors.newFixedThreadPool(2);
        try {
            Future<Boolean> first = pool.submit(() -> attempt(from.getId(), left.getId(), "p-1", limit));
            Future<Boolean> second = pool.submit(() -> attempt(from.getId(), right.getId(), "p-2", limit));
            assertThat(Gate.awaitArrival(3000)).isTrue();
            Gate.release();
            boolean a = first.get(8, TimeUnit.SECONDS);
            boolean b = second.get(8, TimeUnit.SECONDS);
            assertThat(ListOf(a, b)).containsExactlyInAnyOrder(true, false);
        } finally {
            pool.shutdownNow();
            Gate.disarm();
        }
        assertThat(accounts.findById(from.getId()).orElseThrow().getBalance()).isEqualByComparingTo("940.00");
    }

    private boolean attempt(long fromId, long toId, String key, BigDecimal limit) {
        try {
            limits.transfer(fromId, toId, new BigDecimal("60.00"), key, limit);
            return true;
        } catch (DailyLimitExceededException ex) {
            return false;
        }
    }

    private static java.util.List<Boolean> ListOf(boolean a, boolean b) {
        return java.util.List.of(a, b);
    }
}
