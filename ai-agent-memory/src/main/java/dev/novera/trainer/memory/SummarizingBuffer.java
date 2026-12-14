package dev.novera.trainer.memory;

import java.util.ArrayList;
import java.util.List;

/**
 * Упражнение 02 «Сжатие фейковой моделью».
 * compress заменяет выпавшие реплики одним summary фейковой модели и держит хвост дословно.
 * Реализуйте {@code compress}. Сейчас там заглушка {@code UnsupportedOperationException("exercise")}.
 * Тест: {@code ./mvnw -pl ai-agent-memory test -Dtest=AgentMemoryTest}.
 *
 * When history exceeds the budget, older non-system turns are replaced by one SUMMARY message
 * produced by a (possibly fake) LLM. The newest turns that still fit stay verbatim.
 * Several short messages cost more framing tokens than one summary, which is why this helps.
 */
public final class SummarizingBuffer {
    private final Summarizer summarizer;

    public SummarizingBuffer(Summarizer summarizer) {
        this.summarizer = summarizer;
    }

    public List<Message> compress(List<Message> history, int budget) {
        if (Boolean.parseBoolean("true")) {
            throw new UnsupportedOperationException("exercise");
        }
        if (budget <= 0) {
            throw new IllegalArgumentException("budget");
        }
        if (TokenCounter.count(history) <= budget) {
            return List.copyOf(history);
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
        int systemCost = TokenCounter.count(system);
        for (int cut = 0; cut <= turns.size(); cut++) {
            List<Message> dropped = turns.subList(0, cut);
            List<Message> recent = turns.subList(cut, turns.size());
            Message summary = dropped.isEmpty()
                    ? null
                    : new Message(Message.Role.SUMMARY, summarizer.summarize(dropped));
            int cost = systemCost + TokenCounter.count(recent) + (summary == null ? 0 : TokenCounter.countMessage(summary));
            if (cost <= budget) {
                List<Message> out = new ArrayList<>(system);
                if (summary != null) {
                    out.add(summary);
                }
                out.addAll(recent);
                return List.copyOf(out);
            }
        }
        return List.copyOf(system);
    }
}
