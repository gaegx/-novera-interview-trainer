package dev.novera.trainer.algorithms.select;

/**
 * Бинарный поиск нижней границы: первый индекс в неубывающем массиве, где значение {@code >= target}.
 * <p>
 * Если все элементы меньше {@code target}, верните {@code sorted.length}.
 * Пустой массив для любого target даёт {@code 0}.
 * <p>
 * Примеры для {@code [1,2,2,3]}:
 * <ul>
 *   <li>{@code target 2} → {@code 1}</li>
 *   <li>{@code target 0} → {@code 0}</li>
 *   <li>{@code target 4} → {@code 4}</li>
 * </ul>
 * Ограничения: длина до 10<sup>5</sup>, массив отсортирован по неубыванию.
 * <p>
 * Цель: время O(log n), память O(1).
 */
public final class LowerBound {

    public static int lowerBound(int[] sorted, int target) {
        throw new UnsupportedOperationException("exercise");
    }
}
