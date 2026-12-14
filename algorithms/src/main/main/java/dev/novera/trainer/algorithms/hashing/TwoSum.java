package dev.novera.trainer.algorithms.hashing;

import java.util.HashMap;
import java.util.Map;

/**
 * Индексы двух разных элементов, сумма которых равна {@code target}.
 * <p>
 * Ровно одна такая пара. Один и тот же индекс дважды использовать нельзя, даже если {@code 2 * nums[i] == target}.
 * Ответ — индексы в порядке возрастания. Если пары нет, бросьте {@link IllegalArgumentException}.
 * <p>
 * Примеры:
 * <ul>
 *   <li>{@code twoSum([2,7,11,15], 9) = [0,1]}</li>
 *   <li>{@code twoSum([3,3], 6) = [0,1]}</li>
 *   <li>{@code twoSum([3,2,4], 6) = [1,2]}</li>
 * </ul>
 * Ограничения: длина от 2 до 10<sup>4</sup>.
 * <p>
 * Цель: время O(n), память O(n) на хеш-таблицу «значение → индекс».
 */
public final class TwoSum {
    private TwoSum() {
    }

    public static int[] twoSum(int[] nums, int target) {
        Map<Integer, Integer> seen = new HashMap<>();
        for (int index = 0; index < nums.length; index++) {
            Integer earlier = seen.get(target - nums[index]);
            if (earlier != null) {
                return new int[]{earlier, index};
            }
            seen.put(nums[index], index);
        }
        throw new IllegalArgumentException("no pair");
    }
}
