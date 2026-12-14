package dev.novera.trainer.tools;

import java.util.Map;

public record ToolCall(String name, Map<String, Object> args) {
    public ToolCall {
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("name");
        }
        args = args == null ? Map.of() : Map.copyOf(args);
    }
}
