package dev.novera.trainer.algorithms.stack;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class ValidBracketsTest {

    @Test
    void acceptsMatchedAndRejectsCrossed() {
        assertThat(ValidBrackets.isValid("()[]{}")).isTrue();
        assertThat(ValidBrackets.isValid("{[]}")).isTrue();
        assertThat(ValidBrackets.isValid("")).isTrue();
        assertThat(ValidBrackets.isValid("(]")).isFalse();
        assertThat(ValidBrackets.isValid("([)]")).isFalse();
        assertThat(ValidBrackets.isValid("(")).isFalse();
        assertThat(ValidBrackets.isValid(")")).isFalse();
        assertThat(ValidBrackets.isValid("((")).isFalse();
        assertThat(ValidBrackets.isValid("(){")).isFalse();
    }
}
