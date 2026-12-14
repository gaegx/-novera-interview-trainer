package dev.novera.trainer.sqlpractice;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.PostgreSQLContainer;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

@SpringBootTest(classes = SqlPracticeApplication.class)
class SqlPracticeTest {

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

    @Autowired JdbcTemplate jdbc;

    @BeforeEach
    void schema() {
        jdbc.execute("drop table if exists bank_account, bank_client, salary_employee, ledger_entry, dept_employee, movie_ticket, movie_session, person_email, login_day, shop_order, shop_customer cascade");
        jdbc.execute("create table bank_client (id int primary key, name text)");
        jdbc.execute("create table bank_account (id int primary key, client_id int)");
        jdbc.update("insert into bank_client values (1,'Ann'),(2,'Bob'),(3,'Cid'),(4,'Dee')");
        jdbc.update("insert into bank_account values (1,2),(2,2),(3,3),(4,3),(5,3),(6,3),(7,3),(8,3),(9,4),(10,4),(11,4),(12,4),(13,4)");

        jdbc.execute("create table salary_employee (id int primary key, name text, salary int)");
        jdbc.update("insert into salary_employee values (1,'Ann',100),(2,'Bob',300),(3,'Cid',200),(4,'Dee',200),(5,'Eve',null)");

        jdbc.execute("create table ledger_entry (id int primary key, account_id int, amount int)");
        jdbc.update("insert into ledger_entry values (1,1,100),(2,1,-30),(3,1,10),(4,2,50),(5,2,-50)");

        jdbc.execute("create table dept_employee (id int primary key, dept text, salary int)");
        jdbc.update("insert into dept_employee values (1,'eng',100),(2,'eng',300),(3,'eng',280),(4,'eng',300),(5,'hr',150),(6,'hr',150),(7,'hr',90)");

        jdbc.execute("create table movie_session (id int primary key, title text, capacity int)");
        jdbc.execute("create table movie_ticket (id int primary key, session_id int)");
        jdbc.update("insert into movie_session values (1,'A',10),(2,'B',2),(3,'C',5)");
        jdbc.update("insert into movie_ticket values (1,1),(2,1),(3,1),(4,2),(5,2)");

        jdbc.execute("create table person_email (id int primary key, email text)");
        jdbc.update("insert into person_email values (1,'a@x'),(2,'b@x'),(3,'a@x'),(4,'c@x'),(5,'c@x'),(6,'c@x')");

        jdbc.execute("create table login_day (user_id int, day date)");
        jdbc.update("insert into login_day values (1,'2026-01-01'),(1,'2026-01-02'),(1,'2026-01-03'),(1,'2026-01-05'),(1,'2026-01-06'),(2,'2026-01-01')");

        jdbc.execute("create table shop_customer (id int primary key, name text)");
        jdbc.execute("create table shop_order (id int primary key, client_id int)");
        jdbc.update("insert into shop_customer values (1,'Ann'),(2,'Bob'),(3,'Cid')");
        jdbc.update("insert into shop_order values (1,1),(2,null)");
    }

    @Test
    void clientsWithAtMostFiveAccountsIncludeThoseWithNone() {
        assertThat(jdbc.queryForList(SqlScripts.load("01-clients-at-most-five.sql")))
                .extracting(row -> row.get("client_id"), row -> row.get("name"), row -> ((Number) row.get("accounts")).longValue())
                .containsExactly(tuple(1, "Ann", 0L), tuple(2, "Bob", 2L), tuple(4, "Dee", 5L));
    }

    @Test
    void secondHighestSalaryIgnoresNullAndTies() {
        assertThat(jdbc.queryForList(SqlScripts.load("02-second-highest-salary.sql")))
                .extracting(row -> ((Number) row.get("salary")).intValue())
                .containsExactly(200);
    }

    @Test
    void runningBalanceUsesRowsFrame() {
        assertThat(jdbc.queryForList(SqlScripts.load("03-running-balance.sql")))
                .extracting(row -> row.get("id"), row -> row.get("account_id"), row -> row.get("amount"), row -> ((Number) row.get("balance")).intValue())
                .containsExactly(
                        tuple(1, 1, 100, 100),
                        tuple(2, 1, -30, 70),
                        tuple(3, 1, 10, 80),
                        tuple(4, 2, 50, 50),
                        tuple(5, 2, -50, 0));
    }

    @Test
    void topTwoPerDepartmentBreaksTiesById() {
        assertThat(jdbc.queryForList(SqlScripts.load("04-top-n-per-group.sql")))
                .extracting(row -> row.get("id"), row -> row.get("dept"), row -> row.get("salary"))
                .containsExactly(tuple(2, "eng", 300), tuple(4, "eng", 300), tuple(5, "hr", 150), tuple(6, "hr", 150));
    }

    @Test
    void sessionsWithFreeSeatsKeepEmptySessions() {
        assertThat(jdbc.queryForList(SqlScripts.load("05-sessions-free-seats.sql")))
                .extracting(row -> row.get("session_id"), row -> row.get("title"), row -> ((Number) row.get("free_seats")).intValue())
                .containsExactly(tuple(1, "A", 7), tuple(3, "C", 5));
    }

    @Test
    void duplicateEmailsOnly() {
        assertThat(jdbc.queryForList(SqlScripts.load("06-duplicate-emails.sql")))
                .extracting(row -> row.get("email"), row -> ((Number) row.get("copies")).longValue())
                .containsExactly(tuple("a@x", 2L), tuple("c@x", 3L));
    }

    @Test
    void gapsAndIslands() {
        assertThat(jdbc.queryForList(SqlScripts.load("07-gaps-and-islands.sql")))
                .extracting(row -> row.get("user_id"), row -> String.valueOf(row.get("start_day")), row -> String.valueOf(row.get("end_day")), row -> ((Number) row.get("days")).longValue())
                .containsExactly(
                        tuple(1, "2026-01-01", "2026-01-03", 3L),
                        tuple(1, "2026-01-05", "2026-01-06", 2L),
                        tuple(2, "2026-01-01", "2026-01-01", 1L));
    }

    @Test
    void customersWithoutOrdersSurviveNullForeignKey() {
        assertThat(jdbc.queryForList(SqlScripts.load("08-customers-without-orders.sql")))
                .extracting(row -> row.get("client_id"), row -> row.get("name"))
                .containsExactly(tuple(2, "Bob"), tuple(3, "Cid"));
    }
}
