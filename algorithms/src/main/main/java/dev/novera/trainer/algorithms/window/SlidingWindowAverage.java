package dev.novera.trainer.algorithms.window;

import java.util.ArrayDeque;
import java.util.Deque;

/**
 * Скользящее среднее показаний в окне фиксированной ширины.
 * <p>
 * На каждом шаге, когда в окне уже {@code window} элементов, запишите их среднее.
 * Для {@code [1,2,3,4]} и окна {@code 3} ответ {@code [2.0, 3.0]}.
 * Если чисел меньше, чем окно, верните пустой массив. Окно {@code 1} возвращает сами числа как {@code double}.
 * {@code window <= 0} — {@link IllegalArgumentException}.
 * <p>
 * Сумму держите в {@code long}, чтобы два больших {@code int} не переполнили промежуточный {@code int}.
 * <p>
 * Ограничения: длина до 10<sup>5</sup>, {@code 1 <= window <= length} для непустого ответа.
 * <p>
 * Цель: дек значений окна и бегущая сумма, время O(n), память O(window).
 */
public final class SlidingWindowAverage {
    private SlidingWindowAverage() {
    }

    public static double[] averages(int[] readings, int window) {
        if (window <= 0) {
            throw new IllegalArgumentException("window");
        }
        if (readings.length < window) {
            return new double[0];
        }
        double[] result = new double[readings.length - window + 1];
        Deque<Integer> values = new ArrayDeque<>();
        long sum = 0;
        for (int index = 0; index < readings.length; index++) {
            values.addLast(readings[index]);
            sum += readings[index];
            if (values.size() > window) {
                sum -= values.removeFirst();
            }
            if (values.size() == window) {
                result[index - window + 1] = sum / (double) window;
            }
        }
        return result;
    }
}
