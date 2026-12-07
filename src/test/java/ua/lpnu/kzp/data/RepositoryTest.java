package ua.lpnu.kzp.data;

import ua.lpnu.kzp.model.Product;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.function.Predicate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Tests for {@link Repository} (#83).
 */
class RepositoryTest {

    private static final Product LAPTOP = Product.of("Ноутбук A", "Ноутбуки", 30000.00, 24, 2);
    private static final Product MOUSE = Product.of("Миша M", "Миші", 8000.00, 12, 5);
    private static final Product KETTLE = Product.of("Чайник T", "Побутова техніка", 1500.50, 12, 0);

    private static Repository<Product> filled() {
        Repository<Product> repository = new Repository<>();
        repository.add(LAPTOP);
        repository.add(MOUSE);
        repository.add(KETTLE);
        return repository;
    }

    @Test
    void newRepositoryIsEmpty() {
        Repository<Product> repository = new Repository<>();

        assertTrue(repository.all().isEmpty());
        assertTrue(repository.find(p -> true).isEmpty());
    }

    @Test
    void allKeepsInsertionOrderAndTheSameInstances() {
        List<Product> all = filled().all();

        assertEquals(3, all.size());
        assertSame(LAPTOP, all.get(0));
        assertSame(MOUSE, all.get(1));
        assertSame(KETTLE, all.get(2));
    }

    @Test
    void snapshotRejectsModification() {
        List<Product> all = filled().all();

        assertThrows(UnsupportedOperationException.class, () -> all.add(LAPTOP));
        assertThrows(UnsupportedOperationException.class, () -> all.remove(0));
        assertThrows(UnsupportedOperationException.class, () -> all.set(0, MOUSE));
        assertThrows(UnsupportedOperationException.class, all::clear);
    }

    @Test
    void snapshotDoesNotSeeLaterAdditions() {
        Repository<Product> repository = new Repository<>();
        repository.add(LAPTOP);
        List<Product> before = repository.all();

        repository.add(MOUSE);

        assertEquals(List.of(LAPTOP), before);
        assertEquals(List.of(LAPTOP, MOUSE), repository.all());
    }

    @Test
    void findReturnsMatchesInInsertionOrder() {
        List<Product> inStock = filled().find(p -> p.getStock() > 0);

        assertEquals(List.of(LAPTOP, MOUSE), inStock);
        assertThrows(UnsupportedOperationException.class, () -> inStock.add(KETTLE));
    }

    @Test
    void findWithoutMatchesIsEmpty() {
        assertTrue(filled().find(p -> p.getPrice() > 100000.00).isEmpty());
    }

    @Test
    void findAcceptsAPredicateOfASupertype() {
        Predicate<Object> notNull = item -> item != null;

        assertEquals(List.of(LAPTOP, MOUSE, KETTLE), filled().find(notNull));
    }

    @Test
    void worksForANonProductType() {
        Repository<String> repository = new Repository<>();
        repository.add("b");
        repository.add("a");
        repository.add("bc");

        assertEquals(List.of("b", "a", "bc"), repository.all());
        assertEquals(List.of("b", "bc"), repository.find(s -> s.startsWith("b")));
    }

    @Test
    void addNullIsRejected() {
        Repository<Product> repository = new Repository<>();

        assertThrows(NullPointerException.class, () -> repository.add(null));
        assertTrue(repository.all().isEmpty());
    }

    @Test
    void findNullIsRejected() {
        assertThrows(NullPointerException.class, () -> filled().find(null));
    }
}
