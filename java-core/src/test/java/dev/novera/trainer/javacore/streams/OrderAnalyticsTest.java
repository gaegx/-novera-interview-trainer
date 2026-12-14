package dev.novera.trainer.javacore.streams;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

class OrderAnalyticsTest {

    private final OrderAnalytics analytics = new OrderAnalytics();

    @Test
    void revenueSumsDuplicatesPreservesFirstSeenOrderAndBucketsNull() {
        List<OrderLine> lines = List.of(
                line("books", "10.50", true),
                line("games", "5.00", true),
                line("books", "1.50", false),
                line(null, "2.00", true));

        assertThat(analytics.revenueByCategory(lines))
                .containsExactly(
                        entry("books", "12.00"),
                        entry("games", "5.00"),
                        entry("UNKNOWN", "2.00"));
    }

    @Test
    void topCategoriesBreakTiesByName() {
        List<OrderLine> lines = List.of(
                line("beta", "10", true),
                line("alpha", "10", true),
                line("gamma", "3", false),
                line("alpha", "1", true));

        assertThat(analytics.topCategories(lines, 2)).containsExactly("alpha", "beta");
        assertThat(analytics.topCategories(List.of(), 3)).isEmpty();
    }

    @Test
    void partitioningKeepsEncounterOrderAndBothBuckets() {
        List<OrderLine> lines = List.of(
                line("a", "1", true),
                line("b", "1", false),
                line(null, "1", true));

        assertThat(analytics.namesByStock(lines).get(true)).containsExactly("a", "UNKNOWN");
        assertThat(analytics.namesByStock(lines).get(false)).containsExactly("b");
    }

    @Test
    void summaryCollectorIsCorrectSequentiallyAndInParallel() {
        assertThat(analytics.stats(List.of()))
                .isEqualTo(new OrderAnalytics.Summary(0, BigDecimal.ZERO, null, null));

        List<OrderLine> lines = new ArrayList<>();
        for (int i = 0; i < 2_000; i++) {
            lines.add(line("c" + (i % 7), Integer.toString(i % 50), i % 2 == 0));
        }
        OrderAnalytics.Summary sequential = analytics.stats(lines);
        OrderAnalytics.Summary parallel = lines.parallelStream().collect(analytics.summaryCollector());

        assertThat(parallel.count()).isEqualTo(sequential.count()).isEqualTo(lines.size());
        assertThat(parallel.sum()).isEqualByComparingTo(sequential.sum());
        assertThat(parallel.min()).isEqualByComparingTo(sequential.min());
        assertThat(parallel.max()).isEqualByComparingTo(sequential.max());
        assertThat(sequential.min()).isEqualByComparingTo("0");
        assertThat(sequential.max()).isEqualByComparingTo("49");
    }

    private static OrderLine line(String category, String amount, boolean inStock) {
        return new OrderLine(category, new BigDecimal(amount), inStock);
    }

    private static java.util.Map.Entry<String, BigDecimal> entry(String category, String amount) {
        return java.util.Map.entry(category, new BigDecimal(amount));
    }

    @Test
    void streamApiIsUsedForRevenueNotASingleShotPut() {
        OrderLine first = line("books", "1.00", true);
        OrderLine second = line("books", "2.00", true);
        assertThat(analytics.revenueByCategory(Stream.of(first, second).toList()).get("books"))
                .isEqualByComparingTo("3.00");
    }
}
