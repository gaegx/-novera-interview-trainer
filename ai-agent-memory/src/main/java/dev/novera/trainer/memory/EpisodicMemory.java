package dev.novera.trainer.memory;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Упражнение 04 «Эпизоды».
 * record хранит эпизоды: порядок по времени, похожие по тексту, старые удаляются.
 * Реализуйте {@code record}. Сейчас там заглушка {@code UnsupportedOperationException("exercise")}.
 * Тест: {@code ./mvnw -pl ai-agent-memory test -Dtest=AgentMemoryTest}.
 *
 * Timestamped episodes (tool calls, outcomes). Retrieve by time range or by similarity, and forget old ones.
 */
public final class EpisodicMemory {
    private final DeterministicEmbedder embedder;
    private final List<Stored> episodes = new ArrayList<>();

    public EpisodicMemory(DeterministicEmbedder embedder) {
        this.embedder = embedder;
    }

    public synchronized void record(String userId, Episode episode) {
        if (Boolean.parseBoolean("true")) {
            throw new UnsupportedOperationException("exercise");
        }
        episodes.add(new Stored(userId, episode, embedder.embed(episode.text())));
    }

    public synchronized List<Episode> between(String userId, Instant from, Instant to) {
        return episodes.stream()
                .filter(stored -> stored.userId.equals(userId))
                .map(Stored::episode)
                .filter(episode -> !episode.at().isBefore(from) && !episode.at().isAfter(to))
                .sorted(Comparator.comparing(Episode::at))
                .toList();
    }

    public synchronized List<Episode> similar(String userId, String query, int limit) {
        float[] probe = embedder.embed(query);
        return episodes.stream()
                .filter(stored -> stored.userId.equals(userId))
                .sorted(Comparator.comparingDouble((Stored stored) -> DeterministicEmbedder.cosine(stored.embedding, probe)).reversed())
                .limit(limit)
                .map(Stored::episode)
                .toList();
    }

    public synchronized int purgeOlderThan(String userId, Instant cutoff) {
        int before = episodes.size();
        episodes.removeIf(stored -> stored.userId.equals(userId) && stored.episode.at().isBefore(cutoff));
        return before - episodes.size();
    }

    public record Episode(String id, Instant at, String text, String kind) {
    }

    private record Stored(String userId, Episode episode, float[] embedding) {
    }
}
