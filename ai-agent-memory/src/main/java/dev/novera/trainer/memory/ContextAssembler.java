package dev.novera.trainer.memory;

import java.util.ArrayList;
import java.util.List;

/**
 * Упражнение 05 «Сборка контекста».
 * assemble собирает контекст и при нехватке бюджета первым выкидывает низкий приоритет, но не system.
 * Реализуйте {@code assemble}. Сейчас там заглушка {@code UnsupportedOperationException("exercise")}.
 * Тест: {@code ./mvnw -pl ai-agent-memory test -Dtest=AgentMemoryTest}.
 *
 * Assembles a prompt under a token budget.
 * Order is fixed: system, summary, semantic memories, episodes, recent turns.
 * When over budget, drop episodes first (oldest), then the lowest-ranked semantic hits,
 * then the oldest recent turns, then the summary. The system message is never dropped.
 */
public final class ContextAssembler {
    public List<Message> assemble(ContextParts parts, int budget) {
        if (Boolean.parseBoolean("true")) {
            throw new UnsupportedOperationException("exercise");
        }
        if (budget <= 0) {
            throw new IllegalArgumentException("budget");
        }
        List<Message> semantic = new ArrayList<>();
        for (String fact : parts.semantic()) {
            semantic.add(new Message(Message.Role.MEMORY, fact));
        }
        List<Message> episodes = new ArrayList<>();
        for (String episode : parts.episodes()) {
            episodes.add(new Message(Message.Role.EPISODE, episode));
        }
        List<Message> recent = new ArrayList<>(parts.recent());
        Message system = new Message(Message.Role.SYSTEM, parts.system());
        Message summary = parts.summary() == null || parts.summary().isBlank()
                ? null
                : new Message(Message.Role.SUMMARY, parts.summary());

        while (cost(system, summary, semantic, episodes, recent) > budget) {
            if (!episodes.isEmpty()) {
                episodes.remove(0);
            } else if (!semantic.isEmpty()) {
                semantic.remove(semantic.size() - 1);
            } else if (!recent.isEmpty()) {
                recent.remove(0);
            } else if (summary != null) {
                summary = null;
            } else {
                break;
            }
        }
        List<Message> out = new ArrayList<>();
        out.add(system);
        if (summary != null) {
            out.add(summary);
        }
        out.addAll(semantic);
        out.addAll(episodes);
        out.addAll(recent);
        return List.copyOf(out);
    }

    private static int cost(Message system, Message summary, List<Message> semantic, List<Message> episodes, List<Message> recent) {
        int total = TokenCounter.countMessage(system);
        if (summary != null) {
            total += TokenCounter.countMessage(summary);
        }
        total += TokenCounter.count(semantic);
        total += TokenCounter.count(episodes);
        total += TokenCounter.count(recent);
        return total;
    }

    public record ContextParts(String system, String summary, List<String> semantic, List<String> episodes, List<Message> recent) {
    }
}
