package com.codewalnut.catalog.repository;

import com.codewalnut.catalog.entity.Category;
import com.codewalnut.catalog.entity.Product;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ProductRepository extends JpaRepository<Product, String> {

    Page<Product> findByActiveTrueOrderByNameKeyAscIdAsc(Pageable pageable);

    Page<Product> findByActiveTrueAndCategoryOrderByNameKeyAscIdAsc(Category category, Pageable pageable);

    @Query("""
        SELECT p FROM Product p
        WHERE p.active = true
          AND p.nameKey LIKE :prefixPattern ESCAPE '\\'
        ORDER BY p.nameKey ASC, p.id ASC
        """)
    Page<Product> searchActiveByPrefix(
        @Param("prefixPattern") String prefixPattern,
        Pageable pageable
    );

    @Query("""
        SELECT p FROM Product p
        WHERE p.active = true
          AND p.category = :category
          AND p.nameKey LIKE :prefixPattern ESCAPE '\\'
        ORDER BY p.nameKey ASC, p.id ASC
        """)
    Page<Product> searchActiveByCategoryAndPrefix(
        @Param("category") Category category,
        @Param("prefixPattern") String prefixPattern,
        Pageable pageable
    );
}
