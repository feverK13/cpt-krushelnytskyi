# kzp-lab06

Python data report for variant 10, "Electronics store".

The package reads a CSV file with the columns `name,category,price,warranty,stock`,
selects the products with `stock > 0`, computes the stock value by category and the set of
categories, and writes a report with the number of selected products and the largest stock value.

Status: the loader, the analysis, the report, the command line interface, the streaming mode with
its experiment script and the CI checks with their report evidence exist. The release is 1.5.0; the
changes are listed in [CHANGELOG.md](CHANGELOG.md).

Python 3.11 or newer is required. There are no runtime dependencies. Run all commands in `lab06/`.

## CSV format

The first line is a header with the columns `name,category,price,warranty,stock`. Columns are
matched by name. Spaces around values are removed before the checks.

| Column | Type | Rule |
|---|---|---|
| `name` | text | not blank |
| `category` | text | not blank |
| `price` | number, decimals allowed | finite, `>= 0` |
| `warranty` | whole number | `>= 0` |
| `stock` | whole number | `>= 0` |

- The file is UTF-8; lines end with LF or CRLF.
- A field with a comma, a quote or a line break is quoted; a quote inside it is doubled.
- Blank lines are skipped.
- An empty file (no header) is an error. A file with the header only gives an empty list.
- Loading stops at the first invalid row. The input file is not modified.

Example, `data/input.csv`:

```csv
name,category,price,warranty,stock
Ноутбук A,Ноутбуки,30000.0,24,1
Ноутбук B,Ноутбуки,20000.0,24,0
Монітор X,Монітори,8000.0,36,1
"Миша M, бездротова",Миші,800.0,12,50
Клавіатура K,Клавіатури,3000.0,12,10
Пилосос V,Побутова техніка,12000.0,24,3
Чайник T,Побутова техніка,1500.5,12,8
Чайник T,Побутова техніка,1700.0,12,4
Чохол,Аксесуари,0.0,0,100
```

## Errors

Every error is a `DataError`, a subclass of `ValueError`. Messages are Ukrainian. `N` is the line
number in the file (the header is line 1); a record with a quoted line break reports its last line.

| Situation | Message | Exception |
|---|---|---|
| No header | `Файл порожній: немає заголовка CSV` | `DataError` |
| Missing, unexpected or repeated columns (only the parts that apply) | `Некоректний заголовок CSV. Відсутні стовпці: a, b. Зайві стовпці: c. Повторювані стовпці: d.` | `DataError` |
| A value is absent or a number field is empty | `Рядок N: відсутнє значення поля stock` | `DataError` |
| More values than columns | `Рядок N: зайві значення після поля stock` | `DataError` |
| Blank text field | `Рядок N: поле name не може бути порожнім` | `DataError` |
| `price` is not a number | `Рядок N: поле price має бути числом` | `DataError` from `ValueError` |
| `warranty` or `stock` is not whole | `Рядок N: поле stock має бути цілим числом` | `DataError` from `ValueError` |
| `price` is `nan` or `inf` | `Рядок N: поле price має бути скінченним числом` | `DataError` |
| Negative number | `Рядок N: поле stock не може бути від'ємним` | `DataError` |
| `price * stock` is not a finite number or cannot be computed, also when the row is not selected | `Рядок N: вартість запасу (price * stock) виходить за межі допустимих значень` | `DataError`, from `OverflowError` when raised |
| Malformed CSV | `Рядок N: помилка розбору CSV` | `DataError` from `csv.Error` |
| The file cannot be read | `Не вдалося прочитати файл: <path>` | `DataError` from `OSError` |
| The file is not UTF-8 | `Файл не є коректним UTF-8: <path>` | `DataError` from `UnicodeDecodeError` |

## Analysis

`kzp_lab06.analysis` works on the records returned by `load_records` and does not change them.

- Selection: `select_records` keeps the records with `stock > 0`.
- Stock value by category: `stock_value_by_category` adds up `price * stock` per category.
- Summary: `summarize` takes all loaded records, selects those in stock and returns their number,
  their categories, the totals by category and the largest stock value.

"The largest stock value" is given in two readings, which can differ:

- the single record with the greatest `price * stock`; ties go to the smaller name, then to the
  smaller category;
- the category with the greatest total; ties go to the first category in sorted order.

Sorted order is that of Python `sorted`, by code point: `Є`, `І`, `Ї` come before `А`.

An empty selection is not an error: the count is 0, the categories and totals are empty, both
largest entries are `None` with the value `0.0`.

The filters of `select_records`:

```python
select_records(records, min_stock=0, *predicates, **equals)
```

A record is kept if `stock > min_stock`, every predicate is true and every `field=value` matches.
A keyword that is not a column name raises `ValueError`. Predicates come after `min_stock`, so it
is passed by position when predicates are given:

```python
from pathlib import Path

from kzp_lab06.analysis import select_records
from kzp_lab06.loader import load_records

records = load_records(Path("data/input.csv"))
select_records(records, 0, lambda record: record["price"] > 1000, category="Побутова техніка")
```

## Report

`write_report` writes UTF-8 text with LF line ends and a final line break, creates missing parent
directories and overwrites an existing file. Numbers have two decimals. Categories are in sorted
order. For `data/input.csv`:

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

When nothing is in stock, the counts are `0`, the category block has the single line
`  немає даних`, and both "Найбільша вартість запасу" lines end with `немає даних`.

## Command line

After the setup below, run:

```text
kzp-lab06 [--stream] [-h] [--version] input output
```

`python -m kzp_lab06 input output` does the same.

- `input`: the CSV file to read. It is never modified.
- `output`: the report file. It must not be the input file.
- `--stream`: process the file row by row, see "Streaming mode".
- `--version`: print `kzp-lab06` and the installed version.

| Exit code | Situation |
|---|---|
| 0 | The report was written; also `--help` and `--version` |
| 2 | Invalid or unreadable input, unwritable output, input and output are the same file, wrong arguments |
| 1 | Unexpected error: `Неочікувана помилка: <type>: <message>` |

Messages about errors go to stderr. No report is written when the input is invalid.

Success (Windows prints the path with `\`):

```console
$ kzp-lab06 data/input.csv reports/report.txt
Звіт записано: reports/report.txt
```

Errors:

```console
$ kzp-lab06 data/input.csv data/input.csv
Помилка: вхідний і вихідний файли збігаються
$ kzp-lab06 missing.csv reports/report.txt
Помилка: Не вдалося прочитати файл: missing.csv
```

## Streaming mode

```bash
kzp-lab06 --stream data/input.csv reports/report.txt
```

Without the flag all rows are loaded into a list and then summarized. With `--stream`,
`iter_records` yields the validated rows one by one and `summarize_stream` reads them in one pass,
keeping a count, one running total per category and the single best record. Memory grows with the
number of categories, not with the number of rows.

The report is the same byte for byte, and so are the checks, the data error messages and the exit
codes. The category totals are kept as exact fractions and rounded once at the end, which gives the
same numbers as `math.fsum` in the basic mode. The one difference: if a category total exceeds the
float range, both modes exit with 1, but the text after `OverflowError:` differs.

The mode helps with files that are large compared with the available memory. It is meant to save
memory, not time.

## Experiment

`docs/experiments/measure_memory.py` writes a temporary CSV, runs both modes on it, checks that the
results are equal and prints a Markdown table with the peak memory (`tracemalloc`) and the best time
of several runs. It needs the development environment from "Setup":

```bash
source .venv/Scripts/activate   # Windows Git Bash; Linux and macOS: source .venv/bin/activate
python docs/experiments/measure_memory.py
python docs/experiments/measure_memory.py --rows 500000 --repeats 5 --output reports/memory.md
```

The defaults are `--rows 200000` and `--repeats 3`. `--output` also writes the table to a file. The
last line is the ratio of the peaks, `basic / stream`. The numbers depend on the machine and the
Python version, so none are given here.

## Setup

Windows (Git Bash):

```bash
py -3.12 -m venv .venv
source .venv/Scripts/activate
python -m pip install -e ".[dev]"
```

Inside the activated environment, `python` is the interpreter that the `py` launcher selected.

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

The wheel and the source archive are written to `dist/`.

## Check the wheel in a clean environment

```bash
deactivate
py -3.12 -m venv .venv-wheel        # macOS and Ubuntu: python -m venv .venv-wheel
source .venv-wheel/Scripts/activate   # macOS and Ubuntu: source .venv-wheel/bin/activate
python -m pip install --no-deps dist/kzp_lab06-1.5.0-py3-none-any.whl
python -c "import kzp_lab06"
deactivate
```

## CI and the wheel check

The workflow `.github/workflows/python.yml` runs on pushes to `main`, on `v*` tags and on pull
requests: Ubuntu, Windows and macOS with Python 3.12, and Ubuntu with Python 3.11. Each job
installs the package with the dev tools, runs pytest and both ruff checks, builds the wheel, runs
the wheel smoke test and uploads the report evidence and the wheel.

`scripts/wheel_smoke.sh` installs the wheel from `dist/` (exactly one must be there) without
dependencies into a new `.venv-wheel` and calls the installed `kzp-lab06`. It deletes and recreates
`.venv-wheel` and `reports/ci`. To run it locally, activate the development environment so that
`python` exists, then build first:

```bash
source .venv/Scripts/activate   # Windows Git Bash; Linux and macOS: source .venv/bin/activate
python -m build
bash scripts/wheel_smoke.sh
```

| Scenario | Input and arguments | Expected exit code |
|---|---|---|
| `ok` | `data/input.csv` | 0 |
| `empty-selection` | `data/all-out-of-stock.csv`: nothing is in stock | 0 |
| `invalid` | `data/invalid.csv`: a bad price on line 3; no report may be written | 2 |
| `missing` | `data/does-not-exist.csv` | 2 |
| `same-file` | `data/input.csv` as input and output | 2 |
| `version` | `--version` | 0 |

The script also compares the report of `ok` with `tests/data/golden-report.txt` byte for byte,
checks the message about line 3 and checks that the input files did not change. It prints
`SMOKE OK` and exits with 0, or names the failed checks and exits with 1.

The artifact `kzp-lab06-report-<os>-py<version>-build-<run>` holds `reports/ci/`: `report.txt`,
`report-empty.txt`, `exit-codes.txt` and the `.out` and `.err` file of each scenario. It is uploaded
also when a step fails.

## Release

Version 1.5.0, tag `v1.5.0`. The wheel `kzp_lab06-1.5.0-py3-none-any.whl` is attached to the GitHub
Release; the changes are in [CHANGELOG.md](CHANGELOG.md). Download the wheel into the current
directory and install it into a new virtual environment without dependencies:

```bash
py -3.12 -m venv .venv-release        # macOS and Ubuntu: python3 -m venv .venv-release
source .venv-release/Scripts/activate   # macOS and Ubuntu: source .venv-release/bin/activate
python -m pip install --no-deps kzp_lab06-1.5.0-py3-none-any.whl
kzp-lab06 --version
deactivate
```

The version command prints `kzp-lab06 1.5.0`.
