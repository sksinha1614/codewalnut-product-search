package com.example.productsearch.model;

import com.example.productsearch.dto.SearchRequest;
import com.example.productsearch.exception.InvalidSearchException;

/**
 * A search that has passed all the checks.
 * An empty prefix means any name, and a null category means all categories.
 */
public record ValidSearch(String prefix, Category category, int page, int size) {

    static final int MAX_QUERY_LENGTH = 80;
    static final int MAX_PAGE = 1000;
    static final int MAX_SIZE = 100;

    public static ValidSearch from(SearchRequest request) {
        String query = request.q().strip();
        int page = parseNumber("page", request.page(), 0, MAX_PAGE);
        int size = parseNumber("size", request.size(), 1, MAX_SIZE);

        if (query.length() > MAX_QUERY_LENGTH) {
            throw new InvalidSearchException("q must be at most " + MAX_QUERY_LENGTH + " characters");
        }
        return new ValidSearch(Product.normalize(query), parseCategory(request.category().strip()), page, size);
    }

    /** How many results come before this page. */
    public long offset() {
        return (long) page * size;
    }

    /** Accepts only the digits 0 to 9. Nine digits always fit in an int. */
    private static int parseNumber(String name, String value, int min, int max) {
        if (value.matches("[0-9]{1,9}")) {
            int number = Integer.parseInt(value);
            if (number >= min && number <= max) {
                return number;
            }
        }
        throw new InvalidSearchException(name + " must be a whole number from " + min + " to " + max);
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
