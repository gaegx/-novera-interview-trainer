package dev.novera.trainer.tools;

public record LlmMessage(String role, String content) {
    public static LlmMessage user(String content) {
        return new LlmMessage("user", content);
    }

    public static LlmMessage tool(String content) {
        return new LlmMessage("tool", content);
    }
}
