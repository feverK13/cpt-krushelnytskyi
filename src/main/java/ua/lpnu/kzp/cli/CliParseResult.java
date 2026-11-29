package ua.lpnu.kzp.cli;

import java.nio.file.Path;
import java.util.Objects;
import java.util.Optional;

/**
 * Outcome of parsing the command line arguments.
 */
public sealed interface CliParseResult {

    /** The user requested usage help ({@code --help}). */
    record Help() implements CliParseResult {
    }

    /** The user requested the application version ({@code --version}). */
    record Version() implements CliParseResult {
    }

    /**
     * Arguments were parsed successfully into a runnable configuration.
     *
     * @param input   resolved input CSV path
     * @param output  resolved report output path
     * @param verbose whether log records must also be mirrored to stderr
     * @param warrantyCost whether the warranty cost section must be appended to the report
     * @param queries whether the stream queries section must be appended to the report
     * @param find    product name to search in the queries section, if given
     */
    record Run(Path input, Path output, boolean verbose, boolean warrantyCost, boolean queries,
               Optional<String> find) implements CliParseResult {

        /** Rejects a {@code null} search name holder; use {@link Optional#empty()} instead. */
        public Run {
            Objects.requireNonNull(find, "find must not be null");
        }

        /** Creates a configuration without the warranty cost and queries sections. */
        public Run(Path input, Path output, boolean verbose) {
            this(input, output, verbose, false);
        }

        /** Creates a configuration without the queries section. */
        public Run(Path input, Path output, boolean verbose, boolean warrantyCost) {
            this(input, output, verbose, warrantyCost, false, Optional.empty());
        }
    }

    /**
     * Arguments could not be parsed.
     *
     * @param message Ukrainian error message, ready to print to stderr
     */
    record Error(String message) implements CliParseResult {
    }
}
