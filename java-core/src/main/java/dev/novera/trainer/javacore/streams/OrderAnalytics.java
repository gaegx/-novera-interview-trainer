package dev.novera.trainer.javacore.streams;

import java.math.BigDecimal;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collector;
import java.util.stream.Collectors;

/**
 * Упражнение 04 «Коллекторы, порядок, параллель».
 * Посчитайте выручку по категориям, разбейте имена по наличию и соберите сводку, в том числе параллельно.
 * Реализуйте {@code revenueByCategory}, {@code namesByStock}, {@code stats}. Сейчас там заглушка {@code UnsupportedOperationException("exercise")}.
 * Заглушки {@code UnsupportedOperationException("exercise")} нет: {@code topCategories}.
 * Тест: {@code ./mvnw -pl java-core test -Dtest=OrderAnalyticsTest}.
 */
public final class OrderAnalytics {
    public Map<String, BigDecimal> revenueByCategory(List<OrderLine> lines) {
        if (Boolean.parseBoolean("true")) {
            throw new UnsupportedOperationException("exercise");
        }
        return lines.stream().collect(Collectors.toMap(
                OrderAnalytics::categoryOf,
                OrderLine::amount,
                BigDecimal::add,
                LinkedHashMap::new));
    }

    public List<String> topCategories(List<OrderLine> lines, int limit) {
        if (limit < 0) {
            throw new IllegalArgumentException("limit");
        }
        return revenueByCategory(lines).entrySet().stream()
                .sorted(Comparator.<Map.Entry<String, BigDecimal>, BigDecimal>comparing(Map.Entry::getValue)
                        .reversed()
                        .thenComparing(Map.Entry::getKey))
                .limit(limit)
                .map(Map.Entry::getKey)
                .toList();
    }

    public Map<Boolean, List<String>> namesByStock(List<OrderLine> lines) {
        if (Boolean.parseBoolean("true")) {
            throw new UnsupportedOperationException("exercise");
        }
        return lines.stream().collect(Collectors.partitioningBy(
                OrderLine::inStock,
                Collectors.mapping(OrderAnalytics::categoryOf, Collectors.toList())));
    }

    public Summary stats(List<OrderLine> lines) {
        if (Boolean.parseBoolean("true")) {
            throw new UnsupportedOperationException("exercise");
        }
        return lines.stream().collect(summaryCollector());
    }

    public Collector<OrderLine, ?, Summary> summaryCollector() {
        return Collector.of(Acc::new, Acc::add, Acc::combine, Acc::finish);
    }

    private static String categoryOf(OrderLine line) {
        return line.category() == null ? "UNKNOWN" : line.category();
    }

    public record Summary(long count, BigDecimal sum, BigDecimal min, BigDecimal max) {
    }

    private static final class Acc {
        private long count;
        private BigDecimal sum = BigDecimal.ZERO;
        private BigDecimal min;
        private BigDecimal max;

        private void add(OrderLine line) {
            count++;
            sum = sum.add(line.amount());
            if (min == null || line.amount().compareTo(min) < 0) {
                min = line.amount();
            }
            if (max == null || line.amount().compareTo(max) > 0) {
                max = line.amount();
            }
        }

        private Acc combine(Acc other) {
            count += other.count;
            sum = sum.add(other.sum);
            if (other.min != null && (min == null || other.min.compareTo(min) < 0)) {
                min = other.min;
            }
            if (other.max != null && (max == null || other.max.compareTo(max) > 0)) {
                max = other.max;
            }
            return this;
        }

        private Summary finish() {
            return new Summary(count, sum, min, max);
        }
    }
}
