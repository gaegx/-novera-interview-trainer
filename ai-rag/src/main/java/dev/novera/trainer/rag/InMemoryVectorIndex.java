package dev.novera.trainer.rag;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Упражнение 02 «Косинус и порядок».
 * search ставит документ с большим косинусом первым.
 * Реализуйте {@code search}. Сейчас там заглушка {@code UnsupportedOperationException("exercise")}.
 * Тест: {@code ./mvnw -pl ai-rag test -Dtest=RagTest}.
 */
public final class InMemoryVectorIndex {
    private final DeterministicEmbedder embedder;
    private final List<Doc> docs = new ArrayList<>();

    public InMemoryVectorIndex(DeterministicEmbedder embedder) {
        this.embedder = embedder;
    }

    public void add(String id, String text) {
        docs.add(new Doc(id, text, embedder.embed(text)));
    }

    public List<ScoredDoc> search(String query, int limit) {
        if (Boolean.parseBoolean("true")) {
            throw new UnsupportedOperationException("exercise");
        }
        float[] probe = embedder.embed(query);
        return docs.stream()
                .map(doc -> new ScoredDoc(doc.id, doc.text, DeterministicEmbedder.cosine(doc.embedding, probe)))
                .sorted(Comparator.comparingDouble(ScoredDoc::score).reversed())
                .limit(limit)
                .toList();
    }

    public record ScoredDoc(String id, String text, double score) {
    }

    private record Doc(String id, String text, float[] embedding) {
    }
}
