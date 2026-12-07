package ua.lpnu.kzp.query;

import ua.lpnu.kzp.model.Product;
import ua.lpnu.kzp.model.ProductKind;

import java.util.Collections;
import java.util.Comparator;
import java.util.DoubleSummaryStatistics;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.TreeMap;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Stream API queries over a list of products; every method is pure and never mutates its input.
 */
public final class ProductQueries {

    /** Number of products the report shows in the top-by-price query. */
    public static final int DEFAULT_TOP_N = 5;

    private static final Comparator<Product> BY_PRICE_DESC_THEN_NAME =
            Comparator.comparingDouble(Product::getPrice).reversed()
                    .thenComparing(Product::getName);

    private ProductQueries() {
    }

    private static Stream<Product> stream(List<Product> items) {
        return Objects.requireNonNull(items, "items must not be null").stream();
    }

    /**
     * Returns the products with stock greater than zero, in source order.
     *
     * @throws NullPointerException if {@code items} is null
     */
    public static List<Product> availableProducts(List<Product> items) {
        return stream(items).filter(p -> p.getStock() > 0).toList();
    }

    /**
     * Returns the product names, in source order.
     *
     * @throws NullPointerException if {@code items} is null
     */
    public static List<String> productNames(List<Product> items) {
        return stream(items).map(Product::getName).toList();
    }

    /**
     * Returns the warehouse value ({@code price * stock}) summed per category as stored in the
     * product. The map iterates in natural {@code String} order of the categories and is unmodifiable.
     *
     * @throws NullPointerException if {@code items} is null
     */
    public static Map<String, Double> warehouseValueByCategory(List<Product> items) {
        TreeMap<String, Double> sums = stream(items).collect(Collectors.groupingBy(
                Product::getCategory,
                TreeMap::new,
                Collectors.summingDouble(p -> p.getPrice() * p.getStock())));
        return Collections.unmodifiableMap(sums);
    }

    /**
     * Returns the warehouse value ({@code price * stock}) summed per product kind; kinds without
     * products are absent. The map iterates in {@link ProductKind} declaration order.
     *
     * @throws NullPointerException if {@code items} is null
     */
    public static Map<ProductKind, Double> warehouseValueByKind(List<Product> items) {
        EnumMap<ProductKind, Double> sums = stream(items).collect(Collectors.groupingBy(
                Product::kind,
                () -> new EnumMap<>(ProductKind.class),
                Collectors.summingDouble(p -> p.getPrice() * p.getStock())));
        return Collections.unmodifiableMap(sums);
    }

    /**
     * Returns the warehouse value ({@code price * stock}) summed per kind and, inside each kind,
     * per category as stored in the product. Kinds follow {@link ProductKind} order, categories
     * their natural {@code String} order; kinds and categories without products are absent. Both
     * map levels are unmodifiable.
     *
     * @throws NullPointerException if {@code items} is null
     */
    public static Map<ProductKind, Map<String, Double>> warehouseValueByKindAndCategory(List<Product> items) {
        EnumMap<ProductKind, Map<String, Double>> byKind = stream(items).collect(Collectors.groupingBy(
                Product::kind,
                () -> new EnumMap<>(ProductKind.class),
                Collectors.collectingAndThen(
                        Collectors.groupingBy(
                                Product::getCategory,
                                TreeMap::new,
                                Collectors.summingDouble(p -> p.getPrice() * p.getStock())),
                        Collections::unmodifiableMap)));
        return Collections.unmodifiableMap(byKind);
    }

    /**
     * Returns count, sum, min, max and average of the prices. For empty input the count is 0,
     * the sum and average are 0.0, min is {@code Double.POSITIVE_INFINITY} and max is
     * {@code Double.NEGATIVE_INFINITY}; callers must check the count before printing them.
     *
     * @throws NullPointerException if {@code items} is null
     */
    public static DoubleSummaryStatistics priceStatistics(List<Product> items) {
        return stream(items).collect(Collectors.summarizingDouble(Product::getPrice));
    }

    /**
     * Returns at most {@code limit} products sorted by price descending, then name ascending.
     *
     * @throws IllegalArgumentException if {@code limit} is negative
     * @throws NullPointerException if {@code items} is null
     */
    public static List<Product> topByPrice(List<Product> items, int limit) {
        if (limit < 0) {
            throw new IllegalArgumentException("limit must not be negative: " + limit);
        }
        return stream(items).sorted(BY_PRICE_DESC_THEN_NAME).limit(limit).toList();
    }

    /**
     * Returns the first product, in source order, whose name equals {@code name} exactly.
     *
     * @throws NullPointerException if {@code items} or {@code name} is null
     */
    public static Optional<Product> findByName(List<Product> items, String name) {
        Objects.requireNonNull(name, "name must not be null");
        return stream(items).filter(p -> name.equals(p.getName())).findFirst();
    }
}
