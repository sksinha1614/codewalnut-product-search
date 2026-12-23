package com.example.productsearch.dto;

/** Values from the URL. Anything missing gets its default here. */
public record SearchRequest(String q, String category, Integer page, Integer size) {

    public SearchRequest {
        if (q == null) q = "";
        if (category == null) category = "";
        if (page == null) page = 0;
        if (size == null) size = 20;
    }
}
