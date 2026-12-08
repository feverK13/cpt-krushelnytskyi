package ua.lpnu.kzp.data;

import ua.lpnu.kzp.data.CsvTestTypes.Flat;
import ua.lpnu.kzp.model.Product;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Tests for {@link Exporter} and the instance form of {@link CsvExporter} (#86).
 */
class ExporterTest {

    private static final int GENERATED = 2_000;

    @TempDir
    Path tempDir;

    @Test
    void renderEqualsTheExportedFile() throws DataStorageException, IOException {
        Exporter<Product> exporter = new CsvExporter<>(Product.class);
        List<Product> products = ExportFixtures.sixProducts();
        Path file = tempDir.resolve("products.csv");

        exporter.export(file, products);

        assertEquals(exporter.render(products), Files.readString(file, StandardCharsets.UTF_8));
    }

    @Test
    void cachedAndUncachedCsvAreIdentical() throws DataStorageException {
        List<Product> products = ExportFixtures.generated(GENERATED);

        String cached = new CsvExporter<>(Product.class, FieldLookup.CACHED).render(products);
        String uncached = new CsvExporter<>(Product.class, FieldLookup.UNCACHED).render(products);

        assertEquals(cached, uncached);
        assertEquals(GENERATED + 1, CsvParser.parseDocument(cached).size());
    }

    @Test
    void staticFacadeEqualsTheInstancePath() throws DataStorageException, IOException {
        List<Product> products = ExportFixtures.sixProducts();
        Path viaFacade = tempDir.resolve("facade.csv");
        Path viaInstance = tempDir.resolve("instance.csv");

        CsvExporter.write(viaFacade, Product.class, products);
        new CsvExporter<>(Product.class).export(viaInstance, products);

        assertEquals(Files.readString(viaInstance, StandardCharsets.UTF_8),
                Files.readString(viaFacade, StandardCharsets.UTF_8));
    }

    @Test
    void nullArgumentsAreRejected() {
        CsvExporter<Flat> exporter = new CsvExporter<>(Flat.class);
        Path file = tempDir.resolve("x.csv");

        assertThrows(NullPointerException.class, () -> new CsvExporter<>(null));
        assertThrows(NullPointerException.class, () -> new CsvExporter<>(null, FieldLookup.CACHED));
        assertThrows(NullPointerException.class, () -> new CsvExporter<>(Flat.class, null));
        assertThrows(NullPointerException.class, () -> exporter.render(null));
        assertThrows(NullPointerException.class, () -> exporter.export(null, List.of()));
        assertThrows(NullPointerException.class, () -> exporter.export(file, null));
    }

    @Test
    void formatNameAppearsInTheWriteError() throws IOException {
        Path directory = Files.createDirectory(tempDir.resolve("dir"));
        Exporter<String> plain = records -> String.join(",", records);

        DataStorageException csv = assertThrows(DataStorageException.class,
                () -> new CsvExporter<>(Flat.class).export(directory, List.of()));
        DataStorageException other = assertThrows(DataStorageException.class,
                () -> plain.export(directory, List.of("a")));

        assertEquals("CSV", new CsvExporter<>(Flat.class).formatName());
        assertEquals("export", plain.formatName());
        assertTrue(csv.getMessage().startsWith("Cannot write CSV file "), csv.getMessage());
        assertTrue(other.getMessage().startsWith("Cannot write export file "), other.getMessage());
        assertInstanceOf(IOException.class, other.getCause());
    }

    @Test
    void anyExporterImplementationWritesItsRenderedText() throws DataStorageException, IOException {
        Exporter<String> plain = records -> String.join(",", records);
        Path file = tempDir.resolve("a").resolve("plain.txt");

        plain.export(file, List.of("x", "y"));

        assertEquals("x,y", Files.readString(file, StandardCharsets.UTF_8));
    }
}
