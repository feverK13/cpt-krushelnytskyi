package ua.lpnu.kzp.metrics;

import ua.lpnu.kzp.model.Product;
import ua.lpnu.kzp.model.WarrantyStock;

import java.util.List;
import java.util.Optional;

/**
 * Computes the report metrics over valid products.
 */
public final class MetricsCalculator {

    private MetricsCalculator() {
    }

    /**
     * Computes the count, average price, longest warranty and total stock.
     *
     * <p>The stock is summed as {@code long}, so values near {@link Integer#MAX_VALUE} do not
     * overflow. The average uses {@code DoubleStream.average}, whose compensated summation may
     * differ from a plain loop sum in the last bits.</p>
     *
     * @param products valid products
     * @return the metrics, or an empty optional if there are no products
     */
    public static Optional<Metrics> calculate(List<Product> products) {
        if (products.isEmpty()) {
            return Optional.empty();
        }

        double averagePrice = products.stream().mapToDouble(Product::getPrice).average().orElseThrow();
        int longestWarranty = products.stream()
                .map(Product::warrantyStock)
                .mapToInt(WarrantyStock::warrantyMonths)
                .max()
                .orElseThrow();
        long totalStock = products.stream()
                .map(Product::warrantyStock)
                .mapToLong(WarrantyStock::stock)
                .sum();

        return Optional.of(new Metrics(products.size(), averagePrice, longestWarranty, totalStock));
    }
}
