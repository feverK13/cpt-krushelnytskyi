package ua.lpnu.kzp.data;

import ua.lpnu.kzp.data.AnnotatedFields.Column;
import ua.lpnu.kzp.data.CsvTestTypes.Base;
import ua.lpnu.kzp.data.CsvTestTypes.Flat;
import ua.lpnu.kzp.data.CsvTestTypes.NoColumns;
import ua.lpnu.kzp.data.CsvTestTypes.Numbers;
import ua.lpnu.kzp.data.CsvTestTypes.Sub;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Tests for {@link AnnotatedFields}: column resolution, the cache and both lookup modes (#86).
 */
class AnnotatedFieldsTest {

    private static final int THREADS = 8;

    private static List<String> headers(List<Column> columns) {
        List<String> headers = new ArrayList<>();
        for (Column column : columns) {
            headers.add(column.header());
        }
        return headers;
    }

    private static List<String> names(List<Column> columns) {
        List<String> names = new ArrayList<>();
        for (Column column : columns) {
            names.add(column.name());
        }
        return names;
    }

    private static List<Object> values(List<Column> columns, Object record) throws DataStorageException {
        List<Object> values = new ArrayList<>();
        for (Column column : columns) {
            values.add(column.read(record));
        }
        return values;
    }

    @Test
    void cachedLookupReturnsTheSameListInstance() throws DataStorageException {
        assertSame(AnnotatedFields.of(Flat.class, FieldLookup.CACHED), AnnotatedFields.of(Flat.class, FieldLookup.CACHED));
    }

    @Test
    void uncachedLookupReturnsEqualContentButNewInstances() throws DataStorageException {
        List<Column> first = AnnotatedFields.of(Flat.class, FieldLookup.UNCACHED);
        List<Column> second = AnnotatedFields.of(Flat.class, FieldLookup.UNCACHED);

        assertNotSame(first, second);
        assertNotSame(first, AnnotatedFields.of(Flat.class, FieldLookup.CACHED));
        assertEquals(headers(first), headers(second));
        assertEquals(names(first), names(second));
    }

    @Test
    void bothModesGiveTheSameHeadersNamesAndValues() throws DataStorageException {
        List<Object> records = List.of(
                new Flat("z1", "a1", 7),
                new Sub("b1", "o1"),
                new Base("b2"),
                new Numbers(1500.5, 2.5f, null));

        for (Object record : records) {
            List<Column> cached = AnnotatedFields.of(record.getClass(), FieldLookup.CACHED);
            List<Column> uncached = AnnotatedFields.of(record.getClass(), FieldLookup.UNCACHED);

            assertEquals(headers(cached), headers(uncached), record.getClass().getName());
            assertEquals(names(cached), names(uncached), record.getClass().getName());
            assertEquals(values(cached, record), values(uncached, record), record.getClass().getName());
        }
    }

    @Test
    void columnsAreSortedByJavaFieldName() throws DataStorageException {
        List<Column> columns = AnnotatedFields.of(Flat.class, FieldLookup.CACHED);

        assertEquals(List.of("alpha", "count", "zeta"), names(columns));
        assertEquals(List.of("Alpha", "Count", "Zeta"), headers(columns));
        assertEquals(List.of("a1", 7, "z1"), values(columns, new Flat("z1", "a1", 7)));
    }

    @Test
    void columnListIsImmutable() throws DataStorageException {
        List<Column> columns = AnnotatedFields.of(Flat.class, FieldLookup.UNCACHED);

        assertThrows(UnsupportedOperationException.class, () -> columns.remove(0));
    }

    @Test
    void classWithoutAnnotatedFieldsFailsEveryTime() {
        for (FieldLookup lookup : FieldLookup.values()) {
            DataStorageException first = assertThrows(DataStorageException.class,
                    () -> AnnotatedFields.of(NoColumns.class, lookup));
            DataStorageException second = assertThrows(DataStorageException.class,
                    () -> AnnotatedFields.of(NoColumns.class, lookup));

            assertTrue(first.getMessage().startsWith("No @CsvColumn fields in "), first.getMessage());
            assertEquals(first.getMessage(), second.getMessage());
        }
    }

    @Test
    void baseAndSubclassHaveSeparateEntries() throws DataStorageException {
        List<Column> base = AnnotatedFields.of(Base.class, FieldLookup.CACHED);
        List<Column> sub = AnnotatedFields.of(Sub.class, FieldLookup.CACHED);

        assertNotSame(base, sub);
        assertEquals(List.of("base"), headers(base));
        assertEquals(List.of("own", "base"), headers(sub));
        assertSame(base, AnnotatedFields.of(Base.class, FieldLookup.CACHED));
        assertSame(sub, AnnotatedFields.of(Sub.class, FieldLookup.CACHED));
    }

    @Test
    void finiteNumbersArePlainAndNonFiniteFailWithACause() throws DataStorageException {
        Column amount = AnnotatedFields.of(Numbers.class, FieldLookup.CACHED).get(0);

        assertEquals("10000000", amount.plainNumber(1.0E7));
        assertEquals("30000.0", amount.plainNumber(30000.0));
        assertEquals("10000000", amount.plainNumber(1.0E7f));
        assertEquals("42", amount.plainNumber(42));
        DataStorageException e = assertThrows(DataStorageException.class, () -> amount.plainNumber(Double.NaN));
        assertInstanceOf(NumberFormatException.class, e.getCause());
        assertEquals("Field amount is not a finite number: NaN", e.getMessage());
    }

    @Test
    void nullArgumentsAreRejected() {
        assertThrows(NullPointerException.class, () -> AnnotatedFields.of(null, FieldLookup.CACHED));
        assertThrows(NullPointerException.class, () -> AnnotatedFields.of(Flat.class, null));
    }

    @Test
    void concurrentCachedLookupsAgree() throws Exception {
        CountDownLatch start = new CountDownLatch(1);
        Callable<List<Column>> lookup = () -> {
            start.await();
            return AnnotatedFields.of(Numbers.class, FieldLookup.CACHED);
        };
        ExecutorService pool = Executors.newFixedThreadPool(THREADS);
        try {
            List<Future<List<Column>>> futures = new ArrayList<>();
            for (int i = 0; i < THREADS; i++) {
                futures.add(pool.submit(lookup));
            }
            start.countDown();
            List<Column> first = futures.get(0).get(10, TimeUnit.SECONDS);
            for (Future<List<Column>> future : futures) {
                List<Column> result = future.get(10, TimeUnit.SECONDS);
                assertSame(first, result);
                assertEquals(List.of("double", "float", "text"), headers(result));
            }
        } finally {
            pool.shutdownNow();
        }
    }
}
