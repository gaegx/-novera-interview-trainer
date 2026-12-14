package dev.novera.trainer.algorithms.twopointers;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class CompressToRangesTest {

    @Test
    void collapsesAdjacentNumbersAndKeepsGaps() {
        assertThat(CompressToRanges.compress(new int[]{1, 2, 3, 5, 7, 8, 9})).isEqualTo("1-3,5,7-9");
        assertThat(CompressToRanges.compress(new int[]{1, 3})).isEqualTo("1,3");
        assertThat(CompressToRanges.compress(new int[]{1, 2})).isEqualTo("1-2");
    }

    @Test
    void handlesEmptySingleAndNegatives() {
        assertThat(CompressToRanges.compress(new int[]{})).isEmpty();
        assertThat(CompressToRanges.compress(new int[]{5})).isEqualTo("5");
        assertThat(CompressToRanges.compress(new int[]{-2, -1, 0, 2})).isEqualTo("-2-0,2");
    }
}
