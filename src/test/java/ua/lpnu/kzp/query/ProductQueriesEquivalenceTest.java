package ua.lpnu.kzp.query;

import ua.lpnu.kzp.data.CsvReader;
import ua.lpnu.kzp.data.InputProcessor;
import ua.lpnu.kzp.logging.AppLogger;
import ua.lpnu.kzp.model.Product;
import ua.lpnu.kzp.model.ProductKind;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.io.IOException;
import java.io.OutputStream;
import java.io.PrintStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.DoubleSummaryStatistics;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

/**
 * Loop-vs-stream equivalence of every {@link ProductQueries} method against {@link LegacyProductLoops} (#68).
 *
 * <p>Doubles are compared with {@value #TOLERANCE}: {@code DoubleStream.sum} uses compensated
 * summation, so a stream sum may differ from a plain loop sum in the last bits.
 */
class ProductQueriesEquivalenceTest {

    private static final double TOLERANCE = 1e-9;

    @TempDir
    static Path tempDir;

    static Stream<Arguments> controlSets() {
        return Stream.of(
                Arguments.of("fixture", QueryFixtures.products()),
                Arguments.of("data/input.csv", inputCsvProducts()),
                Arguments.of("empty", List.of()));
    }

    /** Valid products of {@code data/input.csv}, read through the same pipeline as the application. */
    private static List<Product> inputCsvProducts() {
        Path logFile = tempDir.resolve("equivalence.log");
        PrintStream silent = new PrintStream(OutputStream.nullOutputStream(), true, StandardCharsets.UTF_8);
        try (AppLogger logger = AppLogger.create(logFile, false, silent)) {
            List<String> lines = CsvReader.readLines(Path.of("data", "input.csv"));
            return InputProcessor.process(lines, logger).products().all();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("controlSets")
    void filterAndMapAreEqual(String label, List<Product> items) {
        assertEquals(LegacyProductLoops.availableProducts(items), ProductQueries.availableProducts(items));
        assertEquals(LegacyProductLoops.productNames(items), ProductQueries.productNames(items));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("controlSets")
    void categoryGroupingIsEqual(String label, List<Product> items) {
        Map<String, Double> expected = LegacyProductLoops.warehouseValueByCategory(items);
        Map<String, Double> actual = ProductQueries.warehouseValueByCategory(items);

        assertEquals(List.copyOf(expected.keySet()), List.copyOf(actual.keySet()));
        expected.forEach((category, value) -> assertEquals(value, actual.get(category), TOLERANCE, category));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("controlSets")
    void groupingIsEqual(String label, List<Product> items) {
        Map<ProductKind, Double> expected = LegacyProductLoops.warehouseValueByKind(items);
        Map<ProductKind, Double> actual = ProductQueries.warehouseValueByKind(items);

        assertEquals(List.copyOf(expected.keySet()), List.copyOf(actual.keySet()));
        expected.forEach((kind, value) -> assertEquals(value, actual.get(kind), TOLERANCE, kind.name()));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("controlSets")
    void twoLevelGroupingIsEqual(String label, List<Product> items) {
        Map<ProductKind, Map<String, Double>> expected = LegacyProductLoops.warehouseValueByKindAndCategory(items);
        Map<ProductKind, Map<String, Double>> actual = ProductQueries.warehouseValueByKindAndCategory(items);

        assertEquals(List.copyOf(expected.keySet()), List.copyOf(actual.keySet()));
        expected.forEach((kind, categories) -> {
            assertEquals(List.copyOf(categories.keySet()), List.copyOf(actual.get(kind).keySet()), kind.name());
            categories.forEach((category, value) ->
                    assertEquals(value, actual.get(kind).get(category), TOLERANCE, category));
        });
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("controlSets")
    void statisticsAreEqual(String label, List<Product> items) {
        double[] expected = LegacyProductLoops.priceStatistics(items);
        DoubleSummaryStatistics actual = ProductQueries.priceStatistics(items);

        assertEquals((long) expected[0], actual.getCount());
        assertEquals(expected[1], actual.getSum(), TOLERANCE);
        assertEquals(expected[2], actual.getMin(), TOLERANCE);
        assertEquals(expected[3], actual.getMax(), TOLERANCE);
        assertEquals(expected[4], actual.getAverage(), TOLERANCE);
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("controlSets")
    void topByPriceIsEqualForEveryLimit(String label, List<Product> items) {
        for (int limit : new int[] {0, 1, ProductQueries.DEFAULT_TOP_N, items.size(), 100}) {
            assertEquals(LegacyProductLoops.topByPrice(items, limit), ProductQueries.topByPrice(items, limit),
                    "limit " + limit);
        }
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("controlSets")
    void findByNameIsEqualForEveryNameAndAnAbsentOne(String label, List<Product> items) {
        for (String name : LegacyProductLoops.productNames(items)) {
            assertEquals(LegacyProductLoops.findByName(items, name), ProductQueries.findByName(items, name), name);
        }
        assertEquals(LegacyProductLoops.findByName(items, "Планшет"), ProductQueries.findByName(items, "Планшет"));
    }

    @Test
    void inputCsvControlSetIsNotEmpty() {
        assertFalse(inputCsvProducts().isEmpty());
    }
}
