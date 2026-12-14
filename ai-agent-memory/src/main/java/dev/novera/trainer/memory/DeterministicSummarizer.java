package dev.novera.trainer.memory;

import java.util.List;
import java.util.stream.Collectors;

/**
 * Offline stand-in for a chat model. Python stacks would inject a FakeListChatModel
 * or a LangGraph fake; here the contract is just {@link Summarizer}.
 */
public final class DeterministicSummarizer implements Summarizer {
    @Override
    public String summarize(List<Message> dropped) {
        return "summary:" + dropped.stream().map(Message::text).collect(Collectors.joining("|"));
    }
}
