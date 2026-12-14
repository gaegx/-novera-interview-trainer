package dev.novera.trainer.algorithms.trees;

/**
 * Заливка области на сетке (flood fill), четыре направления.
 * <p>
 * Замените цвет клетки {@code (sr, sc)} и всех клеток той же исходной компоненты связности на {@code newColor}.
 * Двигаться можно вверх, вниз, влево и вправо. Если новый цвет совпадает со старым, сетка не меняется.
 * Метод меняет переданный массив и возвращает его.
 * <p>
 * Пример:
 * <pre>
 * 1 1 1      2 2 2
 * 1 1 0  →   2 2 0
 * 1 0 1      2 0 1
 * </pre>
 * старт {@code (1, 1)}, новый цвет {@code 2}.
 * <p>
 * Ограничения: сетка не пустая, координаты внутри, размеры до 50×50.
 * <p>
 * Цель: BFS или DFS, время O(n · m), память O(n · m).
 */
public final class FloodFill {
    private FloodFill() {
    }

    public static int[][] fill(int[][] image, int sr, int sc, int newColor) {
        int old = image[sr][sc];
        if (old != newColor) {
            paint(image, sr, sc, old, newColor);
        }
        return image;
    }

    private static void paint(int[][] image, int row, int col, int old, int color) {
        if (row < 0 || col < 0 || row >= image.length || col >= image[row].length || image[row][col] != old) {
            return;
        }
        image[row][col] = color;
        paint(image, row - 1, col, old, color);
        paint(image, row + 1, col, old, color);
        paint(image, row, col - 1, old, color);
        paint(image, row, col + 1, old, color);
    }
}
