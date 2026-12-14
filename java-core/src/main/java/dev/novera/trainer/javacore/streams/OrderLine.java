package dev.novera.trainer.javacore.streams;

import java.math.BigDecimal;
import java.util.Objects;

public record OrderLine(String category, BigDecimal amount, boolean inStock) {
    public OrderLine {
        Objects.requireNonNull(amount, "amount");
    }
}
