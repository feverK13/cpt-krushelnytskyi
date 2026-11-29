package ua.lpnu.kzp.query;

import ua.lpnu.kzp.model.Product;

import org.junit.jupiter.api.Test;

import java.util.DoubleSummaryStatistics;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * Tests for {@link ProductQueries#priceStatistics} (#65).
 */
class ProductQueriesStatisticsTest {

    private static final double DELTA = 1e-9;

    @Test
    void statisticsMatchHandCalculation() {
        DoubleSummaryStatistics stats = ProductQueries.priceStatistics(QueryFixtures.products());
        double sum = 30000.00 + 20000.00 + 8000.00 + 8000.00 + 3000.00 + 12000.00 + 1500.50 + 1700.00;

        assertEquals(8, stats.getCount());
        assertEquals(sum, stats.getSum(), DELTA);
        assertEquals(84200.50, stats.getSum(), DELTA);
        assertEquals(1500.50, stats.getMin(), DELTA);
        assertEquals(30000.00, stats.getMax(), DELTA);
        assertEquals(sum / 8, stats.getAverage(), DELTA);
        assertEquals(10525.0625, stats.getAverage(), DELTA);
    }

    @Test
    void singleProductIsMinMaxAndAverage() {
        DoubleSummaryStatistics stats = ProductQueries.priceStatistics(
                List.of(Product.of("Миша", "Миші", 499.99, 12, 1)));

        assertEquals(1, stats.getCount());
        assertEquals(499.99, stats.getMin(), DELTA);
        assertEquals(499.99, stats.getMax(), DELTA);
        assertEquals(499.99, stats.getAverage(), DELTA);
    }

    @Test
    void emptyInputHasCountZeroAndInfiniteBounds() {
        DoubleSummaryStatistics stats = ProductQueries.priceStatistics(List.of());

        assertEquals(0, stats.getCount());
        assertEquals(0.0, stats.getSum());
        assertEquals(0.0, stats.getAverage());
        assertEquals(Double.POSITIVE_INFINITY, stats.getMin());
        assertEquals(Double.NEGATIVE_INFINITY, stats.getMax());
    }

    @Test
    void nullInputIsRejected() {
        assertThrows(NullPointerException.class, () -> ProductQueries.priceStatistics(null));
    }
}
