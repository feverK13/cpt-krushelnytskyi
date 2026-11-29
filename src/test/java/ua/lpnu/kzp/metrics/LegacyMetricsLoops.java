package ua.lpnu.kzp.metrics;

import ua.lpnu.kzp.model.Product;
import ua.lpnu.kzp.model.WarrantyStock;

import java.util.List;
import java.util.Optional;

/**
 * Exact copy of the loop-based {@code MetricsCalculator.calculate} before the Stream API
 * refactoring (#69); kept only as a reference for equivalence tests.
 */
final class LegacyMetricsLoops {

    private LegacyMetricsLoops() {
    }

    static Optional<Metrics> calculate(List<Product> products) {
        if (products.isEmpty()) {
            return Optional.empty();
        }

        double priceSum = 0;
        int longestWarranty = Integer.MIN_VALUE;
        long totalStock = 0;
        for (Product product : products) {
            WarrantyStock warrantyStock = product.warrantyStock();
            priceSum += product.getPrice();
            longestWarranty = Math.max(longestWarranty, warrantyStock.warrantyMonths());
            totalStock += warrantyStock.stock();
        }

        int count = products.size();
        return Optional.of(new Metrics(count, priceSum / count, longestWarranty, totalStock));
    }
}
