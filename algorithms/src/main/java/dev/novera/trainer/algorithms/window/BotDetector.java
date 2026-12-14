package dev.novera.trainer.algorithms.window;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;

/**
 * Детектор ботов: пользователь, у которого в скользящем окне времени строго больше {@code limit} событий.
 * <p>
 * {@code userIds[i]} и {@code timestamps[i]} — одно событие. Для каждого пользователя метки времени
 * во входе неубывающие. Окно полуоткрытое: в момент {@code t} остаются события с {@code t - timestamp < window}
 * (событие ровно {@code window} единиц назад уже выпадает).
 * Верните id ботов в порядке первого срабатывания, каждый id один раз.
 * <p>
 * Пример: пользователь {@code 1} в моменты {@code 0,10,20}, окно {@code 25}, лимит {@code 2} — бот
 * (в момент 20 в окне три события). Пользователь {@code 2} в моменты {@code 0,25} при том же окне и лимите {@code 1}
 * — не бот: событие {@code 0} выпадает ровно на границе.
 * <p>
 * Ограничения: до 10<sup>5</sup> событий, {@code window > 0}, {@code limit >= 0}.
 * <p>
 * Цель: у каждого пользователя свой дек меток, время O(n), память O(n).
 */
public final class BotDetector {

    public static List<Integer> detect(int[] userIds, long[] timestamps, long window, int limit) {
        throw new UnsupportedOperationException("exercise");
    }
}
