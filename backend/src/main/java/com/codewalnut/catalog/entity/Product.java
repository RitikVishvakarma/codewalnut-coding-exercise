package com.codewalnut.catalog.entity;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.CompoundIndex;
import org.springframework.data.mongodb.core.index.CompoundIndexes;
import org.springframework.data.mongodb.core.mapping.Document;

@Document(collection = "products")
@CompoundIndexes({
    @CompoundIndex(
        name = "idx_active_nameKey_id",
        def = "{'active': 1, 'nameKey': 1, '_id': 1}"
    ),
    @CompoundIndex(
        name = "idx_active_category_nameKey_id",
        def = "{'active': 1, 'category': 1, 'nameKey': 1, '_id': 1}"
    )
})
public class Product {

    @Id
    private String id;
    private String name;
    private String nameKey;
    private Category category;
    private int priceCents;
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
