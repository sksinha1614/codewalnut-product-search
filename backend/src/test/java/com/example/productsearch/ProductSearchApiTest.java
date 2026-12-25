package com.example.productsearch;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.aMapWithSize;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.empty;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.productsearch.dto.SearchRequest;
import com.example.productsearch.model.Category;
import com.example.productsearch.model.Product;
import com.example.productsearch.model.ValidSearch;
import com.example.productsearch.repository.ProductSearchRepository;
import org.bson.Document;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.mongodb.MongoDBContainer;

/** Tests the API with a real MongoDB and all 50,007 products. */
@SpringBootTest
@AutoConfigureMockMvc
@Testcontainers
class ProductSearchApiTest {

    @Container
    @ServiceConnection
    static final MongoDBContainer MONGO = new MongoDBContainer("mongo:7.0");

    /** 45,000 generated items that are not hidden, plus 6 from the spec. */
    private static final int ACTIVE_COUNT = 45_006;

    private static final String HIGHEST_CHARACTER = Character.toString(Character.MAX_CODE_POINT);

    @Autowired
    private MockMvc mvc;

    @Autowired
    private MongoTemplate mongo;

    @Test
    void appliesDefaultsAndCountsOnlyActiveProducts() throws Exception {
        assertThat(mongo.count(new Query(), Product.class)).isEqualTo(50_007);

        mvc.perform(get("/api/products/search")).andExpect(status().isOk())
                .andExpect(jsonPath("$.items", hasSize(20)))
                .andExpect(jsonPath("$.page").value(0))
                .andExpect(jsonPath("$.size").value(20))
                .andExpect(jsonPath("$.total").value(ACTIVE_COUNT))
                .andExpect(jsonPath("$.totalPages").value(2251));
    }

    @Test
    void combinesPrefixAndCategoryInAStableOrderWithoutHiddenProducts() throws Exception {
        search(" ALPHA ", "TOOLS", "0", "20").andExpect(status().isOk())
                .andExpect(jsonPath("$.items[*].id", contains("FIX-001", "FIX-002", "FIX-003")));
        search("alpha", "OFFICE", "0", "20")
                .andExpect(jsonPath("$.items[*].id", contains("FIX-007")));
    }

    @Test
    void returnsOnlyPublicFields() throws Exception {
        search("alpha drill", "", "0", "1")
                .andExpect(jsonPath("$.items[0]", aMapWithSize(4)))
                .andExpect(jsonPath("$.items[0].id").value("FIX-001"))
                .andExpect(jsonPath("$.items[0].name").value("Alpha Drill"))
                .andExpect(jsonPath("$.items[0].category").value("TOOLS"))
                .andExpect(jsonPath("$.items[0].priceCents").value(10_000));
    }

    @Test
    void treatsRegexCharactersLiterally() throws Exception {
        search("A+B", "", "0", "20").andExpect(jsonPath("$.items[*].id", contains("FIX-005")));
        search(".*", "", "0", "20").andExpect(status().isOk())
                .andExpect(jsonPath("$.items", empty()))
                .andExpect(jsonPath("$.total").value(0))
                .andExpect(jsonPath("$.totalPages").value(0));
    }

    @Test
    void matchesPrefixesOnly() throws Exception {
        search("drill", "", "0", "20").andExpect(jsonPath("$.total").value(0));
    }

    /** U+10FFFF is the highest character. U+D7FF is the last one before a gap of numbers that are not characters. */
    @ParameterizedTest
    @ValueSource(strings = {"zed", "zed\uD7FF", "zed\uDBFF\uDFFF", "\uDBFF\uDFFF"})
    void findsNamesWithTheHighestCharacterAfterThePrefix(String prefix) throws Exception {
        Product product = Product.of("TEST-1", prefix + HIGHEST_CHARACTER + "x", Category.TOOLS, 100, true);
        mongo.save(product);
        try {
            search(prefix, "", "0", "20").andExpect(jsonPath("$.items[*].id", contains("TEST-1")));
        } finally {
            mongo.remove(product);
        }
    }

    @Test
    void pagesThroughResultsAndKeepsTheTotalPastTheEnd() throws Exception {
        search("alpha", "TOOLS", "0", "2")
                .andExpect(jsonPath("$.items[*].id", contains("FIX-001", "FIX-002")))
                .andExpect(jsonPath("$.total").value(3))
                .andExpect(jsonPath("$.totalPages").value(2));
        search("alpha", "TOOLS", "1", "2")
                .andExpect(jsonPath("$.items[*].id", contains("FIX-003")));
        search("alpha", "TOOLS", "2", "2").andExpect(status().isOk())
                .andExpect(jsonPath("$.items", empty()))
                .andExpect(jsonPath("$.total").value(3));
    }

    @ParameterizedTest
    @CsvSource({
        "category, TO",
        "page, -1",
        "page, 1001",
        "size, 0",
        "size, 101",
        "size, abc",
        "page, ''",
        "size, ''"
    })
    void rejectsInvalidParameters(String name, String value) throws Exception {
        mvc.perform(get("/api/products/search").param(name, value))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").isNotEmpty());
    }

    @Test
    void rejectsAnOverlongQuery() throws Exception {
        search("a".repeat(81), "", "0", "20").andExpect(status().isBadRequest());
    }

    /** IXSCAN means an index was used. COLLSCAN would mean reading every product, and SORT sorting in memory. */
    @ParameterizedTest
    @ValueSource(strings = {"", "TOOLS"})
    void broadSearchFiltersAndSortsFromAnIndex(String category) {
        ValidSearch search = ValidSearch.from(new SearchRequest("item", category, "0", "20"));
        Query query = ProductSearchRepository.pageQuery(search);
        Document filter = new Document(query.getQueryObject());
        // Here we call MongoDB directly, so the category has to be plain text.
        filter.computeIfPresent("category", (key, value) -> value.toString());

        Document plan = mongo.getCollection("products").find(filter)
                .sort(query.getSortObject())
                .limit(query.getLimit())
                .explain();

        String winningPlan = plan.get("queryPlanner", Document.class).get("winningPlan", Document.class).toJson();
        assertThat(winningPlan).contains("IXSCAN").doesNotContain("COLLSCAN", "\"SORT\"");
        assertThat(plan.get("executionStats", Document.class).getInteger("totalKeysExamined")).isEqualTo(20);
    }

    private ResultActions search(String q, String category, String page, String size) throws Exception {
        return mvc.perform(get("/api/products/search")
                .param("q", q)
                .param("category", category)
                .param("page", page)
                .param("size", size));
    }
}
