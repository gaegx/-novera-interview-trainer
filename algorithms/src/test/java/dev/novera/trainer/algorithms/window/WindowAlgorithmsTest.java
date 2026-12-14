package dev.novera.trainer.algorithms.window;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class LongestSubstringTest {

    @Test
    void lengthOfWindowWithoutRepeats() {
        assertThat(LongestSubstring.lengthOfLongest("abcabcbb")).isEqualTo(3);
        assertThat(LongestSubstring.lengthOfLongest("bbbbb")).isEqualTo(1);
        assertThat(LongestSubstring.lengthOfLongest("")).isZero();
        assertThat(LongestSubstring.lengthOfLongest(" ")).isEqualTo(1);
        assertThat(LongestSubstring.lengthOfLongest("au")).isEqualTo(2);
        assertThat(LongestSubstring.lengthOfLongest("pwwkew")).isEqualTo(3);
        assertThat(LongestSubstring.lengthOfLongest("abba")).isEqualTo(2);
        assertThat(LongestSubstring.lengthOfLongest("dvdf")).isEqualTo(3);
    }
}

class SlidingWindowAverageTest {

    @Test
    void averagesFullWindowsWithRunningSum() {
        assertThat(SlidingWindowAverage.averages(new int[]{1, 2, 3, 4}, 3)).containsExactly(2.0, 3.0);
        assertThat(SlidingWindowAverage.averages(new int[]{1, 2, 3, 4}, 2)).containsExactly(1.5, 2.5, 3.5);
        assertThat(SlidingWindowAverage.averages(new int[]{1, 2, 3, 4}, 1)).containsExactly(1.0, 2.0, 3.0, 4.0);
        assertThat(SlidingWindowAverage.averages(new int[]{1, 2}, 3)).isEmpty();
        assertThat(SlidingWindowAverage.averages(new int[]{}, 1)).isEmpty();
    }

    @Test
    void longSumDoesNotOverflowIntAndWindowMustBePositive() {
        int max = Integer.MAX_VALUE;
        assertThat(SlidingWindowAverage.averages(new int[]{max, max}, 2)).containsExactly((double) max);
        assertThatThrownBy(() -> SlidingWindowAverage.averages(new int[]{1}, 0))
                .isInstanceOf(IllegalArgumentException.class);
    }
}

class BotDetectorTest {

    @Test
    void flagsUserWhoExceedsLimitInsideWindow() {
        assertThat(BotDetector.detect(
                new int[]{1, 2, 1, 1, 2},
                new long[]{0, 0, 10, 20, 25},
                25,
                2)).containsExactly(1);
    }

    @Test
    void boundaryDropsOldEventAndReportsFirstDetectionOrder() {
        assertThat(BotDetector.detect(new int[]{2, 2}, new long[]{0, 25}, 25, 1)).isEmpty();
        assertThat(BotDetector.detect(new int[]{3, 3, 3}, new long[]{0, 5, 5}, 10, 2)).containsExactly(3);
        assertThat(BotDetector.detect(new int[]{}, new long[]{}, 10, 1)).isEmpty();
        assertThat(BotDetector.detect(new int[]{4}, new long[]{0}, 10, 0)).containsExactly(4);
        assertThat(BotDetector.detect(
                new int[]{8, 9, 8, 9, 9},
                new long[]{0, 1, 2, 3, 4},
                10,
                1)).containsExactly(8, 9);
    }
}

class LongestOnesTest {

    @Test
    void longestRunWithLimitedFlips() {
        assertThat(LongestOnes.longest(new int[]{1, 1, 0, 1, 1, 1}, 0)).isEqualTo(3);
        assertThat(LongestOnes.longest(new int[]{1, 1, 0, 1, 1, 1}, 1)).isEqualTo(6);
        assertThat(LongestOnes.longest(new int[]{0, 0, 0}, 2)).isEqualTo(2);
        assertThat(LongestOnes.longest(new int[]{0, 0, 1, 1, 0, 0}, 1)).isEqualTo(3);
        assertThat(LongestOnes.longest(new int[]{0, 1, 1, 0, 1}, 1)).isEqualTo(4);
        assertThat(LongestOnes.longest(new int[]{}, 1)).isZero();
        assertThat(LongestOnes.longest(new int[]{1, 1, 1}, 0)).isEqualTo(3);
    }
}
