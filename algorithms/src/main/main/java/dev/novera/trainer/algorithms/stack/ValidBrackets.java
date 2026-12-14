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

    private ValidBrackets() {
    }

    public static boolean isValid(String text) {
        Deque<Character> stack = new ArrayDeque<>();
        for (int index = 0; index < text.length(); index++) {
            char current = text.charAt(index);
            Character opener = PAIRS.get(current);
            if (opener == null) {
                stack.push(current);
            } else if (stack.isEmpty() || stack.pop() != opener) {
                return false;
            }
        }
        return stack.isEmpty();
    }
}
