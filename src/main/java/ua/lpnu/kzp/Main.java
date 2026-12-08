package ua.lpnu.kzp;

import ua.lpnu.kzp.cli.CliParseResult;
import ua.lpnu.kzp.cli.CliParser;
import ua.lpnu.kzp.data.CsvExporter;
import ua.lpnu.kzp.data.CsvReader;
import ua.lpnu.kzp.data.DataStorageException;
import ua.lpnu.kzp.data.Exporter;
import ua.lpnu.kzp.data.InputProcessor;
import ua.lpnu.kzp.logging.AppLogger;
import ua.lpnu.kzp.metrics.Metrics;
import ua.lpnu.kzp.metrics.MetricsCalculator;
import ua.lpnu.kzp.metrics.WarrantyCostSummary;
import ua.lpnu.kzp.model.Product;
import ua.lpnu.kzp.report.ReportFormatter;
import ua.lpnu.kzp.report.ReportWriter;

import java.io.IOException;
import java.io.PrintStream;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

/**
 * Entry point of the console application for the "Electronics store" domain.
 *
 * <p>The class is final and has a private constructor: it only hosts {@code main} and is never
 * instantiated.</p>
 */
public final class Main {

    private static final int EXIT_OK = 0;
    private static final int EXIT_NO_VALID_RECORDS = 1;
    private static final int EXIT_ARGUMENT_ERROR = 2;
    private static final int EXIT_IO_ERROR = 2;

    private Main() {
    }

    /**
     * Application entry point. Console output is always encoded as UTF-8.
     *
     * @param args command line arguments
     */
    public static void main(String[] args) {
        PrintStream out = ConsoleStreams.utf8(System.out);
        PrintStream err = ConsoleStreams.utf8(System.err);
        int exitCode = run(args, out, err, Path.of("out", "app.log"));
        out.flush();
        err.flush();
        if (exitCode != EXIT_OK) {
            System.exit(exitCode);
        }
    }

    /**
     * Runs the application logic against the given streams, without ever calling
     * {@link System#exit(int)}.
     *
     * @param args    command line arguments
     * @param out     stream for normal program output
     * @param err     stream for error messages
     * @param logFile path to the log file
     * @return the process exit code
     */
    public static int run(String[] args, PrintStream out, PrintStream err, Path logFile) {
        CliParseResult result = CliParser.parse(args);
        return switch (result) {
            case CliParseResult.Help ignored -> {
                out.print(CliParser.usage());
                yield EXIT_OK;
            }
            case CliParseResult.Version ignored -> {
                out.printf(Locale.ROOT, "%s%n", AppVersion.describe());
                yield EXIT_OK;
            }
            case CliParseResult.Error error -> {
                err.print(error.message());
                yield EXIT_ARGUMENT_ERROR;
            }
            case CliParseResult.Run run -> runApplication(run, args, out, err, logFile);
        };
    }

    /**
     * Opens the logger, logs startup and the resolved arguments, runs the pipeline and logs the
     * exit code.
     *
     * @param run     parsed configuration
     * @param args    raw arguments, logged as given
     * @param out     stream for the report
     * @param err     stream for error messages and the verbose log mirror
     * @param logFile path to the log file
     * @return the process exit code
     */
    private static int runApplication(
            CliParseResult.Run run, String[] args, PrintStream out, PrintStream err, Path logFile) {
        try (AppLogger logger = AppLogger.create(logFile, run.verbose(), err)) {
            logger.info("Main.run", "Application started, version " + AppVersion.get());
            logger.info("Main.run", "Arguments: " + Arrays.toString(args));
            logger.info("Main.run", "Resolved input path: " + run.input());
            logger.info("Main.run", "Resolved output path: " + run.output());

            int exitCode = process(run, out, err, logger);
            logger.info("Main.run", "Shutting down with exit code " + exitCode);
            return exitCode;
        }
    }

    /**
     * Reads and validates the input, computes the metrics, prints the report and writes it to
     * the output file. The warranty cost and stream queries sections are appended, in that
     * order, when their flags are given. With {@code --export} the valid products are exported
     * after the report file was written.
     *
     * @param run    parsed configuration
     * @param out    stream for the report
     * @param err    stream for Ukrainian I/O error messages
     * @param logger application logger
     * @return {@code 0} on success, {@code 1} if there are no valid records, {@code 2} if the
     *         input cannot be read, the report cannot be written or the export fails (2 wins over 1)
     */
    private static int process(CliParseResult.Run run, PrintStream out, PrintStream err, AppLogger logger) {
        List<String> lines;
        try {
            lines = CsvReader.readLines(run.input());
        } catch (IOException e) {
            logger.error("Main.run", "Failed to read input file " + run.input(), e);
            err.print(readErrorMessage(run.input(), e));
            return EXIT_IO_ERROR;
        }
        logger.info("Main.run", "Read " + lines.size() + " lines from " + run.input());

        InputProcessor.ProcessedInput input = InputProcessor.process(lines, logger);
        List<Product> products = input.products().all();

        Optional<Metrics> metrics = MetricsCalculator.calculate(products);
        logger.info("Main.run", metrics.map(m -> "Metrics: " + m.summary())
                .orElse("No valid records, metrics are not computed"));

        String report = ReportFormatter.format(run.input(), metrics, input.skippedMessages());
        if (run.warrantyCost()) {
            WarrantyCostSummary summary = WarrantyCostSummary.of(products);
            logger.info("Main.run", "Warranty cost: " + summary.summary());
            report = ReportFormatter.format(
                    run.input(), metrics, input.skippedMessages(), summary);
        }
        if (run.queries()) {
            logger.info("Main.run", "Stream queries section added"
                    + run.find().map(name -> ", search name: " + name).orElse(""));
            report += ReportFormatter.queriesSection(products, run.find());
        }
        out.print(report);
        try {
            ReportWriter.write(run.output(), report);
        } catch (IOException e) {
            logger.error("Main.run", "Failed to write report file " + run.output(), e);
            err.printf(Locale.ROOT, "Не вдалося записати звіт у файл %s: %s%n", run.output(), e);
            return EXIT_IO_ERROR;
        }
        logger.info("Main.run", "Report written to " + run.output());

        int exportExitCode = run.export().map(path -> export(path, products, out, err, logger)).orElse(EXIT_OK);
        if (exportExitCode != EXIT_OK) {
            return exportExitCode;
        }
        return metrics.isPresent() ? EXIT_OK : EXIT_NO_VALID_RECORDS;
    }

    /**
     * Writes the valid products to the export CSV file and prints the Ukrainian export line.
     *
     * @param path     export file
     * @param products valid products, in input order; may be empty (header-only file)
     * @param out      stream for the export line
     * @param err      stream for the Ukrainian error message
     * @param logger   application logger
     * @return {@code 0} on success, {@code 2} if the file cannot be written
     */
    private static int export(
            Path path, List<Product> products, PrintStream out, PrintStream err, AppLogger logger) {
        Exporter<Product> exporter = new CsvExporter<>(Product.class);
        try {
            exporter.export(path, products);
        } catch (DataStorageException e) {
            logger.error("Main.run", "Failed to export to " + path, e);
            err.printf(Locale.ROOT, "Не вдалося експортувати дані у файл %s: %s%n", path, e.getMessage());
            return EXIT_IO_ERROR;
        }
        logger.info("Main.run", "Exported " + products.size() + " products to " + path);
        out.printf(Locale.ROOT, "Експортовано записів: %d, файл: %s%n", products.size(), path);
        return EXIT_OK;
    }

    /**
     * Builds the Ukrainian message for a failed input read.
     *
     * @param input path of the input file
     * @param e     the read failure
     * @return "file not found" for a missing file, otherwise a generic read error with the cause
     */
    private static String readErrorMessage(Path input, IOException e) {
        if (e instanceof NoSuchFileException) {
            return String.format(Locale.ROOT, "Файл не знайдено: %s%n", input);
        }
        return String.format(
                Locale.ROOT, "Не вдалося прочитати файл %s: %s%n", input, e.getMessage());
    }
}
