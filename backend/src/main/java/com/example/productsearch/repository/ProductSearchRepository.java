package com.example.productsearch.repository;

import com.example.productsearch.model.Product;
import com.example.productsearch.model.ValidSearch;
import java.util.List;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.stereotype.Repository;

@Repository
public class ProductSearchRepository {

    private static final Sort BY_NAME_THEN_ID = Sort.by("nameKey", "_id");

    private final MongoTemplate mongo;

    public ProductSearchRepository(MongoTemplate mongo) {
        this.mongo = mongo;
    }

    public List<Product> findPage(ValidSearch search) {
        return mongo.find(pageQuery(search), Product.class);
    }

    public long count(ValidSearch search) {
        return mongo.count(Query.query(filter(search)), Product.class);
    }

    /** Public because a test checks that this query uses an index. */
    public static Query pageQuery(ValidSearch search) {
        return Query.query(filter(search))
                .with(BY_NAME_THEN_ID)
                .skip(search.offset())
                .limit(search.size());
    }

    private static Criteria filter(ValidSearch search) {
        Criteria filter = Criteria.where("active").is(true);
        if (search.category() != null) {
            filter.and("category").is(search.category());
        }
        if (!search.prefix().isEmpty()) {
            // A range instead of a regex, so characters like + and * are just text.
            Criteria name = filter.and("nameKey").gte(search.prefix());
            String end = nextPrefix(search.prefix());
            if (end != null) {
                name.lt(end);
            }
        }
        return filter;
    }

    /**
     * Moves the last character one step forward, so "alpha" becomes "alphb".
     * Every name that starts with "alpha" comes before "alphb".
     */
    private static String nextPrefix(String prefix) {
        if (prefix.isEmpty()) {
            return null; // nothing comes after this prefix
        }
        int last = prefix.codePointBefore(prefix.length());
        String rest = prefix.substring(0, prefix.length() - Character.charCount(last));

        if (last == Character.MAX_CODE_POINT) {
            return nextPrefix(rest); // can't move forward, so try the character before it
        }
        int next = last + 1;
        if (next == Character.MIN_SURROGATE) {
            next = Character.MAX_SURROGATE + 1; // skip numbers that are not real characters
        }
        return rest + Character.toString(next);
    }
}
