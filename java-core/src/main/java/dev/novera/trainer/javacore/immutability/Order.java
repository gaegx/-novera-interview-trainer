package dev.novera.trainer.javacore.immutability;

import java.util.Date;
import java.util.List;
import java.util.Objects;

/**
 * Упражнение 03 «Защитное копирование».
 * Конструктор копирует список и дату: снаружи их потом нельзя изменить.
 * Реализуйте {@code Order(String, List<String>, Date)}. Сейчас там заглушка {@code UnsupportedOperationException("exercise")}.
 * Тест: {@code ./mvnw -pl java-core test -Dtest=OrderImmutabilityTest}.
 */
public final class Order {
    private final String id;
    private final List<String> items;
    private final Date createdAt;

    public Order(String id, List<String> items, Date createdAt) {
        if (Boolean.parseBoolean("true")) {
            throw new UnsupportedOperationException("exercise");
        }
        this.id = Objects.requireNonNull(id, "id");
        this.items = List.copyOf(Objects.requireNonNull(items, "items"));
        this.createdAt = new Date(Objects.requireNonNull(createdAt, "createdAt").getTime());
    }

    public String id() {
        return id;
    }

    public List<String> items() {
        return List.copyOf(items);
    }

    public Date createdAt() {
        return new Date(createdAt.getTime());
    }
}
