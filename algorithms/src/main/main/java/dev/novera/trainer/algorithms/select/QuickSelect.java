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
    private QuickSelect() {
    }

    public static int kthSmallest(int[] nums, int k) {
        if (k < 1 || k > nums.length) {
            throw new IllegalArgumentException("k");
        }
        int[] copy = nums.clone();
        return select(copy, 0, copy.length - 1, k - 1);
    }

    private static int select(int[] values, int left, int right, int target) {
        ThreadLocalRandom random = ThreadLocalRandom.current();
        while (left <= right) {
            int pivot = partition(values, left, right, random.nextInt(left, right + 1));
            if (pivot == target) {
                return values[pivot];
            }
            if (pivot < target) {
                left = pivot + 1;
            } else {
                right = pivot - 1;
            }
        }
        throw new IllegalStateException("select");
    }

    private static int partition(int[] values, int left, int right, int pivotIndex) {
        int pivot = values[pivotIndex];
        swap(values, pivotIndex, right);
        int store = left;
        for (int index = left; index < right; index++) {
            if (values[index] < pivot) {
                swap(values, store, index);
                store++;
            }
        }
        swap(values, store, right);
        return store;
    }

    private static void swap(int[] values, int i, int j) {
        int tmp = values[i];
        values[i] = values[j];
        values[j] = tmp;
    }
}
