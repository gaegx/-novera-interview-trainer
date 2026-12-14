package dev.novera.trainer.algorithms.hashing;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class TwoSumTest {

    @Test
    void returnsEarlierAndLaterIndex() {
        assertThat(TwoSum.twoSum(new int[]{2, 7, 11, 15}, 9)).containsExactly(0, 1);
        assertThat(TwoSum.twoSum(new int[]{3, 2, 4}, 6)).containsExactly(1, 2);
        assertThat(TwoSum.twoSum(new int[]{3, 3}, 6)).containsExactly(0, 1);
    }

    @Test
    void handlesNegativesAndRejectsMissingPair() {
        assertThat(TwoSum.twoSum(new int[]{-1, -2, -3, -4, -5}, -8)).containsExactly(2, 4);
        assertThat(TwoSum.twoSum(new int[]{0, 4, 3, 0}, 0)).containsExactly(0, 3);
        assertThatThrownBy(() -> TwoSum.twoSum(new int[]{1, 2, 3}, 100))
                .isInstanceOf(IllegalArgumentException.class);
    }
}

class AnagramGroupsTest {

    @Test
    void groupsByFirstSeenKeyAndKeepsWordOrder() {
        assertThat(AnagramGroups.group(new String[]{"eat", "tea", "tan", "ate", "nat", "bat"}))
                .containsExactly(
                        List.of("eat", "tea", "ate"),
                        List.of("tan", "nat"),
                        List.of("bat"));
    }

    @Test
    void emptyWordsShareAGroupAndEmptyInputIsEmpty() {
        assertThat(AnagramGroups.group(new String[]{"", "", "a"})).containsExactly(List.of("", ""), List.of("a"));
        assertThat(AnagramGroups.group(new String[]{})).isEmpty();
        assertThat(AnagramGroups.group(new String[]{"ab", "ba", "ab"})).containsExactly(List.of("ab", "ba", "ab"));
    }
}

class SubarraySumTest {

    @Test
    void returnsEarliestEndingWindow() {
        assertThat(SubarraySum.find(new int[]{1, 2, 3}, 3)).containsExactly(0, 1);
        assertThat(SubarraySum.find(new int[]{1, 2, 3}, 5)).containsExactly(1, 2);
        assertThat(SubarraySum.find(new int[]{1, 2, 3}, 6)).containsExactly(0, 2);
        assertThat(SubarraySum.find(new int[]{-1, 1, 2}, 2)).containsExactly(0, 2);
    }

    @Test
    void missingAndEmptyAndZeros() {
        assertThat(SubarraySum.find(new int[]{1, 2, 3}, 7)).isEmpty();
        assertThat(SubarraySum.find(new int[]{}, 0)).isEmpty();
        assertThat(SubarraySum.find(new int[]{0, 0}, 0)).containsExactly(0, 0);
        assertThat(SubarraySum.find(new int[]{1, -1, 0}, 0)).containsExactly(0, 1);
    }
}

class UniqueAndDuplicatesTest {

    @Test
    void splitsByFirstAppearance() {
        UniqueAndDuplicates.Split split = UniqueAndDuplicates.split(new int[]{1, 2, 1, 3, 2, 4});
        assertThat(split.unique()).containsExactly(3, 4);
        assertThat(split.duplicates()).containsExactly(1, 2);
    }

    @Test
    void allUniqueAllSameAndEmpty() {
        assertThat(UniqueAndDuplicates.split(new int[]{1, 2, 3}).unique()).containsExactly(1, 2, 3);
        assertThat(UniqueAndDuplicates.split(new int[]{1, 2, 3}).duplicates()).isEmpty();
        UniqueAndDuplicates.Split same = UniqueAndDuplicates.split(new int[]{7, 7, 7});
        assertThat(same.unique()).isEmpty();
        assertThat(same.duplicates()).containsExactly(7);
        assertThat(UniqueAndDuplicates.split(new int[]{}).unique()).isEmpty();
    }
}
