package com.example.productsearch;

import java.util.Optional;

/**
 * Turns a prefix into the range {@code prefix <= value < upperBound}. Comparing plain strings keeps
 * characters such as "+" or ".*" literal and lets MongoDB scan just the matching part of an index.
 */
final class PrefixRange {

    private PrefixRange() {
    }

    /**
     * The smallest string that sorts after every string starting with the prefix, in MongoDB's
     * default code point order. Empty when no such string exists.
     */
    static Optional<String> upperBound(String prefix) {
        int end = prefix.length();
        while (end > 0) {
            int last = prefix.codePointBefore(end);
            end -= Character.charCount(last);
            if (last < Character.MAX_CODE_POINT) {
                return Optional.of(prefix.substring(0, end) + Character.toString(next(last)));
            }
        }
        return Optional.empty();
    }

    private static int next(int codePoint) {
        // Surrogates are not characters and cannot be stored as UTF-8, so step over them.
        return codePoint + 1 == Character.MIN_SURROGATE ? Character.MAX_SURROGATE + 1 : codePoint + 1;
    }
}
