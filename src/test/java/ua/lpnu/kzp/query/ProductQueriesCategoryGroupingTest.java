package ua.lpnu.kzp.query;

import ua.lpnu.kzp.model.Product;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Tests for {@link ProductQueries#warehouseValueByCategory} (#82).
 */
class ProductQueriesCategoryGroupingTest {

    private static final double DELTA = 1e-9;

    @Test
    void sumsMatchHandCalculation() {
        Map<String, Double> value = ProductQueries.warehouseValueByCategory(QueryFixtures.products());

        assertEquals(5, value.size());
        assertEquals(3000.00 * 10, value.get("Клавіатури"), DELTA);
        assertEquals(8000.00 * 5, value.get("Миші"), DELTA);
        assertEquals(8000.00 * 1, value.get("Монітори"), DELTA);
        assertEquals(30000.00 * 2 + 20000.00 * 0, value.get("Ноутбуки"), DELTA);
        assertEquals(12000.00 * 3 + 1500.50 * 8 + 1700.00 * 4, value.get("Побутова техніка"), DELTA);
        assertEquals(30000.00, value.get("Клавіатури"), DELTA);
        assertEquals(40000.00, value.get("Миші"), DELTA);
        assertEquals(8000.00, value.get("Монітори"), DELTA);
        assertEquals(60000.00, value.get("Ноутбуки"), DELTA);
        assertEquals(54804.00, value.get("Побутова техніка"), DELTA);
    }

    @Test
    void keysFollowNaturalStringOrderWhateverTheInputOrder() {
        List<String> expected = List.of("Клавіатури", "Миші", "Монітори", "Ноутбуки", "Побутова техніка");
        List<Product> reversed = new ArrayList<>(QueryFixtures.products());
        Collections.reverse(reversed);

        assertEquals(expected, List.copyOf(ProductQueries.warehouseValueByCategory(QueryFixtures.products()).keySet()));
        assertEquals(expected, List.copyOf(ProductQueries.warehouseValueByCategory(reversed).keySet()));
    }

    @Test
    void zeroStockKeepsCategoryWithZeroValue() {
        Map<String, Double> value = ProductQueries.warehouseValueByCategory(
                List.of(Product.of("Ноутбук", "Ноутбуки", 20000.00, 24, 0)));

        assertEquals(Map.of("Ноутбуки", 0.0), value);
    }

    @Test
    void emptyInputGivesEmptyMap() {
        assertTrue(ProductQueries.warehouseValueByCategory(List.of()).isEmpty());
    }

    @Test
    void inputListIsUnchanged() {
        List<Product> input = new ArrayList<>(QueryFixtures.products());
        List<Product> snapshot = List.copyOf(input);

        ProductQueries.warehouseValueByCategory(input);

        assertEquals(snapshot.size(), input.size());
        for (int i = 0; i < snapshot.size(); i++) {
            assertSame(snapshot.get(i), input.get(i), "element " + i);
        }
    }

    @Test
    void nullInputIsRejected() {
        assertThrows(NullPointerException.class, () -> ProductQueries.warehouseValueByCategory(null));
    }
}
