package com.example.productsearch;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class PrefixRangeTest {

    private static final String HIGHEST = Character.toString(Character.MAX_CODE_POINT);

    @Test
    void incrementsTheLastCharacter() {
        assertThat(PrefixRange.upperBound("a+b")).contains("a+c");
    }

    @Test
    void stepsOverSurrogates() {
        assertThat(PrefixRange.upperBound("a\uD7FF")).contains("a\uE000");
    }

    @Test
    void dropsCharactersThatCannotBeIncremented() {
        assertThat(PrefixRange.upperBound("a" + HIGHEST)).contains("b");
        assertThat(PrefixRange.upperBound(HIGHEST)).isEmpty();
    }
}
