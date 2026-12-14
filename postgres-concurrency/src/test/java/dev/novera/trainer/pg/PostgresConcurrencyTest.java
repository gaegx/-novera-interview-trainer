package dev.novera.trainer.pg;

import dev.novera.trainer.pg.booking.AtomicSeatBooking;
import dev.novera.trainer.pg.booking.OptimisticSeatBooking;
import dev.novera.trainer.pg.booking.PessimisticSeatBooking;
import dev.novera.trainer.pg.booking.Seat;
import dev.novera.trainer.pg.booking.SeatRepository;
import dev.novera.trainer.pg.booking.SeatStatus;
import dev.novera.trainer.pg.jobs.JobQueue;
import dev.novera.trainer.pg.sql.SqlLab;
import dev.novera.trainer.pg.support.Gate;
import dev.novera.trainer.pg.support.SqlCapture;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.PostgreSQLContainer;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(classes = PgApplication.class)
class PostgresConcurrencyTest {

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

    @Autowired SeatRepository seats;
    @Autowired PessimisticSeatBooking pessimistic;
    @Autowired OptimisticSeatBooking optimistic;
    @Autowired AtomicSeatBooking atomic;
    @Autowired JobQueue jobs;
    @Autowired SqlLab sql;
    @Autowired JdbcTemplate jdbc;

    @BeforeEach
    void clean() {
        seats.deleteAll();
        jdbc.execute("drop table if exists job");
        jdbc.execute("drop table if exists employee");
        jdbc.execute("drop table if exists category");
        jdbc.execute("drop table if exists app_event");
        jobs.migrate();
        sql.migrate();
        Gate.disarm();
        SqlCapture.SQL.clear();
    }

    @Test
    void pessimisticLockIsHeldUntilTheGateOpensAndOnlyOneWinner() throws Exception {
        long id = seats.save(new Seat("e")).getId();
        Gate.arm(1);
        ExecutorService executor = daemon(1);
        try {
            Future<Boolean> booking = executor.submit(() -> pessimistic.book(id, "ada"));
            assertThat(Gate.awaitArrival(3000)).isTrue();
            assertThat(nowait(id)).isFalse();
            Gate.release();
            assertThat(booking.get(5, TimeUnit.SECONDS)).isTrue();
        } finally {
            executor.shutdownNow();
            Gate.disarm();
        }
        assertThat(seats.findById(id).orElseThrow().getStatus()).isEqualTo(SeatStatus.BOOKED);
        assertThat(pessimistic.book(id, "ben")).isFalse();

        long other = seats.save(new Seat("e2")).getId();
        ExecutorService pool = daemon(8);
        try {
            List<Future<Boolean>> futures = new ArrayList<>();
            for (int i = 0; i < 8; i++) {
                String user = "u" + i;
                futures.add(pool.submit(() -> pessimistic.book(id, user)));
            }
            futures.add(pool.submit(() -> pessimistic.book(other, "other")));
            int wins = 0;
            for (Future<Boolean> future : futures) {
                if (future.get(10, TimeUnit.SECONDS)) {
                    wins++;
                }
            }
            assertThat(wins).isEqualTo(1);
        } finally {
            pool.shutdownNow();
        }
    }

    @Test
    void optimisticRetryDoesNotTakeARowLockAndKeepsOneWinner() throws Exception {
        long id = seats.save(new Seat("e")).getId();
        Gate.arm(2);
        ExecutorService executor = daemon(2);
        try {
            Future<Boolean> first = executor.submit(() -> optimistic.book(id, "ada"));
            Future<Boolean> second = executor.submit(() -> optimistic.book(id, "ben"));
            assertThat(Gate.awaitArrival(3000)).isTrue();
            assertThat(nowait(id)).isTrue();
            Gate.release();
            boolean a = first.get(8, TimeUnit.SECONDS);
            boolean b = second.get(8, TimeUnit.SECONDS);
            assertThat(List.of(a, b)).containsExactlyInAnyOrder(true, false);
        } finally {
            executor.shutdownNow();
            Gate.disarm();
        }
    }

    @Test
    void atomicUpdateIsConditionalAndSerializesWinners() throws Exception {
        long id = seats.save(new Seat("e")).getId();
        long other = seats.save(new Seat("e2")).getId();
        SqlCapture.SQL.clear();
        ExecutorService executor = daemon(8);
        try {
            List<Future<Boolean>> futures = new ArrayList<>();
            for (int i = 0; i < 8; i++) {
                String user = "u" + i;
                futures.add(executor.submit(() -> atomic.book(id, user)));
            }
            int wins = 0;
            for (Future<Boolean> future : futures) {
                if (future.get(8, TimeUnit.SECONDS)) {
                    wins++;
                }
            }
            assertThat(wins).isEqualTo(1);
            assertThat(atomic.book(other, "ada")).isTrue();
            assertThat(atomic.book(other, "ben")).isFalse();
        } finally {
            executor.shutdownNow();
        }
        String joined = String.join("\n", SqlCapture.SQL).toLowerCase();
        assertThat(joined).contains("update");
        assertThat(joined).contains("status");
        assertThat(joined).doesNotContain("for update");
    }

    @Test
    void skipLockedClaimsEachJobOnce() throws Exception {
        List<Long> ids = new ArrayList<>();
        for (int i = 0; i < 10; i++) {
            ids.add(jobs.enqueue());
        }
        Set<Long> claimed = ConcurrentHashMap.newKeySet();
        ExecutorService executor = daemon(2);
        try {
            List<Future<?>> workers = List.of(
                    executor.submit(() -> drain("a", claimed)),
                    executor.submit(() -> drain("b", claimed)));
            for (Future<?> worker : workers) {
                worker.get(8, TimeUnit.SECONDS);
            }
        } finally {
            executor.shutdownNow();
        }
        assertThat(claimed).containsExactlyInAnyOrderElementsOf(ids);
        for (Long id : ids) {
            jobs.complete(id);
        }
        Integer done = jdbc.queryForObject("select count(*) from job where status = 'DONE'", Integer.class);
        assertThat(done).isEqualTo(10);
    }

    @Test
    void windowRanksAndRunningTotals() {
        sql.insertEmployee(1, "eng", 100, LocalDate.of(2024, 1, 1));
        sql.insertEmployee(2, "eng", 300, LocalDate.of(2024, 2, 1));
        sql.insertEmployee(3, "eng", 300, LocalDate.of(2024, 3, 1));
        sql.insertEmployee(4, "hr", 200, LocalDate.of(2024, 1, 1));
        assertThat(sql.rankByDepartment()).containsExactly(
                new SqlLab.SalaryRank(2, "eng", 300, 1, 400),
                new SqlLab.SalaryRank(3, "eng", 300, 1, 700),
                new SqlLab.SalaryRank(1, "eng", 100, 3, 100),
                new SqlLab.SalaryRank(4, "hr", 200, 1, 200));
    }

    @Test
    void recursiveCategoryPaths() {
        sql.insertCategory(1, null, "root");
        sql.insertCategory(2, 1, "child");
        sql.insertCategory(3, 2, "grandchild");
        assertThat(sql.categoryTree()).containsExactly(
                new SqlLab.CategoryPath(1, "root", 0),
                new SqlLab.CategoryPath(2, "root/child", 1),
                new SqlLab.CategoryPath(3, "root/child/grandchild", 2));
    }

    @Test
    void indexIsUsedForTheUserTimeline() {
        for (int i = 0; i < 30; i++) {
            jdbc.update("insert into app_event(user_id, created_at, payload) values (7, now() - (? * interval '1 minute'), 'x')", i);
            jdbc.update("insert into app_event(user_id, created_at, payload) values (8, now(), 'y')");
        }
        sql.ensureIndexes();
        List<Long> latest = sql.latestEvents(7, 5);
        assertThat(latest).hasSize(5);
        String plan = sql.explainLatest(7).toLowerCase();
        assertThat(plan).contains("index");
        Integer indexes = jdbc.queryForObject(
                "select count(*) from pg_indexes where indexname = 'idx_event_user_created'", Integer.class);
        assertThat(indexes).isEqualTo(1);
    }

    private void drain(String worker, Set<Long> claimed) {
        while (true) {
            var id = jobs.claim(worker);
            if (id.isEmpty()) {
                return;
            }
            if (!claimed.add(id.get())) {
                throw new IllegalStateException("duplicate " + id.get());
            }
        }
    }

    private boolean nowait(long id) throws SQLException {
        try (Connection connection = DriverManager.getConnection(POSTGRES.getJdbcUrl(), POSTGRES.getUsername(), POSTGRES.getPassword());
             PreparedStatement statement = connection.prepareStatement("select id from seat where id = ? for update nowait")) {
            statement.setLong(1, id);
            statement.executeQuery();
            return true;
        } catch (SQLException ex) {
            if ("55P03".equals(ex.getSQLState()) || String.valueOf(ex.getMessage()).toLowerCase().contains("lock")) {
                return false;
            }
            throw ex;
        }
    }

    private static ExecutorService daemon(int threads) {
        return Executors.newFixedThreadPool(threads, runnable -> {
            Thread thread = new Thread(runnable);
            thread.setDaemon(true);
            return thread;
        });
    }
}
