package ua.lpnu.kzp.query;

import ua.lpnu.kzp.model.Product;
import ua.lpnu.kzp.model.ProductKind;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Tests for {@link ProductQueries#warehouseValueByKindAndCategory} (#71).
 */
class ProductQueriesTwoLevelGroupingTest {

    private static final double DELTA = 1e-9;

    @TempDir
    static Path tempDir;

    private static void assertValues(Map<String, Double> expected, Map<String, Double> actual) {
        assertEquals(expected.keySet(), actual.keySet());
        expected.forEach((category, value) -> assertEquals(value, actual.get(category), DELTA, category));
    }

    @Test
    void fixtureValuesMatchHandCalculation() {
        Map<ProductKind, Map<String, Double>> value =
                ProductQueries.warehouseValueByKindAndCategory(QueryFixtures.products());

        assertEquals(List.of(ProductKind.LAPTOP, ProductKind.PERIPHERAL, ProductKind.OTHER),
                List.copyOf(value.keySet()));
        assertValues(Map.of("Ноутбуки", 30000.00 * 2 + 20000.00 * 0), value.get(ProductKind.LAPTOP));
        assertEquals(List.of("Клавіатури", "Миші", "Монітори"), List.copyOf(value.get(ProductKind.PERIPHERAL).keySet()));
        assertValues(Map.of("Клавіатури", 3000.00 * 10, "Миші", 8000.00 * 5, "Монітори", 8000.00 * 1),
                value.get(ProductKind.PERIPHERAL));
        assertValues(Map.of("Побутова техніка", 12000.00 * 3 + 1500.50 * 8 + 1700.00 * 4),
                value.get(ProductKind.OTHER));
        assertEquals(54804.00, value.get(ProductKind.OTHER).get("Побутова техніка"), DELTA);
    }

    @Test
    void inputCsvValuesMatchHandCalculation() {
        Map<ProductKind, Map<String, Double>> value = ProductQueries.warehouseValueByKindAndCategory(
                QueryFixtures.inputCsvProducts(tempDir.resolve("two-level.log")));

        assertValues(Map.of("Ноутбуки", 24999.00 * 7), value.get(ProductKind.LAPTOP));
        assertEquals(List.of("Аксесуари", "Аудіо", "Монітори"), List.copyOf(value.get(ProductKind.PERIPHERAL).keySet()));
        assertValues(Map.of("Аксесуари", 3899.00 * 25, "Аудіо", 14299.99 * 9, "Монітори", 6499.00 * 12),
                value.get(ProductKind.PERIPHERAL));
        assertEquals(List.of("Побутова техніка", "Смартфони", "Телевізори"),
                List.copyOf(value.get(ProductKind.OTHER).keySet()));
        assertValues(Map.of("Побутова техніка", 18750.00 * 3 + 4299.50 * 0, "Смартфони", 17499.50 * 15,
                "Телевізори", 21999.00 * 4), value.get(ProductKind.OTHER));
        assertEquals(128699.91, value.get(ProductKind.PERIPHERAL).get("Аудіо"), DELTA);
        assertEquals(262492.50, value.get(ProductKind.OTHER).get("Смартфони"), DELTA);
    }

    static Stream<Arguments> controlSets() {
        return Stream.of(
                Arguments.of("fixture", QueryFixtures.products()),
                Arguments.of("data/input.csv", QueryFixtures.inputCsvProducts(tempDir.resolve("invariant.log"))));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("controlSets")
    void innerSumsEqualTheOneLevelGrouping(String label, List<Product> items) {
        Map<ProductKind, Double> byKind = ProductQueries.warehouseValueByKind(items);
        Map<ProductKind, Map<String, Double>> byKindAndCategory = ProductQueries.warehouseValueByKindAndCategory(items);

        assertEquals(byKind.keySet(), byKindAndCategory.keySet());
        byKind.forEach((kind, total) -> assertEquals(total,
                byKindAndCategory.get(kind).values().stream().mapToDouble(Double::doubleValue).sum(),
                DELTA, kind.name()));
    }

    @Test
    void categoryIsUsedAsStoredWithoutRecasing() {
        Map<ProductKind, Map<String, Double>> value = ProductQueries.warehouseValueByKindAndCategory(List.of(
                Product.of("Миша 1", "Миші", 10.00, 0, 1),
                Product.of("Миша 2", "миші", 20.00, 0, 1)));

        assertEquals(Map.of("Миші", 10.00, "миші", 20.00), value.get(ProductKind.PERIPHERAL));
    }

    @Test
    void kindsWithoutProductsAreAbsent() {
        Map<ProductKind, Map<String, Double>> value = ProductQueries.warehouseValueByKindAndCategory(
                List.of(Product.of("Миша", "Миші", 250.00, 12, 4)));

        assertEquals(Map.of(ProductKind.PERIPHERAL, Map.of("Миші", 250.00 * 4)), value);
    }

    @Test
    void emptyInputGivesEmptyMap() {
        assertTrue(ProductQueries.warehouseValueByKindAndCategory(List.of()).isEmpty());
    }

    @Test
    void nullInputIsRejected() {
        assertThrows(NullPointerException.class, () -> ProductQueries.warehouseValueByKindAndCategory(null));
    }

    @Test
    void bothLevelsRejectModification() {
        Map<ProductKind, Map<String, Double>> value =
                ProductQueries.warehouseValueByKindAndCategory(QueryFixtures.products());

        assertThrows(UnsupportedOperationException.class, () -> value.put(ProductKind.OTHER, Map.of()));
        assertThrows(UnsupportedOperationException.class, () -> value.remove(ProductKind.LAPTOP));
        assertThrows(UnsupportedOperationException.class,
                () -> value.get(ProductKind.PERIPHERAL).put("Планшети", 1.0));
        assertThrows(UnsupportedOperationException.class,
                () -> value.get(ProductKind.OTHER).remove("Побутова техніка"));
    }
}
