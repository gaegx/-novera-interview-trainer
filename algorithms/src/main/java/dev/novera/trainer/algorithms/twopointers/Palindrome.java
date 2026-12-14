package dev.novera.trainer.algorithms.twopointers;

/**
 * Палиндром: проверка строки и проверка, можно ли из букв составить палиндром.
 * <p>
 * {@link #isPalindrome} игнорирует всё, кроме букв и цифр, и не различает регистр.
 * {@code "A man, a plan, a canal: Panama"} — палиндром. Пустая строка — палиндром.
 * <p>
 * {@link #canForm} отвечает, можно ли переставить символы так, чтобы получился палиндром.
 * Это возможно, когда не больше одного символа встречается нечётное число раз.
 * Строка здесь — только строчные латинские буквы. Пустая строка годится.
 * <p>
 * Примеры:
 * <ul>
 *   <li>{@code isPalindrome("race a car") = false}</li>
 *   <li>{@code canForm("aab") = true}, {@code canForm("abc") = false}</li>
 * </ul>
 * Ограничения: длина до 10<sup>5</sup>.
 * <p>
 * Цель: время O(n), дополнительная память O(1).
 */
public final class Palindrome {

    public static boolean isPalindrome(String text) {
        throw new UnsupportedOperationException("exercise");
    }

    public static boolean canForm(String letters) {
        throw new UnsupportedOperationException("exercise");
    }
}
