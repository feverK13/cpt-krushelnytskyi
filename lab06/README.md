# kzp-lab06

Python data report for variant 10, "Electronics store".

The package is meant to read a CSV file with the columns `name,category,price,warranty,stock`,
select the products with `stock > 0`, compute the stock value by category and the set of
categories, and write a report with the number of selected products and the largest stock value.

Status: the CSV loader (`kzp_lab06.loader.load_records`), its `DataError` exception and the
analysis (`kzp_lab06.analysis`) exist. Report and command line interface come next.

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
python -m pip install --no-deps dist/kzp_lab06-1.5.0.dev0-py3-none-any.whl
python -c "import kzp_lab06"
deactivate
```
