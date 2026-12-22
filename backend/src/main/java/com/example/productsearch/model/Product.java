package com.example.productsearch.model;

import java.util.Locale;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.CompoundIndex;
import org.springframework.data.mongodb.core.mapping.Document;

/**
 * Both indexes list the equality fields first, then the prefix/sort field, then the tie-breaker,
 * so MongoDB can filter and sort from the index with or without a category.
 */
@Document("products")
@CompoundIndex(name = "active_name_id", def = "{'active': 1, 'nameKey': 1, '_id': 1}")
@CompoundIndex(name = "active_category_name_id", def = "{'active': 1, 'category': 1, 'nameKey': 1, '_id': 1}")
public record Product(
        @Id String id,
        String name,
        String nameKey,
        Category category,
        int priceCents,
        boolean active) {

    public static Product of(String id, String name, Category category, int priceCents, boolean active) {
        return new Product(id, name, normalize(name), category, priceCents, active);
    }

    /** Applied to stored names and search text alike, so the two always compare equal. */
    static String normalize(String text) {
        return text.strip().toLowerCase(Locale.ROOT);
    }
}
