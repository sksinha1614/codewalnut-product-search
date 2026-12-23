package com.example.productsearch.model;

import com.example.productsearch.dto.SearchRequest;
import com.example.productsearch.exception.InvalidSearchException;

/**
 * Validated search input.
 *
 * @param prefix   normalized name prefix; empty matches every name
 * @param category category to match, or null for all
 */
public record SearchCriteria(String prefix, Category category, int page, int size) {

    static final int MAX_QUERY_LENGTH = 80;
    static final int MAX_PAGE = 1000;
    static final int MAX_SIZE = 100;

    public static SearchCriteria from(SearchRequest request) {
        return of(request.q(), request.category(), request.page(), request.size());
    }

    public static SearchCriteria of(String query, String category, int page, int size) {
        String trimmed = query.strip();
        if (trimmed.length() > MAX_QUERY_LENGTH) {
            throw new InvalidSearchException("q must be at most " + MAX_QUERY_LENGTH + " characters");
        }
        if (page < 0 || page > MAX_PAGE) {
            throw new InvalidSearchException("page must be between 0 and " + MAX_PAGE);
        }
        if (size < 1 || size > MAX_SIZE) {
            throw new InvalidSearchException("size must be between 1 and " + MAX_SIZE);
        }
        return new SearchCriteria(Product.normalize(trimmed), parseCategory(category.strip()), page, size);
    }

    private static Category parseCategory(String value) {
        if (value.isEmpty()) {
            return null;
        }
        try {
            return Category.valueOf(value);
        } catch (IllegalArgumentException exception) {
            throw new InvalidSearchException("category must be TOOLS, OFFICE or ELECTRONICS");
        }
    }
}
