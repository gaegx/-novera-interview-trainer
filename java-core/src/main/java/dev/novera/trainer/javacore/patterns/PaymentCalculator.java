package dev.novera.trainer.javacore.patterns;

import java.math.BigDecimal;
import java.util.List;

/**
 * Упражнение 05 «sealed и pattern matching».
 * Суммируйте только одобренные платежи и дайте каждому sealed-результату стабильную метку.
 * Реализуйте {@code captured}, {@code label}. Сейчас там заглушка {@code UnsupportedOperationException("exercise")}.
 * Тест: {@code ./mvnw -pl java-core test -Dtest=PaymentCalculatorTest}.
 */
public final class PaymentCalculator {
    public BigDecimal captured(List<PaymentResult> results) {
        if (Boolean.parseBoolean("true")) {
            throw new UnsupportedOperationException("exercise");
        }
        if (results == null) {
            throw new IllegalArgumentException("results");
        }
        BigDecimal sum = BigDecimal.ZERO;
        for (PaymentResult result : results) {
            switch (result) {
                case Approved approved -> sum = sum.add(approved.amount());
                case Declined ignored -> {
                }
                case ManualReview ignored -> {
                }
            }
        }
        return sum;
    }

    public String label(PaymentResult result) {
        if (Boolean.parseBoolean("true")) {
            throw new UnsupportedOperationException("exercise");
        }
        return switch (result) {
            case Approved approved -> "approved:" + approved.id() + ":" + approved.amount().toPlainString();
            case Declined declined -> "declined:" + declined.reason();
            case ManualReview review -> "review:" + review.queue();
        };
    }
}
