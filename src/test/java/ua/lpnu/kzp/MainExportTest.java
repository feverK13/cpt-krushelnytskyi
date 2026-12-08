package ua.lpnu.kzp;

import ua.lpnu.kzp.data.CsvParser;
import ua.lpnu.kzp.data.CsvReader;
import ua.lpnu.kzp.data.DataStorageException;
import ua.lpnu.kzp.data.InputProcessor;
import ua.lpnu.kzp.logging.AppLogger;
import ua.lpnu.kzp.model.Product;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * End-to-end tests of {@code --export <path>} through {@link Main#run} (#85).
 */
class MainExportTest {

    private static final String NL = System.lineSeparator();
    private static final String HEADER = "категорія,назва,ціна,залишок,гарантія";
    private static final Path DEMO = Path.of("data", "queries-demo.csv");
    private static final Path ALL_INVALID = Path.of("src", "test", "resources", "fixtures", "all-invalid.csv");

    @TempDir
    Path tempDir;

    private ByteArrayOutputStream outBuffer = new ByteArrayOutputStream();
    private ByteArrayOutputStream errBuffer = new ByteArrayOutputStream();

    private int run(Path input, String... extraArgs) {
        outBuffer = new ByteArrayOutputStream();
        errBuffer = new ByteArrayOutputStream();
        List<String> args = new ArrayList<>(List.of(
                "--input", input.toString(), "--output", tempDir.resolve("report.txt").toString()));
        args.addAll(Arrays.asList(extraArgs));
        return Main.run(args.toArray(new String[0]),
                new PrintStream(outBuffer, true, StandardCharsets.UTF_8),
                new PrintStream(errBuffer, true, StandardCharsets.UTF_8),
                tempDir.resolve("app.log"));
    }

    private String out() {
        return outBuffer.toString(StandardCharsets.UTF_8);
    }

    private String err() {
        return errBuffer.toString(StandardCharsets.UTF_8);
    }

    private static List<Product> processed(Path input, Path logFile) throws IOException {
        PrintStream silent = new PrintStream(OutputStream.nullOutputStream(), true, StandardCharsets.UTF_8);
        try (AppLogger logger = AppLogger.create(logFile, false, silent)) {
            return InputProcessor.process(CsvReader.readLines(input), logger).products().all();
        }
    }

    private static List<Product> restored(Path exported) throws IOException, DataStorageException {
        List<List<String>> records = CsvParser.parseDocument(Files.readString(exported, StandardCharsets.UTF_8));
        assertEquals(List.of("категорія", "назва", "ціна", "залишок", "гарантія"), records.get(0));
        List<Product> products = new ArrayList<>();
        for (List<String> fields : records.subList(1, records.size())) {
            products.add(Product.fromFields(fields));
        }
        return products;
    }

    @ParameterizedTest
    @ValueSource(strings = {"data/input.csv", "data/queries-demo.csv"})
    void exportedFileRestoresTheValidProducts(String inputName) throws Exception {
        Path input = Path.of(inputName);
        Path exported = tempDir.resolve("export.csv");

        assertEquals(0, run(input, "--export", exported.toString()));

        List<Product> expected = processed(input, tempDir.resolve("reference.log"));
        assertFalse(expected.isEmpty());
        assertEquals(expected, restored(exported));
    }

    @Test
    void demoExportHasTheExactContent() throws IOException {
        Path exported = tempDir.resolve("export.csv");

        assertEquals(0, run(DEMO, "--export", exported.toString()));

        String expected = String.join(NL,
                HEADER,
                "Ноутбуки,Ноутбук A,30000.0,2,24",
                "Ноутбуки,Ноутбук B,20000.0,0,24",
                "Монітори,Монітор X,8000.0,1,36",
                "Миші,Миша M,8000.0,5,12",
                "Клавіатури,Клавіатура K,3000.0,10,12",
                "Побутова техніка,Пилосос V,12000.0,3,24",
                "Побутова техніка,Чайник T,1500.5,8,12",
                "Побутова техніка,Чайник T,1700.0,4,12") + NL;
        assertEquals(expected, Files.readString(exported, StandardCharsets.UTF_8));
    }

    @Test
    void stdoutIsTheReportFollowedByTheExportLine() {
        Path exported = tempDir.resolve("export.csv");
        assertEquals(0, run(DEMO));
        String report = out();

        assertEquals(0, run(DEMO, "--export", exported.toString()));

        assertEquals(report + "Експортовано записів: 8, файл: " + exported + NL, out());
        assertEquals("", err());
    }

    @Test
    void noValidRecordsExportsTheHeaderOnlyAndExitsWithOne() throws IOException {
        Path exported = tempDir.resolve("export.csv");

        assertEquals(1, run(ALL_INVALID, "--export", exported.toString()));

        assertEquals(HEADER + NL, Files.readString(exported, StandardCharsets.UTF_8));
        assertTrue(out().endsWith("Експортовано записів: 0, файл: " + exported + NL), out());
    }

    @Test
    void exportIntoADirectoryFailsWithTwoAndKeepsTheReport() throws IOException {
        Path directory = Files.createDirectory(tempDir.resolve("target-dir"));

        assertEquals(2, run(DEMO, "--export", directory.toString()));

        assertTrue(err().startsWith("Не вдалося експортувати дані у файл " + directory + ": "), err());
        assertFalse(out().contains("Експортовано записів"));
        assertTrue(Files.readString(tempDir.resolve("report.txt"), StandardCharsets.UTF_8)
                .startsWith("Звіт: електронний магазин"));
        String log = Files.readString(tempDir.resolve("app.log"), StandardCharsets.UTF_8);
        assertTrue(log.contains("| ERROR | Main.run |"), log);
        assertTrue(log.contains("| Failed to export to " + directory), log);
        assertTrue(log.contains("ua.lpnu.kzp.data.DataStorageException: Cannot write CSV file"), log);
        assertTrue(log.contains("Caused by: java.nio.file."), log);
        assertTrue(log.contains("Shutting down with exit code 2"), log);
    }

    @Test
    void exportFailureWinsOverNoValidRecords() throws IOException {
        Path directory = Files.createDirectory(tempDir.resolve("target-dir"));

        assertEquals(2, run(ALL_INVALID, "--export", directory.toString()));
    }

    @Test
    void withoutExportNothingChanges() throws IOException {
        assertEquals(0, run(DEMO, "--queries"));

        try (Stream<Path> files = Files.list(tempDir)) {
            assertEquals(Set.of("report.txt", "app.log"),
                    files.map(p -> p.getFileName().toString()).collect(Collectors.toSet()));
        }
        assertEquals(golden("/baseline/lab4-queries-demo.txt"), normalize(out()));
        assertFalse(Files.readString(tempDir.resolve("app.log"), StandardCharsets.UTF_8).contains("Export"));
    }

    @Test
    void parentDirectoriesOfTheExportAreCreated() throws IOException {
        Path exported = tempDir.resolve("a").resolve("b").resolve("export.csv");

        assertEquals(0, run(DEMO, "--export", exported.toString()));

        assertTrue(Files.readString(exported, StandardCharsets.UTF_8).startsWith(HEADER + NL));
        assertTrue(Files.readString(tempDir.resolve("app.log"), StandardCharsets.UTF_8)
                .contains("Exported 8 products to " + exported));
    }

    private static String normalize(String text) {
        return Arrays.stream(text.replace("\r\n", "\n").split("\n", -1))
                .map(line -> line.startsWith("Вхідний файл:") ? line.replace('\\', '/') : line)
                .collect(Collectors.joining("\n"));
    }

    private static String golden(String name) throws IOException {
        try (InputStream in = MainExportTest.class.getResourceAsStream(name)) {
            return normalize(new String(in.readAllBytes(), StandardCharsets.UTF_8));
        }
    }
}
