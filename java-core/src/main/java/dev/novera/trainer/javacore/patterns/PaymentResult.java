package dev.novera.trainer.javacore.patterns;

import java.math.BigDecimal;

public sealed interface PaymentResult permits Approved, Declined, ManualReview {
}

record Approved(String id, BigDecimal amount) implements PaymentResult {
}

record Declined(String reason) implements PaymentResult {
}

record ManualReview(String queue) implements PaymentResult {
}
