# Project rules: cpt-krushelnytskyi

Java 21 console application, domain "Electronics store".
Record: `name;category;price;warrantyMonths;stock` (String;String;double;int;int),
separator `;`, UTF-8, no header line and no comments in the CSV.
Metrics: count of valid records, average price, longest warranty,
total stock (sum of `stock`, type long).

## Language
- Code, javadoc, docs, commits, issues, PRs, logs: English.
- Program report and skipped-line messages: Ukrainian, money in "грн".
- Lab reports (`docs/REPORT-lab1.md`, `docs/REPORT-lab2.md`, `docs/REPORT-lab3.md`, `docs/REPORT-lab4.md`, `docs/REPORT-lab5.md`) are written in Ukrainian; do not edit them unless asked.

## Build
- Maven only through the Wrapper: `./mvnw -B clean verify` (Git Bash/Unix), `.\mvnw.cmd -B clean verify` (cmd).
- JUnit 5 (test scope), SpotBugs bound to `verify`, Maven Shade for the executable JAR.
- No runtime dependencies. Package `ua.lpnu.kzp`, entry point `Main`.
- Lifecycle order: compile, test, package, verify.

## Hard rules
- No entity classes (that is lab 2): records are String[] and primitives. Reading, validation,
  calculation and formatting are separate methods or utility classes. Lab 1 rule; Lab 2 allows
  entity classes, see "Lab 2 rules" below.
- Use `Path`, explicit UTF-8, `Locale.ROOT`, `%n`. No hard-coded path separators.
- Validation: trim fields; name and category not blank; numbers must match `-?\d+(\.\d+)?`
  (no exponent, no f/d suffix, no NaN/Infinity); price > 0; warrantyMonths >= 0; stock >= 0;
  int overflow is rejected.
- Every invalid line (including an empty one) yields a message with line number and reason
  and never stops processing. No valid records: report says so, metrics are not computed,
  exit code 1. Argument and I/O errors: exit code 2.
- Report numbers: 2 decimals, locale-independent.
- Logging: English, `java.util.logging`, file `out/app.log`, `--verbose` mirrors to stderr.
  Format: `ISO-8601 time | LEVEL | Class.method | line=N field=X | message`.
  Log startup, arguments, every skipped line with reason, summary, exceptions with stack traces.
- Never disable SpotBugs rules; `@SuppressFBWarnings` only with a justification in the PR.
- Do not commit `target/` or `out/`.
- Javadoc for public classes, `main` and non-trivial methods.
- Docs: concise and factual, no emoji, no filler.

## Workflow
- Tasks live in GitHub Issues. Before starting, read the Issue with `gh issue view <N>` and follow its acceptance criteria.
- One PR covers a small group of related Issues; branch `<type>/<N>-<M>-<slug>`, one logical change per commit. Stay within the scope of the listed Issues.
- Write tests from the Issue acceptance criteria first, then the implementation.
- `clean verify` must be green before finishing a step.
- Conventional Commits (`feat(parser): ...`, `test:`, `ci:`, `build:`, `docs:`, `fix:`),
  one logical change per commit. PR body contains `Closes #N`.
- Show the diff and explain each change briefly. Do not push without confirmation.
- Output style: terse. Do not recap steps already shown or restate file contents; report only command results, diffs and decisions that need my input.

## Lab 2 rules

- Behaviour preservation: report, metrics, error messages, their order and exit codes must
  match the Lab 1 snapshot in `docs/baseline/lab1/`.
- Validation rules live only in `Product` (constructor / `fromCsv`) and the records; no
  duplicated validators.
- Branches are `lab2/<issue-numbers>-<slug>`; one PR per group of Issues, body contains `Closes #N`.
- Tick Issue acceptance criteria and the PR checklist at merge time, only for verified items.
- No push without my explicit "push" message. No merging.
- I run `./mvnw` myself with the `!` prefix when asked.

## Lab 3 rules

Variant 10 "Магазин техніки": inheritance, interfaces, polymorphism. Lab 2 rules above stay in force.

- `Product` becomes an abstract base class (later sealed). Subtypes: `Laptop`, `Peripheral`,
  `OtherProduct` (fallback). Subtypes contain no validation and no field duplication.
- All Lab 2 validation, check order and `ProductValidationException` messages stay in the base.
  The default report output and error messages stay byte-identical to Lab 2
  (`docs/baseline/lab2/`); the golden test must stay green unchanged.
- `ProductKind` enum: label, CSV categories, creator, `fromCategory` never throws,
  unknown maps to `OTHER`. Compare enums with `==`.
- Factories on `Product`: `fromCsv`, `of(...)` replacing the public constructor, `builder()`.
  Old tests are migrated, never deleted or weakened.
- Polymorphic `warrantyCost()`: `Laptop` 3% of price per warranty year plus 100 UAH per started
  year; `Peripheral` 1% per year; `OtherProduct` 2% per year; 0 when `warrantyMonths` is 0.
  No if/switch on subtype for it.
- `equals`/`hashCode`: same class and all five fields (`Double.compare` for price); different
  subtypes are never equal; covered by `HashSet` and `HashMap` tests.
- New optional CLI flag `--warranty-cost` adds a "Гарантійна вартість:" section; without it the
  output is unchanged.
- Star task: sealed hierarchy and exhaustive `switch` with pattern matching and no `default`.
- Version 1.2.0, tag `v1.2.0`, same release and CI-artifact flow as Lab 2.
- Branches are `feat/<slug>`, `chore/<slug>` and `docs/<slug>`; the prep branch was `chore/lab3-prep`.

## Lab 4 rules

Variant 10 "Магазин техніки": Stream API instead of loops over `Product` collections.
Lab 2 and Lab 3 rules above stay in force.

- Default report, console output, log and exit codes stay byte-identical to `docs/baseline/lab3/`
  (also captured in `docs/baseline/lab4/`); `GoldenReportTest` and `GoldenWarrantyCostReportTest`
  stay unchanged and green.
- Queries live in `ua.lpnu.kzp.query.ProductQueries`: final class, private constructor, static pure
  methods over `List<Product>`. No console formatting inside collectors, a new stream per query,
  never a `Stream` in a field, no `forEach` accumulation into outside lists, no manual loops, no
  if/instanceof/switch on subtype inside queries. The input is never mutated; results are
  unmodifiable.
- Variant 10 queries:
  - filter `stock > 0`; map to names;
  - `groupingBy` warehouse value (`price * stock`) by category via `warehouseValueByCategory` into a
    `TreeMap`; Lab 4 first grouped by `ProductKind`, corrected in Lab 5 under #82; the by-kind and
    two-level queries stay;
  - `summarizingDouble` over price; empty input handled explicitly, the infinite min/max are
    never printed;
  - top-N (N = 5 in the report) by price descending, then name ascending: `reversed()` is applied
    to the price comparator before `thenComparing`, `limit` comes after `sorted`; N < 0 throws
    `IllegalArgumentException`, N = 0 gives an empty list, N > size gives all;
  - `findByName` returns `Optional<Product>`: exact match, first in source order on duplicates,
    never `null`.
- Floating point: `Locale.ROOT`, 2 decimals. Stream sums may differ from loop sums in the last
  bits (`DoubleStream.sum` uses compensated summation), so equivalence tests compare with a
  documented tolerance; golden tests compare the 2-decimal text exactly.
- Loops that stay (`InputProcessor`; side effects such as logging and line numbers) are named and
  justified in the PR description.
- Old loop implementations stay in the test sources as "legacy" references for loop-vs-stream
  equivalence tests. Old tests are migrated, never deleted or weakened.
- CLI (later PR): optional `--queries` adds a "Потокові запити:" section; optional `--find <name>`
  is valid only together with `--queries` (otherwise exit code 2); without them the output is
  unchanged.
- Star task: two-level grouping `ProductKind` -> category -> warehouse value, plus a reproducible
  sequential vs parallel experiment as a standalone source file under `docs/experiments/`, not
  part of the Maven build.
- Version 1.3.0, tag `v1.3.0`, same release and CI-artifact flow as before.
- Branches are `feat/<slug>`, `chore/<slug>` and `docs/<slug>`; the prep branch is `chore/lab4-prep`.

## Lab 5 rules

Variant 10 "Магазин техніки": `Repository<T>`, checked `DataStorageException`, `@CsvColumn`,
reflective CSV exporter and parser. Lab 2, Lab 3 and Lab 4 rules above stay in force.

- Default report, console output, log and exit codes stay byte-identical to `docs/baseline/lab5/`;
  golden tests stay unchanged. Only the `--queries` section changes, and only through issue #82.
- `Repository<T>`: no raw types; `find(Predicate<? super T>)`; `all()` is an unmodifiable snapshot.
- `DataStorageException`: checked, constructors `(message)` and `(message, cause)`. Never swallowed:
  no empty catch, no catch of `Exception` that hides the error; wrap with the cause; log with the
  stack trace at the boundary.
- `@CsvColumn(value)`: `RUNTIME`, `FIELD`; on the five fields of base `Product`. Headers are written
  explicitly: назва, категорія, ціна, гарантія, залишок (do not reuse `RecordField` labels: its STOCK
  label is «запас»). `kind` is derived and not exported.
- Exporter: `getDeclaredFields` along the superclass chain, only annotated fields, sorted by Java
  field name (category, name, price, stock, warrantyMonths), `trySetAccessible`, no assumption that
  fields are public. Takes `Class<T>` so an empty collection still writes the header. Escapes comma,
  quote and line break; explicit UTF-8; `Files.writeString` with `CREATE`, `TRUNCATE_EXISTING`,
  `WRITE`; parent directories created; doubles via `BigDecimal.valueOf(d).toPlainString()`; the line
  separator is fixed and documented.
- Parser: no `split(",")`; a state machine with quoted fields; a wrong field count or a bad number
  gives `DataStorageException` with the cause.
- The export format (comma, header, quotes) differs from the input format (`;`, no header);
  `--input` cannot read it.
- Tests: generic exporter with a test-only non-`Product` class and with `Laptop.class`; round trip on
  at least 5 records (comma, quote and line break in one); empty set; wrong field count; bad number;
  multi-line field; file error with `getCause()`; the round-trip key is name plus category.
- Star task: `Exporter<T>`, `JsonExporter`, cached field list with a timing comparison under
  `docs/experiments/`.
- Version 1.4.0, tag `v1.4.0`, release with the plain `lab01-1.4.0.jar` (not a zip), CI on the same
  four runners.
- Branches: `chore/lab5-prep`, `fix/warehouse-value-by-category`, `feat/repository-storage-error`,
  `feat/csv-annotation-exporter`, `feat/csv-export-cli`, `feat/json-exporter-cache`,
  `chore/release-1.4.0`, `docs/lab5-report`.
- Verification: before deleting, renaming or declaring code unused, show the `git grep` or test that
  proves it.

## Lab 6 rules

Variant 10 "Магазин техніки": a Python data report over the CSV `name,category,price,warranty,stock`:
selection `stock > 0`, stock value by category, set of categories, report with the count and the
largest stock value.

- The Python package lives in `lab06/`. Lab 1-5 Java rules stay in force; Lab 6 PRs do not touch the
  Java tree.
- Python >= 3.11, standard library only at runtime.
- Read with `csv.DictReader`, `encoding="utf-8"` and `newline=""`; never `split(",")`.
- No bare `except`; chain with `raise ... from error`; `except Exception` only at the CLI boundary.
  `DataError` messages are Ukrainian and name the row and the field.
- Modules: loader reads, analysis computes (no files), reporting formats and writes, errors holds the
  exceptions, cli wires and parses arguments. No code runs on import.
- Report: sorted, `:.2f`, written with `\n`.
- Exit codes: 0 success, 2 expected error or argument error, 1 unexpected error. The input file is
  never modified.
- Every public function has a one-line English docstring; comments are rare.
- `python -m pytest`, `ruff check .` and `ruff format --check .` are identical locally and in CI.
  `.venv*`, `build/`, `dist/` and caches are never committed.
- Version 1.5.0, tag `v1.5.0`, release with the wheel.
- Branches: `chore/lab6-prep`, `feat/lab6-loader-errors`, `feat/lab6-analysis`,
  `feat/lab6-reporting-cli`, `ci/lab6-wheel-smoke`, `feat/lab6-streaming`, `chore/release-1.5.0`,
  `docs/lab6-report`.
- Star task numbers are produced by the user's command, never written by the agent.
- Verification: before deleting, renaming or declaring code unused, show the `git grep` or test that
  proves it.

## Lab 7 rules

Variant 10 "Магазин техніки": the Lab 6 report rebuilt with classes `Product`, `Laptop` and
`Peripheral`, a shared `support_cost()`, and a summary of the stock value.

- The package lives in `lab07/`. `lab06/` and the tag `v1.5.0` are the legacy reference and are never
  edited. Lab 1-6 rules stay in force.
- The CSV fields and the default report stay byte-identical to the Lab 6 report
  (`lab07/tests/data/legacy-report.txt`).
- The subtype comes from the category, without changing the CSV: `Ноутбуки` gives `Laptop`, any other
  category gives `Peripheral`.
- `support_cost()` is per unit by warranty years: `Laptop` 2 % of the price per year, `Peripheral`
  0.5 % per year. It appears only with `--support`.
- No new validation rule may reject a CSV that Lab 6 accepted.
- `Product`: validated `@property` setters (a setter writes the inner field, never the property),
  `__str__`, `__repr__`, `__eq__` (same concrete type and full state, `NotImplemented` for foreign
  objects), no `__hash__`.
- Ordering goes through the key function `ranking_key` in `models.py` (typed with the Protocol) that
  analysis uses. Analysis works through a `Protocol` and has no `isinstance` and no subtype names.
  The summary is a `@dataclass(frozen=True)`.
- The loader turns a constructor `ValueError` into `DataError` with the row and the field, with
  `raise ... from`.
- The report is written through a context manager that closes and cleans up on an exception.
- No `--stream`.
- Modules: `models`, `loader`, `analysis`, `reporting`, `errors`, `cli`. No code runs on import.
- Exit codes 0 / 2 / 1 as in Lab 6. The input file is never modified.
- `.venv*`, `build/`, `dist/` and caches are never committed.
- Version 1.6.0, tag `v1.6.0`, release with the wheel.
- Branches: `chore/lab7-prep`, `feat/lab7-models`, `feat/lab7-loader-memory`,
  `feat/lab7-analysis-summary`, `feat/lab7-reporting-cli`, `ci/lab7-wheel-compare`,
  `chore/release-1.6.0`, `docs/lab7-report`.
- Measured numbers (memory) come from the user's command and are never written by the agent.
- Verification: before deleting, renaming or declaring code unused, show the `git grep` or test that
  proves it.

## Comment policy

- Javadoc on public API as the lab requires; keep it concise: one sentence of purpose,
  `@param`/`@return`/`@throws` only when not obvious, no HTML lists that mirror the code.
- Inline comments only for non-obvious reasons (why, not what); never restate the code.
- No `// Arrange` / `// Act` / `// Assert` markers in tests.

## Handoff clarity

- Whenever I wait for the user, end the message with exactly one of:
  - `YOUR ACTION: run <exact command> and paste <what>`
  - `YOUR ACTION: reply push`
  - `NOTHING needed from me, I continue`
- State whether the action is required before push or optional.
- No vague phrases such as "next is your step".
