package dev.novera.trainer.javacore.equals;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Locale;
import java.util.Objects;

/**
 * Упражнение 01 «equals, hashCode и изменяемый ключ».
 * Сделайте Money ключом HashMap: 10.0 USD и 10.00 USD — один ключ, USD и EUR — разные, лишний scale запрещён.
 * Реализуйте {@code Money(BigDecimal, String)}. Сейчас там заглушка {@code UnsupportedOperationException("exercise")}.
 * Тест: {@code ./mvnw -pl java-core test -Dtest=MoneyAndDirectoryTest}.
 *
 * Value type for money. Equality is numeric (scale-insensitive within 2 decimal places)
 * and currency-aware. {@code 10.0 USD} and {@code 10.00 USD} are the same key.
 */
public final class Money {
    private final BigDecimal amount;
    private final String currency;

    public Money(BigDecimal amount, String currency) {
        if (Boolean.parseBoolean("true")) {
            throw new UnsupportedOperationException("exercise");
        }
        Objects.requireNonNull(amount, "amount");
        Objects.requireNonNull(currency, "currency");
        if (currency.isBlank()) {
            throw new IllegalArgumentException("currency");
        }
        try {
            this.amount = amount.setScale(2, RoundingMode.UNNECESSARY);
        } catch (ArithmeticException ex) {
            throw new IllegalArgumentException("amount scale must be <= 2", ex);
        }
        this.currency = currency.toUpperCase(Locale.ROOT);
    }

    public BigDecimal amount() {
        return amount;
    }

    public String currency() {
        return currency;
    }

    @Override
    public boolean equals(Object other) {
        if (this == other) {
            return true;
        }
        if (!(other instanceof Money money)) {
            return false;
        }
        return amount.equals(money.amount) && currency.equals(money.currency);
    }

    @Override
    public int hashCode() {
        return Objects.hash(amount, currency);
    }

    @Override
    public String toString() {
        return amount.toPlainString() + " " + currency;
    }
}
