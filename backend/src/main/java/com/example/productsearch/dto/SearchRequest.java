package com.example.productsearch.dto;

/**
 * Values from the URL, exactly as typed. Anything missing gets its default here.
 * page and size stay as text, so a blank "page=" is not mistaken for a missing one.
 */
public record SearchRequest(String q, String category, String page, String size) {

    public SearchRequest {
        if (q == null) q = "";
        if (category == null) category = "";
        if (page == null) page = "0";
        if (size == null) size = "20";
    }
}
