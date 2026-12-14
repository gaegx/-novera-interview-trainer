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

    public static List<Integer> sort(int n, int[][] edges) {
        throw new UnsupportedOperationException("exercise");
    }
}
