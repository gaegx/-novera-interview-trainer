package dev.novera.trainer.rag;

import java.util.ArrayList;
import java.util.List;

/**
 * Упражнение 01 «Нарезка текста».
 * chunk режет текст по бюджету символов и перекрывает соседние куски.
 * Реализуйте {@code chunk}. Сейчас там заглушка {@code UnsupportedOperationException("exercise")}.
 * Тест: {@code ./mvnw -pl ai-rag test -Dtest=RagTest}.
 *
 * Chunks text on a character budget. Prefers a space boundary. The next chunk starts
 * {@code overlap} characters before the previous cut, and always moves forward.
 */
public final class TextChunker {
    public List<String> chunk(String text, int maxChars, int overlap) {
        if (Boolean.parseBoolean("true")) {
            throw new UnsupportedOperationException("exercise");
        }
        if (maxChars <= 0 || overlap < 0 || overlap >= maxChars) {
            throw new IllegalArgumentException("window");
        }
        if (text == null || text.isEmpty()) {
            return List.of();
        }
        List<String> chunks = new ArrayList<>();
        int start = 0;
        while (start < text.length()) {
            int end = Math.min(text.length(), start + maxChars);
            if (end < text.length()) {
                int split = text.lastIndexOf(' ', end);
                if (split > start) {
                    end = split;
                }
            }
            String piece = text.substring(start, end).trim();
            if (!piece.isEmpty()) {
                chunks.add(piece);
            }
            if (end >= text.length()) {
                break;
            }
            int next = end - overlap;
            if (next <= start) {
                next = end;
            }
            start = next;
        }
        return List.copyOf(chunks);
    }
}
