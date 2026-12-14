package dev.novera.trainer.algorithms.intervals;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;

/**
 * Слить пересекающиеся отрезки.
 * <p>
 * Каждый отрезок задан парой {@code [start, end]} включительно. Отрезки, которые касаются концами
 * ({@code [1,2]} и {@code [2,3]}), тоже сливаются. Вложенный отрезок поглощается внешним.
 * Исходный массив не меняется. Результат отсортирован по началу.
 * <p>
 * Примеры:
 * <ul>
 *   <li>{@code [[1,3],[2,6],[8,10],[15,18]]} → {@code [[1,6],[8,10],[15,18]]}</li>
 *   <li>{@code [[1,4],[4,5]]} → {@code [[1,5]]}</li>
 *   <li>{@code []} → пустой массив</li>
 * </ul>
 * Ограничения: до 10<sup>4</sup> отрезков, {@code start <= end}.
 * <p>
 * Цель: сортировка и один проход, время O(n log n), память O(n) на ответ.
 */
public final class MergeIntervals {

    public static int[][] merge(int[][] intervals) {
        throw new UnsupportedOperationException("exercise");
    }
}
