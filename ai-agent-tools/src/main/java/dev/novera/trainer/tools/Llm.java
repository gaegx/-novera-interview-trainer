package dev.novera.trainer.tools;

import java.util.List;

/** Scripted in tests. A LangGraph model node would sit behind the same contract. */
public interface Llm {
    LlmTurn complete(List<LlmMessage> messages);
}
