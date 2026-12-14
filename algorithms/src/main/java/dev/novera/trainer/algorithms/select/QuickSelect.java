package dev.novera.trainer.algorithms.select;

import java.util.concurrent.ThreadLocalRandom;

/**
 * {@code k}-й по возрастанию элемент (k считается с 1) без полной сортировки.
 * <p>
 * {@code k = 1} — минимум, {@code k = nums.length} — максимум. Дубликаты учитываются как отдельные элементы:
 * в {@code [2,2]} второй по порядку тоже {@code 2}. Исходный массив не меняется.
 * {@code k} вне диапазона — {@link IllegalArgumentException}.
 * <p>
 * Примеры:
 * <ul>
 *   <li>{@code kthSmallest([3,2,1,5,6,4], 2) = 2}</li>
 *   <li>{@code kthSmallest([3,2,3,1,2,4,5,5,6], 4) = 3}</li>
 * </ul>
 * Ограничения: длина от 1 до 10<sup>5</sup>.
 * <p>
 * Цель: QuickSelect со случайным опорным элементом. Среднее время O(n), худшее O(n²), дополнительная память O(n) на копию.
 */
public final class QuickSelect {

    public static int kthSmallest(int[] nums, int k) {
        throw new UnsupportedOperationException("exercise");
    }



}
