package ua.lpnu.kzp.metrics;

import ua.lpnu.kzp.model.Product;
import ua.lpnu.kzp.model.ProductKind;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * Exact copy of the loop-based {@code WarrantyCostSummary.of} before the Stream API
 * refactoring (#69); kept only as a reference for equivalence tests.
 */
final class LegacyWarrantyCostLoops {

    private LegacyWarrantyCostLoops() {
    }

    static WarrantyCostSummary of(List<Product> products) {
        Map<ProductKind, List<Product>> byKind = new EnumMap<>(ProductKind.class);
        for (Product product : products) {
            byKind.computeIfAbsent(product.kind(), kind -> new ArrayList<>()).add(product);
        }
        List<WarrantyCostSummary.Group> groups = new ArrayList<>();
        double total = 0;
        for (ProductKind kind : ProductKind.values()) {
            List<Product> members = byKind.get(kind);
            if (members == null) {
                continue;
            }
            double subtotal = 0;
            for (Product member : members) {
                subtotal += member.warrantyCost();
            }
            groups.add(new WarrantyCostSummary.Group(kind, members.size(), subtotal, members.get(0)));
            total += subtotal;
        }
        return new WarrantyCostSummary(groups, total);
    }
}
