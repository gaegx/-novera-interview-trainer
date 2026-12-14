package dev.novera.trainer.memory;

import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class AgentMemoryTest {

    @Test
    void slidingWindowKeepsSystemAndNewestTurnsInsideBudget() {
        Message system = new Message(Message.Role.SYSTEM, "You are a tutor for Java.");
        List<Message> history = new ArrayList<>();
        history.add(system);
        for (int i = 0; i < 8; i++) {
            history.add(new Message(Message.Role.USER, "turn-" + i + "-xxxxxxxx"));
        }
        int budget = TokenCounter.countMessage(system)
                + TokenCounter.countMessage(history.get(history.size() - 1))
                + TokenCounter.countMessage(history.get(history.size() - 2));
        List<Message> window = new ConversationBuffer().window(history, budget);

        assertThat(window.get(0)).isEqualTo(system);
        assertThat(window).hasSize(3);
        assertThat(window.get(1).text()).contains("turn-6");
        assertThat(window.get(2).text()).contains("turn-7");
        assertThat(TokenCounter.count(window)).isLessThanOrEqualTo(budget);
        assertThat(window).noneMatch(message -> message.text().contains("turn-0"));
    }

    @Test
    void summarizerCompressesDroppedTurnsAndKeepsAVerbatimTail() {
        Message system = new Message(Message.Role.SYSTEM, "sys");
        List<Message> history = new ArrayList<>();
        history.add(system);
        for (int i = 0; i < 6; i++) {
            history.add(new Message(Message.Role.USER, "fact-" + i));
        }
        int budget = TokenCounter.count(history) - TokenCounter.countMessage(history.get(1));
        assertThat(TokenCounter.count(history)).isGreaterThan(budget);

        List<Message> compressed = new SummarizingBuffer(new DeterministicSummarizer()).compress(history, budget);

        assertThat(TokenCounter.count(compressed)).isLessThanOrEqualTo(budget);
        assertThat(compressed.get(0).role()).isEqualTo(Message.Role.SYSTEM);
        assertThat(compressed).anyMatch(message -> message.role() == Message.Role.SUMMARY && message.text().contains("fact-0"));
        assertThat(compressed.get(compressed.size() - 1).text()).isEqualTo("fact-5");
        assertThat(compressed.stream().filter(message -> message.role() == Message.Role.USER).map(Message::text))
                .allMatch(text -> history.stream().anyMatch(original -> original.text().equals(text)));
    }

    @Test
    void semanticMemoryUpdatesByKeyDedupsNearCopiesAndForgets() {
        SemanticMemory memory = new SemanticMemory(new DeterministicEmbedder(), 0.99);
        Instant t0 = Instant.parse("2026-01-01T00:00:00Z");
        memory.remember("ada", "city", "user lives in berlin", t0);
        memory.remember("ada", "city", "user lives in paris", t0.plusSeconds(10));
        assertThat(memory.activeCount("ada")).isEqualTo(1);
        assertThat(memory.recall("ada", "user lives in paris", 1).get(0).value()).isEqualTo("user lives in paris");

        memory.remember("ada", "alias", "user lives in paris", t0.plusSeconds(20));
        assertThat(memory.activeCount("ada")).isEqualTo(1);

        memory.remember("ada", "bread", "sourdough bread baking temperature", t0.plusSeconds(30));
        assertThat(memory.activeCount("ada")).isEqualTo(2);
        assertThat(memory.recall("ada", "sourdough bread baking", 1).get(0).key()).isEqualTo("bread");

        memory.forget("ada", "alias");
        assertThat(memory.activeCount("ada")).isEqualTo(1);
        assertThat(memory.recall("ada", "user lives in paris", 3)).noneMatch(fact -> fact.value().contains("paris"));
    }

    @Test
    void episodesAreOrderedByTimeSimilarByTextAndPurged() {
        EpisodicMemory memory = new EpisodicMemory(new DeterministicEmbedder());
        Instant t0 = Instant.parse("2026-04-01T00:00:00Z");
        memory.record("ada", new EpisodicMemory.Episode("e1", t0, "called get_balance account 42", "tool"));
        memory.record("ada", new EpisodicMemory.Episode("e2", t0.plusSeconds(5), "balance was 100", "tool"));
        memory.record("ada", new EpisodicMemory.Episode("e3", t0.plusSeconds(50), "sourdough bread recipe", "note"));

        assertThat(memory.between("ada", t0, t0.plusSeconds(5))).extracting(EpisodicMemory.Episode::id)
                .containsExactly("e1", "e2");
        assertThat(memory.similar("ada", "get_balance account", 1).get(0).id()).isEqualTo("e1");
        assertThat(memory.purgeOlderThan("ada", t0.plusSeconds(50))).isEqualTo(2);
        assertThat(memory.between("ada", t0, t0.plusSeconds(100))).extracting(EpisodicMemory.Episode::id)
                .containsExactly("e3");
    }

    @Test
    void contextAssemblyDropsLowPrioritySectionsFirstAndNeverDropsSystem() {
        Message recentOld = new Message(Message.Role.USER, "old-turn");
        Message recentNew = new Message(Message.Role.USER, "new-turn");
        ContextAssembler.ContextParts parts = new ContextAssembler.ContextParts(
                "system-prompt",
                "running-summary",
                List.of("semantic-high", "semantic-low"),
                List.of("episode-old", "episode-new"),
                List.of(recentOld, recentNew));
        ContextAssembler assembler = new ContextAssembler();
        Message system = new Message(Message.Role.SYSTEM, "system-prompt");
        Message summary = new Message(Message.Role.SUMMARY, "running-summary");
        int budget = TokenCounter.countMessage(system)
                + TokenCounter.countMessage(summary)
                + TokenCounter.countMessage(new Message(Message.Role.MEMORY, "semantic-high"))
                + TokenCounter.countMessage(recentOld)
                + TokenCounter.countMessage(recentNew);

        List<Message> assembled = assembler.assemble(parts, budget);

        assertThat(assembled).extracting(Message::role).containsExactly(
                Message.Role.SYSTEM,
                Message.Role.SUMMARY,
                Message.Role.MEMORY,
                Message.Role.USER,
                Message.Role.USER);
        assertThat(assembled.get(2).text()).isEqualTo("semantic-high");
        assertThat(assembled).noneMatch(message -> message.role() == Message.Role.EPISODE);
        assertThat(TokenCounter.count(assembled)).isLessThanOrEqualTo(budget);

        List<Message> onlySystem = assembler.assemble(parts, 1);
        assertThat(onlySystem).extracting(Message::text).containsExactly("system-prompt");
        assertThatThrownBy(() -> assembler.assemble(parts, 0)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void piiIsRedactedBeforeSemanticMemoryIsPersisted() {
        SemanticMemory store = new SemanticMemory(new DeterministicEmbedder(), 0.99);
        RedactingSemanticMemory memory = new RedactingSemanticMemory(store, new PiiRedactor());
        String raw = "mail ada@novera.dev phone +7 999 123-45-67 card 4111111111111111 auth Bearer abcdefghijklmnop key sk-liveSecret";
        memory.remember("ada", "contact", raw, Instant.parse("2026-01-01T00:00:00Z"));

        String stored = memory.recall("ada", "contact", 1).get(0).value();
        assertThat(stored).doesNotContain("ada@novera.dev", "4111111111111111", "abcdefghijklmnop", "sk-liveSecret", "999");
        assertThat(stored).contains("[email]", "[phone]", "[card]", "Bearer [secret]", "[secret]");
    }
}
