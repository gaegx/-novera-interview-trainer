package dev.novera.trainer.memory;

public record Message(Role role, String text) {
    public Message {
        if (role == null || text == null) {
            throw new IllegalArgumentException("message");
        }
    }

    public enum Role {
        SYSTEM, SUMMARY, USER, ASSISTANT, MEMORY, EPISODE
    }
}
