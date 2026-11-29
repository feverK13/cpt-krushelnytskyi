package ua.lpnu.kzp.metrics;

import ua.lpnu.kzp.model.Product;
import ua.lpnu.kzp.model.ProductKind;
import ua.lpnu.kzp.query.QueryFixtures;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Stream-based {@link WarrantyCostSummary#of} against the legacy loop copy (#69).
 *
 * <p>Subtotals and the total are compared with {@value #TOLERANCE}: {@code DoubleStream.sum}
 * uses compensated summation, so it may differ from the loop sum in the last bits.
 */
class WarrantyCostSummaryEquivalenceTest {

    private static final double TOLERANCE = 1e-9;

    @TempDir
    static Path tempDir;

    static Stream<Arguments> controlSets() {
        return Stream.of(
                Arguments.of("fixture", QueryFixtures.products()),
                Arguments.of("data/input.csv", QueryFixtures.inputCsvProducts(tempDir.resolve("warranty.log"))),
                Arguments.of("empty", List.of()));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("controlSets")
    void streamSummaryEqualsLoopSummary(String label, List<Product> items) {
        WarrantyCostSummary expected = LegacyWarrantyCostLoops.of(items);
        WarrantyCostSummary actual = WarrantyCostSummary.of(items);

        assertEquals(expected.groups().size(), actual.groups().size());
        for (int i = 0; i < expected.groups().size(); i++) {
            WarrantyCostSummary.Group e = expected.groups().get(i);
            WarrantyCostSummary.Group a = actual.groups().get(i);
            assertEquals(e.kind(), a.kind());
            assertEquals(e.count(), a.count());
            assertSame(e.representative(), a.representative());
            assertEquals(e.subtotal(), a.subtotal(), TOLERANCE, e.kind().name());
        }
        assertEquals(expected.total(), actual.total(), TOLERANCE);
        assertEquals(expected.summary(), actual.summary());
    }

    @Test
    void fixtureGroupsFollowKindOrderWithFirstMemberAsRepresentative() {
        List<WarrantyCostSummary.Group> groups = WarrantyCostSummary.of(QueryFixtures.products()).groups();

        assertEquals(List.of(ProductKind.LAPTOP, ProductKind.PERIPHERAL, ProductKind.OTHER),
                groups.stream().map(WarrantyCostSummary.Group::kind).toList());
        assertEquals(List.of(2, 3, 3), groups.stream().map(WarrantyCostSummary.Group::count).toList());
        assertSame(QueryFixtures.LAPTOP_A, groups.get(0).representative());
        assertSame(QueryFixtures.MONITOR_X, groups.get(1).representative());
        assertSame(QueryFixtures.VACUUM_V, groups.get(2).representative());
    }

    @Test
    void emptyInputHasNoGroupsAndZeroTotal() {
        WarrantyCostSummary summary = WarrantyCostSummary.of(List.of());

        assertTrue(summary.groups().isEmpty());
        assertEquals(0.0, summary.total());
    }
}
