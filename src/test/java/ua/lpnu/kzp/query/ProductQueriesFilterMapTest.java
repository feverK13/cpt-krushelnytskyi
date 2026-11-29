package ua.lpnu.kzp.query;

import ua.lpnu.kzp.model.Product;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static ua.lpnu.kzp.query.QueryFixtures.KETTLE_FIRST;
import static ua.lpnu.kzp.query.QueryFixtures.KETTLE_SECOND;
import static ua.lpnu.kzp.query.QueryFixtures.KEYBOARD_K;
import static ua.lpnu.kzp.query.QueryFixtures.LAPTOP_A;
import static ua.lpnu.kzp.query.QueryFixtures.MONITOR_X;
import static ua.lpnu.kzp.query.QueryFixtures.MOUSE_M;
import static ua.lpnu.kzp.query.QueryFixtures.VACUUM_V;

/**
 * Tests for {@link ProductQueries#availableProducts} and {@link ProductQueries#productNames} (#63).
 */
class ProductQueriesFilterMapTest {

    @Test
    void availableProductsDropsOnlyZeroStockAndKeepsSourceOrder() {
        assertEquals(
                List.of(LAPTOP_A, MONITOR_X, MOUSE_M, KEYBOARD_K, VACUUM_V, KETTLE_FIRST, KETTLE_SECOND),
                ProductQueries.availableProducts(QueryFixtures.products()));
    }

    @ParameterizedTest(name = "stock {0} -> included {1}")
    @CsvSource({"0, false", "1, true", "2, true"})
    void stockBoundary(int stock, boolean included) {
        Product product = Product.of("Товар", "Миші", 100.00, 12, stock);
        assertEquals(included ? List.of(product) : List.of(),
                ProductQueries.availableProducts(List.of(product)));
    }

    @Test
    void productNamesKeepsSourceOrderAndDuplicates() {
        assertEquals(
                List.of("Ноутбук A", "Ноутбук B", "Монітор X", "Миша M", "Клавіатура K",
                        "Пилосос V", "Чайник T", "Чайник T"),
                ProductQueries.productNames(QueryFixtures.products()));
    }

    @Test
    void emptyInputGivesEmptyLists() {
        assertTrue(ProductQueries.availableProducts(List.of()).isEmpty());
        assertTrue(ProductQueries.productNames(List.of()).isEmpty());
    }

    @Test
    void nullInputIsRejected() {
        NullPointerException filter = assertThrows(NullPointerException.class,
                () -> ProductQueries.availableProducts(null));
        assertEquals("items must not be null", filter.getMessage());
        assertThrows(NullPointerException.class, () -> ProductQueries.productNames(null));
    }
}
