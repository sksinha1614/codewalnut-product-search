package com.example.productsearch.dto;

import com.example.productsearch.model.Category;
import com.example.productsearch.model.Product;

/** What the browser gets for each product. nameKey and active stay on the server. */
public record ProductResponse(String id, String name, Category category, int priceCents) {

    public static ProductResponse from(Product product) {
        return new ProductResponse(product.id(), product.name(), product.category(), product.priceCents());
    }
}
