package com.codewalnut.catalog.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;

@Entity
@Table(
    name = "products",
    indexes = {
        @Index(name = "idx_products_active_namekey_id", columnList = "active, name_key, id"),
        @Index(name = "idx_products_active_cat_namekey_id", columnList = "active, category, name_key, id")
    }
)
public class Product {

    @Id
    @Column(name = "id", nullable = false, length = 64)
    private String id;

    @Column(name = "name", nullable = false, length = 255)
    private String name;

    @Column(name = "name_key", nullable = false, length = 255)
    private String nameKey;

    @Enumerated(EnumType.STRING)
    @Column(name = "category", nullable = false, length = 32)
    private Category category;

    @Column(name = "price_cents", nullable = false)
    private int priceCents;

    @Column(name = "active", nullable = false)
    private boolean active;

    protected Product() {
    }

    public Product(String id, String name, String nameKey, Category category, int priceCents, boolean active) {
        this.id = id;
        this.name = name;
        this.nameKey = nameKey;
        this.category = category;
        this.priceCents = priceCents;
        this.active = active;
    }

    public String getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public String getNameKey() {
        return nameKey;
    }

    public Category getCategory() {
        return category;
    }

    public int getPriceCents() {
        return priceCents;
    }

    public boolean isActive() {
        return active;
    }
}
