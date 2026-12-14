package dev.novera.trainer.algorithms.onepass;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class RunLengthEncodeTest {

    @Test
    void encodesRunsAndLeavesSingles() {
        assertThat(RunLengthEncode.encode("aaabbc")).isEqualTo("a3b2c");
        assertThat(RunLengthEncode.encode("abcd")).isEqualTo("abcd");
        assertThat(RunLengthEncode.encode("a")).isEqualTo("a");
        assertThat(RunLengthEncode.encode("")).isEqualTo("");
    }

    @Test
    void writesMultiDigitCounts() {
        assertThat(RunLengthEncode.encode("a".repeat(12) + "bb")).isEqualTo("a12b2");
        assertThat(RunLengthEncode.encode("aabb")).isEqualTo("a2b2");
        assertThat(RunLengthEncode.encode("aaa")).isEqualTo("a3");
    }
}
