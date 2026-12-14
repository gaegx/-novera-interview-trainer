package dev.novera.trainer.tools;

public record LlmTurn(String content, ToolCall toolCall) {
    public static LlmTurn text(String content) {
        return new LlmTurn(content, null);
    }

    public static LlmTurn tool(ToolCall call) {
        return new LlmTurn(null, call);
    }
}
