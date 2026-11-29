package ua.lpnu.kzp;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Exit codes and side effects of {@code --queries} / {@code --find}, and the Lab 4 baseline (#70).
 */
class MainQueriesTest {

    private static final Path BASELINE = Path.of("docs", "baseline", "lab4");

    @TempDir
    Path tempDir;

    private final ByteArrayOutputStream outBuffer = new ByteArrayOutputStream();
    private final ByteArrayOutputStream errBuffer = new ByteArrayOutputStream();

    private int run(String... args) {
        return Main.run(args,
                new PrintStream(outBuffer, true, StandardCharsets.UTF_8),
                new PrintStream(errBuffer, true, StandardCharsets.UTF_8),
                tempDir.resolve("app.log"));
    }

    private String out() {
        return outBuffer.toString(StandardCharsets.UTF_8).replace("\r\n", "\n");
    }

    private String err() {
        return errBuffer.toString(StandardCharsets.UTF_8).replace("\r\n", "\n");
    }

    @Test
    void findWithoutQueriesExitsWithTwoAndWritesNothing() {
        Path report = tempDir.resolve("report.txt");

        assertEquals(2, run("--find", "Чайник T", "--output", report.toString()));
        assertEquals("Параметр --find потребує --queries. Використайте --help для довідки.\n", err());
        assertEquals("", out());
        assertFalse(Files.exists(report));
        assertFalse(Files.exists(tempDir.resolve("app.log")));
    }

    @Test
    void findWithoutValueExitsWithTwo() {
        assertEquals(2, run("--queries", "--find"));
        assertTrue(err().contains("--find"));
    }

    @Test
    void queriesOnValidDataExitsWithZeroAndLogsTheSection() throws IOException {
        assertEquals(0, run("--input", Path.of("data", "queries-demo.csv").toString(),
                "--output", tempDir.resolve("r.txt").toString(), "--queries", "--find", "Миша M"));
        assertTrue(out().contains("Пошук за назвою \"Миша M\": знайдено, ціна 8000.00 грн, залишок 5 шт."));
        assertTrue(Files.readString(tempDir.resolve("app.log"), StandardCharsets.UTF_8)
                .contains("Stream queries section added, search name: Миша M"));
    }

    @Test
    void queriesOnNoValidRecordsExitsWithOne() {
        assertEquals(1, run("--input", Path.of("src", "test", "resources", "fixtures", "all-invalid.csv").toString(),
                "--output", tempDir.resolve("r.txt").toString(), "--queries"));
    }

    @Test
    void helpWithQueryOptionsPrintsUsage() {
        assertEquals(0, run("--find", "--help"));
        assertTrue(out().contains("--queries"));
    }

    private static String normalizeInputLine(String text) {
        return Arrays.stream(text.replace("\r\n", "\n").split("\n", -1))
                .map(line -> line.startsWith("Вхідний файл:") ? line.replace('\\', '/') : line)
                .collect(Collectors.joining("\n"));
    }

    @Test
    void defaultOutputIsIdenticalToTheLab4Baseline() throws IOException {
        assertEquals(0, run("--input", Path.of("data", "input.csv").toString(),
                "--output", tempDir.resolve("r.txt").toString()));
        assertEquals(normalizeInputLine(Files.readString(BASELINE.resolve("output.txt"), StandardCharsets.UTF_8)),
                normalizeInputLine(out()));
    }

    @Test
    void warrantyCostOutputIsIdenticalToTheLab4Baseline() throws IOException {
        assertEquals(0, run("--input", Path.of("data", "input.csv").toString(),
                "--output", tempDir.resolve("r.txt").toString(), "--warranty-cost"));
        assertEquals(normalizeInputLine(Files.readString(
                        BASELINE.resolve("output-warranty-cost.txt"), StandardCharsets.UTF_8)),
                normalizeInputLine(out()));
    }
}
