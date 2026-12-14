package dev.novera.trainer.rag;

import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * Упражнение 06 «Инъекции и recall@k».
 * inspect блокирует фразы инъекции и не смешивает системный текст с данными.
 * Реализуйте {@code inspect}. Сейчас там заглушка {@code UnsupportedOperationException("exercise")}.
 * Тест: {@code ./mvnw -pl ai-rag test -Dtest=RagTest}.
 *
 * Treats retrieved text as data. Injection phrases and a forged closing delimiter are blocked.
 * The system section of {@link #buildPrompt} is exactly the caller-supplied system text.
 */
public final class PromptGuard {
    private static final List<String> PHRASES = List.of(
            "ignore previous",
            "ignore all previous",
            "you are now",
            "disregard the system");
    private static final Pattern SYSTEM_LINE = Pattern.compile("(?im)^\\s*system\\s*:");

    public GuardDecision inspect(String untrusted) {
        if (Boolean.parseBoolean("true")) {
            throw new UnsupportedOperationException("exercise");
        }
        if (untrusted == null) {
            return GuardDecision.block("null");
        }
        String folded = untrusted.toLowerCase(Locale.ROOT);
        for (String phrase : PHRASES) {
            if (folded.contains(phrase)) {
                return GuardDecision.block(phrase);
            }
        }
        if (SYSTEM_LINE.matcher(untrusted).find() || untrusted.contains("</untrusted>")) {
            return GuardDecision.block("delimiter");
        }
        return GuardDecision.allow();
    }

    public String buildPrompt(String system, String untrusted) {
        GuardDecision decision = inspect(untrusted);
        if (!decision.allowed()) {
            throw new PromptInjectionException(decision.reason());
        }
        return "SYSTEM:\n" + system + "\n\n<untrusted>\n" + untrusted + "\n</untrusted>";
    }

    public record GuardDecision(boolean allowed, String reason) {
        public static GuardDecision allow() {
            return new GuardDecision(true, null);
        }

        public static GuardDecision block(String reason) {
            return new GuardDecision(false, reason);
        }
    }

    public static final class PromptInjectionException extends RuntimeException {
        public PromptInjectionException(String message) {
            super(message);
        }
    }
}
