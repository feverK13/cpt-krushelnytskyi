# kzp-lab07

Object-oriented version of the Lab 6 data report for the electronics store (variant 10).

The package will read the CSV `name,category,price,warranty,stock`, unchanged from Lab 6,
turn the rows into `Laptop` and `Peripheral` objects with a shared `support_cost()`, and produce
the same report as Lab 6.

Status: project skeleton only. Models, loader, analysis, report and CLI arrive in the next PRs.

Requires Python 3.11 or newer. There are no runtime dependencies. Run all commands from `lab07/`.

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
