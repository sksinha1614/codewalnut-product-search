package com.example.productsearch.service;

import com.example.productsearch.dto.ProductResponse;
import com.example.productsearch.dto.SearchResponse;
import com.example.productsearch.model.ValidSearch;
import com.example.productsearch.repository.ProductSearchRepository;
import java.util.List;
import org.springframework.stereotype.Service;

@Service
public class ProductSearchService {

    private final ProductSearchRepository repository;

    public ProductSearchService(ProductSearchRepository repository) {
        this.repository = repository;
    }

    public SearchResponse search(ValidSearch search) {
        long total = repository.count(search);
        List<ProductResponse> items = repository.findPage(search).stream()
                .map(ProductResponse::from)
                .toList();
        return SearchResponse.of(items, search.page(), search.size(), total);
    }
}
