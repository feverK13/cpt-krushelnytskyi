package ua.lpnu.kzp;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Runs the application with {@code --queries} and compares console output and report file with
 * the stored, hand-written reports (#70).
 */
class GoldenQueriesReportTest {

    private static final String INPUT_LINE_PREFIX = "Вхідний файл:";
    private static final Path DEMO = Path.of("data", "queries-demo.csv");
    private static final Path INPUT = Path.of("data", "input.csv");
    private static final Path ALL_INVALID = Path.of("src", "test", "resources", "fixtures", "all-invalid.csv");

    @TempDir
    Path tempDir;

    private static String normalize(String text) {
        return Arrays.stream(text.replace("\r\n", "\n").split("\n", -1))
                .map(line -> line.startsWith(INPUT_LINE_PREFIX) ? line.replace('\\', '/') : line)
                .collect(Collectors.joining("\n"));
    }

    private static String resource(String name) throws IOException {
        try (InputStream in = GoldenQueriesReportTest.class.getResourceAsStream(name)) {
            return normalize(new String(in.readAllBytes(), StandardCharsets.UTF_8));
        }
    }

    private String run(Path input, int expectedExitCode, String... args) throws IOException {
        ByteArrayOutputStream outBuffer = new ByteArrayOutputStream();
        PrintStream out = new PrintStream(outBuffer, true, StandardCharsets.UTF_8);
        PrintStream err = new PrintStream(new ByteArrayOutputStream(), true, StandardCharsets.UTF_8);
        Path reportFile = tempDir.resolve("report.txt");
        List<String> all = new ArrayList<>(List.of("--input", input.toString(), "--output", reportFile.toString()));
        all.addAll(Arrays.asList(args));

        int exitCode = Main.run(all.toArray(new String[0]), out, err, tempDir.resolve("app.log"));

        assertEquals(expectedExitCode, exitCode);
        String console = normalize(outBuffer.toString(StandardCharsets.UTF_8));
        assertEquals(console, normalize(Files.readString(reportFile, StandardCharsets.UTF_8)));
        return console;
    }

    @Test
    void demoDataWithQueries() throws IOException {
        assertEquals(resource("/baseline/lab4-queries-demo.txt"), run(DEMO, 0, "--queries"));
    }

    @Test
    void demoDataWithQueriesAndFoundName() throws IOException {
        assertEquals(resource("/baseline/lab4-queries-demo-find.txt"),
                run(DEMO, 0, "--queries", "--find", "Чайник T"));
    }

    @Test
    void demoDataWithAbsentNameEndsWithNotFound() throws IOException {
        assertEquals(resource("/baseline/lab4-queries-demo.txt") + "Пошук за назвою \"Планшет\": не знайдено\n",
                run(DEMO, 0, "--queries", "--find", "Планшет"));
    }

    @Test
    void inputCsvWithQueriesKeepsTheLab1ReportAsPrefix() throws IOException {
        String console = run(INPUT, 0, "--queries");

        assertEquals(resource("/baseline/lab4-queries-input.txt"), console);
        assertTrue(console.startsWith(resource("/baseline/lab1-report.txt")));
    }

    @Test
    void queriesSectionFollowsTheWarrantyCostSection() throws IOException {
        String expected = resource("/baseline/lab4-queries-warranty-cost-input.txt");

        assertEquals(expected, run(INPUT, 0, "--queries", "--warranty-cost"));
        assertEquals(expected, run(INPUT, 0, "--warranty-cost", "--queries"));
        assertTrue(expected.startsWith(resource("/baseline/lab3-warranty-cost-report.txt")));
    }

    @Test
    void noValidRecordsPrintsExplicitLinesAndExitsWithOne() throws IOException {
        String console = run(ALL_INVALID, 1, "--queries", "--find", "Чайник T");

        assertEquals(resource("/baseline/lab4-queries-empty.txt"), console);
        assertTrue(!console.contains("Infinity") && !console.contains("∞"));
    }
}
