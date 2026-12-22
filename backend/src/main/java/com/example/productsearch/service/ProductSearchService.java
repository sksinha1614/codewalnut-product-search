package com.example.productsearch.service;

import com.example.productsearch.dto.ProductSummary;
import com.example.productsearch.dto.SearchResponse;
import com.example.productsearch.model.SearchCriteria;
import com.example.productsearch.repository.ProductSearchRepository;
import java.util.List;
import org.springframework.stereotype.Service;

@Service
public class ProductSearchService {

    private final ProductSearchRepository repository;

    public ProductSearchService(ProductSearchRepository repository) {
        this.repository = repository;
    }

    public SearchResponse search(SearchCriteria criteria) {
        long total = repository.count(criteria);
        List<ProductSummary> items = repository.findPage(criteria).stream()
                .map(ProductSummary::from)
                .toList();
        return SearchResponse.of(items, criteria.page(), criteria.size(), total);
    }
}
