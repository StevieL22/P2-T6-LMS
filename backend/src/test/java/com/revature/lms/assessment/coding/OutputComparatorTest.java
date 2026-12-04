package com.revature.lms.assessment.coding;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * How a program's output is compared with a test case's expected output.
 * Forgiving about invisible differences (Windows line endings, trailing spaces, a final newline),
 * strict about everything a learner can see.
 */
class OutputComparatorTest {

    @Test
    void identicalOutputMatches() {
        assertThat(OutputComparator.matches("Hello, Ada", "Hello, Ada")).isTrue();
    }

    @Test
    void windowsLineEndingsAndATrailingNewlineDoNotMatter() {
        assertThat(OutputComparator.matches("1\n2", "1\r\n2\r\n")).isTrue();
    }

    @Test
    void trailingSpacesAndBlankLinesAtTheEndDoNotMatter() {
        assertThat(OutputComparator.matches("a\nb", "a   \nb\t\n\n\n")).isTrue();
    }

    @Test
    void visibleDifferencesDoMatter() {
        assertThat(OutputComparator.matches("Hello, Ada", "hello, Ada")).isFalse();
        assertThat(OutputComparator.matches("1 2", "1  2")).isFalse();
        assertThat(OutputComparator.matches("a\nb", "a\n\nb")).isFalse();
        assertThat(OutputComparator.matches("  indented", "indented")).isFalse();
    }

    @Test
    void nullOutputNeverMatches() {
        assertThat(OutputComparator.matches("x", null)).isFalse();
    }
}
