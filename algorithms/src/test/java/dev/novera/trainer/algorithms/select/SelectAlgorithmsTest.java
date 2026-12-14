package dev.novera.trainer.algorithms.select;

import org.junit.jupiter.api.Test;

import java.util.Arrays;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class QuickSelectTest {

    @Test
    void findsKthWithoutMutatingInput() {
        int[] nums = {3, 2, 1, 5, 6, 4};
        assertThat(QuickSelect.kthSmallest(nums, 2)).isEqualTo(2);
        assertThat(nums).containsExactly(3, 2, 1, 5, 6, 4);
        assertThat(QuickSelect.kthSmallest(new int[]{3, 2, 3, 1, 2, 4, 5, 5, 6}, 4)).isEqualTo(3);
        assertThat(QuickSelect.kthSmallest(new int[]{7}, 1)).isEqualTo(7);
        assertThat(QuickSelect.kthSmallest(new int[]{2, 2, 2}, 2)).isEqualTo(2);
    }

    @Test
    void matchesFullSortOnEdgesAndRejectsBadK() {
        int[] nums = {9, -1, 4, 4, 0, 8, -3};
        int[] sorted = nums.clone();
        Arrays.sort(sorted);
        assertThat(QuickSelect.kthSmallest(nums, 1)).isEqualTo(sorted[0]);
        assertThat(QuickSelect.kthSmallest(nums, nums.length)).isEqualTo(sorted[sorted.length - 1]);
        assertThat(QuickSelect.kthSmallest(nums, 4)).isEqualTo(sorted[3]);
        assertThatThrownBy(() -> QuickSelect.kthSmallest(nums, 0)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> QuickSelect.kthSmallest(nums, nums.length + 1)).isInstanceOf(IllegalArgumentException.class);
    }
}

class LowerBoundTest {

    @Test
    void firstIndexNotLessThanTarget() {
        int[] sorted = {1, 2, 2, 3};
        assertThat(LowerBound.lowerBound(sorted, 2)).isEqualTo(1);
        assertThat(LowerBound.lowerBound(sorted, 0)).isZero();
        assertThat(LowerBound.lowerBound(sorted, 4)).isEqualTo(4);
        assertThat(LowerBound.lowerBound(sorted, 3)).isEqualTo(3);
        assertThat(LowerBound.lowerBound(new int[]{}, 1)).isZero();
        assertThat(LowerBound.lowerBound(new int[]{5, 5, 5}, 5)).isZero();
        assertThat(LowerBound.lowerBound(new int[]{-2, 0, 4}, -2)).isZero();
    }
}
