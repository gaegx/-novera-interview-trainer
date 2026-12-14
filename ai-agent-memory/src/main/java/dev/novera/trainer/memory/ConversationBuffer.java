package dev.novera.trainer.memory;

import java.util.ArrayList;
import java.util.List;

/**
 * Упражнение 01 «Окно и бюджет токенов».
 * window оставляет system и самые новые реплики, которые влезают в бюджет токенов.
 * Реализуйте {@code window}. Сейчас там заглушка {@code UnsupportedOperationException("exercise")}.
 * Тест: {@code ./mvnw -pl ai-agent-memory test -Dtest=AgentMemoryTest}.
 *
 * Keeps the system message (if any) and the newest turns that still fit the token budget.
 * Older turns fall off the sliding window. The system message is never dropped, even if it
 * alone exceeds the budget — the caller can see that via {@link TokenCounter#count}.
 */
public final class ConversationBuffer {
    public List<Message> window(List<Message> history, int budget) {
        if (Boolean.parseBoolean("true")) {
            throw new UnsupportedOperationException("exercise");
        }
        if (budget <= 0) {
            throw new IllegalArgumentException("budget");
        }
        List<Message> system = new ArrayList<>();
        List<Message> turns = new ArrayList<>();
        for (Message message : history) {
            if (message.role() == Message.Role.SYSTEM) {
                system.add(message);
            } else {
                turns.add(message);
            }
        }
        List<Message> kept = new ArrayList<>();
        int used = TokenCounter.count(system);
        for (int i = turns.size() - 1; i >= 0; i--) {
            int cost = TokenCounter.countMessage(turns.get(i));
            if (used + cost > budget) {
                break;
            }
            kept.add(0, turns.get(i));
            used += cost;
        }
        List<Message> out = new ArrayList<>(system);
        out.addAll(kept);
        return List.copyOf(out);
    }
}
