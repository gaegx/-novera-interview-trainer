package dev.novera.trainer.javacore.patterns;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class PaymentCalculatorTest {

    private final PaymentCalculator calculator = new PaymentCalculator();

    @Test
    void capturedSumsOnlyApprovedResults() {
        List<PaymentResult> results = List.of(
                new Approved("p1", new BigDecimal("10.50")),
                new Declined("insufficient_funds"),
                new ManualReview("risk"),
                new Approved("p2", new BigDecimal("0.50")));

        assertThat(calculator.captured(results)).isEqualByComparingTo("11.00");
        assertThat(calculator.captured(List.of())).isEqualByComparingTo("0");
    }

    @Test
    void nullResultsAreRejected() {
        assertThatThrownBy(() -> calculator.captured(null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("results");
    }

    @Test
    void labelsAreExhaustiveAndStable() {
        assertThat(calculator.label(new Approved("p1", new BigDecimal("10.50")))).isEqualTo("approved:p1:10.50");
        assertThat(calculator.label(new Declined("fraud"))).isEqualTo("declined:fraud");
        assertThat(calculator.label(new ManualReview("kyc"))).isEqualTo("review:kyc");
    }
}
