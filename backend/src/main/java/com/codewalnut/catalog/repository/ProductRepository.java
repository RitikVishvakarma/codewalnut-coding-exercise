package com.codewalnut.catalog.repository;

import com.codewalnut.catalog.entity.Category;
import com.codewalnut.catalog.entity.Product;
import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.stereotype.Repository;

@Repository
public class ProductRepository {

    private static final Sort DETERMINISTIC_SORT = Sort.by(
        Sort.Order.asc("nameKey"),
        Sort.Order.asc("_id")
    );

    private final MongoTemplate mongoTemplate;

    public ProductRepository(MongoTemplate mongoTemplate) {
        this.mongoTemplate = mongoTemplate;
    }

    public Page<Product> searchActive(String escapedAnchoredRegex, Category category, Pageable pageable) {
        Query query = buildSearchQuery(escapedAnchoredRegex, category);
        long total = mongoTemplate.count(query, Product.class);
        if (total == 0) {
            return new PageImpl<>(List.of(), pageable, 0);
        }

        query.with(DETERMINISTIC_SORT).with(pageable);
        List<Product> items = mongoTemplate.find(query, Product.class);
        return new PageImpl<>(items, pageable, total);
    }

    public Query buildSearchQuery(String escapedAnchoredRegex, Category category) {
        Criteria criteria = Criteria.where("active").is(true);
        if (category != null) {
            criteria = criteria.and("category").is(category);
        }
        if (escapedAnchoredRegex != null && !escapedAnchoredRegex.isEmpty()) {
            criteria = criteria.and("nameKey").regex(escapedAnchoredRegex);
        }
        return new Query(criteria);
    }
}
