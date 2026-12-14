package dev.novera.trainer.pg.sql;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.Statement;
import java.time.LocalDate;
import java.util.List;

/**
 * В этом классе несколько упражнений.
 *
 * Упражнение 03 «RANK и нарастающая сумма».
 * rankByDepartment считает RANK внутри отдела и нарастающую сумму.
 * Реализуйте {@code rankByDepartment}. Сейчас там заглушка {@code UnsupportedOperationException("exercise")}.
 *
 * Упражнение 04 «Дерево категорий».
 * categoryTree собирает путь категории рекурсивным CTE.
 * Реализуйте {@code categoryTree}. Сейчас там заглушка {@code UnsupportedOperationException("exercise")}.
 *
 * Упражнение 05 «Индекс и план».
 * ensureIndexes создаёт индекс, которым пользуется план запроса по пользователю.
 * Реализуйте {@code ensureIndexes}. Сейчас там заглушка {@code UnsupportedOperationException("exercise")}.
 *
 * Тест: {@code ./mvnw -pl postgres-concurrency test -Dtest=PostgresConcurrencyTest}.
 */
@Service
public class SqlLab {
    private final JdbcTemplate jdbc;

    public SqlLab(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public void migrate() {
        jdbc.execute("create table if not exists employee (id int primary key, dept varchar not null, salary int not null, hired_on date not null)");
        jdbc.execute("create table if not exists category (id int primary key, parent_id int, name varchar not null)");
        jdbc.execute("create table if not exists app_event (id bigserial primary key, user_id bigint not null, created_at timestamp not null, payload varchar)");
    }

    public List<SalaryRank> rankByDepartment() {
        if (Boolean.parseBoolean("true")) {
            throw new UnsupportedOperationException("exercise");
        }
        return jdbc.query("""
                select id, dept, salary,
                       rank() over (partition by dept order by salary desc) as rnk,
                       sum(salary) over (partition by dept order by hired_on, id) as running
                from employee
                order by dept, rnk, id
                """, (rs, row) -> new SalaryRank(rs.getInt("id"), rs.getString("dept"), rs.getInt("salary"), rs.getInt("rnk"), rs.getInt("running")));
    }

    public List<CategoryPath> categoryTree() {
        if (Boolean.parseBoolean("true")) {
            throw new UnsupportedOperationException("exercise");
        }
        return jdbc.query("""
                with recursive tree as (
                    select id, parent_id, name, name::text as path, 0 as depth
                    from category where parent_id is null
                    union all
                    select c.id, c.parent_id, c.name, t.path || '/' || c.name, t.depth + 1
                    from category c join tree t on c.parent_id = t.id
                )
                select id, path, depth from tree order by path
                """, (rs, row) -> new CategoryPath(rs.getInt("id"), rs.getString("path"), rs.getInt("depth")));
    }

    public void ensureIndexes() {
        if (Boolean.parseBoolean("true")) {
            throw new UnsupportedOperationException("exercise");
        }
        jdbc.execute("create index if not exists idx_event_user_created on app_event (user_id, created_at desc)");
    }

    public List<Long> latestEvents(long userId, int limit) {
        return jdbc.query("select id from app_event where user_id = ? order by created_at desc limit ?",
                (rs, row) -> rs.getLong(1), userId, limit);
    }

    public String explainLatest(long userId) {
        return jdbc.execute((Connection connection) -> {
            try (Statement statement = connection.createStatement()) {
                statement.execute("set enable_seqscan = off");
            }
            try (PreparedStatement statement = connection.prepareStatement(
                    "explain (format json) select id from app_event where user_id = ? order by created_at desc limit 5")) {
                statement.setLong(1, userId);
                try (ResultSet rows = statement.executeQuery()) {
                    rows.next();
                    return rows.getString(1);
                }
            }
        });
    }

    public void insertEmployee(int id, String dept, int salary, LocalDate hired) {
        jdbc.update("insert into employee(id, dept, salary, hired_on) values (?,?,?,?)", id, dept, salary, hired);
    }

    public void insertCategory(int id, Integer parent, String name) {
        jdbc.update("insert into category(id, parent_id, name) values (?,?,?)", id, parent, name);
    }

    public record SalaryRank(int id, String dept, int salary, int rank, int running) {
    }

    public record CategoryPath(int id, String path, int depth) {
    }
}
