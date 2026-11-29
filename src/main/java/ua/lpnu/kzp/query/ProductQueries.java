package ua.lpnu.kzp.query;

import ua.lpnu.kzp.model.Product;
import ua.lpnu.kzp.model.ProductKind;

import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Stream API queries over a list of products; every method is pure and never mutates its input.
 */
public final class ProductQueries {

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
}
