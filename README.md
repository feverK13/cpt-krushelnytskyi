# cpt-krushelnytskyi

Java 21 console application for the "Electronics store" domain. It reads a CSV file of product
records, validates every line, computes four metrics over the valid records and writes a
Ukrainian report to the console and to a file.

## Requirements

JDK 21. No Maven installation is needed: the build uses the Maven Wrapper (`mvnw`, `mvnw.cmd`).

## Build and run

| Shell | Build | Run |
|---|---|---|
| Windows (cmd, PowerShell) | `.\mvnw.cmd -B clean verify` | `java -jar target/lab01-1.4.0.jar` |
| Unix, Git Bash | `./mvnw -B clean verify` | `java -jar target/lab01-1.4.0.jar` |

Console output is always UTF-8; legacy `cmd.exe` needs `chcp 65001` to display it correctly.

## CLI options

| Option | Meaning | Default |
|---|---|---|
| `--help` | Print usage and exit | - |
| `--version` | Print version and build number and exit | - |
| `--input <path>` | Input CSV file | `data/input.csv` |
| `--output <path>` | Report file | `out/report.txt` |
| `--verbose` | Mirror log records to stderr | off |
| `--warranty-cost` | Append the "Гарантійна вартість:" section to the report | off |
| `--queries` | Append the "Потокові запити:" section to the report | off |
| `--find <name>` | Search a product by exact name in the queries section; requires `--queries` | - |
| `--export <path>` | Write the valid products to a CSV file after the report (see "CSV export"); must differ from `--input` and `--output` | - |

`--find` without `--queries` is an argument error (exit code 2).
`--help` takes precedence over every other argument, `--version` over any argument error;
neither creates files.

## Input format

UTF-8, separator `;`, no header line, one record per line. LF and CRLF line endings and a
leading BOM are accepted. Every field is trimmed before validation.

| Field | Type | Rule |
|---|---|---|
| `name` | String | not blank |
| `category` | String | not blank |
| `price` | double | plain decimal, finite, greater than 0 |
| `warrantyMonths` | int | integer, 0 or more, at most 2147483647 |
| `stock` | int | integer, 0 or more, at most 2147483647 |

Numbers must match `-?\d+(\.\d+)?`: no exponent, no `+` sign, no `f`/`d` suffix, no `NaN` or
`Infinity`, no thousands or comma separators.

```text
Ноутбук Lenovo IdeaPad 3;Ноутбуки;24999.00;24;7
```

## Validation

Checks run in this order and the first failing check wins. Every skipped line appears in the
report with its line number and reason, and processing continues.

| Check | Example message |
|---|---|
| Empty or blank line | `Рядок 1: порожній рядок` |
| Exactly 5 fields | `Рядок 2: очікується 5 полів, отримано 4` |
| Name not blank | `Рядок 3: назва: порожнє поле` |
| Category not blank | `Рядок 4: категорія: порожнє поле` |
| Price, warranty, stock present | `Рядок 5: ціна: порожнє поле` |
| Price is a plain decimal | `Рядок 6: ціна: не є числом: "1e3"` |
| Price fits into double | `Рядок 9: ціна: завелике значення: "111…"` (400 digits, shortened) |
| Price not negative | `Рядок 8: ціна: від'ємне значення: "-5"` |
| Price greater than 0 (`0`, `-0`) | `Рядок 7: ціна: має бути більше нуля: "0"` |
| Warranty/stock is a number | `Рядок 11: гарантія: не є числом: "+5"` |
| Warranty/stock has no fraction | `Рядок 10: гарантія: має бути цілим числом: "12.5"` |
| Warranty/stock not negative | `Рядок 12: запас: від'ємне значення: "-3"` |
| Warranty/stock fits into int | `Рядок 13: запас: завелике значення: "2147483648"` |

Line numbers in the examples are illustrative.

The price rule is `> 0`, not `>= 0`. This is a compliant refinement of the Lab 2 minimum rule:
Lab 1 rejected a price of 0, and allowing it would change the average price. Warranty and stock
allow 0.

## Model

The records of Lab 1 (`String[]` and primitives) are replaced by objects in `ua.lpnu.kzp.model`.

`Product` is a final, immutable class. Every invariant is checked in its constructor, so an invalid
`Product` cannot exist.

| Field | Type | Invariant |
|---|---|---|
| `name` | String | not blank, stored trimmed |
| `category` | String | not blank, stored trimmed |
| `price` | double | finite, greater than 0 |
| `warrantyMonths` | int | 0 or more |
| `stock` | int | 0 or more |

- Constructor `Product(name, category, price, warrantyMonths, stock)` checks the fields in this
  order; the first failing check wins. A `null` name or category throws `NullPointerException`;
  any other violation throws `ProductValidationException` (an `IllegalArgumentException`) that
  carries the field, the reason and the offending value.
- `Product.fromCsv(String line)` parses one line field by field: it parses a field, runs that
  field's check, then moves on. Its exception quotes the raw field text, so the skipped-line
  messages are the Lab 1 messages. The line number is added by `InputProcessor`, not by `Product`.
  A price that overflows `double` is reported as "too large"; the constructor rejects non-finite
  prices for direct callers.
- `Product.builder()` returns a `Product.Builder` with a fluent setter per field. `build()` calls
  the constructor, so validation cannot be bypassed and every call returns a new `Product`. Unset
  text fails like a `null` argument, an unset price like a price of 0, unset numbers are 0.

```java
Product product = Product.builder()
        .name("Монітор").category("Монітори").price(6499.00).warrantyMonths(36).stock(12)
        .build();
```

`WarrantyStock(int warrantyMonths, int stock)` is a record that groups the two quantities. Its
compact constructor rejects negative values; `Product.warrantyStock()` returns one, and
`MetricsCalculator` reads the warranty and the stock through it.

### Changes since Lab 1

- `RecordSplitter`, `RecordValidator` and `LineResult` are removed (they remain at tag `v1.0.0`).
  `InputProcessor` builds a `List<Product>` with `Product.fromCsv`; an invalid line is never added
  to the list and never changes the metrics.
- `MetricsCalculator` takes `List<Product>`; `ReportFormatter` is unchanged.
- The report, the metrics, the skipped-line messages and their order, the log format and the exit
  codes are the same as in Lab 1. `GoldenReportTest` compares the output for `data/input.csv` with
  the Lab 1 report; the snapshot is in [docs/baseline/lab1/](docs/baseline/lab1/).

## Output

Real output of `java -jar target/lab01-1.4.0.jar` for [data/input.csv](data/input.csv)
(run on Windows; on Unix the path is printed as `data/input.csv`):

```text
Звіт: електронний магазин
Вхідний файл: data\input.csv

Показник                                   Значення
---------------------------------------------------
Кількість коректних записів                       8
Середня ціна                           14030.62 грн
Найдовша гарантія, міс.                          36
Загальний запас, шт.                             75

Пропущено рядків: 6

Пропущені рядки:
Рядок 3: ціна: не є числом: "абв"
Рядок 5: порожній рядок
Рядок 7: запас: від'ємне значення: "-3"
Рядок 9: очікується 5 полів, отримано 4
Рядок 11: назва: порожнє поле
Рядок 13: гарантія: має бути цілим числом: "12.5"
```

The table holds the count of valid records, the average price (2 decimals, `Locale.ROOT`), the
longest warranty and the total stock (summed as `long`). The skipped-lines section lists the
skipped lines in file order. The same text is written to the `--output` file in UTF-8; missing
parent directories are created. Without valid records the table is replaced by
`Немає жодного коректного запису.`

## Warranty cost section

With `--warranty-cost` the normal report is printed unchanged and a section is appended: for each
product kind that has valid products (laptop, peripheral, other) the count, the sum of
`warrantyCost()` and the warranty policy in words, then the total. Without valid records the
section says `Немає коректних записів для розрахунку.`

```text
Гарантійна вартість:
Ноутбук, шт.: 1                         1699.94 грн
  3% ціни за кожен рік гарантії + 100 грн за кожен розпочатий рік
Периферія, шт.: 3                        415.95 грн
  1% ціни за кожен рік гарантії
Інше, шт.: 4                            2790.93 грн
  2% ціни за кожен рік гарантії
---------------------------------------------------
Разом                                   4906.82 грн
```

Rules: laptop 3% of the price per warranty year plus 100 UAH per started year, peripheral 1%,
other 2%; 0 when the warranty is 0 months; each cost is rounded to 2 decimals.

## Stream queries

`ua.lpnu.kzp.query.ProductQueries` holds pure Stream API queries over the valid products; the
input list is never changed and list/map results are unmodifiable. With `--queries` the report
gets a "Потокові запити:" section after the base report (and after the warranty cost section,
if both flags are given):

| Query | Result |
|---|---|
| `availableProducts` | products with stock > 0, input order; the section prints their count and names |
| `warehouseValueByCategory` | sum of `price * stock` per category as stored, in a `TreeMap` (natural order); printed first as "Вартість складу за категорією:" |
| `warehouseValueByKind` | sum of `price * stock` per kind in an `EnumMap`; only kinds that occur |
| `warehouseValueByKindAndCategory` | the same sum per kind, then per category (`EnumMap` of `TreeMap`, categories in natural order as stored); printed as indented rows under each kind |
| `priceStatistics` | count, min, max, average and sum of prices (`DoubleSummaryStatistics`) |
| `topByPrice` | first N = 5 by price descending, ties by name ascending |
| `findByName` | `Optional` with the first product whose name equals `--find` exactly |

Without valid records the section prints `Немає коректних записів.` (and
`Немає коректних записів для статистики.`) instead of numbers. `data/queries-demo.csv` is a
small data set that shows the zero-stock filter, a price tie and a duplicate name:

```text
java -jar target/lab01-1.4.0.jar --input data/queries-demo.csv --queries --find "Чайник T"
```

Expected output: `src/test/resources/baseline/lab4-queries-demo-find.txt`.

## CSV export

`--export <path>` writes the valid products, in input order, with `CsvExporter` after the report
file was written; the console gets one more line, `Експортовано записів: N, файл: <path>`. Without
valid records the file holds only the header (exit code stays 1).

- Header line: `категорія,назва,ціна,залишок,гарантія`. Columns are the `@CsvColumn` fields of
  `Product` sorted by Java field name (category, name, price, stock, warrantyMonths); `kind` is
  derived and not exported.
- Separator `,`. A value that contains a comma, a quote or a line break is wrapped in quotes with
  inner quotes doubled; headers are escaped the same way.
- UTF-8; every line, the last one included, ends with `System.lineSeparator()`.
- Prices are plain decimals (`BigDecimal.valueOf(d).toPlainString()`): `30000.0`, `1500.5`.
- The file is created or replaced; missing parent directories are created.

The export format differs from the input format (`;`, no header): `--input` cannot read an
exported file. `CsvParser` and `Product.fromFields` read it back. If the export path equals the
`--input` or the `--output` path after `toAbsolutePath().normalize()`, the arguments are rejected
(exit code 2); the comparison does not resolve symbolic links, so a link to the input file is not
detected.

```text
java -jar target/lab01-1.4.0.jar --input data/queries-demo.csv --export out/products.csv
```

`out/products.csv`:

```text
категорія,назва,ціна,залишок,гарантія
Ноутбуки,Ноутбук A,30000.0,2,24
Ноутбуки,Ноутбук B,20000.0,0,24
Монітори,Монітор X,8000.0,1,36
Миші,Миша M,8000.0,5,12
Клавіатури,Клавіатура K,3000.0,10,12
Побутова техніка,Пилосос V,12000.0,3,24
Побутова техніка,Чайник T,1500.5,8,12
Побутова техніка,Чайник T,1700.0,4,12
```

## JSON export and field cache

`Exporter<T>` has one abstract method, `String render(List<? extends T>)`, which builds the
whole document without I/O, and a default `export(Path, List<? extends T>)`, which writes the
rendered text in UTF-8 (parent directories created, an existing file replaced, an `IOException`
wrapped in `DataStorageException` with the cause). `CsvExporter<T>` and `JsonExporter<T>` implement
it; `Main` uses an `Exporter<Product>` for `--export`. The static `CsvExporter.write` stays as a
shortcut for `new CsvExporter<>(type).export(path, records)`.

JSON is a library feature: no CLI option writes it. `JsonExporter` writes the same annotated
fields in the same order as the CSV columns, with the `@CsvColumn` values as keys: an array with
one object per line, indented by two spaces, `System.lineSeparator()` after every line; an empty
list gives `[]`.

```text
[
  {"категорія": "Ноутбуки", "назва": "Ноутбук A", "ціна": 30000.0, "залишок": 2, "гарантія": 24},
  {"категорія": "Миші", "назва": "Миша M", "ціна": 8000.0, "залишок": 5, "гарантія": 12}
]
```

- Numbers are JSON numbers in the same plain decimal text as in CSV (`30000.0`, `1.0E7` gives
  `10000000`); NaN and infinity fail with `DataStorageException`. `Boolean` is `true`/`false`,
  `null` is `null`, every other value is a string.
- Strings and keys escape `"` and `\` with a backslash, backspace, form feed, line feed, carriage
  return and tab as `\b \f \n \r \t`, other characters below U+0020 as `\u00XX` (lower-case hex);
  Cyrillic and all other characters are written as they are.
- Inherited fields are exported: the columns come from the class and all its superclasses, so
  `Product.class` and `Laptop.class` give the same document. Nested objects are not expanded; one
  record is one flat object.

Both exporters find their columns through `AnnotatedFields`. With `FieldLookup.CACHED` (the
default) the column list of a class is resolved once and kept in a `ConcurrentHashMap`; a failed
lookup is not cached and entries are never evicted (one entry per exported class for the lifetime
of the program). `FieldLookup.UNCACHED` repeats the reflection on every `render` call. Both modes
give identical text. `docs/experiments/ExportCacheExperiment.java` compares their speed; run it
after `./mvnw -B clean verify` with
`java -cp target/classes docs/experiments/ExportCacheExperiment.java > docs/experiments/export-cache-results.txt`
(see `docs/experiments/README.md`). The results file depends on the machine.

## Exit codes

| Code | Meaning |
|---|---|
| 0 | Report written with at least one valid record; also `--help` and `--version` |
| 1 | No valid records; the report is still printed and written |
| 2 | Argument error, input file cannot be read, report file cannot be written, or export failed (wins over 1) |

## Error handling

| Situation | Level | Exception | Result |
|---|---|---|---|
| Input file not found or unreadable | CLI | `IOException` | message on stderr, exit 2 |
| Invalid input line | line | `ProductValidationException` | skipped-line message in the report and a WARN log record; processing continues |
| No valid records | run | none | report says so, exit 1 |
| Report file cannot be written | CLI | `IOException` | message on stderr, exit 2 |
| Export target cannot be written | storage | `DataStorageException` with the `IOException` cause | report kept, message on stderr, ERROR log record with stack trace, exit 2 |
| Export path equals input or output | argument | none (`CliParseResult.Error`) | message on stderr, exit 2, no files |
| Malformed exported CSV or invalid field when read back (`CsvParser`, `Product.fromFields`) | storage | `DataStorageException` | library level; not reachable from the CLI |
| Unknown argument or missing value | argument | none (`CliParseResult.Error`) | message on stderr, exit 2 |

## Logging

Every run except `--help`, `--version` and argument errors writes `out/app.log` in UTF-8
(overwritten each run) through `java.util.logging`. `--verbose` mirrors the records to stderr;
otherwise stderr carries only error messages. Format:
`ISO-8601 time | LEVEL | Class.method | line=N field=X | message`, with `-` for an absent line or
field. ERROR records include the stack trace. If the log file cannot be created, a warning is
printed to stderr and the run continues.

```text
2026-10-06T22:30:27.829+03:00 | INFO | Main.run | line=- field=- | Application started, version 1.2.0
2026-10-06T22:30:27.857+03:00 | WARN | InputProcessor.process | line=3 field=price | Skipped line: not a number: "абв"
```

## Testing

`./mvnw -B clean verify` runs 736 JUnit 5 tests, many of them parameterized:

| Area | Covered |
|---|---|
| CLI parsing | defaults, every option, precedence, unknown arguments, missing values, `--find` without `--queries` |
| Reading | LF/CRLF, BOM, blank lines, empty file, directory as input, malformed UTF-8 |
| Validation | `Product.fromCsv`: every rule, boundaries (0, 0.01, `-0`, 400-digit price, `Integer.MAX_VALUE` and one above), whitespace and tabs, first failing field, raw text in messages |
| Model | `Product` constructor and invariants, immutability, `Product.Builder`, `WarrantyStock` |
| Metrics | known datasets, single record, rounding, stock sum above `Integer.MAX_VALUE`, no records, warranty cost per kind |
| Stream queries | `ProductQueries` on an 8-product fixture with hand-calculated values: category sums in natural order, stock boundary 0/1/2, price tie, top-N limits 0/1/5/8/100/-1, duplicate and absent names, empty and `null` input |
| Loop vs stream | every query, `MetricsCalculator` and `WarrantyCostSummary.of` equal their former loop versions (kept in test sources) on the fixture, `data/input.csv` and empty input; doubles within 1e-9 |
| Immutability | no query changes its input (size, order, elements); list and map results reject modification |
| Storage | `Repository<T>`: insertion order, immutable and isolated snapshots, `find` with `Predicate<? super T>`, non-`Product` type, `null` rejected; `DataStorageException` is checked and keeps message and cause |
| CSV export | `CsvParser` state machine (quotes, `""`, line breaks in fields, LF/CR/CRLF, errors); `CsvExporter` on test-only types (field-name order, superclass fields, escaping, number format, empty list, UTF-8, truncation, I/O cause); `Product.fromFields` validation order; round trip of 6 products incl. comma, quote and line break in one name |
| JSON export and cache | `AnnotatedFields` cache (same instance, uncached new instances, failures not cached, base and subclass entries, 8 concurrent threads); `Exporter` default `export` equals `render`; `JsonExporter` exact documents (empty, one, two products, escaping incl. control characters and keys, numbers, `Boolean`, `null`), errors, file handling, `Product.class` vs `Laptop.class`; cached and uncached identical on 2,000 products for CSV and JSON; CSV and JSON through one `List<Exporter<Product>>`; every JSON text passes a strict test-only syntax checker |
| CLI export | `--export` parsing, last occurrence, data-loss guard (input, output, normalised paths); `Main.run` round trip on `data/input.csv` and `data/queries-demo.csv`, exact file, stdout line, header-only file with exit 1, directory target with exit 2 and the logged cause, no file without the option, parent directories |
| Report | exact text, locale independence, UTF-8 file, parent directories, unwritable path |
| Logging | line format, stack traces, verbose mirror, handler I/O failures |
| End-to-end | `Main.run` over fixture files in `src/test/resources/fixtures` and `data/input.csv` |
| Behaviour | golden tests: default output equals the Lab 1 report, `--warranty-cost` the Lab 3 report, `--queries` hand-written reports (demo data, `--find`, `data/input.csv`, both sections, no valid records); default and `--warranty-cost` output equal `docs/baseline/lab4/` |

JaCoCo enforces a minimum covered ratio in `verify`: 95% instructions and 90% branches
(`pom.xml`). The HTML report is in `target/site/jacoco`; CI uploads it as `jacoco-report`.
Not covered on purpose: `Main.main`, which calls `System.exit`, and two `getParent() == null`
branches that the application's paths never reach.

## Project structure

```text
src/main/java/ua/lpnu/kzp
  Main, ConsoleStreams, AppVersion   entry point and orchestration, UTF-8 console, version info
  cli/      CliParser, CliParseResult   argument parsing
  data/     CsvReader, InputProcessor   reading lines and storing the valid products
            Repository, DataStorageException   generic in-memory storage, checked storage error
            CsvColumn, CsvParser, CsvExporter   column annotation, quoted-CSV parser, reflective CSV export
            Exporter, JsonExporter, FieldLookup   export interface, reflective JSON export, field cache mode
  model/    Product (sealed), Laptop, Peripheral, OtherProduct, ProductKind, ProductDescriber,
            WarrantyStock, ProductValidationException, RecordField, ValidationError
            the entity hierarchy with Product.of and Product.fromCsv, its invariants and the
            validation reasons
  metrics/  MetricsCalculator, Metrics, WarrantyCostSummary   the four metrics, warranty cost
  report/   ReportFormatter, ReportWriter   report text and report file
  query/    ProductQueries   Stream API queries for the "Потокові запити:" section
  logging/  AppLogger, AppLogFormatter, WriterHandler   log file and verbose mirror
src/test/java      JUnit 5 tests
src/test/resources/fixtures   CSV files for end-to-end tests
src/test/resources/baseline   expected reports compared by the Golden*Test classes
data/              input.csv (default input), queries-demo.csv (stream queries demo)
docs/baseline/     output snapshots of each lab, checked for behaviour preservation
docs/experiments/  standalone experiments (sequential vs parallel streams, export field cache) and their results
ai/                agent role definitions
```

## CI and versioning

GitHub Actions runs `verify` on `ubuntu-latest`, `ubuntu-24.04-arm`, `windows-latest` and
`macos-latest` for pull requests, pushes to `main` and `v*` tags, with the Maven repository
cached. SpotBugs runs in `verify` and fails the build on findings. Each runner uploads the
shaded JAR as `jar-<os>-build-<N>`, where `N` is the workflow run number; `ubuntu-latest`
also uploads `jacoco-report`. The job fails if the tests created `out/` in the project directory.
A smoke run starts the built JAR (`--version`, `data/input.csv`, `--queries --warranty-cost` on
`data/queries-demo.csv`); it also exports `data/queries-demo.csv` with `--export`, checks the
header line and the 9 lines (header and 8 records, CR stripped), and checks that an export path
equal to the input path gives exit code 2 and leaves `data/input.csv` unchanged.

The version is set in `pom.xml` (`1.4.0`) and a `v*` tag triggers CI. CI passes the run
number as `ci.build.number`; it goes into the JAR manifest (`Build-Number`) and into
`--version`, which prints `1.4.0 (build 12)` in CI and `1.4.0 (build local)` for local builds.
The version in `pom.xml`, in the tag `v1.4.0` and in the `--version` output is the same.

## Lab 3: class hierarchy

```mermaid
classDiagram
    class Product {
        <<abstract, sealed>>
        +of(...) Product
        +fromCsv(String) Product
        +builder() Builder
        +kind() ProductKind
        +warrantyCost() double
    }
    class Laptop { <<final>> }
    class Peripheral { <<final>> }
    class OtherProduct { <<final>> }
    class ProductKind {
        <<enumeration>>
        LAPTOP
        PERIPHERAL
        OTHER
        +fromCategory(String) ProductKind
    }
    class ProductDescriber { +describe(Product) String }
    class WarrantyCostSummary { +of(List~Product~) WarrantyCostSummary }
    Product <|-- Laptop
    Product <|-- Peripheral
    Product <|-- OtherProduct
    Product --> ProductKind
    ProductDescriber ..> Product
    WarrantyCostSummary ..> Product
```

- The kind is derived from the CSV category (`ProductKind.fromCategory`); an unknown category
  gives `OTHER`, so every valid line still yields a product.
- All validation, its order and its messages live only in the base class `Product`; the
  subtypes add no fields and no checks.
- `warrantyCost()` is polymorphic: each subtype overrides it, there is no `switch` or
  `instanceof` in the calculation.
- Two products are equal if they have the same class and all five fields; subtypes never equal.
- `Product` is sealed. The only exhaustive `switch` without `default` is in `ProductDescriber`
  (presentation), so a new subtype is a compile error until it is described there.
- The CSV format and the default report are unchanged from Lab 2.

| Subtype | Warranty cost (`years = warrantyMonths / 12`) |
|---|---|
| `Laptop` | `price * 0.03 * years + 100 * ceil(years)` |
| `Peripheral` | `price * 0.01 * years` |
| `OtherProduct` | `price * 0.02 * years` |

The result is in UAH, rounded to 2 decimals, and 0 when the warranty is 0 months. Run
`java -jar target/lab01-1.4.0.jar --warranty-cost` to append the section to the report; the
output for the sample file is in [docs/baseline/lab3/](docs/baseline/lab3/).

## Workflow

Every task is a GitHub Issue with acceptance criteria. A small group of related Issues is done
on one branch (`<type>/<N>-<M>-<slug>`) with Conventional Commits. Each branch goes through a
pull request with `Closes #N` and green CI, and is merged with a merge commit. Agent roles
are described in [ai/](ai/); lab reports are in [docs/](docs/).

## Labs

| Lab | Topic                          | Status                                                         |
|---|---|---|
| 1   | Deployment and data processing | Done, tag `v1.0.0`, [docs/REPORT-lab1.md](docs/REPORT-lab1.md) |
| 2   | Classes, record, encapsulation | Done, tag `v1.1.0`, [docs/REPORT-lab2.md](docs/REPORT-lab2.md) |
| 3   | Inheritance, interfaces, polymorphism | Done, tag `v1.2.0`, [docs/REPORT-lab3.md](docs/REPORT-lab3.md) |
| 4   | Stream API: queries over the Product collection | Done, tag `v1.3.0`, [docs/REPORT-lab4.md](docs/REPORT-lab4.md) |
| 5   | Generic `Repository<T>`, checked exceptions, CSV export | Done, tag `v1.4.0`, [docs/REPORT-lab5.md](docs/REPORT-lab5.md) |
| 6   | Python data processing: CSV, collections, CLI, wheel | Done, tag `v1.5.0`, [docs/REPORT-lab6.md](docs/REPORT-lab6.md), [lab06/](lab06/) |
| 7   | Python object-oriented data processing: classes, dataclass, Protocol, CLI, wheel | Done, tag `v1.6.0`, [REPORT.md](REPORT.md), [lab07/](lab07/) |

The Lab 1 output snapshot used to check behaviour preservation is in
[docs/baseline/lab1/](docs/baseline/lab1/).
