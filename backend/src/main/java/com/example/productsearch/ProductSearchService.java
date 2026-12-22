package com.example.productsearch;

import java.util.List;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.stereotype.Service;

@Service
public class ProductSearchService {

    private static final Sort BY_NAME_THEN_ID = Sort.by("nameKey", "_id");

    private final MongoTemplate mongo;

    public ProductSearchService(MongoTemplate mongo) {
        this.mongo = mongo;
    }

    public SearchResponse search(SearchCriteria criteria) {
        long total = mongo.count(Query.query(filter(criteria)), Product.class);
        List<ProductSummary> items = mongo.find(pageQuery(criteria), Product.class).stream()
                .map(ProductSummary::from)
                .toList();
        return SearchResponse.of(items, criteria.page(), criteria.size(), total);
    }

    static Query pageQuery(SearchCriteria criteria) {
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
            Criteria name = filter.and("nameKey").gte(criteria.prefix());
            PrefixRange.upperBound(criteria.prefix()).ifPresent(name::lt);
        }
        return filter;
    }
}
