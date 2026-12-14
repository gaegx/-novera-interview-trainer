package dev.novera.trainer.algorithms.twopointers;

/**
 * Сжатие отсортированного массива целых в строку диапазонов.
 * <p>
 * Соседние числа, которые идут подряд ({@code prev + 1}), схлопываются в {@code start-end}.
 * Одиночное число остаётся без дефиса. Куски разделяются запятой без пробела.
 * <p>
 * Примеры:
 * <ul>
 *   <li>{@code [1,2,3,5,7,8,9]} → {@code "1-3,5,7-9"}</li>
 *   <li>{@code [5]} → {@code "5"}</li>
 *   <li>{@code []} → {@code ""}</li>
 * </ul>
 * Ограничения: массив строго возрастающий, длина до 10<sup>4</sup>, числа помещаются в {@code int}.
 * <p>
 * Цель: один проход, время O(n), дополнительная память O(1) помимо результата.
 */
public final class CompressToRanges {
    private CompressToRanges() {
    }

    public static String compress(int[] sorted) {
        if (sorted.length == 0) {
            return "";
        }
        StringBuilder out = new StringBuilder();
        int start = sorted[0];
        int previous = sorted[0];
        for (int index = 1; index < sorted.length; index++) {
            if (sorted[index] == previous + 1) {
                previous = sorted[index];
                continue;
            }
            append(out, start, previous);
            start = sorted[index];
            previous = sorted[index];
        }
        append(out, start, previous);
        return out.toString();
    }

    private static void append(StringBuilder out, int start, int end) {
        if (!out.isEmpty()) {
            out.append(',');
        }
        out.append(start);
        if (start != end) {
            out.append('-').append(end);
        }
    }
}
