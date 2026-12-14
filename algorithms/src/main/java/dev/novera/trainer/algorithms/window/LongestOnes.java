package dev.novera.trainer.algorithms.window;

/**
 * Самый длинный непрерывный отрезок из единиц, если можно заменить не больше {@code k} нулей на единицы.
 * <p>
 * Массив состоит из {@code 0} и {@code 1}. При {@code k = 0} это просто самая длинная серия единиц.
 * Пустой массив даёт {@code 0}.
 * <p>
 * Примеры:
 * <ul>
 *   <li>{@code longest([1,1,0,1,1,1], 0) = 3}</li>
 *   <li>{@code longest([1,1,0,1,1,1], 1) = 6}</li>
 *   <li>{@code longest([0,0,0], 2) = 2}</li>
 * </ul>
 * Ограничения: длина до 10<sup>5</sup>, {@code k >= 0}.
 * <p>
 * Цель: скользящее окно, время O(n), память O(1).
 */
public final class LongestOnes {
    private LongestOnes() {
    }

    public static int longest(int[] nums, int flips) {
        int left = 0;
        int zeros = 0;
        int best = 0;
        for (int right = 0; right < nums.length; right++) {
            if (nums[right] == 0) {
                zeros++;
            }
            while (zeros > flips) {
                if (nums[left] == 0) {
                    zeros--;
                }
                left++;
            }
            best = Math.max(best, right - left + 1);
        }
        return best;
    }
}
