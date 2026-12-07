package ua.lpnu.kzp.query;

import ua.lpnu.kzp.data.CsvReader;
import ua.lpnu.kzp.data.InputProcessor;
import ua.lpnu.kzp.logging.AppLogger;
import ua.lpnu.kzp.model.Product;

import java.io.IOException;
import java.io.OutputStream;
import java.io.PrintStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.List;

/**
 * Shared control set for the query tests: eight valid products covering the filter boundary,
 * a price tie, top-5 truncation and a duplicate name.
 */
public final class QueryFixtures {

    public static final Product LAPTOP_A = Product.of("Ноутбук A", "Ноутбуки", 30000.00, 24, 2);
    public static final Product LAPTOP_B = Product.of("Ноутбук B", "Ноутбуки", 20000.00, 24, 0);
    public static final Product MONITOR_X = Product.of("Монітор X", "Монітори", 8000.00, 36, 1);
    public static final Product MOUSE_M = Product.of("Миша M", "Миші", 8000.00, 12, 5);
    public static final Product KEYBOARD_K = Product.of("Клавіатура K", "Клавіатури", 3000.00, 12, 10);
    public static final Product VACUUM_V = Product.of("Пилосос V", "Побутова техніка", 12000.00, 24, 3);
    public static final Product KETTLE_FIRST = Product.of("Чайник T", "Побутова техніка", 1500.50, 12, 8);
    public static final Product KETTLE_SECOND = Product.of("Чайник T", "Побутова техніка", 1700.00, 12, 4);

    private QueryFixtures() {
    }

    /** Returns the eight products in their fixed source order. */
    public static List<Product> products() {
        return List.of(LAPTOP_A, LAPTOP_B, MONITOR_X, MOUSE_M, KEYBOARD_K, VACUUM_V,
                KETTLE_FIRST, KETTLE_SECOND);
    }

    /**
     * Returns the valid products of {@code data/input.csv}, read through the application pipeline.
     *
     * @param logFile log file for the pipeline, usually in a temporary directory
     */
    public static List<Product> inputCsvProducts(Path logFile) {
        PrintStream silent = new PrintStream(OutputStream.nullOutputStream(), true, StandardCharsets.UTF_8);
        try (AppLogger logger = AppLogger.create(logFile, false, silent)) {
            List<String> lines = CsvReader.readLines(Path.of("data", "input.csv"));
            return InputProcessor.process(lines, logger).products().all();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
