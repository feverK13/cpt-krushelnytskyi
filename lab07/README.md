# kzp-lab07

Object-oriented version of the Lab 6 data report for the electronics store (variant 10).

The package will read the CSV `name,category,price,warranty,stock`, unchanged from Lab 6,
turn the rows into `Laptop` and `Peripheral` objects with a shared `support_cost()`, and produce
the same report as Lab 6.

Status: the product model is in place. Loader, analysis, report and CLI arrive in the next PRs.

Requires Python 3.11 or newer. There are no runtime dependencies. Run all commands from `lab07/`.

## Model

`kzp_lab07.models` has three classes. `Product` holds the data and the shared behaviour, `Laptop`
and `Peripheral` add only their support rate. The subtype comes from the category: `Ноутбуки` gives
`Laptop`, any other category gives `Peripheral`. The loader that applies this rule arrives in the
next PRs.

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
pip install --no-deps dist/kzp_lab07-1.6.0.dev0-py3-none-any.whl
python -c "import kzp_lab07"
```

On macOS and Ubuntu use `python3 -m venv .venv-wheel` and `source .venv-wheel/bin/activate`.

## Test data

`tests/data/legacy-report.txt` is the report of `kzp-lab06` 1.5.0 for `data/input.csv`.
