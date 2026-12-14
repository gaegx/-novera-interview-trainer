package dev.novera.trainer.algorithms.window;

import java.util.HashMap;
import java.util.Map;

/**
 * Длина самой длинной подстроки без повторяющихся символов.
 * <p>
 * Подстрока непрерывна. {@code "abcabcbb"} → {@code 3} ({@code "abc"}), {@code "bbbbb"} → {@code 1},
 * пустая строка → {@code 0}.
 * <p>
 * Ограничения: длина до 10<sup>5</sup>, символы — печатные ASCII.
 * <p>
 * Цель: скользящее окно и хеш-таблица последних индексов, время O(n), память O(алфавит).
 */
public final class LongestSubstring {
    private LongestSubstring() {
    }

    public static int lengthOfLongest(String text) {
        Map<Character, Integer> last = new HashMap<>();
        int best = 0;
        int left = 0;
        for (int right = 0; right < text.length(); right++) {
            char current = text.charAt(right);
            if (last.containsKey(current)) {
                left = Math.max(left, last.get(current) + 1);
            }
            last.put(current, right);
            best = Math.max(best, right - left + 1);
        }
        return best;
    }
}
