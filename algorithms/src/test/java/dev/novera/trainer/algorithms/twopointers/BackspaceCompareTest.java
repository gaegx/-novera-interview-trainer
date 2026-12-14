package dev.novera.trainer.algorithms.twopointers;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class BackspaceCompareTest {

    @Test
    void comparesTextAfterBackspaces() {
        assertThat(BackspaceCompare.compare("ab#c", "ad#c")).isTrue();
        assertThat(BackspaceCompare.compare("a#c", "b")).isFalse();
        assertThat(BackspaceCompare.compare("a##c", "#a#c")).isTrue();
        assertThat(BackspaceCompare.compare("a#c", "c")).isTrue();
    }

    @Test
    void extraBackspacesAndEmptyResultsMatch() {
        assertThat(BackspaceCompare.compare("a#", "b#")).isTrue();
        assertThat(BackspaceCompare.compare("###", "")).isTrue();
        assertThat(BackspaceCompare.compare("", "")).isTrue();
        assertThat(BackspaceCompare.compare("abc", "abcd")).isFalse();
        assertThat(BackspaceCompare.compare("bxj##tw", "bxo#j##tw")).isTrue();
        assertThat(BackspaceCompare.compare("bxj##tw", "bxj###tw")).isFalse();
    }
}
