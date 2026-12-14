package dev.novera.trainer.algorithms.onepass;

/**
 * Сжатие строки кодированием длин серий (RLE).
 * <p>
 * Подряд идущие одинаковые символы заменяются символом и числом повторов, если повторов больше одного.
 * Одиночный символ остаётся как есть: {@code "aaabbc"} → {@code "a3b2c"}, {@code "abcd"} → {@code "abcd"}.
 * Десять и больше повторов пишутся несколькими цифрами: двенадцать {@code 'a'} → {@code "a12"}.
 * Пустая строка даёт пустую строку.
 * <p>
 * Примеры:
 * <ul>
 *   <li>{@code encode("aaabbc") = "a3b2c"}</li>
 *   <li>{@code encode("a") = "a"}</li>
 *   <li>{@code encode("") = ""}</li>
 * </ul>
 * Ограничения: длина до 10<sup>4</sup>, символы — печатные ASCII. Декодирование не требуется.
 * <p>
 * Цель: время O(n), дополнительная память O(1) помимо строки-результата.
 */
public final class RunLengthEncode {
    private RunLengthEncode() {
    }

    public static String encode(String s) {
        if (s.isEmpty()) {
            return "";
        }
        StringBuilder out = new StringBuilder();
        int index = 0;
        while (index < s.length()) {
            int end = index + 1;
            while (end < s.length() && s.charAt(end) == s.charAt(index)) {
                end++;
            }
            out.append(s.charAt(index));
            int count = end - index;
            if (count > 1) {
                out.append(count);
            }
            index = end;
        }
        return out.toString();
    }
}
