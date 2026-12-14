package dev.novera.trainer.algorithms.hashing;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Сгруппировать слова, которые являются анаграммами друг друга.
 * <p>
 * Анаграммы состоят из одних и тех же букв с теми же кратностями. Регистр значим.
 * Порядок групп — по первому появлению ключа во входе. Внутри группы слова идут в исходном порядке.
 * Пустые строки попадают в одну группу.
 * <p>
 * Пример: {@code ["eat","tea","tan","ate","nat","bat"]} →
 * {@code [["eat","tea","ate"],["tan","nat"],["bat"]]}.
 * <p>
 * Ограничения: до 10<sup>4</sup> слов, длина слова до 100, строчные латинские буквы (пустая строка допустима).
 * <p>
 * Цель: время O(n · k log k) из-за сортировки букв слова длины k, память O(n · k).
 */
public final class AnagramGroups {
    private AnagramGroups() {
    }

    public static List<List<String>> group(String[] words) {
        Map<String, List<String>> groups = new LinkedHashMap<>();
        for (String word : words) {
            char[] letters = word.toCharArray();
            Arrays.sort(letters);
            groups.computeIfAbsent(new String(letters), key -> new ArrayList<>()).add(word);
        }
        return new ArrayList<>(groups.values());
    }
}
