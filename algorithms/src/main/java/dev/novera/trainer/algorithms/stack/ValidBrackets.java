package dev.novera.trainer.algorithms.stack;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Map;

/**
 * Правильно ли расставлены скобки {@code ()[]{}}.
 * <p>
 * Каждая закрывающая скобка закрывает ближайшую ещё открытую того же вида.
 * Пустая строка считается правильной. Лишняя закрывающая или незакрытая открывающая — нет.
 * <p>
 * Примеры:
 * <ul>
 *   <li>{@code isValid("()[]{}") = true}</li>
 *   <li>{@code isValid("(]") = false}</li>
 *   <li>{@code isValid("([)]") = false}</li>
 *   <li>{@code isValid("{[]}") = true}</li>
 * </ul>
 * Ограничения: длина до 10<sup>4</sup>, только шесть видов скобок.
 * <p>
 * Цель: стек, время O(n), память O(n).
 */
public final class ValidBrackets {
    private static final Map<Character, Character> PAIRS = Map.of(')', '(', ']', '[', '}', '{');


    public static boolean isValid(String text) {
        throw new UnsupportedOperationException("exercise");
    }
}
