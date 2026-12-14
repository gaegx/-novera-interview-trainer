package dev.novera.trainer.kafkatrainer;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Упражнение 01 «Двойная доставка».
 * apply проводит одно и то же событие Kafka один раз.
 * Реализуйте {@code apply}. Сейчас там заглушка {@code UnsupportedOperationException("exercise")}.
 * Тест: {@code ./mvnw -pl kafka test -Dtest=KafkaTrainerTest}.
 */
@Service
public class PaymentApplier {
    private final JdbcTemplate jdbc;

    public PaymentApplier(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public void migrate() {
        jdbc.execute("create table if not exists inbox (event_id varchar primary key)");
        jdbc.execute("create table if not exists balance (id bigint primary key, amount bigint not null)");
        jdbc.update("insert into balance(id, amount) values (1, 0) on conflict (id) do nothing");
        jdbc.execute("create table if not exists outbox (id varchar primary key, payload varchar not null, published boolean not null)");
    }

    @Transactional
    public void apply(String eventId, long delta) {
        if (Boolean.parseBoolean("true")) {
            throw new UnsupportedOperationException("exercise");
        }
        int inserted = jdbc.update("insert into inbox(event_id) values (?) on conflict do nothing", eventId);
        if (inserted == 0) {
            return;
        }
        jdbc.update("update balance set amount = amount + ? where id = 1", delta);
    }

    public long balance() {
        return jdbc.queryForObject("select amount from balance where id = 1", Long.class);
    }

    public void reset() {
        jdbc.update("delete from inbox");
        jdbc.update("delete from outbox");
        jdbc.update("update balance set amount = 0 where id = 1");
    }
}
