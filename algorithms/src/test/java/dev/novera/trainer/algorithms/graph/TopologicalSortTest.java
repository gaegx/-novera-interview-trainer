package dev.novera.trainer.algorithms.graph;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class TopologicalSortTest {

    @Test
    void ordersByKahnWithSmallestReadyVertexFirst() {
        assertThat(TopologicalSort.sort(3, new int[][]{{0, 1}, {1, 2}})).containsExactly(0, 1, 2);
        assertThat(TopologicalSort.sort(3, new int[][]{{0, 2}, {1, 2}})).containsExactly(0, 1, 2);
        assertThat(TopologicalSort.sort(1, new int[0][])).containsExactly(0);
        assertThat(TopologicalSort.sort(0, new int[0][])).isEmpty();
        assertThat(TopologicalSort.sort(4, new int[][]{{3, 1}, {2, 0}, {1, 0}})).containsExactly(2, 3, 1, 0);
    }

    @Test
    void cycleAndSelfLoopFail() {
        assertThatThrownBy(() -> TopologicalSort.sort(2, new int[][]{{0, 1}, {1, 0}}))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> TopologicalSort.sort(1, new int[][]{{0, 0}}))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
