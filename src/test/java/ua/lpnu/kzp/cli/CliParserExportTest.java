package ua.lpnu.kzp.cli;

import org.junit.jupiter.api.Test;

import java.nio.file.Path;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Tests for the {@code --export <path>} option and its data-loss guard (#85).
 */
class CliParserExportTest {

    private static final String SAME_AS_INPUT =
            "Параметр --export не може вказувати на той самий файл, що й --input. Використайте --help для довідки.%n";
    private static final String SAME_AS_OUTPUT =
            "Параметр --export не може вказувати на той самий файл, що й --output. Використайте --help для довідки.%n";

    private static CliParseResult.Run run(String... args) {
        return assertInstanceOf(CliParseResult.Run.class, CliParser.parse(args));
    }

    private static String error(String... args) {
        return assertInstanceOf(CliParseResult.Error.class, CliParser.parse(args)).message();
    }

    @Test
    void defaultHasNoExport() {
        assertEquals(Optional.empty(), run().export());
    }

    @Test
    void exportTakesTheNextArgumentAsPath() {
        assertEquals(Optional.of(Path.of("a.csv")), run("--export", "a.csv").export());
    }

    @Test
    void missingValueIsAnError() {
        assertEquals(
                String.format("Відсутнє значення для параметра --export. Використайте --help для довідки.%n"),
                error("--export"));
    }

    @Test
    void lastOccurrenceWins() {
        assertEquals(Optional.of(Path.of("b.csv")), run("--export", "a.csv", "--export", "b.csv").export());
    }

    @Test
    void combinesWithEveryOtherOptionInAnyOrder() {
        CliParseResult.Run expected = new CliParseResult.Run(Path.of("in.csv"), Path.of("r.txt"), true, true, true,
                Optional.of("X"), Optional.of(Path.of("e.csv")));

        assertEquals(expected, run("--export", "e.csv", "--input", "in.csv", "--output", "r.txt", "--verbose",
                "--warranty-cost", "--queries", "--find", "X"));
        assertEquals(expected, run("--input", "in.csv", "--queries", "--find", "X", "--output", "r.txt",
                "--export", "e.csv", "--warranty-cost", "--verbose"));
    }

    @Test
    void exportEqualToInputIsAnError() {
        assertEquals(String.format(SAME_AS_INPUT), error("--input", "in.csv", "--export", "in.csv"));
    }

    @Test
    void exportEqualToTheDefaultInputIsAnError() {
        assertEquals(String.format(SAME_AS_INPUT), error("--export", CliParser.DEFAULT_INPUT.toString()));
    }

    @Test
    void exportEqualToOutputIsAnError() {
        assertEquals(String.format(SAME_AS_OUTPUT), error("--output", "r.txt", "--export", "r.txt"));
    }

    @Test
    void exportEqualAfterNormalisationIsAnError() {
        String dotted = Path.of(".", "out", "..", "r.txt").toString();

        assertEquals(String.format(SAME_AS_OUTPUT), error("--output", "r.txt", "--export", dotted));
        assertEquals(String.format(SAME_AS_INPUT), error("--input", dotted, "--export", "r.txt"));
    }

    @Test
    void differentPathsPass() {
        CliParseResult.Run run = run("--input", "in.csv", "--output", "r.txt", "--export", Path.of("out", "r.txt").toString());

        assertEquals(Optional.of(Path.of("out", "r.txt")), run.export());
    }

    @Test
    void helpWinsOverEverything() {
        assertInstanceOf(CliParseResult.Help.class, CliParser.parse(new String[] {"--export", "--help"}));
        assertInstanceOf(CliParseResult.Help.class,
                CliParser.parse(new String[] {"--input", "a.csv", "--export", "a.csv", "--help"}));
    }

    @Test
    void usageListsTheOption() {
        assertTrue(CliParser.usage().contains(
                "  --export <шлях>     записати коректні товари у CSV-файл (кома, заголовок; "
                        + "цей файл не читається через --input)"));
    }

    @Test
    void oldSixArgumentConstructorHasNoExport() {
        assertEquals(new CliParseResult.Run(Path.of("a"), Path.of("b"), false, true, true, Optional.of("X"),
                        Optional.empty()),
                new CliParseResult.Run(Path.of("a"), Path.of("b"), false, true, true, Optional.of("X")));
        assertEquals(Optional.empty(), new CliParseResult.Run(Path.of("a"), Path.of("b"), false).export());
    }

    @Test
    void nullExportHolderIsRejected() {
        assertThrows(NullPointerException.class, () -> new CliParseResult.Run(
                Path.of("a"), Path.of("b"), false, false, false, Optional.empty(), null));
    }
}
