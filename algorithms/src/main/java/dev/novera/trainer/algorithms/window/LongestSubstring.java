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

    public static int lengthOfLongest(String text) {
        throw new UnsupportedOperationException("exercise");
    }
}
