package com.example.productsearch.seed;

import static com.example.productsearch.model.Category.ELECTRONICS;
import static com.example.productsearch.model.Category.OFFICE;
import static com.example.productsearch.model.Category.TOOLS;

import com.example.productsearch.model.Category;
import com.example.productsearch.model.Product;
import java.util.List;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.data.mongodb.core.BulkOperations;
import org.springframework.data.mongodb.core.FindAndReplaceOptions;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.stereotype.Component;

/** Adds the 7 products from the spec and 50,000 generated ones when the app first starts. */
@Component
public class ProductSeeder implements ApplicationRunner {

    static final int GENERATED_COUNT = 50_000;

    static final List<Product> FIXTURES = List.of(
            Product.of("FIX-001", "Alpha Drill", TOOLS, 10_000, true),
            Product.of("FIX-002", "Alpha Drill", TOOLS, 12_000, true),
            Product.of("FIX-003", "Alpha Driver", TOOLS, 1_550, true),
            Product.of("FIX-004", "Alpha Hidden", TOOLS, 9_900, false),
            Product.of("FIX-005", "A+B Adapter", ELECTRONICS, 2_499, true),
            Product.of("FIX-006", "AB Adapter", ELECTRONICS, 1_999, true),
            Product.of("FIX-007", "Alpha Notebook", OFFICE, 799, true));

    static final int TOTAL_COUNT = GENERATED_COUNT + FIXTURES.size();

    private static final Logger log = LoggerFactory.getLogger(ProductSeeder.class);

    private final MongoTemplate mongo;

    public ProductSeeder(MongoTemplate mongo) {
        this.mongo = mongo;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (mongo.count(new Query(), Product.class) >= TOTAL_COUNT) {
            return;
        }
        // Upsert, so if seeding is interrupted the next start can finish it.
        BulkOperations upserts = mongo.bulkOps(BulkOperations.BulkMode.UNORDERED, Product.class);
        Stream.concat(FIXTURES.stream(), IntStream.rangeClosed(1, GENERATED_COUNT).mapToObj(ProductSeeder::item))
                .forEach(product -> upserts.replaceOne(
                        Query.query(Criteria.where("_id").is(product.id())),
                        product,
                        FindAndReplaceOptions.options().upsert()));
        upserts.execute();
        log.info("Seeded {} products", TOTAL_COUNT);
    }

    /** Every 10th item is hidden, so we can see that hidden products are left out. */
    private static Product item(int number) {
        Category category = Category.values()[number % Category.values().length];
        int priceCents = 100 + number * 37 % 50_000;
        return Product.of(
                "ITEM-%05d".formatted(number), "Item %05d".formatted(number), category, priceCents, number % 10 != 0);
    }
}
