package dev.novera.trainer.ms.messaging;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/**
 * Упражнение 03 «Транзакционные входящие и исходящие».
 * place пишет исходящее в той же транзакции, что и бизнес-данные, а входящее применяет один раз.
 * Реализуйте {@code place}. Сейчас там заглушка {@code UnsupportedOperationException("exercise")}.
 * Тест: {@code ./mvnw -pl microservices-patterns test -Dtest=MicroservicePatternTest}.
 *
 * Transactional outbox plus an inbox. The business row and the outbox row commit together.
 * A crash after send but before mark rolls the mark back, so the relay retries.
 * The consumer's inbox primary key makes that retry idempotent.
 */
public final class TransactionalMessaging {
    private final DataSource dataSource;

    public TransactionalMessaging(DataSource dataSource) {
        this.dataSource = dataSource;
    }

    public void migrate() {
        inTransaction(connection -> {
            try (Statement statement = connection.createStatement()) {
                statement.execute("create table if not exists outbox (id varchar primary key, amount bigint not null, published boolean not null)");
                statement.execute("create table if not exists inbox (message_id varchar primary key)");
                statement.execute("create table if not exists account (id int primary key, balance bigint not null)");
                statement.execute("merge into account (id, balance) key(id) values (1, 0)");
            }
        });
    }

    public void place(String orderId, long amount) {
        if (Boolean.parseBoolean("true")) {
            throw new UnsupportedOperationException("exercise");
        }
        inTransaction(connection -> {
            try (PreparedStatement statement = connection.prepareStatement(
                    "insert into outbox(id, amount, published) values (?, ?, false)")) {
                statement.setString(1, orderId);
                statement.setLong(2, amount);
                statement.executeUpdate();
            }
        });
    }

    public int dispatch(Consumer<OutboxMessage> sender) {
        return inTransactionReturning(connection -> {
            List<OutboxMessage> batch = new ArrayList<>();
            try (PreparedStatement statement = connection.prepareStatement(
                    "select id, amount from outbox where published = false order by id for update")) {
                try (ResultSet rows = statement.executeQuery()) {
                    while (rows.next()) {
                        batch.add(new OutboxMessage(rows.getString(1), rows.getLong(2)));
                    }
                }
            }
            for (OutboxMessage message : batch) {
                sender.accept(message);
                try (PreparedStatement mark = connection.prepareStatement(
                        "update outbox set published = true where id = ?")) {
                    mark.setString(1, message.id());
                    mark.executeUpdate();
                }
            }
            return batch.size();
        });
    }

    public boolean consume(String messageId, long amount) {
        try {
            inTransactionReturning(connection -> {
                try (PreparedStatement insert = connection.prepareStatement(
                        "insert into inbox(message_id) values (?)")) {
                    insert.setString(1, messageId);
                    insert.executeUpdate();
                }
                try (PreparedStatement update = connection.prepareStatement(
                        "update account set balance = balance + ? where id = 1")) {
                    update.setLong(1, amount);
                    update.executeUpdate();
                }
                return null;
            });
            return true;
        } catch (DuplicateMessageException ex) {
            return false;
        }
    }

    public int unpublished() {
        return queryInt("select count(*) from outbox where published = false");
    }

    public long balance() {
        return queryInt("select balance from account where id = 1");
    }

    private int queryInt(String sql) {
        try (Connection connection = dataSource.getConnection();
             Statement statement = connection.createStatement();
             ResultSet rows = statement.executeQuery(sql)) {
            rows.next();
            return rows.getInt(1);
        } catch (SQLException ex) {
            throw new IllegalStateException(ex);
        }
    }

    private void inTransaction(SqlWork work) {
        inTransactionReturning(connection -> {
            work.run(connection);
            return null;
        });
    }

    private <T> T inTransactionReturning(SqlCall<T> work) {
        try (Connection connection = dataSource.getConnection()) {
            connection.setAutoCommit(false);
            try {
                T value = work.run(connection);
                connection.commit();
                return value;
            } catch (DuplicateMessageException ex) {
                connection.rollback();
                throw ex;
            } catch (RuntimeException | SQLException ex) {
                connection.rollback();
                if (isConstraintViolation(ex)) {
                    throw new DuplicateMessageException();
                }
                if (ex instanceof RuntimeException runtime) {
                    throw runtime;
                }
                throw new IllegalStateException(ex);
            }
        } catch (SQLException ex) {
            throw new IllegalStateException(ex);
        }
    }

    private static boolean isConstraintViolation(Exception exception) {
        if (exception instanceof SQLException sql) {
            return "23505".equals(sql.getSQLState()) || sql.getErrorCode() == 23505;
        }
        return false;
    }

    private static final class DuplicateMessageException extends RuntimeException {
    }

    public record OutboxMessage(String id, long amount) {
    }

    @FunctionalInterface
    private interface SqlWork {
        void run(Connection connection) throws SQLException;
    }

    @FunctionalInterface
    private interface SqlCall<T> {
        T run(Connection connection) throws SQLException;
    }
}
