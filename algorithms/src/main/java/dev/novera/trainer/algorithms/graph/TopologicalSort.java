package dev.novera.trainer.algorithms.graph;

import java.util.ArrayList;
import java.util.List;
import java.util.PriorityQueue;

/**
 * Топологическая сортировка ориентированного графа алгоритмом Кана, с обнаружением цикла.
 * <p>
 * Вершины — {@code 0 .. n-1}. Ребро {@code [from, to]} значит «сначала from, потом to».
 * Если есть несколько допустимых порядков, среди вершин с нулевой входящей степенью берите меньший номер:
 * порядок тогда однозначный. Если в графе цикл (в том числе петля), бросьте {@link IllegalArgumentException}.
 * Дубликатов рёбер нет.
 * <p>
 * Примеры:
 * <ul>
 *   <li>{@code n = 3}, рёбра {@code [0,1],[1,2]} → {@code [0,1,2]}</li>
 *   <li>{@code n = 3}, рёбра {@code [0,2],[1,2]} → {@code [0,1,2]}</li>
 *   <li>{@code [0,1],[1,0]} → исключение</li>
 * </ul>
 * Ограничения: {@code n} до 10<sup>4</sup>, рёбер до 10<sup>5</sup>.
 * <p>
 * Цель: BFS по входящим степеням, время O((n + m) log n) из-за очереди с приоритетом, память O(n + m).
 */
public final class TopologicalSort {
    private TopologicalSort() {
    }

    public static List<Integer> sort(int n, int[][] edges) {
        List<List<Integer>> graph = new ArrayList<>();
        int[] indegree = new int[n];
        for (int vertex = 0; vertex < n; vertex++) {
            graph.add(new ArrayList<>());
        }
        for (int[] edge : edges) {
            graph.get(edge[0]).add(edge[1]);
            indegree[edge[1]]++;
        }
        PriorityQueue<Integer> ready = new PriorityQueue<>();
        for (int vertex = 0; vertex < n; vertex++) {
            if (indegree[vertex] == 0) {
                ready.add(vertex);
            }
        }
        List<Integer> order = new ArrayList<>();
        while (!ready.isEmpty()) {
            int vertex = ready.remove();
            order.add(vertex);
            for (int next : graph.get(vertex)) {
                indegree[next]--;
                if (indegree[next] == 0) {
                    ready.add(next);
                }
            }
        }
        if (order.size() != n) {
            throw new IllegalArgumentException("cycle");
        }
        return order;
    }
}
