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
import com.example.productsearch.model.Product;
import com.example.productsearch.model.SearchCriteria;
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

/** Runs the whole API against a real MongoDB holding the full seed. */
@SpringBootTest
@AutoConfigureMockMvc
@Testcontainers
class ProductSearchApiTest {

    @Container
    @ServiceConnection
    static final MongoDBContainer MONGO = new MongoDBContainer("mongo:7.0");

    /** 50,000 generated items less the inactive tenth, plus 6 active fixtures. */
    private static final int ACTIVE_COUNT = 45_006;

    @Autowired
    private MockMvc mvc;

    @Autowired
    private MongoTemplate mongo;

    @Test
    void appliesDefaultsAndCountsOnlyActiveProducts() throws Exception {
        assertThat(mongo.count(new Query(), Product.class)).isEqualTo(50_007);

        search("", "", "", "").andExpect(status().isOk())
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
        "category, tools",
        "page, -1",
        "page, 1001",
        "page, 1.5",
        "size, 0",
        "size, 101",
        "size, abc",
        "size, 99999999999"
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

    /** A SORT or COLLSCAN stage here would mean MongoDB is not serving the query from an index. */
    @ParameterizedTest
    @ValueSource(strings = {"", "TOOLS"})
    void broadSearchFiltersAndSortsFromAnIndex(String category) {
        Query query = ProductSearchRepository.pageQuery(SearchCriteria.from(new SearchRequest("item", category, 0, 20)));
        Document filter = new Document(query.getQueryObject());
        // The raw driver has no codec for our enum, which Spring Data stores by name.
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
