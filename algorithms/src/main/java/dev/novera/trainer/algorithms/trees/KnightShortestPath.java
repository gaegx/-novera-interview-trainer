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


    public static int shortest(int n, int[][] blocked, int[] start, int[] end) {
        throw new UnsupportedOperationException("exercise");
    }
}
