package com.example.productsearch.dto;

import com.example.productsearch.model.Category;
import com.example.productsearch.model.Product;

/** The public view of a product. Leaves out internal fields such as nameKey and active. */
public record ProductSummary(String id, String name, Category category, int priceCents) {

    public static ProductSummary from(Product product) {
        return new ProductSummary(product.id(), product.name(), product.category(), product.priceCents());
    }
}
