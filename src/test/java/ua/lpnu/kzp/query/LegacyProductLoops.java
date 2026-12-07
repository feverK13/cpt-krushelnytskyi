package ua.lpnu.kzp.query;

import ua.lpnu.kzp.model.Product;
import ua.lpnu.kzp.model.ProductKind;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;

/**
 * Reference loop implementations of the {@link ProductQueries} methods, kept only for
 * loop-vs-stream equivalence tests. Written independently of the stream code on purpose.
 */
final class LegacyProductLoops {

    private LegacyProductLoops() {
    }

    static List<Product> availableProducts(List<Product> items) {
        List<Product> result = new ArrayList<>();
        for (Product p : items) {
            if (p.getStock() > 0) {
                result.add(p);
            }
        }
        return result;
    }

    static List<String> productNames(List<Product> items) {
        List<String> result = new ArrayList<>();
        for (Product p : items) {
            result.add(p.getName());
        }
        return result;
    }

    static Map<String, Double> warehouseValueByCategory(List<Product> items) {
        Map<String, Double> result = new TreeMap<>();
        for (Product p : items) {
            double previous = result.containsKey(p.getCategory()) ? result.get(p.getCategory()) : 0.0;
            result.put(p.getCategory(), previous + p.getPrice() * p.getStock());
        }
        return result;
    }

    static Map<ProductKind, Double> warehouseValueByKind(List<Product> items) {
        Map<ProductKind, Double> result = new EnumMap<>(ProductKind.class);
        for (Product p : items) {
            double previous = result.containsKey(p.kind()) ? result.get(p.kind()) : 0.0;
            result.put(p.kind(), previous + p.getPrice() * p.getStock());
        }
        return result;
    }

    static Map<ProductKind, Map<String, Double>> warehouseValueByKindAndCategory(List<Product> items) {
        Map<ProductKind, Map<String, Double>> result = new EnumMap<>(ProductKind.class);
        for (Product p : items) {
            Map<String, Double> byCategory = result.get(p.kind());
            if (byCategory == null) {
                byCategory = new TreeMap<>();
                result.put(p.kind(), byCategory);
            }
            double previous = byCategory.containsKey(p.getCategory()) ? byCategory.get(p.getCategory()) : 0.0;
            byCategory.put(p.getCategory(), previous + p.getPrice() * p.getStock());
        }
        return result;
    }

    /** Returns {count, sum, min, max, average}; min and max are infinite for empty input. */
    static double[] priceStatistics(List<Product> items) {
        long count = 0;
        double sum = 0.0;
        double min = Double.POSITIVE_INFINITY;
        double max = Double.NEGATIVE_INFINITY;
        for (Product p : items) {
            count++;
            sum += p.getPrice();
            min = Math.min(min, p.getPrice());
            max = Math.max(max, p.getPrice());
        }
        double average = count == 0 ? 0.0 : sum / count;
        return new double[] {count, sum, min, max, average};
    }

    /** Selection by repeated scans for the maximum, so it shares no comparator with the stream code. */
    static List<Product> topByPrice(List<Product> items, int limit) {
        if (limit < 0) {
            throw new IllegalArgumentException("limit must not be negative: " + limit);
        }
        List<Product> remaining = new ArrayList<>(items);
        List<Product> result = new ArrayList<>();
        while (result.size() < limit && !remaining.isEmpty()) {
            int best = 0;
            for (int i = 1; i < remaining.size(); i++) {
                Product candidate = remaining.get(i);
                Product current = remaining.get(best);
                if (candidate.getPrice() > current.getPrice()
                        || candidate.getPrice() == current.getPrice()
                        && candidate.getName().compareTo(current.getName()) < 0) {
                    best = i;
                }
            }
            result.add(remaining.remove(best));
        }
        return result;
    }

    static Optional<Product> findByName(List<Product> items, String name) {
        for (Product p : items) {
            if (p.getName().equals(name)) {
                return Optional.of(p);
            }
        }
        return Optional.empty();
    }
}
