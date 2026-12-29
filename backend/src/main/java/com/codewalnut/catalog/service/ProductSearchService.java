package com.codewalnut.catalog.service;

import com.codewalnut.catalog.dto.ProductDto;
import com.codewalnut.catalog.dto.ProductSearchResponse;
import com.codewalnut.catalog.entity.Product;
import com.codewalnut.catalog.repository.ProductRepository;
import com.codewalnut.catalog.service.SearchQueryValidator.ValidatedSearchQuery;
import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;

@Service
public class ProductSearchService {

    private final ProductRepository productRepository;
    private final SearchQueryValidator validator;

    public ProductSearchService(ProductRepository productRepository, SearchQueryValidator validator) {
        this.productRepository = productRepository;
        this.validator = validator;
    }

    public ProductSearchResponse search(String q, String category, int page, int size) {
        ValidatedSearchQuery validated = validator.validate(q, category, page, size);
        Pageable pageable = PageRequest.of(validated.page(), validated.size());
        String anchoredRegex = validator.toAnchoredLiteralRegex(validated.normalizedPrefix());

        Page<Product> resultPage = productRepository.searchActive(
            anchoredRegex,
            validated.category(),
            pageable
        );

        List<ProductDto> items = resultPage.getContent()
            .stream()
            .map(ProductDto::from)
            .toList();

        long total = resultPage.getTotalElements();
        int totalPages = total == 0 ? 0 : resultPage.getTotalPages();

        return new ProductSearchResponse(
            items,
            validated.page(),
            validated.size(),
            total,
            totalPages
        );
    }
}
