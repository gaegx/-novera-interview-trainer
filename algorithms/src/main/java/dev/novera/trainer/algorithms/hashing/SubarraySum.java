package dev.novera.trainer.algorithms.hashing;

import java.util.HashMap;
import java.util.Map;

/**
 * Непрерывный подмассив с суммой {@code target}.
 * <p>
 * Верните включительные индексы {@code [left, right]}. Если подходящих несколько, нужен самый ранний правый конец,
 * а при равенстве — самый длинный (самый ранний левый). Если такого подмассива нет, верните пустой массив.
 * Числа могут быть отрицательными и нулевыми, поэтому двух указателей по окну недостаточно.
 * <p>
 * Примеры:
 * <ul>
 *   <li>{@code find([1,2,3], 3) = [0,1]}</li>
 *   <li>{@code find([1,2,3], 5) = [1,2]}</li>
 *   <li>{@code find([1,2,3], 7) = []}</li>
 * </ul>
 * Ограничения: длина до 10<sup>5</sup>.
 * <p>
 * Цель: префиксные суммы и хеш-таблица, время O(n), память O(n).
 */
public final class SubarraySum {

    public static int[] find(int[] nums, int target) {
        throw new UnsupportedOperationException("exercise");
    }
}
