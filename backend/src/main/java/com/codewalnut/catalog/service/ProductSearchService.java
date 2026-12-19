package com.codewalnut.catalog.service;

import com.codewalnut.catalog.dto.ProductDto;
import com.codewalnut.catalog.dto.ProductSearchResponse;
import com.codewalnut.catalog.entity.Category;
import com.codewalnut.catalog.entity.Product;
import com.codewalnut.catalog.repository.ProductRepository;
import com.codewalnut.catalog.service.SearchQueryValidator.ValidatedSearchQuery;
import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ProductSearchService {

    private final ProductRepository productRepository;
    private final SearchQueryValidator validator;

    public ProductSearchService(ProductRepository productRepository, SearchQueryValidator validator) {
        this.productRepository = productRepository;
        this.validator = validator;
    }

    @Transactional(readOnly = true)
    public ProductSearchResponse search(String q, String category, int page, int size) {
        ValidatedSearchQuery validated = validator.validate(q, category, page, size);
        Pageable pageable = PageRequest.of(validated.page(), validated.size());

        Page<Product> resultPage = executeQuery(
            validated.normalizedPrefix(),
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

    private Page<Product> executeQuery(String normalizedPrefix, Category category, Pageable pageable) {
        boolean hasPrefix = !normalizedPrefix.isEmpty();
        if (!hasPrefix && category == null) {
            return productRepository.findByActiveTrueOrderByNameKeyAscIdAsc(pageable);
        }
        if (!hasPrefix) {
            return productRepository.findByActiveTrueAndCategoryOrderByNameKeyAscIdAsc(category, pageable);
        }
        String prefixPattern = validator.toLikePrefixPattern(normalizedPrefix);
        if (category == null) {
            return productRepository.searchActiveByPrefix(prefixPattern, pageable);
        }
        return productRepository.searchActiveByCategoryAndPrefix(category, prefixPattern, pageable);
    }
}
