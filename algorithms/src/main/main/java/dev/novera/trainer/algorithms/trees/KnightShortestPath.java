package dev.novera.trainer.algorithms.trees;

import java.util.ArrayDeque;
import java.util.Deque;

/**
 * Кратчайший маршрут шахматного коня по квадратной доске {@code n × n} с препятствиями.
 * <p>
 * Конь ходит буквой «Г»: ±2 по одной оси и ±1 по другой. Координаты — {@code [row, col]} от нуля.
 * {@code blocked} — клетки, на которые вставать нельзя (может быть пустым).
 * Верните число ходов. Если старт и финиш совпадают и клетка свободна — {@code 0}.
 * Если пути нет, старт или финиш заблокирован — {@code -1}.
 * <p>
 * Примеры на доске 8×8 без препятствий:
 * <ul>
 *   <li>{@code (0,0) → (2,1)} = {@code 1}</li>
 *   <li>{@code (0,0) → (4,2)} = {@code 2}</li>
 *   <li>{@code (0,0) → (1,1)} = {@code 4}</li>
 * </ul>
 * Ограничения: {@code 1 <= n <= 64}.
 * <p>
 * Цель: BFS по клеткам, время O(n²), память O(n²). Первый раз, когда финиш извлечён из очереди, путь кратчайший.
 */
public final class KnightShortestPath {
    private static final int[] DR = {-2, -2, -1, -1, 1, 1, 2, 2};
    private static final int[] DC = {-1, 1, -2, 2, -2, 2, -1, 1};

    private KnightShortestPath() {
    }

    public static int shortest(int n, int[][] blocked, int[] start, int[] end) {
        boolean[][] wall = new boolean[n][n];
        for (int[] cell : blocked) {
            wall[cell[0]][cell[1]] = true;
        }
        if (wall[start[0]][start[1]] || wall[end[0]][end[1]]) {
            return -1;
        }
        if (start[0] == end[0] && start[1] == end[1]) {
            return 0;
        }
        boolean[][] seen = new boolean[n][n];
        Deque<int[]> queue = new ArrayDeque<>();
        queue.add(new int[]{start[0], start[1], 0});
        seen[start[0]][start[1]] = true;
        while (!queue.isEmpty()) {
            int[] current = queue.removeFirst();
            for (int move = 0; move < 8; move++) {
                int row = current[0] + DR[move];
                int col = current[1] + DC[move];
                if (row < 0 || col < 0 || row >= n || col >= n || seen[row][col] || wall[row][col]) {
                    continue;
                }
                if (row == end[0] && col == end[1]) {
                    return current[2] + 1;
                }
                seen[row][col] = true;
                queue.add(new int[]{row, col, current[2] + 1});
            }
        }
        return -1;
    }
}
