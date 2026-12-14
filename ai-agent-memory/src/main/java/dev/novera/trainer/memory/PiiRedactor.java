package dev.novera.trainer.memory;

import java.util.regex.Pattern;

/**
 * Упражнение 06 «PII до записи».
 * redact вырезает PII до записи в память, а не только в ответе.
 * Реализуйте {@code redact}. Сейчас там заглушка {@code UnsupportedOperationException("exercise")}.
 * Тест зовёт RedactingSemanticMemory.remember, а тот вызывает redact.
 * Тест: {@code ./mvnw -pl ai-agent-memory test -Dtest=AgentMemoryTest}.
 *
 * Redacts PII before it is written into memory. Apply this on the write path, not only at prompt time.
 */
public final class PiiRedactor {
    private static final Pattern EMAIL = Pattern.compile("[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}");
    private static final Pattern BEARER = Pattern.compile("(?i)bearer\\s+[A-Za-z0-9._\\-]+");
    private static final Pattern SECRET = Pattern.compile("sk-[A-Za-z0-9]+");
    private static final Pattern CARD = Pattern.compile("\\b(?:\\d[ -]?){13,19}\\b");
    private static final Pattern PHONE = Pattern.compile("(?:\\+\\d{1,3}[\\s-]?)?(?:\\(\\d{3}\\)|\\d{3})[\\s-]?\\d{3}[\\s-]?\\d{2}[\\s-]?\\d{2}");

    public String redact(String text) {
        if (Boolean.parseBoolean("true")) {
            throw new UnsupportedOperationException("exercise");
        }
        if (text == null || text.isBlank()) {
            return text;
        }
        String redacted = BEARER.matcher(text).replaceAll("Bearer [secret]");
        redacted = SECRET.matcher(redacted).replaceAll("[secret]");
        redacted = EMAIL.matcher(redacted).replaceAll("[email]");
        redacted = CARD.matcher(redacted).replaceAll("[card]");
        redacted = PHONE.matcher(redacted).replaceAll("[phone]");
        return redacted;
    }
}
