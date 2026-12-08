package ua.lpnu.kzp.data;

import java.lang.reflect.Field;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Resolves the export columns of a class: its {@link CsvColumn} fields and those of all its
 * superclasses up to {@code Object}, sorted by Java field name.
 *
 * <p>The {@link FieldLookup#CACHED} mode keeps one immutable column list per class in a
 * {@link ConcurrentHashMap}. A failed lookup is not cached. Entries are never evicted, so the cache
 * holds one entry for every class ever exported while the program runs. Field values are read as
 * they are: nested objects are not expanded, one record is one flat row.</p>
 */
final class AnnotatedFields {

    private static final Map<Class<?>, List<Column>> CACHE = new ConcurrentHashMap<>();

    private AnnotatedFields() {
    }

    /**
     * Returns the columns of {@code type}.
     *
     * @param type   class whose annotated fields define the columns
     * @param lookup whether to reuse a cached result
     * @return immutable list of columns, sorted by Java field name
     * @throws DataStorageException if the class has no annotated field or a field cannot be made accessible
     */
    static List<Column> of(Class<?> type, FieldLookup lookup) throws DataStorageException {
        Objects.requireNonNull(type, "type");
        Objects.requireNonNull(lookup, "lookup");
        if (lookup == FieldLookup.UNCACHED) {
            return resolve(type);
        }
        List<Column> cached = CACHE.get(type);
        if (cached != null) {
            return cached;
        }
        // Two threads may resolve the same class at once; the first stored list wins for both.
        CACHE.putIfAbsent(type, resolve(type));
        return CACHE.get(type);
    }

    private static List<Column> resolve(Class<?> type) throws DataStorageException {
        List<Field> fields = new ArrayList<>();
        for (Class<?> current = type; current != null; current = current.getSuperclass()) {
            for (Field field : current.getDeclaredFields()) {
                if (field.isAnnotationPresent(CsvColumn.class)) {
                    fields.add(field);
                }
            }
        }
        if (fields.isEmpty()) {
            throw new DataStorageException("No @CsvColumn fields in " + type.getName());
        }
        fields.sort(Comparator.comparing(Field::getName));
        List<Column> columns = new ArrayList<>(fields.size());
        for (Field field : fields) {
            if (!field.trySetAccessible()) {
                throw new DataStorageException("Cannot access field " + field.getName() + " of " + type.getName());
            }
            columns.add(new Column(field));
        }
        return List.copyOf(columns);
    }

    /**
     * One export column; it reads a field without exposing it.
     */
    static final class Column {

        private final Field field;
        private final String header;

        private Column(Field field) {
            this.field = field;
            this.header = field.getAnnotation(CsvColumn.class).value();
        }

        /** Returns the header text from {@link CsvColumn#value()}. */
        String header() {
            return header;
        }

        /** Returns the Java field name. */
        String name() {
            return field.getName();
        }

        /**
         * Reads the field value of {@code record}.
         *
         * @param record object of the column's class or a subclass
         * @return the value, boxed for primitives; may be {@code null}
         * @throws DataStorageException if the field cannot be read
         */
        Object read(Object record) throws DataStorageException {
            try {
                return field.get(record);
            } catch (IllegalAccessException e) {
                throw new DataStorageException("Cannot read field " + name(), e);
            }
        }

        /**
         * Formats a number of this column as plain decimal text: {@code Double} and {@code Float}
         * through {@link BigDecimal} without an exponent, other numbers with {@link String#valueOf}.
         *
         * @param value number read from this column
         * @return plain decimal text, for example {@code 30000.0} or {@code 10000000}
         * @throws DataStorageException if the value is NaN or infinite; the cause is the {@link NumberFormatException}
         */
        String plainNumber(Number value) throws DataStorageException {
            try {
                if (value instanceof Double d) {
                    return BigDecimal.valueOf(d).toPlainString();
                }
                if (value instanceof Float f) {
                    return new BigDecimal(Float.toString(f)).toPlainString();
                }
            } catch (NumberFormatException e) {
                throw new DataStorageException("Field " + name() + " is not a finite number: " + value, e);
            }
            return String.valueOf(value);
        }
    }
}
