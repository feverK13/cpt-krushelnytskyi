package ua.lpnu.kzp.metrics;

import ua.lpnu.kzp.model.Product;
import ua.lpnu.kzp.query.QueryFixtures;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Stream-based {@link MetricsCalculator#calculate} against the legacy loop copy (#69).
 *
 * <p>The average is compared with {@value #TOLERANCE}: {@code DoubleStream.average} uses
 * compensated summation, so it may differ from the loop sum in the last bits.
 */
class MetricsCalculatorEquivalenceTest {

    private static final double TOLERANCE = 1e-9;

    @TempDir
    static Path tempDir;

    static Stream<Arguments> controlSets() {
        return Stream.of(
                Arguments.of("fixture", QueryFixtures.products()),
                Arguments.of("data/input.csv", QueryFixtures.inputCsvProducts(tempDir.resolve("metrics.log"))));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("controlSets")
    void streamMetricsEqualLoopMetrics(String label, List<Product> items) {
        Metrics expected = LegacyMetricsLoops.calculate(items).orElseThrow();
        Metrics actual = MetricsCalculator.calculate(items).orElseThrow();

        assertEquals(expected.validCount(), actual.validCount());
        assertEquals(expected.averagePrice(), actual.averagePrice(), TOLERANCE);
        assertEquals(expected.longestWarrantyMonths(), actual.longestWarrantyMonths());
        assertEquals(expected.totalStock(), actual.totalStock());
        assertEquals(expected.summary(), actual.summary());
    }

    @Test
    void fixtureValuesAreHandChecked() {
        Metrics metrics = MetricsCalculator.calculate(QueryFixtures.products()).orElseThrow();

        assertEquals(8, metrics.validCount());
        assertEquals((30000.00 + 20000.00 + 8000.00 + 8000.00 + 3000.00 + 12000.00 + 1500.50 + 1700.00) / 8,
                metrics.averagePrice(), TOLERANCE);
        assertEquals(36, metrics.longestWarrantyMonths());
        assertEquals(2L + 0 + 1 + 5 + 10 + 3 + 8 + 4, metrics.totalStock());
    }

    @Test
    void emptyInputGivesEmptyLikeTheLoop() {
        assertEquals(LegacyMetricsLoops.calculate(List.of()), MetricsCalculator.calculate(List.of()));
        assertTrue(MetricsCalculator.calculate(List.of()).isEmpty());
        assertEquals(Optional.empty(), MetricsCalculator.calculate(List.of()));
    }
}
