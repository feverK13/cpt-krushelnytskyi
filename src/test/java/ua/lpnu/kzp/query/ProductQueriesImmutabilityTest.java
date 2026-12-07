package ua.lpnu.kzp.query;

import ua.lpnu.kzp.model.Product;
import ua.lpnu.kzp.model.ProductKind;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * Proves that no {@link ProductQueries} method mutates its input and that collection results
 * cannot be modified (#68).
 */
class ProductQueriesImmutabilityTest {

    static Stream<Arguments> queries() {
        return Stream.of(
                query("availableProducts", ProductQueries::availableProducts),
                query("productNames", ProductQueries::productNames),
                query("warehouseValueByCategory", ProductQueries::warehouseValueByCategory),
                query("warehouseValueByKind", ProductQueries::warehouseValueByKind),
                query("warehouseValueByKindAndCategory", ProductQueries::warehouseValueByKindAndCategory),
                query("priceStatistics", ProductQueries::priceStatistics),
                query("topByPrice", items -> ProductQueries.topByPrice(items, ProductQueries.DEFAULT_TOP_N)),
                query("findByName", items -> ProductQueries.findByName(items, "Чайник T")));
    }

    private static Arguments query(String name, Function<List<Product>, ?> query) {
        return Arguments.of(name, query);
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("queries")
    void inputListIsUnchanged(String name, Function<List<Product>, ?> query) {
        List<Product> input = new ArrayList<>(QueryFixtures.products());
        List<Product> snapshot = List.copyOf(input);

        query.apply(input);

        assertEquals(snapshot.size(), input.size());
        for (int i = 0; i < snapshot.size(); i++) {
            assertSame(snapshot.get(i), input.get(i), "element " + i);
        }
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("queries")
    void worksOnUnmodifiableInput(String name, Function<List<Product>, ?> query) {
        assertDoesNotThrow(() -> query.apply(List.copyOf(QueryFixtures.products())));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("queries")
    void nullInputIsRejected(String name, Function<List<Product>, ?> query) {
        assertThrows(NullPointerException.class, () -> query.apply(null));
    }

    @Test
    void listResultsRejectModification() {
        List<Product> items = QueryFixtures.products();

        assertThrows(UnsupportedOperationException.class,
                () -> ProductQueries.availableProducts(items).add(QueryFixtures.LAPTOP_A));
        assertThrows(UnsupportedOperationException.class,
                () -> ProductQueries.productNames(items).add("Планшет"));
        assertThrows(UnsupportedOperationException.class,
                () -> ProductQueries.topByPrice(items, 3).remove(0));
    }

    @Test
    void mapResultRejectsModification() {
        Map<ProductKind, Double> value = ProductQueries.warehouseValueByKind(QueryFixtures.products());

        assertThrows(UnsupportedOperationException.class, () -> value.put(ProductKind.OTHER, 0.0));
        assertThrows(UnsupportedOperationException.class, () -> value.remove(ProductKind.LAPTOP));
    }

    @Test
    void categoryMapResultRejectsModification() {
        Map<String, Double> value = ProductQueries.warehouseValueByCategory(QueryFixtures.products());

        assertThrows(UnsupportedOperationException.class, () -> value.put("Планшети", 0.0));
        assertThrows(UnsupportedOperationException.class, () -> value.remove("Миші"));
    }
}
