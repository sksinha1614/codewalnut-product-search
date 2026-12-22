package com.example.productsearch.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.example.productsearch.exception.InvalidSearchException;
import java.util.Locale;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

class SearchCriteriaTest {

    @Test
    void trimsAndLowercasesTheQuery() {
        assertThat(SearchCriteria.of("  ALPHA Drill ", " TOOLS ", 0, 20))
                .isEqualTo(new SearchCriteria("alpha drill", Category.TOOLS, 0, 20));
    }

    @Test
    void lowercasesTheSameWayInEveryServerLocale() {
        Locale original = Locale.getDefault();
        try {
            Locale.setDefault(Locale.forLanguageTag("tr"));
            assertThat(SearchCriteria.of("ITEM", "", 0, 20).prefix()).isEqualTo("item");
        } finally {
            Locale.setDefault(original);
        }
    }

    @Test
    void treatsBlankQueryAndCategoryAsNoFilter() {
        assertThat(SearchCriteria.of("  ", "  ", 0, 20)).isEqualTo(new SearchCriteria("", null, 0, 20));
    }

    @Test
    void measuresQueryLengthAfterTrimming() {
        String longest = "a".repeat(80);

        assertThat(SearchCriteria.of("  " + longest + "  ", "", 0, 20).prefix()).isEqualTo(longest);
        assertThatThrownBy(() -> SearchCriteria.of(longest + "a", "", 0, 20))
                .isInstanceOf(InvalidSearchException.class);
    }

    @ParameterizedTest
    @CsvSource({"0,1", "1000,100"})
    void acceptsPageAndSizeLimits(int page, int size) {
        SearchCriteria criteria = SearchCriteria.of("", "", page, size);

        assertThat(criteria.page()).isEqualTo(page);
        assertThat(criteria.size()).isEqualTo(size);
    }

    @ParameterizedTest
    @CsvSource({"-1,20", "1001,20", "0,0", "0,-1", "0,101"})
    void rejectsPageAndSizeOutsideLimits(int page, int size) {
        assertThatThrownBy(() -> SearchCriteria.of("", "", page, size))
                .isInstanceOf(InvalidSearchException.class);
    }

    @ParameterizedTest
    @ValueSource(strings = {"TO", "tools", "TOOLS,OFFICE"})
    void rejectsUnknownCategories(String category) {
        assertThatThrownBy(() -> SearchCriteria.of("", category, 0, 20))
                .isInstanceOf(InvalidSearchException.class);
    }
}
