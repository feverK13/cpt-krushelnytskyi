package ua.lpnu.kzp.data;

import ua.lpnu.kzp.model.Product;

import java.util.ArrayList;
import java.util.List;

/**
 * Deterministic product lists for the exporter tests.
 */
final class ExportFixtures {

    /** A name with a comma, a quote and a line break in one value. */
    static final String TRICKY_NAME = "Монітор 27\", IPS\nнова модель";

    private static final String[] CATEGORIES = {"Ноутбуки", "Миші", "Монітори", "Побутова техніка", "Дрони"};

    private ExportFixtures() {
    }

    /** Returns the six products of the CSV round trip, one of each kind and one tricky name. */
    static List<Product> sixProducts() {
        return List.of(
                Product.of("Ноутбук A", "Ноутбуки", 30000.00, 24, 2),
                Product.of("Ноутбук B", "Laptops", 20000.00, 24, 0),
                Product.of(TRICKY_NAME, "Монітори", 8000.00, 36, 1),
                Product.of("Миша M", "Миші", 8000.00, 12, 5),
                Product.of("Чайник T", "Побутова техніка", 1500.50, 12, 8),
                Product.of("Дрон D", "Дрони", 1.0E7, 6, 1));
    }

    /**
     * Builds {@code count} valid products from the index alone; every 100th name contains a comma,
     * a quote and a line break.
     */
    static List<Product> generated(int count) {
        List<Product> products = new ArrayList<>(count);
        for (int i = 0; i < count; i++) {
            String name = i % 100 == 0 ? "Товар " + i + ", \"спец\"\nрядок 2" : "Товар " + i;
            products.add(Product.of(name, CATEGORIES[i % CATEGORIES.length], 100.0 + i * 1.25, i % 37, i % 50));
        }
        return products;
    }
}
