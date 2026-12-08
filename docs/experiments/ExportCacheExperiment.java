import ua.lpnu.kzp.data.CsvExporter;
import ua.lpnu.kzp.data.DataStorageException;
import ua.lpnu.kzp.data.Exporter;
import ua.lpnu.kzp.data.FieldLookup;
import ua.lpnu.kzp.data.JsonExporter;
import ua.lpnu.kzp.model.Product;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Random;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.stream.IntStream;

/**
 * Cached vs uncached field lookup in the reflective exporters (Lab 5 star task, #86).
 *
 * <p>Standalone single-file program, not part of the Maven build. Run from the repository root
 * after {@code ./mvnw -B clean verify}:
 *
 * <pre>
 * java -cp target/classes docs/experiments/ExportCacheExperiment.java [total] [repeats] [warmups]
 * </pre>
 *
 * <p>{@code total} is the number of records (default 200000), split into batches of 1, 10, 1000 and
 * all records; every batch is one {@code render} call, so the number of field lookups changes while
 * the amount of rendered data stays the same. {@code repeats} is the number of measured rounds per
 * cell (default 10), {@code warmups} the number of unmeasured rounds before them (default 5). Only
 * {@code render} is measured, there is no file I/O. Output is ASCII only.
 */
public final class ExportCacheExperiment {

    private static final long SEED = 42L;
    private static final int DEFAULT_TOTAL = 200_000;
    private static final int DEFAULT_REPEATS = 10;
    private static final int DEFAULT_WARMUPS = 5;
    private static final int[] BATCH_SIZES = {1, 10, 1_000};

    private static final String[] NAMES = {
        "Ноутбук", "Монітор", "Миша", "Клавіатура", "Навушники", "Пилосос", "Смартфон", "Телевізор"
    };
    private static final String[] CATEGORIES = {
        "Ноутбуки", "Монітори", "Миші", "Клавіатури", "Аудіо", "Побутова техніка", "Смартфони", "Телевізори"
    };

    /** Keeps results reachable so the JIT cannot drop the measured work. */
    private static volatile Object sink;

    private ExportCacheExperiment() {
    }

    private record Format(String name, Function<FieldLookup, Exporter<Product>> factory) {
    }

    private record Timing(double medianMs, double minMs) {
    }

    /** Total length and combined hash of all rendered batches; equal for both lookup modes. */
    private record Digest(long length, int hash) {
    }

    public static void main(String[] args) {
        int total = args.length > 0 ? Integer.parseInt(args[0]) : DEFAULT_TOTAL;
        int repeats = args.length > 1 ? Integer.parseInt(args[1]) : DEFAULT_REPEATS;
        int warmups = args.length > 2 ? Integer.parseInt(args[2]) : DEFAULT_WARMUPS;
        if (total < 1 || repeats < 1 || warmups < 0) {
            throw new IllegalArgumentException("total and repeats must be positive, warmups not negative");
        }

        printMachineInfo(total, repeats, warmups);

        List<Product> products = generate(total);
        int[] batchSizes = batchSizes(total);
        List<Format> formats = List.of(
                new Format("CSV", lookup -> new CsvExporter<>(Product.class, lookup)),
                new Format("JSON", lookup -> new JsonExporter<>(Product.class, lookup)));

        String header = String.format(Locale.ROOT, "%-6s %8s %8s %12s %12s %12s %12s %8s",
                "format", "batch", "calls", "uncached med", "uncached min", "cached med", "cached min", "ratio");
        System.out.println(header);
        System.out.println("-".repeat(header.length()));

        for (Format format : formats) {
            Exporter<Product> uncached = format.factory().apply(FieldLookup.UNCACHED);
            Exporter<Product> cached = format.factory().apply(FieldLookup.CACHED);
            for (int batchSize : batchSizes) {
                List<List<Product>> batches = split(products, batchSize);
                sanityCheck(renderAll(uncached, batches), renderAll(cached, batches), format.name(), batchSize);

                Timing slow = measure(() -> renderAll(uncached, batches), warmups, repeats);
                Timing fast = measure(() -> renderAll(cached, batches), warmups, repeats);
                System.out.println(String.format(Locale.ROOT, "%-6s %8d %8d %12.3f %12.3f %12.3f %12.3f %7.2fx",
                        format.name(), batchSize, batches.size(), slow.medianMs(), slow.minMs(),
                        fast.medianMs(), fast.minMs(), slow.medianMs() / fast.medianMs()));
            }
        }
        System.out.println();
        System.out.println("Times in milliseconds for rendering all " + total + " records."
                + " ratio = uncached median / cached median; above 1.00x the cache saved time.");
    }

    private static void printMachineInfo(int total, int repeats, int warmups) {
        System.out.println("Cached vs uncached field lookup in CsvExporter and JsonExporter (render only)");
        System.out.println("Java:       " + System.getProperty("java.version") + " (" + System.getProperty("java.vm.name") + ")");
        System.out.println("OS:         " + System.getProperty("os.name") + " " + System.getProperty("os.version"));
        System.out.println("Arch:       " + System.getProperty("os.arch"));
        System.out.println("CPUs:       " + Runtime.getRuntime().availableProcessors() + " (availableProcessors)");
        System.out.println("Records:    " + total + ", batches " + Arrays.toString(batchSizes(total))
                + ", warm-up rounds " + warmups + ", measured rounds " + repeats + ", seed " + SEED);
        System.out.println();
    }

    /** Returns 1, 10, 1000 and {@code total}, without sizes above {@code total} and without duplicates. */
    private static int[] batchSizes(int total) {
        return IntStream.concat(Arrays.stream(BATCH_SIZES), IntStream.of(total))
                .filter(size -> size <= total)
                .distinct()
                .toArray();
    }

    /** Builds a deterministic list of valid products; the same seed gives the same data on every run. */
    private static List<Product> generate(int size) {
        Random random = new Random(SEED);
        List<Product> products = new ArrayList<>(size);
        for (int i = 0; i < size; i++) {
            double price = (100_00 + random.nextInt(50_000_00)) / 100.0;
            products.add(Product.of(
                    NAMES[random.nextInt(NAMES.length)] + " " + i,
                    CATEGORIES[i % CATEGORIES.length],
                    price,
                    random.nextInt(37),
                    random.nextInt(50)));
        }
        return products;
    }

    private static List<List<Product>> split(List<Product> products, int batchSize) {
        List<List<Product>> batches = new ArrayList<>();
        for (int from = 0; from < products.size(); from += batchSize) {
            batches.add(products.subList(from, Math.min(from + batchSize, products.size())));
        }
        return batches;
    }

    /** Renders every batch with one {@code render} call each. */
    private static Digest renderAll(Exporter<Product> exporter, List<List<Product>> batches) {
        long length = 0;
        int hash = 1;
        for (List<Product> batch : batches) {
            String text;
            try {
                text = exporter.render(batch);
            } catch (DataStorageException e) {
                throw new IllegalStateException("render failed", e);
            }
            length += text.length();
            hash = 31 * hash + text.hashCode();
        }
        return new Digest(length, hash);
    }

    private static Timing measure(Supplier<Object> run, int warmups, int repeats) {
        for (int i = 0; i < warmups; i++) {
            sink = run.get();
        }
        System.gc();
        double[] ms = new double[repeats];
        for (int i = 0; i < repeats; i++) {
            long start = System.nanoTime();
            sink = run.get();
            ms[i] = (System.nanoTime() - start) / 1_000_000.0;
        }
        Arrays.sort(ms);
        double median = repeats % 2 == 1 ? ms[repeats / 2] : (ms[repeats / 2 - 1] + ms[repeats / 2]) / 2;
        return new Timing(median, ms[0]);
    }

    /** Throws if the two lookup modes rendered different text. */
    private static void sanityCheck(Digest uncached, Digest cached, String format, int batchSize) {
        if (!uncached.equals(cached)) {
            throw new IllegalStateException("Sanity check failed: " + format + " batch " + batchSize
                    + " uncached " + uncached + " vs cached " + cached);
        }
    }
}
