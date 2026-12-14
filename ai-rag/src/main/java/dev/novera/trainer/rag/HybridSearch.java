package dev.novera.trainer.rag;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Упражнение 04 «Reciprocal rank fusion».
 * fuse смешивает лексический и векторный списки через reciprocal rank fusion, ранг с единицы.
 * Реализуйте {@code fuse}. Сейчас там заглушка {@code UnsupportedOperationException("exercise")}.
 * Тест: {@code ./mvnw -pl ai-rag test -Dtest=RagTest}.
 *
 * Reciprocal rank fusion. Rank is 1-based. score(doc) = sum 1 / (k + rank).
 */
public final class HybridSearch {
    public List<String> fuse(List<String> lexical, List<String> vector, int limit, int rrfK) {
        if (Boolean.parseBoolean("true")) {
            throw new UnsupportedOperationException("exercise");
        }
        if (rrfK <= 0 || limit <= 0) {
            throw new IllegalArgumentException("k");
        }
        Map<String, Double> scores = new LinkedHashMap<>();
        add(scores, lexical, rrfK);
        add(scores, vector, rrfK);
        return scores.entrySet().stream()
                .sorted(Map.Entry.<String, Double>comparingByValue().reversed().thenComparing(Map.Entry::getKey))
                .limit(limit)
                .map(Map.Entry::getKey)
                .toList();
    }

    private static void add(Map<String, Double> scores, List<String> ranking, int rrfK) {
        for (int i = 0; i < ranking.size(); i++) {
            String id = ranking.get(i);
            scores.merge(id, 1.0 / (rrfK + i + 1), Double::sum);
        }
    }
}
