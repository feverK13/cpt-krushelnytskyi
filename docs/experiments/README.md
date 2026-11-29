# Sequential vs parallel streams

Lab 4 star task (#72). `ParallelStreamExperiment.java` measures the same stream pipelines over a
`List<Product>` once with `stream()` and once with `parallelStream()`. It is a standalone
single-file program: it is not part of the Maven build and nothing under `src/` depends on it.
`ProductQueries` itself stays sequential.

## Run

From the repository root, build the classes first, then launch the source file directly
(Java 21 single-file source mode):

```
./mvnw -B clean verify
java -cp target/classes docs/experiments/ParallelStreamExperiment.java [sizes] [repeats] [warmups]
```

| Parameter | Meaning | Default |
|---|---|---|
| `sizes` | comma-separated list sizes | `1000,100000,2000000` |
| `repeats` | measured rounds per cell | `10` |
| `warmups` | unmeasured rounds before them | `5` |

Example: `java -cp target/classes docs/experiments/ParallelStreamExperiment.java 1000,50000 20 10`.
The 2,000,000 size needs roughly 0.5-1 GiB of heap; add `-Xmx2g` before `-cp` if it fails with
`OutOfMemoryError`.

## Data

Deterministic synthetic products built with `Product.of` from `java.util.Random` with seed 42:
names from a small pool plus an index, categories cycling through laptop, peripheral and other
categories (all three `ProductKind`s occur), prices 100.00-50099.99, warranty 0-36 months,
stock 0-49. The same arguments give the same data on every run.

## What is measured

| Workload | Pipeline |
|---|---|
| price statistics | `collect(summarizingDouble(Product::getPrice))` |
| value by kind | `collect(groupingBy(kind, EnumMap, summingDouble(price * stock)))`, the collector of `ProductQueries.warehouseValueByKind` |
| cpu-heavy map+sum | `mapToDouble` with 300 `Math.sqrt`/`Math.sin` iterations per element, then `sum()` |

For every size and workload: one sanity check (sequential and parallel results agree: exact for
counts, min/max and grouping keys, within 1e-6 relative for sums, because parallel summation adds
in a different order), then `warmups` unmeasured rounds and `repeats` rounds timed with
`System.nanoTime`, for the sequential and then the parallel pipeline. The table shows median, min
and max in milliseconds and the speed-up `sequential median / parallel median`; a value below
1.00x means the parallel stream was slower. The header prints Java version, OS,
`availableProcessors`, max heap and the common pool parallelism.

## Caveats

- This is a simple harness, not JMH: no forked JVMs, no dead-code elimination guarantees beyond a
  volatile sink, sequential rounds run before parallel ones in the same JVM.
- Results depend on the machine: core count, turbo and power settings, other running programs,
  memory bandwidth and the GC. Only numbers from the same run are comparable.
- Parallel streams use the shared `ForkJoinPool.commonPool`; splitting, thread hand-off and
  merging partial results (especially maps) have a fixed cost that small lists do not repay.
- Conclusions from one data size or one workload do not generalise to others, and in particular
  not to the small data sets the application actually processes.

Measured results are recorded in `results.txt`.
