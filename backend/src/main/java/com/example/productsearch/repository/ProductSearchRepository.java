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

    /** The highest possible character, used to mark the end of a "starts with" range. */
    private static final String LAST_CHARACTER = Character.toString(Character.MAX_CODE_POINT);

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
                .skip((long) search.page() * search.size())
                .limit(search.size());
    }

    private static Criteria filter(ValidSearch search) {
        Criteria filter = Criteria.where("active").is(true);
        if (search.category() != null) {
            filter.and("category").is(search.category());
        }
        if (!search.prefix().isEmpty()) {
            // A range instead of a regex, so characters like + and * are just text.
            filter.and("nameKey").gte(search.prefix()).lt(search.prefix() + LAST_CHARACTER);
        }
        return filter;
    }
}
