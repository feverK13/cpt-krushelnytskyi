# kzp-lab06

Python data report for variant 10, "Electronics store".

The package is meant to read a CSV file with the columns `name,category,price,warranty,stock`,
select the products with `stock > 0`, compute the stock value by category and the set of
categories, and write a report with the number of selected products and the largest stock value.

Status: this is the project skeleton. The loader, analysis, report and command line interface
arrive in the next pull requests.

Python 3.11 or newer is required. There are no runtime dependencies. Run all commands in `lab06/`.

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
