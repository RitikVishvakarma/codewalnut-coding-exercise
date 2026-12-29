package com.codewalnut.catalog.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.empty;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.codewalnut.catalog.entity.Category;
import com.codewalnut.catalog.repository.ProductRepository;
import com.codewalnut.catalog.service.SearchQueryValidator;
import org.bson.Document;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
class ProductSearchControllerIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private MongoTemplate mongoTemplate;

    @Autowired
    private ProductRepository productRepository;

    @Autowired
    private SearchQueryValidator validator;

    @Test
    void searchTrimsLowercasesAndExcludesInactiveInDeterministicOrder() throws Exception {
        mockMvc.perform(get("/api/products/search")
                .param("q", " ALPHA ")
                .param("category", "TOOLS"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.items[*].id", contains("FIX-001", "FIX-002", "FIX-003")))
            .andExpect(jsonPath("$.total").value(3))
            .andExpect(jsonPath("$.totalPages").value(1))
            .andExpect(jsonPath("$.items[0].priceCents").value(10000))
            .andExpect(jsonPath("$.items[0].active").doesNotExist())
            .andExpect(jsonPath("$.items[0].nameKey").doesNotExist());
    }

    @Test
    void searchTreatsRegexAndWildcardCharactersLiterally() throws Exception {
        mockMvc.perform(get("/api/products/search").param("q", "A+B"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.items", hasSize(1)))
            .andExpect(jsonPath("$.items[0].id").value("FIX-005"))
            .andExpect(jsonPath("$.total").value(1));

        mockMvc.perform(get("/api/products/search").param("q", ".*"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.items", empty()))
            .andExpect(jsonPath("$.total").value(0))
            .andExpect(jsonPath("$.totalPages").value(0));

        mockMvc.perform(get("/api/products/search").param("q", "%"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.items", empty()))
            .andExpect(jsonPath("$.total").value(0));
    }

    @Test
    void searchFiltersByCategoryAndRejectsInvalidCategory() throws Exception {
        mockMvc.perform(get("/api/products/search")
                .param("q", "alpha")
                .param("category", "OFFICE"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.items", hasSize(1)))
            .andExpect(jsonPath("$.items[0].id").value("FIX-007"));

        mockMvc.perform(get("/api/products/search").param("category", "TO"))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.status").value(400));
    }

    @Test
    void searchPaginatesDeterministicallyIncludingOutOfRangeValidPage() throws Exception {
        mockMvc.perform(get("/api/products/search")
                .param("q", "alpha")
                .param("category", "TOOLS")
                .param("page", "0")
                .param("size", "2"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.items[*].id", contains("FIX-001", "FIX-002")))
            .andExpect(jsonPath("$.page").value(0))
            .andExpect(jsonPath("$.size").value(2))
            .andExpect(jsonPath("$.total").value(3))
            .andExpect(jsonPath("$.totalPages").value(2));

        mockMvc.perform(get("/api/products/search")
                .param("q", "alpha")
                .param("category", "TOOLS")
                .param("page", "1")
                .param("size", "2"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.items[*].id", contains("FIX-003")))
            .andExpect(jsonPath("$.total").value(3))
            .andExpect(jsonPath("$.totalPages").value(2));

        mockMvc.perform(get("/api/products/search")
                .param("q", "alpha")
                .param("category", "TOOLS")
                .param("page", "2")
                .param("size", "2"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.items", empty()))
            .andExpect(jsonPath("$.total").value(3))
            .andExpect(jsonPath("$.totalPages").value(2));
    }

    @Test
    void searchRejectsInvalidBoundsAndNonNumericParameters() throws Exception {
        mockMvc.perform(get("/api/products/search").param("page", "-1"))
            .andExpect(status().isBadRequest());
        mockMvc.perform(get("/api/products/search").param("page", "1001"))
            .andExpect(status().isBadRequest());
        mockMvc.perform(get("/api/products/search").param("size", "0"))
            .andExpect(status().isBadRequest());
        mockMvc.perform(get("/api/products/search").param("size", "101"))
            .andExpect(status().isBadRequest());
        mockMvc.perform(get("/api/products/search").param("size", "abc"))
            .andExpect(status().isBadRequest());
        mockMvc.perform(get("/api/products/search").param("q", "x".repeat(81)))
            .andExpect(status().isBadRequest());
    }

    @Test
    void defaultSearchReturnsSeededActiveCatalogCountAndUsesCompoundIndex() throws Exception {
        mockMvc.perform(get("/api/products/search"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.items", hasSize(20)))
            .andExpect(jsonPath("$.total").value(45006))
            .andExpect(jsonPath("$.totalPages").value(2251));

        Query query = productRepository.buildSearchQuery(
                validator.toAnchoredLiteralRegex("alpha"),
                Category.TOOLS
            )
            .with(Sort.by(Sort.Order.asc("nameKey"), Sort.Order.asc("_id")))
            .with(PageRequest.of(0, 20));

        Document explainCommand = new Document("explain", new Document("find", "products")
            .append("filter", query.getQueryObject())
            .append("sort", query.getSortObject())
            .append("limit", 20))
            .append("verbosity", "executionStats");

        Document explainResult = mongoTemplate.executeCommand(explainCommand);
        Document executionStats = explainResult.get("executionStats", Document.class);
        assertThat(executionStats).isNotNull();
        assertThat(executionStats.getInteger("totalDocsExamined")).isLessThanOrEqualTo(10);

        String planText = explainResult.toJson();
        assertThat(planText).contains("IXSCAN");
        assertThat(planText).doesNotContain("COLLSCAN");
    }
}
