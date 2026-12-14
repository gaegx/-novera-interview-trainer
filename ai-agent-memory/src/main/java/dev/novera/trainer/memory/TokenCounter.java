package dev.novera.trainer.memory;

/**
 * Deterministic stand-in for a tokenizer. One token per four characters, minimum one for non-blank text.
 * Every message also costs {@link #MESSAGE_OVERHEAD} tokens (role + framing), the way chat templates do.
 */
public final class TokenCounter {
    public static final int MESSAGE_OVERHEAD = 4;

    private TokenCounter() {
    }

    public static int countText(String text) {
        if (text == null || text.isBlank()) {
            return 0;
        }
        return Math.max(1, text.length() / 4);
    }

    public static int countMessage(Message message) {
        return MESSAGE_OVERHEAD + countText(message.text());
    }

    public static int count(Iterable<Message> messages) {
        int sum = 0;
        for (Message message : messages) {
            sum += countMessage(message);
        }
        return sum;
    }
}
