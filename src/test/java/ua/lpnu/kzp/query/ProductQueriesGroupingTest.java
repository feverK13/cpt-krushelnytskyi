package ua.lpnu.kzp.query;

import ua.lpnu.kzp.model.Product;
import ua.lpnu.kzp.model.ProductKind;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Tests for {@link ProductQueries#warehouseValueByKind} (#64).
 */
class ProductQueriesGroupingTest {

    private static final double DELTA = 1e-9;

    @Test
    void sumsMatchHandCalculation() {
        Map<ProductKind, Double> value = ProductQueries.warehouseValueByKind(QueryFixtures.products());

        assertEquals(30000.00 * 2 + 20000.00 * 0, value.get(ProductKind.LAPTOP), DELTA);
        assertEquals(8000.00 * 1 + 8000.00 * 5 + 3000.00 * 10, value.get(ProductKind.PERIPHERAL), DELTA);
        assertEquals(12000.00 * 3 + 1500.50 * 8 + 1700.00 * 4, value.get(ProductKind.OTHER), DELTA);
        assertEquals(60000.00, value.get(ProductKind.LAPTOP), DELTA);
        assertEquals(78000.00, value.get(ProductKind.PERIPHERAL), DELTA);
        assertEquals(54804.00, value.get(ProductKind.OTHER), DELTA);
    }

    @Test
    void keysFollowEnumOrderLikeEnumMap() {
        List<Product> reversedKinds = List.of(
                Product.of("Чайник", "Кухня", 10.00, 0, 1),
                Product.of("Миша", "Миші", 20.00, 0, 1),
                Product.of("Ноутбук", "Ноутбуки", 30.00, 0, 1));

        assertEquals(List.of(ProductKind.LAPTOP, ProductKind.PERIPHERAL, ProductKind.OTHER),
                List.copyOf(ProductQueries.warehouseValueByKind(reversedKinds).keySet()));
    }

    @Test
    void kindsWithoutProductsAreAbsent() {
        Map<ProductKind, Double> value = ProductQueries.warehouseValueByKind(
                List.of(Product.of("Миша", "Миші", 250.00, 12, 4)));

        assertEquals(Map.of(ProductKind.PERIPHERAL, 250.00 * 4), value);
        assertFalse(value.containsKey(ProductKind.LAPTOP));
        assertFalse(value.containsKey(ProductKind.OTHER));
    }

    @Test
    void zeroStockKeepsKindWithZeroValue() {
        Map<ProductKind, Double> value = ProductQueries.warehouseValueByKind(
                List.of(Product.of("Ноутбук", "Ноутбуки", 20000.00, 24, 0)));

        assertEquals(Map.of(ProductKind.LAPTOP, 0.0), value);
    }

    @Test
    void emptyInputGivesEmptyMap() {
        assertTrue(ProductQueries.warehouseValueByKind(List.of()).isEmpty());
    }

    @Test
    void nullInputIsRejected() {
        assertThrows(NullPointerException.class, () -> ProductQueries.warehouseValueByKind(null));
    }
}
