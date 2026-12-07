package ua.lpnu.kzp.data;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.Predicate;

/**
 * In-memory storage that keeps items in insertion order and hands out immutable snapshots.
 *
 * @param <T> type of the stored items
 */
public final class Repository<T> {

    private final List<T> items = new ArrayList<>();

    /**
     * Appends an item.
     *
     * @throws NullPointerException if {@code item} is null
     */
    public void add(T item) {
        items.add(Objects.requireNonNull(item, "item must not be null"));
    }

    /** Returns an immutable snapshot of all items in insertion order; later additions are not visible in it. */
    public List<T> all() {
        return List.copyOf(items);
    }

    /**
     * Returns the items that match {@code predicate}, in insertion order, as an unmodifiable list.
     *
     * @throws NullPointerException if {@code predicate} is null
     */
    public List<T> find(Predicate<? super T> predicate) {
        Objects.requireNonNull(predicate, "predicate must not be null");
        return items.stream().filter(predicate).toList();
    }
}
