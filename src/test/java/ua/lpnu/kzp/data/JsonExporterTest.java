package ua.lpnu.kzp.data;

import ua.lpnu.kzp.data.CsvTestTypes.Flags;
import ua.lpnu.kzp.data.CsvTestTypes.Flat;
import ua.lpnu.kzp.data.CsvTestTypes.NoColumns;
import ua.lpnu.kzp.data.CsvTestTypes.Numbers;
import ua.lpnu.kzp.data.CsvTestTypes.QuotedHeader;
import ua.lpnu.kzp.model.Laptop;
import ua.lpnu.kzp.model.Product;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Tests for {@link JsonExporter}; expected documents are written by hand (#86).
 */
class JsonExporterTest {

    private static final String NL = System.lineSeparator();
    private static final int GENERATED = 2_000;

    @TempDir
    Path tempDir;

    private static String lines(String... lines) {
        return String.join(NL, lines) + NL;
    }

    /** Renders with a cached exporter and checks the JSON syntax of the result. */
    private static <T> String render(Class<T> type, List<? extends T> records) throws DataStorageException {
        String text = new JsonExporter<>(type).render(records);
        JsonSyntax.check(text);
        return text;
    }

    private static List<Product> twoProducts() {
        return List.of(
                Product.of("Ноутбук A", "Ноутбуки", 30000.0, 24, 2),
                Product.of("Миша M", "Миші", 8000.0, 12, 5));
    }

    private static final String TWO_PRODUCTS = lines(
            "[",
            "  {\"категорія\": \"Ноутбуки\", \"назва\": \"Ноутбук A\", \"ціна\": 30000.0, \"залишок\": 2, \"гарантія\": 24},",
            "  {\"категорія\": \"Миші\", \"назва\": \"Миша M\", \"ціна\": 8000.0, \"залишок\": 5, \"гарантія\": 12}",
            "]");

    @Test
    void emptyListIsAnEmptyArray() throws DataStorageException {
        assertEquals("[]" + NL, render(Flat.class, List.of()));
    }

    @Test
    void oneRecordIsOneObjectLine() throws DataStorageException {
        assertEquals(lines("[", "  {\"Alpha\": \"a1\", \"Count\": 1, \"Zeta\": \"z1\"}", "]"),
                render(Flat.class, List.of(new Flat("z1", "a1", 1))));
    }

    @Test
    void productsUseTheColumnHeadersInFieldNameOrder() throws DataStorageException {
        assertEquals(TWO_PRODUCTS, render(Product.class, twoProducts()));
    }

    @Test
    void stringsAreEscapedAndCyrillicIsKept() throws DataStorageException {
        Flat flat = new Flat("a\nb\tc\u0001d Ж\b\f\r", "q\"b\\c", 3);

        assertEquals(lines(
                "[",
                "  {\"Alpha\": \"q\\\"b\\\\c\", \"Count\": 3, \"Zeta\": \"a\\nb\\tc\\u0001d Ж\\b\\f\\r\"}",
                "]"), render(Flat.class, List.of(flat)));
    }

    @Test
    void keysAreEscapedLikeValues() throws DataStorageException {
        assertEquals(lines("[", "  {\"say \\\"hi\\\" \\\\ end\": \"x\"}", "]"),
                render(QuotedHeader.class, List.of(new QuotedHeader("x"))));
    }

    @Test
    void numbersArePlainDecimals() throws DataStorageException {
        String text = render(Numbers.class, List.of(
                new Numbers(30000.0, 2.5f, "a"),
                new Numbers(1500.5, 1.0E7f, null),
                new Numbers(1.0E7, null, "c")));

        assertEquals(lines(
                "[",
                "  {\"double\": 30000.0, \"float\": 2.5, \"text\": \"a\"},",
                "  {\"double\": 1500.5, \"float\": 10000000, \"text\": null},",
                "  {\"double\": 10000000, \"float\": null, \"text\": \"c\"}",
                "]"), text);
    }

    @Test
    void booleansNullsAndOtherValues() throws DataStorageException {
        String text = render(Flags.class, List.of(
                new Flags(true, 'x', null),
                new Flags(false, '"', "n"),
                new Flags(null, 'y', "m")));

        assertEquals(lines(
                "[",
                "  {\"active\": true, \"letter\": \"x\", \"note\": null},",
                "  {\"active\": false, \"letter\": \"\\\"\", \"note\": \"n\"},",
                "  {\"active\": null, \"letter\": \"y\", \"note\": \"m\"}",
                "]"), text);
    }

    @Test
    void nanIsRejectedWithACause() {
        DataStorageException e = assertThrows(DataStorageException.class,
                () -> render(Numbers.class, List.of(new Numbers(Double.NaN, 1f, "a"))));

        assertInstanceOf(NumberFormatException.class, e.getCause());
    }

    @Test
    void nullRecordIsRejected() {
        DataStorageException e = assertThrows(DataStorageException.class,
                () -> render(Flat.class, Arrays.asList(new Flat("z", "a", 1), null)));

        assertEquals("Record 1 is null", e.getMessage());
    }

    @Test
    void typeWithoutAnnotatedFieldsIsRejectedEvenForAnEmptyList() {
        DataStorageException e = assertThrows(DataStorageException.class,
                () -> render(NoColumns.class, List.of()));

        assertTrue(e.getMessage().startsWith("No @CsvColumn fields in "), e.getMessage());
    }

    @Test
    void nullArgumentsAreRejected() {
        JsonExporter<Flat> exporter = new JsonExporter<>(Flat.class);

        assertThrows(NullPointerException.class, () -> new JsonExporter<>(null));
        assertThrows(NullPointerException.class, () -> new JsonExporter<>(null, FieldLookup.CACHED));
        assertThrows(NullPointerException.class, () -> new JsonExporter<>(Flat.class, null));
        assertThrows(NullPointerException.class, () -> exporter.render(null));
        assertThrows(NullPointerException.class, () -> exporter.export(null, List.of()));
    }

    @Test
    void fileIsUtf8InCreatedParentDirectories() throws DataStorageException, IOException {
        Path file = tempDir.resolve("a").resolve("b").resolve("products.json");

        new JsonExporter<>(Product.class).export(file, twoProducts());

        assertArrayEquals(TWO_PRODUCTS.getBytes(StandardCharsets.UTF_8), Files.readAllBytes(file));
    }

    @Test
    void existingLongerFileIsTruncated() throws DataStorageException, IOException {
        Path file = tempDir.resolve("old.json");
        Files.writeString(file, "x".repeat(1000), StandardCharsets.UTF_8);

        new JsonExporter<>(Flat.class).export(file, List.of());

        assertEquals("[]" + NL, Files.readString(file, StandardCharsets.UTF_8));
    }

    @Test
    void directoryAsTargetFailsWithTheIoCause() throws IOException {
        Path directory = Files.createDirectory(tempDir.resolve("dir"));

        DataStorageException e = assertThrows(DataStorageException.class,
                () -> new JsonExporter<>(Flat.class).export(directory, List.of()));

        assertInstanceOf(IOException.class, e.getCause());
        assertTrue(e.getMessage().startsWith("Cannot write JSON file "), e.getMessage());
        assertEquals("JSON", new JsonExporter<>(Flat.class).formatName());
    }

    @Test
    void productAndLaptopClassGiveTheSameJson() throws DataStorageException {
        List<Laptop> laptops = List.of(
                (Laptop) Product.of("Ноутбук A", "Ноутбуки", 30000.0, 24, 2),
                (Laptop) Product.of("Ноутбук C", "Ноутбуки", 45999.99, 36, 0));

        assertEquals(render(Product.class, laptops), render(Laptop.class, laptops));
    }

    @Test
    void cachedAndUncachedJsonAreIdentical() throws DataStorageException {
        List<Product> products = ExportFixtures.generated(GENERATED);

        String cached = new JsonExporter<>(Product.class, FieldLookup.CACHED).render(products);
        String uncached = new JsonExporter<>(Product.class, FieldLookup.UNCACHED).render(products);

        assertEquals(cached, uncached);
        assertEquals(GENERATED, JsonSyntax.arraySize(cached));
    }

    @Test
    void csvAndJsonExportersAreInterchangeable() throws DataStorageException, IOException {
        List<Product> products = ExportFixtures.sixProducts();
        List<Exporter<Product>> exporters = List.of(new CsvExporter<>(Product.class), new JsonExporter<>(Product.class));

        for (Exporter<Product> exporter : exporters) {
            exporter.export(tempDir.resolve("products." + exporter.formatName().toLowerCase(Locale.ROOT)), products);
        }

        String csv = Files.readString(tempDir.resolve("products.csv"), StandardCharsets.UTF_8);
        String json = Files.readString(tempDir.resolve("products.json"), StandardCharsets.UTF_8);
        int csvRecords = CsvParser.parseDocument(csv).size() - 1;
        assertEquals(products.size(), csvRecords);
        assertEquals(csvRecords, JsonSyntax.arraySize(json));
        assertTrue(json.contains("\"назва\": \"Монітор 27\\\", IPS\\nнова модель\""), json);
    }
}
