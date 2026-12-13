package dev.novera.trainer.memory;

import java.time.Instant;
import java.util.List;

/** Write path that refuses to persist raw PII. Reads go through the underlying store. */
public final class RedactingSemanticMemory {
    private final SemanticMemory memory;
    private final PiiRedactor redactor;

    public RedactingSemanticMemory(SemanticMemory memory, PiiRedactor redactor) {
        this.memory = memory;
        this.redactor = redactor;
    }

    public SemanticMemory.Fact remember(String userId, String key, String value, Instant now) {
        return memory.remember(userId, key, redactor.redact(value), now);
    }

    public List<SemanticMemory.Fact> recall(String userId, String query, int limit) {
        return memory.recall(userId, query, limit);
    }
}
