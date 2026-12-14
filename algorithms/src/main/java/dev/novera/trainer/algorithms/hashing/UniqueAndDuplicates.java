package dev.novera.trainer.algorithms.hashing;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Разделить значения на те, что встретились один раз, и те, что встретились больше одного раза.
 * <p>
 * В обоих списках значение встречается один раз, в порядке первого появления во входе.
 * {@code [1,2,1,3,2,4]} → уникальные {@code [3,4]}, дубликаты {@code [1,2]}.
 * <p>
 * Ограничения: длина до 10<sup>5</sup>.
 * <p>
 * Цель: один проход со счётчиком на {@link LinkedHashMap}, время O(n), память O(n).
 */
public final class UniqueAndDuplicates {

    public record Split(List<Integer> unique, List<Integer> duplicates) {
    }

    public static Split split(int[] nums) {
        throw new UnsupportedOperationException("exercise");
    }
}
