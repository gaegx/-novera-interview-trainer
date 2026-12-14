package dev.novera.trainer.memory;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Упражнение 03 «Факты: ключ, дедуп, забывание».
 * remember обновляет факт по ключу, схлопывает почти-дубли и умеет забывать ключ.
 * Реализуйте {@code remember}. Сейчас там заглушка {@code UnsupportedOperationException("exercise")}.
 * Заглушки {@code UnsupportedOperationException("exercise")} нет: {@code forget}.
 * Тест: {@code ./mvnw -pl ai-agent-memory test -Dtest=AgentMemoryTest}.
 *
 * Long-term facts per user. Same key updates the fact. Near-duplicate text (cosine {@code >= threshold})
 * collapses into the existing fact instead of inserting a second row. {@link #forget} drops a key.
 */
public final class SemanticMemory {
    private final DeterministicEmbedder embedder;
    private final double duplicateThreshold;
    private final List<Fact> facts = new CopyOnWriteArrayList<>();

    public SemanticMemory(DeterministicEmbedder embedder, double duplicateThreshold) {
        this.embedder = embedder;
        this.duplicateThreshold = duplicateThreshold;
    }

    public Fact remember(String userId, String key, String value, Instant now) {
        if (Boolean.parseBoolean("true")) {
            throw new UnsupportedOperationException("exercise");
        }
        float[] embedding = embedder.embed(value);
        Optional<Fact> sameKey = facts.stream()
                .filter(fact -> fact.userId.equals(userId) && fact.key.equals(key) && !fact.forgotten)
                .findFirst();
        if (sameKey.isPresent()) {
            return replace(sameKey.get(), value, embedding, now);
        }
        Optional<Fact> near = facts.stream()
                .filter(fact -> fact.userId.equals(userId) && !fact.forgotten)
                .filter(fact -> DeterministicEmbedder.cosine(fact.embedding, embedding) >= duplicateThreshold)
                .findFirst();
        if (near.isPresent()) {
            Fact fact = near.get();
            fact.key = key;
            return replace(fact, value, embedding, now);
        }
        Fact created = new Fact(userId, key, value, embedding, now);
        facts.add(created);
        return created;
    }

    public void forget(String userId, String key) {
        for (Fact fact : facts) {
            if (fact.userId.equals(userId) && fact.key.equals(key)) {
                fact.forgotten = true;
            }
        }
    }

    public List<Fact> recall(String userId, String query, int limit) {
        float[] probe = embedder.embed(query);
        return facts.stream()
                .filter(fact -> fact.userId.equals(userId) && !fact.forgotten)
                .sorted(Comparator.comparingDouble((Fact fact) -> DeterministicEmbedder.cosine(fact.embedding, probe)).reversed())
                .limit(limit)
                .map(Fact::copy)
                .toList();
    }

    public int activeCount(String userId) {
        int count = 0;
        for (Fact fact : facts) {
            if (fact.userId.equals(userId) && !fact.forgotten) {
                count++;
            }
        }
        return count;
    }

    private Fact replace(Fact fact, String value, float[] embedding, Instant now) {
        fact.value = value;
        fact.embedding = embedding;
        fact.updatedAt = now;
        return fact.copy();
    }

    public static final class Fact {
        private final String userId;
        private String key;
        private String value;
        private float[] embedding;
        private Instant updatedAt;
        private boolean forgotten;

        private Fact(String userId, String key, String value, float[] embedding, Instant now) {
            this.userId = userId;
            this.key = key;
            this.value = value;
            this.embedding = embedding;
            this.updatedAt = now;
        }

        public String key() {
            return key;
        }

        public String value() {
            return value;
        }

        public Instant updatedAt() {
            return updatedAt;
        }

        private Fact copy() {
            Fact copy = new Fact(userId, key, value, embedding, updatedAt);
            copy.forgotten = forgotten;
            return copy;
        }
    }
}
