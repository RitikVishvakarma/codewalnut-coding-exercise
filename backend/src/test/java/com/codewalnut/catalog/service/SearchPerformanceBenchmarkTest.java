package com.codewalnut.catalog.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.codewalnut.catalog.dto.ProductSearchResponse;
import com.codewalnut.catalog.entity.Category;
import com.codewalnut.catalog.repository.ProductRepository;
import java.util.Arrays;
import org.bson.Document;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Query;

@SpringBootTest
class SearchPerformanceBenchmarkTest {

    private static final int WARMUP_RUNS = 10;
    private static final int BENCHMARK_RUNS = 60;

    @Autowired
    private ProductSearchService productSearchService;

    @Autowired
    private ProductRepository productRepository;

    @Autowired
    private SearchQueryValidator validator;

    @Autowired
    private MongoTemplate mongoTemplate;

    @Test
    void sequentialBroadSearchesAndExplainPlansMeetPerformanceExpectations() {
        for (int i = 0; i < WARMUP_RUNS; i++) {
            productSearchService.search("item 00", null, 0, 20);
        }

        double[] latenciesMs = new double[BENCHMARK_RUNS];
        for (int i = 0; i < BENCHMARK_RUNS; i++) {
            long startNanos = System.nanoTime();
            ProductSearchResponse response = productSearchService.search("item 00", null, i % 5, 20);
            long elapsedNanos = System.nanoTime() - startNanos;
            latenciesMs[i] = elapsedNanos / 1_000_000.0;
            assertThat(response.total()).isEqualTo(900);
            assertThat(response.items()).hasSize(20);
        }

        Arrays.sort(latenciesMs);
        double p50 = latenciesMs[(int) Math.floor(0.50 * (BENCHMARK_RUNS - 1))];
        double p95 = latenciesMs[(int) Math.ceil(0.95 * BENCHMARK_RUNS) - 1];
        double max = latenciesMs[BENCHMARK_RUNS - 1];

        Query broadQuery = productRepository.buildSearchQuery(
                validator.toAnchoredLiteralRegex("item 00"),
                null
            )
            .with(Sort.by(Sort.Order.asc("nameKey"), Sort.Order.asc("_id")))
            .with(PageRequest.of(0, 20));

        Document explainFind = mongoTemplate.executeCommand(
            new Document("explain", new Document("find", "products")
                .append("filter", broadQuery.getQueryObject())
                .append("sort", broadQuery.getSortObject())
                .append("limit", 20))
                .append("verbosity", "executionStats")
        );

        Document execStats = explainFind.get("executionStats", Document.class);
        assertThat(execStats).isNotNull();
        int docsExamined = execStats.getInteger("totalDocsExamined");
        int keysExamined = execStats.getInteger("totalKeysExamined");

        Query categoryQuery = productRepository.buildSearchQuery(
                validator.toAnchoredLiteralRegex("alpha"),
                Category.TOOLS
            )
            .with(Sort.by(Sort.Order.asc("nameKey"), Sort.Order.asc("_id")))
            .with(PageRequest.of(0, 20));

        Document explainCat = mongoTemplate.executeCommand(
            new Document("explain", new Document("find", "products")
                .append("filter", categoryQuery.getQueryObject())
                .append("sort", categoryQuery.getSortObject())
                .append("limit", 20))
                .append("verbosity", "executionStats")
        );
        Document catStats = explainCat.get("executionStats", Document.class);

        System.out.printf(
            "BENCHMARK_SUMMARY runs=%d p50=%.2fms p95=%.2fms max=%.2fms broadDocsExamined=%d broadKeysExamined=%d catDocsExamined=%d catKeysExamined=%d%n",
            BENCHMARK_RUNS, p50, p95, max, docsExamined, keysExamined,
            catStats.getInteger("totalDocsExamined"),
            catStats.getInteger("totalKeysExamined")
        );

        assertThat(p95).isLessThanOrEqualTo(200.0);
        assertThat(docsExamined).isLessThanOrEqualTo(20);
        assertThat(explainFind.toJson()).contains("IXSCAN");
    }
}
