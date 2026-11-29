package ua.lpnu.kzp.query;

import ua.lpnu.kzp.model.Product;

import java.util.List;

/**
 * Shared control set for the query tests: eight valid products covering the filter boundary,
 * a price tie, top-5 truncation and a duplicate name.
 */
final class QueryFixtures {

    static final Product LAPTOP_A = Product.of("Ноутбук A", "Ноутбуки", 30000.00, 24, 2);
    static final Product LAPTOP_B = Product.of("Ноутбук B", "Ноутбуки", 20000.00, 24, 0);
    static final Product MONITOR_X = Product.of("Монітор X", "Монітори", 8000.00, 36, 1);
    static final Product MOUSE_M = Product.of("Миша M", "Миші", 8000.00, 12, 5);
    static final Product KEYBOARD_K = Product.of("Клавіатура K", "Клавіатури", 3000.00, 12, 10);
    static final Product VACUUM_V = Product.of("Пилосос V", "Побутова техніка", 12000.00, 24, 3);
    static final Product KETTLE_FIRST = Product.of("Чайник T", "Побутова техніка", 1500.50, 12, 8);
    static final Product KETTLE_SECOND = Product.of("Чайник T", "Побутова техніка", 1700.00, 12, 4);

    private QueryFixtures() {
    }

    /** Returns the eight products in their fixed source order. */
    static List<Product> products() {
        return List.of(LAPTOP_A, LAPTOP_B, MONITOR_X, MOUSE_M, KEYBOARD_K, VACUUM_V,
                KETTLE_FIRST, KETTLE_SECOND);
    }
}
