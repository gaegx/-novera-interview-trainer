package dev.novera.trainer.kafkatrainer;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

/**
 * Упражнение 02 «Крах между send и mark».
 * publishBatch не теряет строку outbox, если процесс упал между send и mark.
 * Реализуйте {@code publishBatch}. Сейчас там заглушка {@code UnsupportedOperationException("exercise")}.
 * Тест: {@code ./mvnw -pl kafka test -Dtest=KafkaTrainerTest}.
 */
@Service
public class OutboxRelay {
    public static volatile boolean crashAfterSend;
    private final JdbcTemplate jdbc;
    private final KafkaTemplate<String, String> kafka;

    public OutboxRelay(JdbcTemplate jdbc, KafkaTemplate<String, String> kafka) {
        this.jdbc = jdbc;
        this.kafka = kafka;
    }

    @Transactional
    public void place(String id, String payload) {
        jdbc.update("insert into outbox(id, payload, published) values (?, ?, false)", id, payload);
    }

    @Transactional
    public int publishBatch() {
        if (Boolean.parseBoolean("true")) {
            throw new UnsupportedOperationException("exercise");
        }
        List<Row> rows = jdbc.query("""
                select id, payload from outbox where published = false order by id
                for update skip locked
                """, (rs, n) -> new Row(rs.getString(1), rs.getString(2)));
        for (Row row : rows) {
            try {
                kafka.send("orders", row.id, row.payload).get(10, TimeUnit.SECONDS);
            } catch (InterruptedException ex) {
                Thread.currentThread().interrupt();
                throw new IllegalStateException(ex);
            } catch (ExecutionException | TimeoutException ex) {
                throw new IllegalStateException(ex);
            }
            if (crashAfterSend) {
                crashAfterSend = false;
                throw new IllegalStateException("crash after send");
            }
            jdbc.update("update outbox set published = true where id = ?", row.id);
        }
        return rows.size();
    }

    public int unpublished() {
        return jdbc.queryForObject("select count(*) from outbox where published = false", Integer.class);
    }

    private record Row(String id, String payload) {
    }
}
