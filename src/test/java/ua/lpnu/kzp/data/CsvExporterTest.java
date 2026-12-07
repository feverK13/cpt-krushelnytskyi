package ua.lpnu.kzp.data;

import ua.lpnu.kzp.data.CsvTestTypes.Base;
import ua.lpnu.kzp.data.CsvTestTypes.Flat;
import ua.lpnu.kzp.data.CsvTestTypes.NoColumns;
import ua.lpnu.kzp.data.CsvTestTypes.Numbers;
import ua.lpnu.kzp.data.CsvTestTypes.OddHeader;
import ua.lpnu.kzp.data.CsvTestTypes.Sub;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Tests for {@link CsvExporter} with test-only types (#84).
 */
class CsvExporterTest {

    private static final String NL = System.lineSeparator();

    @TempDir
    Path tempDir;

    private static String lines(String... lines) {
        return String.join(NL, lines) + NL;
    }

    private <T> String export(Class<T> type, List<? extends T> records) throws DataStorageException, IOException {
        Path file = tempDir.resolve("export.csv");
        CsvExporter.write(file, type, records);
        return Files.readString(file, StandardCharsets.UTF_8);
    }

    @Test
    void writesHeaderAndRowsSortedByFieldName() throws Exception {
        String text = export(Flat.class, List.of(new Flat("z1", "a1", 1), new Flat("z2", "a2", 22)));

        assertEquals(lines("Alpha,Count,Zeta", "a1,1,z1", "a2,22,z2"), text);
        assertFalse(text.contains("hidden"));
        assertFalse(text.contains("static"));
    }

    @Test
    void superclassFieldsAreIncludedAndTheGivenTypeDecides() throws Exception {
        List<Sub> subs = List.of(new Sub("b1", "o1"));
        Path subFile = tempDir.resolve("sub.csv");
        Path baseFile = tempDir.resolve("base.csv");

        CsvExporter.write(subFile, Sub.class, subs);
        CsvExporter.write(baseFile, Base.class, subs);

        assertEquals(lines("own,base", "o1,b1"), Files.readString(subFile, StandardCharsets.UTF_8));
        assertEquals(lines("base", "b1"), Files.readString(baseFile, StandardCharsets.UTF_8));
    }

    @Test
    void valuesWithCommaQuoteOrLineBreakAreQuoted() throws Exception {
        String text = export(Flat.class, List.of(
                new Flat("a,b", "say \"hi\"", 1),
                new Flat("line1\nline2", "cr\rhere", 2)));

        assertEquals(lines(
                "Alpha,Count,Zeta",
                "\"say \"\"hi\"\"\",1,\"a,b\"",
                "\"cr\rhere\",2,\"line1\nline2\""), text);
    }

    @Test
    void headerIsEscapedLikeAValue() throws Exception {
        assertEquals(lines("\"ціна, грн\"", "100"), export(OddHeader.class, List.of(new OddHeader("100"))));
    }

    @Test
    void numbersArePlainDecimalsAndNullIsEmpty() throws Exception {
        String text = export(Numbers.class, List.of(
                new Numbers(30000.0, 2.5f, "a"),
                new Numbers(1500.5, 1.0E7f, null),
                new Numbers(1.0E7, null, "c")));

        assertEquals(lines(
                "double,float,text",
                "30000.0,2.5,a",
                "1500.5,10000000,",
                "10000000,,c"), text);
    }

    @Test
    void nonFiniteNumbersAreRejectedWithACause() {
        DataStorageException nan = assertThrows(DataStorageException.class,
                () -> export(Numbers.class, List.of(new Numbers(Double.NaN, 1f, "a"))));
        DataStorageException infinite = assertThrows(DataStorageException.class,
                () -> export(Numbers.class, List.of(new Numbers(1.0, Float.POSITIVE_INFINITY, "a"))));

        assertInstanceOf(NumberFormatException.class, nan.getCause());
        assertInstanceOf(NumberFormatException.class, infinite.getCause());
    }

    @Test
    void emptyListWritesTheHeaderOnly() throws Exception {
        assertEquals(lines("Alpha,Count,Zeta"), export(Flat.class, List.of()));
    }

    @Test
    void typeWithoutAnnotatedFieldsIsRejected() {
        DataStorageException e = assertThrows(DataStorageException.class,
                () -> export(NoColumns.class, List.of(new NoColumns())));

        assertTrue(e.getMessage().startsWith("No @CsvColumn fields in "), e.getMessage());
    }

    @Test
    void nullRecordIsRejected() {
        DataStorageException e = assertThrows(DataStorageException.class,
                () -> export(Flat.class, Arrays.asList(new Flat("z", "a", 1), null)));

        assertEquals("Record 1 is null", e.getMessage());
    }

    @Test
    void nullArgumentsAreRejected() {
        Path file = tempDir.resolve("x.csv");
        List<Flat> records = List.of();

        assertThrows(NullPointerException.class, () -> CsvExporter.write(null, Flat.class, records));
        assertThrows(NullPointerException.class, () -> CsvExporter.write(file, null, records));
        assertThrows(NullPointerException.class, () -> CsvExporter.write(file, Flat.class, null));
    }

    @Test
    void parentDirectoriesAreCreated() throws Exception {
        Path file = tempDir.resolve("a").resolve("b").resolve("export.csv");

        CsvExporter.write(file, Flat.class, List.of(new Flat("z", "a", 1)));

        assertEquals(lines("Alpha,Count,Zeta", "a,1,z"), Files.readString(file, StandardCharsets.UTF_8));
    }

    @Test
    void fileIsUtf8() throws Exception {
        Path file = tempDir.resolve("utf8.csv");

        CsvExporter.write(file, Flat.class, List.of(new Flat("Ноутбук", "Миша", 3)));

        assertArrayEquals(lines("Alpha,Count,Zeta", "Миша,3,Ноутбук").getBytes(StandardCharsets.UTF_8),
                Files.readAllBytes(file));
    }

    @Test
    void existingLongerFileIsTruncated() throws Exception {
        Path file = tempDir.resolve("old.csv");
        Files.writeString(file, "x".repeat(1000), StandardCharsets.UTF_8);

        CsvExporter.write(file, Flat.class, List.of());

        assertEquals(lines("Alpha,Count,Zeta"), Files.readString(file, StandardCharsets.UTF_8));
    }

    @Test
    void directoryAsTargetFailsWithTheIoCause() throws Exception {
        Path directory = Files.createDirectory(tempDir.resolve("dir"));

        DataStorageException e = assertThrows(DataStorageException.class,
                () -> CsvExporter.write(directory, Flat.class, List.of()));

        assertInstanceOf(IOException.class, e.getCause());
        assertTrue(e.getMessage().startsWith("Cannot write CSV file "), e.getMessage());
    }
}
