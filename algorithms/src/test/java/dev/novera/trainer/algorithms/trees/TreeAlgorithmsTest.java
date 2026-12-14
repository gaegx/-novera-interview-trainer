package dev.novera.trainer.algorithms.trees;

import dev.novera.trainer.algorithms.support.TreeNode;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class MirrorBinaryTreeTest {

    @Test
    void swapsChildrenRecursively() {
        TreeNode root = TreeNode.of(1, 2, 3, 4);
        assertThat(MirrorBinaryTree.mirror(root)).isSameAs(root);
        assertThat(TreeNode.preorder(root)).containsExactly(1, 3, null, null, 2, null, 4, null, null);
        assertThat(MirrorBinaryTree.mirror(null)).isNull();
        assertThat(TreeNode.preorder(MirrorBinaryTree.mirror(TreeNode.of(1)))).containsExactly(1, null, null);
    }
}

class FloodFillTest {

    @Test
    void paintsConnectedComponent() {
        int[][] image = {{1, 1, 1}, {1, 1, 0}, {1, 0, 1}};
        assertThat(FloodFill.fill(image, 1, 1, 2)).isSameAs(image);
        assertThat(image).isDeepEqualTo(new int[][]{{2, 2, 2}, {2, 2, 0}, {2, 0, 1}});
    }

    @Test
    void sameColorIsANoOpAndSingleCellFills() {
        int[][] image = {{1, 1}, {1, 0}};
        FloodFill.fill(image, 0, 0, 1);
        assertThat(image).isDeepEqualTo(new int[][]{{1, 1}, {1, 0}});
        int[][] one = {{0}};
        FloodFill.fill(one, 0, 0, 9);
        assertThat(one).isDeepEqualTo(new int[][]{{9}});
    }
}

class KnightShortestPathTest {

    @Test
    void shortestKnightMovesOnEmptyBoard() {
        assertThat(KnightShortestPath.shortest(8, new int[0][], new int[]{0, 0}, new int[]{0, 0})).isZero();
        assertThat(KnightShortestPath.shortest(8, new int[0][], new int[]{0, 0}, new int[]{2, 1})).isEqualTo(1);
        assertThat(KnightShortestPath.shortest(8, new int[0][], new int[]{0, 0}, new int[]{4, 2})).isEqualTo(2);
        assertThat(KnightShortestPath.shortest(8, new int[0][], new int[]{0, 0}, new int[]{1, 1})).isEqualTo(4);
        assertThat(KnightShortestPath.shortest(8, new int[0][], new int[]{0, 0}, new int[]{3, 3})).isEqualTo(2);
    }

    @Test
    void obstaclesAndBlockedEnds() {
        assertThat(KnightShortestPath.shortest(8, new int[][]{{1, 2}, {2, 1}}, new int[]{0, 0}, new int[]{4, 2})).isEqualTo(-1);
        assertThat(KnightShortestPath.shortest(8, new int[][]{{2, 1}}, new int[]{0, 0}, new int[]{2, 1})).isEqualTo(-1);
        assertThat(KnightShortestPath.shortest(5, new int[][]{{1, 2}, {2, 1}}, new int[]{0, 0}, new int[]{4, 4})).isEqualTo(-1);
        assertThat(KnightShortestPath.shortest(3, new int[0][], new int[]{0, 0}, new int[]{1, 1})).isEqualTo(-1);
        assertThat(KnightShortestPath.shortest(8, new int[][]{{1, 2}}, new int[]{0, 0}, new int[]{2, 1})).isEqualTo(1);
    }
}
