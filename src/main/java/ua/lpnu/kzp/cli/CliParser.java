package ua.lpnu.kzp.cli;

import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

/**
 * Parses command line arguments into a {@link CliParseResult}.
 *
 * <p>Recognised options: {@code --help}, {@code --version}, {@code --input <path>},
 * {@code --output <path>}, {@code --verbose}, {@code --warranty-cost}, {@code --queries},
 * {@code --find <name>} (only together with {@code --queries}). {@code --help} takes precedence over every other
 * argument, and {@code --version} takes precedence over any parsing error.</p>
 */
public final class CliParser {

    /** Default input CSV path used when {@code --input} is not given. */
    public static final Path DEFAULT_INPUT = Path.of("data", "input.csv");

    /** Default report output path used when {@code --output} is not given. */
    public static final Path DEFAULT_OUTPUT = Path.of("out", "report.txt");

    private static final String HELP_OPTION = "--help";
    private static final String VERSION_OPTION = "--version";
    private static final String INPUT_OPTION = "--input";
    private static final String OUTPUT_OPTION = "--output";
    private static final String VERBOSE_OPTION = "--verbose";
    private static final String WARRANTY_COST_OPTION = "--warranty-cost";
    private static final String QUERIES_OPTION = "--queries";
    private static final String FIND_OPTION = "--find";

    private CliParser() {
    }

    /**
     * Parses the given command line arguments.
     *
     * @param args raw command line arguments
     * @return the parsed result: help, version, a runnable configuration, or an error
     */
    public static CliParseResult parse(String[] args) {
        for (String arg : args) {
            if (HELP_OPTION.equals(arg)) {
                return new CliParseResult.Help();
            }
        }
        for (String arg : args) {
            if (VERSION_OPTION.equals(arg)) {
                return new CliParseResult.Version();
            }
        }

        Path input = DEFAULT_INPUT;
        Path output = DEFAULT_OUTPUT;
        boolean verbose = false;
        boolean warrantyCost = false;
        boolean queries = false;
        String find = null;

        for (int i = 0; i < args.length; i++) {
            String arg = args[i];
            switch (arg) {
                case INPUT_OPTION -> {
                    if (i + 1 >= args.length) {
                        return missingValueError(INPUT_OPTION);
                    }
                    input = Path.of(args[++i]);
                }
                case OUTPUT_OPTION -> {
                    if (i + 1 >= args.length) {
                        return missingValueError(OUTPUT_OPTION);
                    }
                    output = Path.of(args[++i]);
                }
                case VERBOSE_OPTION -> verbose = true;
                case WARRANTY_COST_OPTION -> warrantyCost = true;
                case QUERIES_OPTION -> queries = true;
                case FIND_OPTION -> {
                    if (i + 1 >= args.length) {
                        return missingValueError(FIND_OPTION);
                    }
                    find = args[++i];
                }
                default -> {
                    return unknownArgumentError(arg);
                }
            }
        }

        if (find != null && !queries) {
            return new CliParseResult.Error(String.format(
                    Locale.ROOT,
                    "Параметр %s потребує %s. Використайте --help для довідки.%n",
                    FIND_OPTION, QUERIES_OPTION));
        }

        return new CliParseResult.Run(input, output, verbose, warrantyCost, queries, Optional.ofNullable(find));
    }

    private static final List<String> USAGE_LINES = List.of(
            "Використання: lab01 [опції]",
            "",
            "Опції:",
            "  --help              показати цю довідку та завершити роботу",
            "  --version           показати версію програми та завершити роботу",
            "  --input <шлях>      шлях до вхідного CSV-файлу (типово: data/input.csv)",
            "  --output <шлях>     шлях до файлу звіту (типово: out/report.txt)",
            "  --verbose           дублювати журнал подій у stderr",
            "  --warranty-cost     додати до звіту розділ \"Гарантійна вартість:\"",
            "  --queries           додати до звіту розділ \"Потокові запити:\"",
            "  --find <назва>      знайти товар за точною назвою (лише разом із --queries)");

    /**
     * Renders the Ukrainian usage text shown for {@code --help}.
     *
     * @return usage text terminated with a platform-independent line separator
     */
    public static String usage() {
        return String.join(System.lineSeparator(), USAGE_LINES) + System.lineSeparator();
    }

    private static CliParseResult.Error unknownArgumentError(String argument) {
        return new CliParseResult.Error(String.format(
                Locale.ROOT,
                "Невідомий аргумент: %s. Використайте --help для довідки.%n",
                argument));
    }

    private static CliParseResult.Error missingValueError(String option) {
        return new CliParseResult.Error(String.format(
                Locale.ROOT,
                "Відсутнє значення для параметра %s. Використайте --help для довідки.%n",
                option));
    }
}
