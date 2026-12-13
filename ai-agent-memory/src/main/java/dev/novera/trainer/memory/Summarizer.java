package dev.novera.trainer.memory;

import java.util.List;

public interface Summarizer {
    String summarize(List<Message> dropped);
}
