package ua.lpnu.kzp.model;

import ua.lpnu.kzp.data.CsvExporter;
import ua.lpnu.kzp.data.CsvParser;
import ua.lpnu.kzp.data.DataStorageException;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Exports products with {@link CsvExporter} and reads them back with {@link CsvParser} and
 * {@link Product#fromFields} (#84).
 */
class ProductCsvRoundTripTest {

    private static final String HEADER = "категорія,назва,ціна,залишок,гарантія";
    private static final String TRICKY_NAME = "Монітор 27\", IPS\nнова модель";

    @TempDir
    Path tempDir;

    private static List<Product> products() {
        return List.of(
                Product.of("Ноутбук A", "Ноутбуки", 30000.00, 24, 2),
                Product.of("Ноутбук B", "Laptops", 20000.00, 24, 0),
                Product.of(TRICKY_NAME, "Монітори", 8000.00, 36, 1),
                Product.of("Миша M", "Миші", 8000.00, 12, 5),
                Product.of("Чайник T", "Побутова техніка", 1500.50, 12, 8),
                Product.of("Дрон D", "Дрони", 1.0E7, 6, 1));
    }

    private static String key(Product p) {
        return p.getName() + "|" + p.getCategory();
    }

    @Test
    void exportedProductsAreRestoredEqual() throws DataStorageException, IOException {
        List<Product> originals = products();
        Path file = tempDir.resolve("out").resolve("products.csv");

        CsvExporter.write(file, Product.class, originals);
        String text = Files.readString(file, StandardCharsets.UTF_8);
        List<List<String>> records = CsvParser.parseDocument(text);

        assertEquals(HEADER, text.lines().findFirst().orElseThrow());
        assertEquals(List.of("категорія", "назва", "ціна", "залишок", "гарантія"), records.get(0));
        List<Product> restored = new ArrayList<>();
        for (List<String> fields : records.subList(1, records.size())) {
            restored.add(Product.fromFields(fields));
        }
        assertEquals(originals.size(), restored.size());
        for (int i = 0; i < originals.size(); i++) {
            assertEquals(originals.get(i), restored.get(i), "record " + i);
            assertEquals(key(originals.get(i)), key(restored.get(i)), "key of record " + i);
            assertEquals(originals.get(i).getClass(), restored.get(i).getClass(), "subtype of record " + i);
        }
        assertInstanceOf(OtherProduct.class, restored.get(5));
        assertEquals(TRICKY_NAME, restored.get(2).getName());
        assertTrue(text.lines().count() > records.size(),
                "the line break inside a name adds a physical line: " + text.lines().count());
    }

    @Test
    void laptopClassUsesTheInheritedColumns() throws DataStorageException, IOException {
        List<Laptop> laptops = List.of((Laptop) Product.of("Ноутбук A", "Ноутбуки", 30000.00, 24, 2));
        Path file = tempDir.resolve("laptops.csv");

        CsvExporter.write(file, Laptop.class, laptops);

        String nl = System.lineSeparator();
        assertEquals(HEADER + nl + "Ноутбуки,Ноутбук A,30000.0,2,24" + nl,
                Files.readString(file, StandardCharsets.UTF_8));
    }
}
