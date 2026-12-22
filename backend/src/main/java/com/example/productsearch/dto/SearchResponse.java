package com.example.productsearch.dto;

import java.util.List;

public record SearchResponse(List<ProductSummary> items, int page, int size, long total, long totalPages) {

    public static SearchResponse of(List<ProductSummary> items, int page, int size, long total) {
        return new SearchResponse(items, page, size, total, Math.ceilDiv(total, size));
    }
}
