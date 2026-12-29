package com.codewalnut.catalog.seed;

import com.codewalnut.catalog.entity.Category;
import com.codewalnut.catalog.entity.Product;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.BulkOperations;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.index.Index;
import org.springframework.data.mongodb.core.index.IndexOperations;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.stereotype.Component;

@Component
public class CatalogSeeder implements ApplicationRunner {

    private static final int FIXTURE_COUNT = 7;
    private static final int BATCH_SIZE = 5000;

    private final MongoTemplate mongoTemplate;
    private final int generatedCount;

    public CatalogSeeder(
        MongoTemplate mongoTemplate,
        @Value("${catalog.seed.generated-count:50000}") int generatedCount
    ) {
        this.mongoTemplate = mongoTemplate;
        this.generatedCount = generatedCount;
    }

    @Override
    public void run(ApplicationArguments args) {
        ensureIndexes();

        long expectedTotal = FIXTURE_COUNT + (long) generatedCount;
        long existingCount = mongoTemplate.count(new Query(), Product.class);
        long existingFixtures = mongoTemplate.count(
            Query.query(Criteria.where("_id").in(
                "FIX-001", "FIX-002", "FIX-003", "FIX-004", "FIX-005", "FIX-006", "FIX-007"
            )),
            Product.class
        );

        if (existingCount >= expectedTotal && existingFixtures == FIXTURE_COUNT) {
            return;
        }

        if (existingCount > 0) {
            mongoTemplate.dropCollection(Product.class);
            ensureIndexes();
        }

        List<Product> batch = new ArrayList<>(BATCH_SIZE);
        batch.add(fixture("FIX-001", "Alpha Drill", Category.TOOLS, 10000, true));
        batch.add(fixture("FIX-002", "Alpha Drill", Category.TOOLS, 12000, true));
        batch.add(fixture("FIX-003", "Alpha Driver", Category.TOOLS, 15000, true));
        batch.add(fixture("FIX-004", "Alpha Hidden", Category.TOOLS, 20000, false));
        batch.add(fixture("FIX-005", "A+B Adapter", Category.ELECTRONICS, 2500, true));
        batch.add(fixture("FIX-006", "AB Adapter", Category.ELECTRONICS, 2200, true));
        batch.add(fixture("FIX-007", "Alpha Notebook", Category.OFFICE, 850, true));

        Category[] categories = Category.values();
        for (int i = 1; i <= generatedCount; i++) {
            String id = String.format(Locale.ROOT, "ITEM-%05d", i);
            String name = String.format(Locale.ROOT, "Item %05d", i);
            Category category = categories[(i - 1) % categories.length];
            int priceCents = 500 + ((i * 37) % 25000);
            boolean active = (i % 10) != 0;
            batch.add(fixture(id, name, category, priceCents, active));

            if (batch.size() >= BATCH_SIZE) {
                insertBatch(batch);
                batch.clear();
            }
        }

        if (!batch.isEmpty()) {
            insertBatch(batch);
        }
    }

    private void ensureIndexes() {
        IndexOperations indexOps = mongoTemplate.indexOps(Product.class);
        indexOps.ensureIndex(
            new Index()
                .named("idx_active_nameKey_id")
                .on("active", Sort.Direction.ASC)
                .on("nameKey", Sort.Direction.ASC)
                .on("_id", Sort.Direction.ASC)
        );
        indexOps.ensureIndex(
            new Index()
                .named("idx_active_category_nameKey_id")
                .on("active", Sort.Direction.ASC)
                .on("category", Sort.Direction.ASC)
                .on("nameKey", Sort.Direction.ASC)
                .on("_id", Sort.Direction.ASC)
        );
    }

    private void insertBatch(List<Product> batch) {
        mongoTemplate.bulkOps(BulkOperations.BulkMode.UNORDERED, Product.class)
            .insert(batch)
            .execute();
    }

    private static Product fixture(String id, String name, Category category, int priceCents, boolean active) {
        return new Product(id, name, name.toLowerCase(Locale.ROOT), category, priceCents, active);
    }
}
