import ua.lpnu.kzp.model.Product;
import ua.lpnu.kzp.model.ProductKind;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.DoubleSummaryStatistics;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;
import java.util.concurrent.ForkJoinPool;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Sequential vs parallel stream experiment over synthetic products (Lab 4 star task, #72).
 *
 * <p>Standalone single-file program, not part of the Maven build. Run from the repository root
 * after {@code ./mvnw -B clean verify}:
 *
 * <pre>
 * java -cp target/classes docs/experiments/ParallelStreamExperiment.java [sizes] [repeats] [warmups]
 * </pre>
 *
 * <p>{@code sizes} is a comma-separated list (default {@code 1000,100000,2000000}), {@code repeats}
 * the number of measured rounds per cell (default 10), {@code warmups} the number of unmeasured
 * rounds before them (default 5). Output is ASCII only.
 */
public final class ParallelStreamExperiment {

    private static final long SEED = 42L;
    private static final int[] DEFAULT_SIZES = {1_000, 100_000, 2_000_000};
    private static final int DEFAULT_REPEATS = 10;
    private static final int DEFAULT_WARMUPS = 5;
    private static final int HEAVY_ITERATIONS = 300;
    private static final double RELATIVE_TOLERANCE = 1e-6;

    private static final String[] NAMES = {
        "Ноутбук", "Монітор", "Миша", "Клавіатура", "Навушники", "Пилосос", "Смартфон", "Телевізор"
    };
    /** Cycles through laptop, peripheral and other categories so every ProductKind occurs. */
    private static final String[] CATEGORIES = {
        "Ноутбуки", "Монітори", "Миші", "Клавіатури", "Аудіо", "Побутова техніка", "Смартфони", "Телевізори"
    };

    /** Keeps results reachable so the JIT cannot drop the measured work. */
    private static volatile Object sink;

    private ParallelStreamExperiment() {
    }

    private record Workload(String name, Function<Stream<Product>, Object> pipeline) {
    }

    private record Timing(double medianMs, double minMs, double maxMs) {
    }

    public static void main(String[] args) {
        int[] sizes = args.length > 0
                ? Arrays.stream(args[0].split(",")).map(String::trim).mapToInt(Integer::parseInt).toArray()
                : DEFAULT_SIZES;
        int repeats = args.length > 1 ? Integer.parseInt(args[1]) : DEFAULT_REPEATS;
        int warmups = args.length > 2 ? Integer.parseInt(args[2]) : DEFAULT_WARMUPS;
        if (repeats < 1 || warmups < 0 || Arrays.stream(sizes).anyMatch(s -> s < 1)) {
            throw new IllegalArgumentException("sizes and repeats must be positive, warmups not negative");
        }

        printMachineInfo(sizes, repeats, warmups);

        List<Workload> workloads = List.of(
                new Workload("price statistics", s -> s.collect(Collectors.summarizingDouble(Product::getPrice))),
                new Workload("value by kind", s -> s.collect(Collectors.groupingBy(
                        Product::kind,
                        () -> new EnumMap<>(ProductKind.class),
                        Collectors.summingDouble(p -> p.getPrice() * p.getStock())))),
                new Workload("cpu-heavy map+sum", s -> s.mapToDouble(ParallelStreamExperiment::heavy).sum()));

        String header = String.format(Locale.ROOT, "%-10s %-18s %10s %10s %10s %10s %10s %10s %8s",
                "size", "workload", "seq med", "seq min", "seq max", "par med", "par min", "par max", "speedup");
        System.out.println(header);
        System.out.println("-".repeat(header.length()));

        for (int size : sizes) {
            List<Product> products = generate(size);
            for (Workload workload : workloads) {
                sanityCheck(workload.pipeline().apply(products.stream()),
                        workload.pipeline().apply(products.parallelStream()));

                Timing seq = measure(() -> workload.pipeline().apply(products.stream()), warmups, repeats);
                Timing par = measure(() -> workload.pipeline().apply(products.parallelStream()), warmups, repeats);
                System.out.println(String.format(Locale.ROOT, "%-10d %-18s %10.3f %10.3f %10.3f %10.3f %10.3f %10.3f %7.2fx",
                        size, workload.name(), seq.medianMs(), seq.minMs(), seq.maxMs(),
                        par.medianMs(), par.minMs(), par.maxMs(), seq.medianMs() / par.medianMs()));
            }
        }
        System.out.println();
        System.out.println("Times in milliseconds. speedup = sequential median / parallel median;"
                + " below 1.00x the parallel stream was slower.");
    }

    private static void printMachineInfo(int[] sizes, int repeats, int warmups) {
        Runtime runtime = Runtime.getRuntime();
        System.out.println("Sequential vs parallel streams over List<Product>");
        System.out.println("Java:       " + System.getProperty("java.version") + " (" + System.getProperty("java.vm.name") + ")");
        System.out.println("OS:         " + System.getProperty("os.name") + " " + System.getProperty("os.version")
                + " " + System.getProperty("os.arch"));
        System.out.println("CPUs:       " + runtime.availableProcessors() + " (availableProcessors)");
        System.out.println("Max heap:   " + runtime.maxMemory() / (1024 * 1024) + " MiB");
        System.out.println("Pool:       ForkJoinPool.commonPool parallelism "
                + ForkJoinPool.getCommonPoolParallelism());
        System.out.println("Sizes:      " + Arrays.toString(sizes) + ", warm-up rounds " + warmups
                + ", measured rounds " + repeats + ", seed " + SEED);
        System.out.println();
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

    /** Deliberately expensive per-element function, so the work per element dominates the stream overhead. */
    private static double heavy(Product product) {
        double x = product.getPrice();
        double acc = 0;
        for (int i = 1; i <= HEAVY_ITERATIONS; i++) {
            acc += Math.sqrt(x + i) * Math.sin(x / i);
        }
        return acc;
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
        return new Timing(median, ms[0], ms[repeats - 1]);
    }

    /** Throws if the sequential and parallel results of one workload disagree. */
    private static void sanityCheck(Object sequential, Object parallel) {
        if (sequential instanceof DoubleSummaryStatistics s && parallel instanceof DoubleSummaryStatistics p) {
            require(s.getCount() == p.getCount() && s.getMin() == p.getMin() && s.getMax() == p.getMax(),
                    "statistics count/min/max differ");
            requireClose(s.getSum(), p.getSum(), "statistics sum");
        } else if (sequential instanceof Map<?, ?> s && parallel instanceof Map<?, ?> p) {
            require(List.copyOf(s.keySet()).equals(List.copyOf(p.keySet())), "grouping keys differ");
            s.forEach((key, value) -> requireClose((Double) value, (Double) p.get(key), "grouping value " + key));
        } else if (sequential instanceof Double s && parallel instanceof Double p) {
            requireClose(s, p, "heavy sum");
        } else {
            throw new IllegalStateException("unexpected result types");
        }
    }

    private static void require(boolean condition, String message) {
        if (!condition) {
            throw new IllegalStateException("Sanity check failed: " + message);
        }
    }

    /** Parallel summation adds in a different order, so sums are compared with a relative tolerance. */
    private static void requireClose(double expected, double actual, String what) {
        double scale = Math.max(1.0, Math.max(Math.abs(expected), Math.abs(actual)));
        require(Math.abs(expected - actual) <= RELATIVE_TOLERANCE * scale, what + ": " + expected + " vs " + actual);
    }
}
