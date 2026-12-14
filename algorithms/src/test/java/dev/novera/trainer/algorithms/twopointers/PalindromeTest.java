package dev.novera.trainer.algorithms.twopointers;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class PalindromeTest {

    @Test
    void ignoresCaseAndNonAlphanumeric() {
        assertThat(Palindrome.isPalindrome("A man, a plan, a canal: Panama")).isTrue();
        assertThat(Palindrome.isPalindrome("race a car")).isFalse();
        assertThat(Palindrome.isPalindrome("")).isTrue();
        assertThat(Palindrome.isPalindrome(" ")).isTrue();
        assertThat(Palindrome.isPalindrome("0P")).isFalse();
        assertThat(Palindrome.isPalindrome(".,")).isTrue();
    }

    @Test
    void canFormWhenAtMostOneOddCount() {
        assertThat(Palindrome.canForm("aab")).isTrue();
        assertThat(Palindrome.canForm("abc")).isFalse();
        assertThat(Palindrome.canForm("")).isTrue();
        assertThat(Palindrome.canForm("a")).isTrue();
        assertThat(Palindrome.canForm("aaa")).isTrue();
        assertThat(Palindrome.canForm("aabbccdd")).isTrue();
        assertThat(Palindrome.canForm("aabbccdde")).isTrue();
        assertThat(Palindrome.canForm("abcabc")).isTrue();
    }
}
