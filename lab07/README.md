# kzp-lab07

Object-oriented version of the Lab 6 data report for the electronics store (variant 10).

The package reads the CSV `name,category,price,warranty,stock`, unchanged from Lab 6, turns the
rows into `Laptop` and `Peripheral` objects with a shared `support_cost()`, and produces the same
report as Lab 6.

Status: all features are in place and the release is 1.6.0. The lab report comes next. Changes are
listed in [CHANGELOG.md](CHANGELOG.md).

Requires Python 3.11 or newer. There are no runtime dependencies. Run all commands from `lab07/`.

## Usage

Install the package first (see Setup), then:

```bash
kzp-lab07 data/input.csv reports/report.txt
kzp-lab07 data/input.csv reports/report.txt --support
python -m kzp_lab07 data/input.csv reports/report.txt
```

`-h` shows the help and `--version` the version. Help texts and program messages are Ukrainian.

The default report for `data/input.csv`:

```text
Звіт про залишки товарів
Кількість товарів у наявності: 8
Категорій: 6
Вартість запасу за категоріями:
  Аксесуари: 0.00
  Клавіатури: 30000.00
  Миші: 40000.00
  Монітори: 8000.00
  Ноутбуки: 30000.00
  Побутова техніка: 54804.00
Найбільша вартість запасу, окремий товар: Миша M, бездротова (Миші), 40000.00
Найбільша вартість запасу, категорія: Побутова техніка, 54804.00
```

With `--support` a blank line and this section follow the default report:

```text
Загальна вартість складу: 162804.00
Вартість підтримки за категоріями:
  Аксесуари: 0.00
  Клавіатури: 150.00
  Миші: 200.00
  Монітори: 120.00
  Ноутбуки: 1200.00
  Побутова техніка: 454.02
Загальна вартість підтримки: 2124.02
```

| Exit code | Meaning |
|---|---|
| 0 | the report is written |
| 2 | argument error, bad or unreadable input, unwritable output, input and output are the same file |
| 1 | unexpected error |

The report is written only after a successful analysis, through a temporary file
(`<output>.tmp` next to the target) that replaces the target at the end. A failed run leaves an
existing report untouched, and the input file is never modified: an input that is the output or its
temporary file is rejected. `ReportWriter` in `kzp_lab07.reporting` is the context manager that does
this.

Known limit: with `--support` a product with a huge `warranty` can make `support_cost()` raise
`OverflowError`, which is reported as an unexpected error with exit code 1.

## Model

`kzp_lab07.models` has three classes. `Product` holds the data and the shared behaviour, `Laptop`
and `Peripheral` add only their support rate. The subtype comes from the category: `Ноутбуки` gives
`Laptop`, any other category gives `Peripheral`. The comparison is case-sensitive.

| Field | Rule |
|---|---|
| `name`, `category` | non-blank text |
| `price` | finite number, not negative, stored as `float` |
| `warranty` | whole months, not negative |
| `stock` | whole number, not negative |

Every field is a property whose setter validates before it assigns, so a rejected value raises
`ValueError` and leaves the old one. `stock_value` is the read-only `price * stock`.

`support_cost()` is the cost for one unit over the whole warranty:

- `Laptop`: `price * 0.02 * (warranty / 12)`
- `Peripheral`: `price * 0.005 * (warranty / 12)`

`Product.support_cost()` raises `NotImplementedError`.

Two objects are equal when they have the same concrete type and the same five fields. The objects
are mutable, so they are not hashable.

`StockItem` is a `typing.Protocol` with the read-only members that analysis needs, so a class does
not have to inherit from `Product`. `ranking_key` orders items by stock value, largest first, then
by name and category.

## Input and loader

`load_products(path)` in `kzp_lab07.loader` reads a UTF-8 CSV and returns a list of `Laptop` and
`Peripheral` objects. The first line is a header with exactly the columns
`name,category,price,warranty,stock`; they are matched by name, so their order is free. A missing,
extra or repeated column is an error. Spaces around values are stripped, blank lines are skipped and
the file is never modified. `make_product` builds one object and applies the category rule.

Every problem raises `DataError` (a `ValueError`) with a Ukrainian message, and the first bad row
stops the load. A row error starts with the line number; for a record that spans several lines it is
the last one. The cause is chained where there is one.

- A value rejected by the model: `Рядок 3: поле price має бути числом`
- Broken CSV syntax: `Рядок 2: помилка розбору CSV`

A row with several problems reports missing values first, then the first invalid value in field
order. Lab 6 reported them strictly in field order.

A row is rejected when `price * stock` is not finite. Known limit: a huge `warranty` is accepted, as
in Lab 6, and `support_cost()` of such an object can raise `OverflowError`.

## Analysis

`kzp_lab07.analysis` works only through the `StockItem` protocol and `ranking_key`: it checks no
types, knows no subtype names, opens no files and prints nothing.

| Function | Result |
|---|---|
| `select_in_stock(items, min_stock=0)` | items with `stock > min_stock`, in input order |
| `categories_of(items)` | set of categories |
| `stock_value_by_category(items)` | total `price * stock` per category, keys sorted |
| `most_valuable(items)` | first item by `ranking_key`, or `None` |
| `support_cost_by_category(items)` | total `support_cost() * stock` per category, keys sorted |
| `total_support_cost(items)` | total `support_cost() * stock` |
| `summarize(items)` | frozen `StockSummary` of the items with `stock > 0` |

Only `summarize` selects by itself; the other functions use the items they are given.

"Largest stock value" has two readings, and the summary holds both: the single most valuable line
(ties by name, then category) and the category with the largest total (ties: the alphabetically
first). On `data/input.csv` they differ. An empty selection gives a count of 0, no categories,
`None` names and 0.0 values.

Support cost is not part of `StockSummary`, so the default report stays as in Lab 6. Equal summaries
compare equal, but `hash(summary)` is not supported because the totals are a read-only mapping.

## Memory experiment

`docs/experiments/measure_memory.py` compares the retained memory and the build time of
dictionaries, `Product` objects and a script-local class with `__slots__`. It is not part of the
tests or CI.

```bash
python docs/experiments/measure_memory.py --rows 200000 --repeats 3
```

## Setup

Git Bash on Windows:

```bash
py -3.12 -m venv .venv
source .venv/Scripts/activate
python -m pip install -e ".[dev]"
```

macOS and Ubuntu:

```bash
python3 -m venv .venv
source .venv/bin/activate
python -m pip install -e ".[dev]"
```

## Checks

```bash
python -m pytest
ruff check .
ruff format --check .
```

## Build

```bash
python -m build
```

Check the wheel in a clean virtual environment. In Git Bash on Windows:

```bash
py -3.12 -m venv .venv-wheel
source .venv-wheel/Scripts/activate
pip install --no-deps dist/kzp_lab07-1.6.0-py3-none-any.whl
python -c "import kzp_lab07"
```

On macOS and Ubuntu use `python3 -m venv .venv-wheel` and `source .venv-wheel/bin/activate`.

## CI and checks

`.github/workflows/python-lab07.yml` runs on Ubuntu, Windows and macOS with Python 3.12, and on
Ubuntu with Python 3.11. The steps of each job:

| Step | What it proves |
|------|----------------|
| Install the package with dev tools | the package installs from the sources |
| Test | the pytest suite passes |
| Lint, Check formatting | `ruff check` and `ruff format --check` are clean |
| Build the wheel and sdist | the distributions build |
| Wheel smoke test | the wheel works in a clean environment |
| Compare with the Lab 6 reports | the wheel behaves as the Lab 6 package does |

Smoke scenarios (`scripts/wheel_smoke.sh`):

| Scenario | Exit code |
|----------|-----------|
| `ok` | 0 |
| `support` | 0 |
| `empty-selection` | 0 |
| `invalid` | 2 |
| `missing` | 2 |
| `same-file` | 2 |
| `version` | 0 |

The smoke test also checks that the default report equals the golden file, that the `--support`
report starts with it and has both support totals, that an invalid input creates no report and that
the input files do not change.

The comparison (`scripts/compare_with_lab06.sh`) installs `../lab06` and the lab07 wheel into two
clean environments and runs both commands with the same arguments: `ok`, `empty-selection`,
`invalid`, `missing`, `same-file` and `generated` (a CSV of 5000 rows). The exit codes and stderr
must be equal, successful runs must give byte-identical reports, and failing runs no report.
`reports/compare/summary.txt` has one line per scenario:

```text
<name>: old <code>, new <code>, report <identical|absent|DIFFERENT>, stderr <identical|DIFFERENT>
```

Artifacts of each job (`<job>` is `<os>-py<version>-build-<run>`):

- `kzp-lab07-wheel-<job>`: the wheel;
- `kzp-lab07-report-<job>`: `reports/ci/`, the smoke evidence;
- `kzp-lab07-compare-<job>`: `reports/compare/`, the comparison evidence.

To run both scripts locally in Git Bash, from `lab07/` with the virtual environment active
(`py -3.12` on Windows):

```bash
python -m build
bash scripts/wheel_smoke.sh
bash scripts/compare_with_lab06.sh
```

## Release

Version 1.6.0, tag `v1.6.0`. The wheel `kzp_lab07-1.6.0-py3-none-any.whl` is attached to the GitHub
Release. Install the downloaded file in a clean virtual environment. In Git Bash on Windows:

```bash
py -3.12 -m venv .venv-release
source .venv-release/Scripts/activate
pip install --no-deps kzp_lab07-1.6.0-py3-none-any.whl
kzp-lab07 --version
```

On macOS and Ubuntu use `python3 -m venv .venv-release` and `source .venv-release/bin/activate`.
The last command prints `kzp-lab07 1.6.0`.

## Test data

`tests/data/legacy-report.txt` is the report of `kzp-lab06` 1.5.0 for `data/input.csv`.
