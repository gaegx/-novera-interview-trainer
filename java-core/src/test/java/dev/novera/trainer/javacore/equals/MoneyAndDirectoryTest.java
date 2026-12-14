package dev.novera.trainer.javacore.equals;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class MoneyAndDirectoryTest {

    @Test
    void moneyEqualityIgnoresScaleAndNormalizesCurrency() {
        Money a = new Money(new BigDecimal("10.0"), "usd");
        Money b = new Money(new BigDecimal("10.00"), "USD");

        assertThat(a).isEqualTo(b);
        assertThat(a.hashCode()).isEqualTo(b.hashCode());
        assertThat(a.currency()).isEqualTo("USD");
        assertThat(a.amount()).isEqualByComparingTo("10.00");

        Set<Money> set = new HashSet<>();
        set.add(a);
        set.add(b);
        assertThat(set).hasSize(1);

        Map<Money, String> prices = new HashMap<>();
        prices.put(a, "listed");
        assertThat(prices.get(b)).isEqualTo("listed");
    }

    @Test
    void moneyDistinguishesCurrencyAndRejectsExcessScale() {
        Money usd = new Money(new BigDecimal("10"), "USD");
        Money eur = new Money(new BigDecimal("10.00"), "EUR");
        assertThat(usd).isNotEqualTo(eur);
        assertThat(usd).isNotEqualTo(null);
        assertThat(usd.equals(usd)).isTrue();

        assertThatThrownBy(() -> new Money(new BigDecimal("10.001"), "USD"))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new Money(new BigDecimal("1"), " "))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void directorySnapshotsEmailSoMutationCannotLoseTheEntry() {
        ProfileDirectory directory = new ProfileDirectory();
        Profile profile = new Profile("a@novera.dev");
        directory.put(profile, "Ada");

        profile.setEmail("b@novera.dev");

        assertThat(directory.findByEmail("a@novera.dev")).contains("Ada");
        assertThat(directory.findByEmail("b@novera.dev")).isEmpty();
    }
}
