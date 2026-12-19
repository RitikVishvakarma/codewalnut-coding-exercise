package com.codewalnut.catalog.seed;

import com.codewalnut.catalog.entity.Category;
import java.sql.PreparedStatement;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

@Component
public class CatalogSeeder implements ApplicationRunner {

    private static final String INSERT_SQL =
        "INSERT INTO products (id, name, name_key, category, price_cents, active) VALUES (?, ?, ?, ?, ?, ?)";

    private static final int BATCH_SIZE = 1000;

    private final JdbcTemplate jdbcTemplate;
    private final int generatedCount;

    public CatalogSeeder(
        JdbcTemplate jdbcTemplate,
        @Value("${catalog.seed.generated-count:50000}") int generatedCount
    ) {
        this.jdbcTemplate = jdbcTemplate;
        this.generatedCount = generatedCount;
    }

    @Override
    public void run(ApplicationArguments args) {
        Long existing = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM products", Long.class);
        if (existing != null && existing > 0) {
            return;
        }

        List<SeedRow> rows = new ArrayList<>(7 + generatedCount);
        rows.add(fixture("FIX-001", "Alpha Drill", Category.TOOLS, 10000, true));
        rows.add(fixture("FIX-002", "Alpha Drill", Category.TOOLS, 12000, true));
        rows.add(fixture("FIX-003", "Alpha Driver", Category.TOOLS, 15000, true));
        rows.add(fixture("FIX-004", "Alpha Hidden", Category.TOOLS, 20000, false));
        rows.add(fixture("FIX-005", "A+B Adapter", Category.ELECTRONICS, 2500, true));
        rows.add(fixture("FIX-006", "AB Adapter", Category.ELECTRONICS, 2200, true));
        rows.add(fixture("FIX-007", "Alpha Notebook", Category.OFFICE, 850, true));

        Category[] categories = Category.values();
        for (int i = 1; i <= generatedCount; i++) {
            String id = String.format(Locale.ROOT, "ITEM-%05d", i);
            String name = String.format(Locale.ROOT, "Item %05d", i);
            Category category = categories[(i - 1) % categories.length];
            int priceCents = 500 + ((i * 37) % 25000);
            boolean active = (i % 10) != 0;
            rows.add(fixture(id, name, category, priceCents, active));
        }

        jdbcTemplate.batchUpdate(INSERT_SQL, rows, BATCH_SIZE, (PreparedStatement ps, SeedRow row) -> {
            ps.setString(1, row.id());
            ps.setString(2, row.name());
            ps.setString(3, row.nameKey());
            ps.setString(4, row.category().name());
            ps.setInt(5, row.priceCents());
            ps.setBoolean(6, row.active());
        });
    }

    private static SeedRow fixture(String id, String name, Category category, int priceCents, boolean active) {
        return new SeedRow(id, name, name.toLowerCase(Locale.ROOT), category, priceCents, active);
    }

    private record SeedRow(String id, String name, String nameKey, Category category, int priceCents, boolean active) {
    }
}
