package dev.novera.trainer.algorithms.trees;

import dev.novera.trainer.algorithms.support.TreeNode;

/**
 * Зеркально отразить бинарное дерево на месте: поменять местами левое и правое поддерево в каждом узле.
 * <p>
 * Пустое дерево остаётся пустым. Метод возвращает тот же корень.
 * <p>
 * Пример: дерево {@code 1 / 2,3 / 4} становится {@code 1 / 3,2 / (у 2 правый ребёнок 4)}.
 * <p>
 * Ограничения: до 10<sup>4</sup> узлов.
 * <p>
 * Цель: обход в глубину, время O(n), память O(h) на стек рекурсии.
 */
public final class MirrorBinaryTree {
    private MirrorBinaryTree() {
    }

    public static TreeNode mirror(TreeNode root) {
        if (root == null) {
            return null;
        }
        TreeNode left = root.left;
        root.left = mirror(root.right);
        root.right = mirror(left);
        return root;
    }
}
