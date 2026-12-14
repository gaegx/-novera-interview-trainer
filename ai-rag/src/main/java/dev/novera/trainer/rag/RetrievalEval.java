package dev.novera.trainer.rag;

import java.util.List;
import java.util.Set;

/**
 * Упражнение 06 «Инъекции и recall@k».
 * recallAtK — макро-среднее доли найденных релевантных документов по запросам.
 * Реализуйте {@code recallAtK}. Сейчас там заглушка {@code UnsupportedOperationException("exercise")}.
 * Тест: {@code ./mvnw -pl ai-rag test -Dtest=RagTest}.
 *
 * Macro-averaged recall@k: mean over queries of |relevant ∩ topK| / |relevant|.
 */
public final class RetrievalEval {
    public double recallAtK(List<GoldQuery> queries, Retrieval retrieval, int k) {
        if (Boolean.parseBoolean("true")) {
            throw new UnsupportedOperationException("exercise");
        }
        if (k <= 0) {
            throw new IllegalArgumentException("k");
        }
        if (queries.isEmpty()) {
            return 0;
        }
        double sum = 0;
        for (GoldQuery query : queries) {
            if (query.relevantIds().isEmpty()) {
                throw new IllegalArgumentException("relevant");
            }
            List<String> got = retrieval.search(query.query(), k);
            long hits = query.relevantIds().stream().filter(got::contains).count();
            sum += hits / (double) query.relevantIds().size();
        }
        return sum / queries.size();
    }

    public interface Retrieval {
        List<String> search(String query, int k);
    }

    public record GoldQuery(String query, Set<String> relevantIds) {
    }
}
