package dev.novera.trainer.algorithms.intervals;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class MergeIntervalsTest {

    @Test
    void mergesOverlapsTouchesAndContained() {
        assertThat(MergeIntervals.merge(new int[][]{{1, 3}, {2, 6}, {8, 10}, {15, 18}}))
                .isDeepEqualTo(new int[][]{{1, 6}, {8, 10}, {15, 18}});
        assertThat(MergeIntervals.merge(new int[][]{{1, 4}, {4, 5}})).isDeepEqualTo(new int[][]{{1, 5}});
        assertThat(MergeIntervals.merge(new int[][]{{1, 4}, {0, 2}, {3, 5}})).isDeepEqualTo(new int[][]{{0, 5}});
        assertThat(MergeIntervals.merge(new int[][]{{1, 4}, {2, 3}})).isDeepEqualTo(new int[][]{{1, 4}});
    }

    @Test
    void keepsInputAndHandlesEdges() {
        int[][] input = {{5, 6}, {1, 2}};
        assertThat(MergeIntervals.merge(input)).isDeepEqualTo(new int[][]{{1, 2}, {5, 6}});
        assertThat(input).isDeepEqualTo(new int[][]{{5, 6}, {1, 2}});
        assertThat(MergeIntervals.merge(new int[0][])).isEmpty();
        assertThat(MergeIntervals.merge(new int[][]{{-3, -1}, {-2, 0}})).isDeepEqualTo(new int[][]{{-3, 0}});
        assertThat(MergeIntervals.merge(new int[][]{{1, 1}, {1, 1}})).isDeepEqualTo(new int[][]{{1, 1}});
    }
}
