package com.example.productsearch.controller;

import com.example.productsearch.dto.SearchRequest;
import com.example.productsearch.dto.SearchResponse;
import com.example.productsearch.model.SearchCriteria;
import com.example.productsearch.service.ProductSearchService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/products")
public class ProductSearchController {

    private final ProductSearchService service;

    public ProductSearchController(ProductSearchService service) {
        this.service = service;
    }

    @GetMapping("/search")
    public SearchResponse search(@ModelAttribute SearchRequest request) {
        return service.search(SearchCriteria.from(request));
    }
}
