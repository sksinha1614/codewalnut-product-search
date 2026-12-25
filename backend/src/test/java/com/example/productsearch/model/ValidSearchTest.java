package com.example.productsearch.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.example.productsearch.dto.SearchRequest;
import com.example.productsearch.exception.InvalidSearchException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

class ValidSearchTest {

    @Test
    void trimsAndLowercasesTheQuery() {
        assertThat(ValidSearch.from(new SearchRequest("  ALPHA Drill ", " TOOLS ", "0", "20")))
                .isEqualTo(new ValidSearch("alpha drill", Category.TOOLS, 0, 20));
    }

    @Test
    void measuresQueryLengthAfterTrimming() {
        String longest = "a".repeat(80);

        assertThat(ValidSearch.from(new SearchRequest("  " + longest + "  ", "", "0", "20")).prefix())
                .isEqualTo(longest);
        assertThatThrownBy(() -> ValidSearch.from(new SearchRequest(longest + "a", "", "0", "20")))
                .isInstanceOf(InvalidSearchException.class);
    }

    @ParameterizedTest
    @CsvSource({"0,1", "1000,100"})
    void acceptsPageAndSizeLimits(int page, int size) {
        ValidSearch search = ValidSearch.from(
                new SearchRequest("", "", String.valueOf(page), String.valueOf(size)));

        assertThat(search.page()).isEqualTo(page);
        assertThat(search.size()).isEqualTo(size);
    }

    @ParameterizedTest
    @CsvSource({"-1,20", "1001,20", "0,0", "0,101"})
    void rejectsPageAndSizeOutsideLimits(String page, String size) {
        assertThatThrownBy(() -> ValidSearch.from(new SearchRequest("", "", page, size)))
                .isInstanceOf(InvalidSearchException.class);
    }

    /** 0x10 is 16 in another number system, ١ is an Arabic 1, and the last one is too big for an int. */
    @ParameterizedTest
    @ValueSource(strings = {"", " ", "abc", "1.5", "+1", "0x10", "١", "99999999999"})
    void rejectsPageAndSizeThatAreNotPlainNumbers(String value) {
        assertThatThrownBy(() -> ValidSearch.from(new SearchRequest("", "", value, "20")))
                .isInstanceOf(InvalidSearchException.class);
        assertThatThrownBy(() -> ValidSearch.from(new SearchRequest("", "", "0", value)))
                .isInstanceOf(InvalidSearchException.class);
    }

    @ParameterizedTest
    @ValueSource(strings = {"TO", "tools"})
    void rejectsUnknownCategories(String category) {
        assertThatThrownBy(() -> ValidSearch.from(new SearchRequest("", category, "0", "20")))
                .isInstanceOf(InvalidSearchException.class);
    }
}
