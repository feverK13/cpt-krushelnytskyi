package ua.lpnu.kzp.cli;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.nio.file.Path;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Tests for the {@code --queries} flag and the {@code --find <name>} option (#70).
 */
class CliParserQueriesTest {

    private static CliParseResult.Run run(String... args) {
        return assertInstanceOf(CliParseResult.Run.class, CliParser.parse(args));
    }

    private static String error(String... args) {
        return assertInstanceOf(CliParseResult.Error.class, CliParser.parse(args)).message();
    }

    @Test
    void defaultsHaveNoQueriesAndNoFind() {
        CliParseResult.Run run = run();

        assertFalse(run.queries());
        assertEquals(Optional.empty(), run.find());
    }

    @Test
    void queriesFlagIsRecognised() {
        CliParseResult.Run run = run("--queries");

        assertTrue(run.queries());
        assertEquals(Optional.empty(), run.find());
        assertFalse(run.warrantyCost());
    }

    @Test
    void findTakesTheNextArgumentAsIsIncludingSpaces() {
        assertEquals(Optional.of("Чайник T"), run("--queries", "--find", "Чайник T").find());
    }

    @Test
    void findBeforeQueriesIsAccepted() {
        CliParseResult.Run run = run("--find", "Миша M", "--queries");

        assertTrue(run.queries());
        assertEquals(Optional.of("Миша M"), run.find());
    }

    @Test
    void allOptionsTogether() {
        assertEquals(
                new CliParseResult.Run(Path.of("in.csv"), Path.of("r.txt"), true, true, true, Optional.of("X")),
                run("--input", "in.csv", "--output", "r.txt", "--verbose", "--warranty-cost",
                        "--queries", "--find", "X"));
    }

    @Test
    void findWithoutQueriesIsAnError() {
        assertEquals(String.format("Параметр --find потребує --queries. Використайте --help для довідки.%n"),
                error("--find", "Чайник T"));
    }

    @Test
    void findWithoutValueIsAMissingValueError() {
        assertEquals(
                String.format("Відсутнє значення для параметра --find. Використайте --help для довідки.%n"),
                error("--queries", "--find"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"--find", "--queries"})
    void helpWinsOverQueryOptions(String option) {
        assertInstanceOf(CliParseResult.Help.class, CliParser.parse(new String[] {option, "--help"}));
    }

    @Test
    void versionWinsOverFindWithoutQueries() {
        assertInstanceOf(CliParseResult.Version.class,
                CliParser.parse(new String[] {"--find", "X", "--version"}));
    }

    @Test
    void usageListsBothOptions() {
        assertTrue(CliParser.usage().contains("--queries"));
        assertTrue(CliParser.usage().contains("--find <назва>"));
    }

    @Test
    void oldConstructorsDefaultToNoQueries() {
        assertEquals(new CliParseResult.Run(Path.of("a"), Path.of("b"), false, true, false, Optional.empty()),
                new CliParseResult.Run(Path.of("a"), Path.of("b"), false, true));
        assertFalse(new CliParseResult.Run(Path.of("a"), Path.of("b"), false).queries());
    }

    @Test
    void nullFindHolderIsRejected() {
        assertThrows(NullPointerException.class,
                () -> new CliParseResult.Run(Path.of("a"), Path.of("b"), false, false, true, null));
    }
}
