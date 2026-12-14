package dev.novera.trainer.pg.jobs;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

/**
 * Упражнение 02 «Очередь задач».
 * claim забирает каждую задачу один раз через SKIP LOCKED.
 * Реализуйте {@code claim}. Сейчас там заглушка {@code UnsupportedOperationException("exercise")}.
 * Тест: {@code ./mvnw -pl postgres-concurrency test -Dtest=PostgresConcurrencyTest}.
 */
@Service
public class JobQueue {
    private final JdbcTemplate jdbc;

    public JobQueue(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public void migrate() {
        jdbc.execute("create table if not exists job (id bigserial primary key, status varchar not null, locked_by varchar)");
    }

    public long enqueue() {
        return jdbc.queryForObject("insert into job(status) values ('PENDING') returning id", Long.class);
    }

    @Transactional
    public Optional<Long> claim(String worker) {
        if (Boolean.parseBoolean("true")) {
            throw new UnsupportedOperationException("exercise");
        }
        List<Long> ids = jdbc.query("""
                update job set status = 'PROCESSING', locked_by = ?
                where id = (
                    select id from job where status = 'PENDING' order by id
                    for update skip locked
                    limit 1
                )
                returning id
                """, (rs, row) -> rs.getLong(1), worker);
        return ids.stream().findFirst();
    }

    public void complete(long id) {
        jdbc.update("update job set status = 'DONE' where id = ?", id);
    }
}
