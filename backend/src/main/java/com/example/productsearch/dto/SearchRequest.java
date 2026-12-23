package com.example.productsearch.dto;

/** The search values from the URL. Missing values get their defaults here. */
public record SearchRequest(String q, String category, Integer page, Integer size) {

    public SearchRequest {
        if (q == null) q = "";
        if (category == null) category = "";
        if (page == null) page = 0;
        if (size == null) size = 20;
    }
}
