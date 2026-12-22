package com.example.productsearch.repository;

import com.example.productsearch.model.Product;
import com.example.productsearch.model.SearchCriteria;
import java.util.List;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.stereotype.Repository;

/** Filters, sorts, pages and counts in MongoDB. */
@Repository
public class ProductSearchRepository {

    private static final Sort BY_NAME_THEN_ID = Sort.by("nameKey", "_id");

    /** The highest Unicode character, so prefix + LAST_CHARACTER sorts after every name with that prefix. */
    private static final String LAST_CHARACTER = Character.toString(Character.MAX_CODE_POINT);

    private final MongoTemplate mongo;

    public ProductSearchRepository(MongoTemplate mongo) {
        this.mongo = mongo;
    }

    public List<Product> findPage(SearchCriteria criteria) {
        return mongo.find(pageQuery(criteria), Product.class);
    }

    public long count(SearchCriteria criteria) {
        return mongo.count(Query.query(filter(criteria)), Product.class);
    }

    /** Public so that a test can check its query plan. */
    public static Query pageQuery(SearchCriteria criteria) {
        return Query.query(filter(criteria))
                .with(BY_NAME_THEN_ID)
                .skip((long) criteria.page() * criteria.size())
                .limit(criteria.size());
    }

    private static Criteria filter(SearchCriteria criteria) {
        Criteria filter = Criteria.where("active").is(true);
        if (criteria.category() != null) {
            filter.and("category").is(criteria.category());
        }
        if (!criteria.prefix().isEmpty()) {
            filter.and("nameKey").gte(criteria.prefix()).lt(criteria.prefix() + LAST_CHARACTER);
        }
        return filter;
    }
}
