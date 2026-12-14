package dev.novera.trainer.algorithms.support;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.Queue;

/** Узел бинарного дерева. {@code null} в {@link #of} означает отсутствие ребёнка. */
public final class TreeNode {
    public int val;
    public TreeNode left;
    public TreeNode right;

    public TreeNode(int val) {
        this.val = val;
    }

    public static TreeNode of(Integer... levelOrder) {
        if (levelOrder.length == 0 || levelOrder[0] == null) {
            return null;
        }
        TreeNode root = new TreeNode(levelOrder[0]);
        Queue<TreeNode> queue = new ArrayDeque<>();
        queue.add(root);
        int index = 1;
        while (!queue.isEmpty() && index < levelOrder.length) {
            TreeNode node = queue.remove();
            if (index < levelOrder.length && levelOrder[index] != null) {
                node.left = new TreeNode(levelOrder[index]);
                queue.add(node.left);
            }
            index++;
            if (index < levelOrder.length && levelOrder[index] != null) {
                node.right = new TreeNode(levelOrder[index]);
                queue.add(node.right);
            }
            index++;
        }
        return root;
    }

    /** Прямой обход, {@code null} на месте отсутствующего ребёнка — структура однозначна. */
    public static List<Integer> preorder(TreeNode node) {
        List<Integer> values = new ArrayList<>();
        walk(node, values);
        return values;
    }

    private static void walk(TreeNode node, List<Integer> values) {
        if (node == null) {
            values.add(null);
            return;
        }
        values.add(node.val);
        walk(node.left, values);
        walk(node.right, values);
    }
}
