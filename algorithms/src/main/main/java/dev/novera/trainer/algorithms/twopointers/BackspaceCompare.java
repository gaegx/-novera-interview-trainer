package dev.novera.trainer.algorithms.twopointers;

/**
 * Равны ли две строки после обработки символа {@code '#'} как Backspace.
 * <p>
 * {@code '#'} удаляет предыдущий ещё не удалённый символ. Лишний {@code '#'} в начале ничего не удаляет.
 * Сравнивать нужно результат, а не исходный текст: {@code "ab#c"} и {@code "ad#c"} оба дают {@code "ac"}.
 * <p>
 * Примеры:
 * <ul>
 *   <li>{@code compare("ab#c", "ad#c") = true}</li>
 *   <li>{@code compare("a#c", "b") = false}</li>
 *   <li>{@code compare("a##c", "#a#c") = true}</li>
 * </ul>
 * Ограничения: длины до 10<sup>5</sup>, символы — строчные латинские и {@code '#'}.
 * <p>
 * Цель: время O(n), дополнительная память O(1) — два указателя с конца, без сборки новых строк.
 */
public final class BackspaceCompare {
    private BackspaceCompare() {
    }

    public static boolean compare(String left, String right) {
        int i = left.length() - 1;
        int j = right.length() - 1;
        while (i >= 0 || j >= 0) {
            i = next(left, i);
            j = next(right, j);
            if (i < 0 && j < 0) {
                return true;
            }
            if (i < 0 || j < 0 || left.charAt(i) != right.charAt(j)) {
                return false;
            }
            i--;
            j--;
        }
        return true;
    }

    private static int next(String text, int index) {
        int skip = 0;
        while (index >= 0) {
            if (text.charAt(index) == '#') {
                skip++;
                index--;
            } else if (skip > 0) {
                skip--;
                index--;
            } else {
                return index;
            }
        }
        return -1;
    }
}
