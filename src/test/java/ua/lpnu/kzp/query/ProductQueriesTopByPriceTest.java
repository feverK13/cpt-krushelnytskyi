package ua.lpnu.kzp.query;

import ua.lpnu.kzp.model.Product;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.List;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static ua.lpnu.kzp.query.QueryFixtures.KETTLE_FIRST;
import static ua.lpnu.kzp.query.QueryFixtures.KETTLE_SECOND;
import static ua.lpnu.kzp.query.QueryFixtures.KEYBOARD_K;
import static ua.lpnu.kzp.query.QueryFixtures.LAPTOP_A;
import static ua.lpnu.kzp.query.QueryFixtures.LAPTOP_B;
import static ua.lpnu.kzp.query.QueryFixtures.MONITOR_X;
import static ua.lpnu.kzp.query.QueryFixtures.MOUSE_M;
import static ua.lpnu.kzp.query.QueryFixtures.VACUUM_V;

/**
 * Tests for {@link ProductQueries#topByPrice} (#66).
 */
class ProductQueriesTopByPriceTest {

    private static final List<Product> FULL_ORDER = List.of(
            LAPTOP_A, LAPTOP_B, VACUUM_V, MOUSE_M, MONITOR_X, KEYBOARD_K, KETTLE_SECOND, KETTLE_FIRST);

    static Stream<Arguments> limits() {
        return Stream.of(
                Arguments.of(0, List.of()),
                Arguments.of(1, List.of(LAPTOP_A)),
                Arguments.of(5, List.of(LAPTOP_A, LAPTOP_B, VACUUM_V, MOUSE_M, MONITOR_X)),
                Arguments.of(8, FULL_ORDER),
                Arguments.of(100, FULL_ORDER));
    }

    @ParameterizedTest(name = "limit {0}")
    @MethodSource("limits")
    void returnsSortedPrefix(int limit, List<Product> expected) {
        assertEquals(expected, ProductQueries.topByPrice(QueryFixtures.products(), limit));
    }

    @Test
    void defaultTopFiveDropsTheSixth() {
        List<Product> top = ProductQueries.topByPrice(QueryFixtures.products(), ProductQueries.DEFAULT_TOP_N);

        assertEquals(5, ProductQueries.DEFAULT_TOP_N);
        assertEquals(List.of("Ноутбук A", "Ноутбук B", "Пилосос V", "Миша M", "Монітор X"),
                top.stream().map(Product::getName).toList());
    }

    @Test
    void priceTieIsDecidedByNameAscending() {
        assertEquals(List.of(MOUSE_M, MONITOR_X),
                ProductQueries.topByPrice(List.of(MONITOR_X, MOUSE_M), 2));
    }

    @Test
    void negativeLimitIsRejected() {
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class,
                () -> ProductQueries.topByPrice(QueryFixtures.products(), -1));
        assertEquals("limit must not be negative: -1", e.getMessage());
    }

    @Test
    void emptyInputGivesEmptyList() {
        assertEquals(List.of(), ProductQueries.topByPrice(List.of(), 5));
    }

    @Test
    void nullInputIsRejected() {
        assertThrows(NullPointerException.class, () -> ProductQueries.topByPrice(null, 5));
    }
}
