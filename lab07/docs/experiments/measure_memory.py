"""Compare the memory and the build time of dictionaries, products and slotted objects.

Run from lab07/ with the package installed (pip install -e ".[dev]"):

    python docs/experiments/measure_memory.py
    python docs/experiments/measure_memory.py --rows 500000 --repeats 5 --output reports/memory.md

All representations are built from the same parsed rows, so the text and number objects are
shared and the retained memory is that of the containers. The numbers depend on the machine
and the Python version.
"""

import argparse
import csv
import itertools
import math
import platform
import sys
import tempfile
import time
import tracemalloc
from collections.abc import Callable
from pathlib import Path

from kzp_lab07.loader import EXPECTED_COLUMNS, load_products, make_product

TEMPLATES = (
    ("Ноутбук", "Ноутбуки", "30000.0", 24, 1),
    ("Ноутбук офісний", "Ноутбуки", "20000.0", 24, 0),
    ("Монітор", "Монітори", "8000.0", 36, 2),
    ("Миша", "Миші", "800.0", 12, 50),
    ("Клавіатура", "Клавіатури", "3000.0", 12, 10),
    ("Пилосос", "Побутова техніка", "12000.0", 24, 3),
    ("Чайник", "Побутова техніка", "1500.5", 12, 8),
    ("Тостер", "Побутова техніка", "1700.3", 12, 0),
    ("Чохол", "Аксесуари", "0.1", 0, 100),
    ("Кабель", "Аксесуари", "149.9", 6, 25),
)

Row = tuple[str, str, float, int, int]


class SlotProduct:
    """The five fields in slots, without validation; used only by this experiment."""

    __slots__ = EXPECTED_COLUMNS

    def __init__(self, name: str, category: str, price: float, warranty: int, stock: int) -> None:
        self.name = name
        self.category = category
        self.price = price
        self.warranty = warranty
        self.stock = stock


def write_rows(path: Path, rows: int) -> None:
    """Write the CSV row by row, never holding the whole file in memory."""
    templates = itertools.islice(itertools.cycle(TEMPLATES), rows)
    with path.open("w", encoding="utf-8", newline="") as file:
        writer = csv.writer(file, lineterminator="\n")
        writer.writerow(EXPECTED_COLUMNS)
        for number, (name, category, price, warranty, stock) in enumerate(templates, 1):
            writer.writerow((f"{name} {number}", category, price, warranty, stock))


def parsed_rows(path: Path) -> list[Row]:
    """Read the CSV into plain tuples with the loader's conversions."""
    return [
        (item.name, item.category, item.price, item.warranty, item.stock)
        for item in load_products(path)
    ]


def as_dicts(rows: list[Row]) -> list:
    """Build one dictionary per row."""
    return [dict(zip(EXPECTED_COLUMNS, row, strict=True)) for row in rows]


def as_products(rows: list[Row]) -> list:
    """Build one validated model object per row."""
    return [make_product(*row) for row in rows]


def as_slots(rows: list[Row]) -> list:
    """Build one slotted object per row."""
    return [SlotProduct(*row) for row in rows]


def dict_total(items: list) -> float:
    """Return the total stock value of dictionaries."""
    return math.fsum(item["price"] * item["stock"] for item in items)


def object_total(items: list) -> float:
    """Return the total stock value of objects."""
    return math.fsum(item.price * item.stock for item in items)


REPRESENTATIONS = (
    ("dict", as_dicts, dict_total),
    ("Product", as_products, object_total),
    ("SlotProduct", as_slots, object_total),
)


def measure(
    build: Callable[[list[Row]], list],
    total: Callable[[list], float],
    rows: list[Row],
    repeats: int,
) -> tuple[float, int, int, float]:
    """Return the total value, the retained and peak bytes and the best time in ms."""
    tracemalloc.start()
    items = build(rows)
    retained, peak = tracemalloc.get_traced_memory()
    tracemalloc.stop()
    value = total(items)
    del items
    # Timed separately: tracing slows the code down.
    times = []
    for _ in range(repeats):
        started = time.perf_counter()
        build(rows)
        times.append(time.perf_counter() - started)
    return value, retained, peak, min(times) * 1000


def positive(text: str) -> int:
    """Parse a whole number above zero."""
    number = int(text)
    if number <= 0:
        raise argparse.ArgumentTypeError("must be above zero")
    return number


def main() -> int:
    """Measure every representation and print the table; return 1 if their totals differ."""
    parser = argparse.ArgumentParser(description=__doc__.partition("\n")[0])
    parser.add_argument("--rows", type=positive, default=200_000, help="data rows in the CSV")
    parser.add_argument("--repeats", type=positive, default=3, help="timed builds per variant")
    parser.add_argument("--output", type=Path, help="also write the table to this Markdown file")
    args = parser.parse_args()

    with tempfile.TemporaryDirectory() as directory:
        path = Path(directory) / "data.csv"
        write_rows(path, args.rows)
        rows = parsed_rows(path)

    results = {
        label: measure(build, total, rows, args.repeats) for label, build, total in REPRESENTATIONS
    }
    if len({value for value, *_ in results.values()}) != 1:
        print("The total stock values differ", file=sys.stderr)
        return 1

    lines = [
        "| Representation | Rows | Retained, KiB | Bytes per record | Peak, KiB | Best time, ms |",
        "|---|---|---|---|---|---|",
    ]
    for label, (_, retained, peak, best) in results.items():
        lines.append(
            f"| {label} | {args.rows} | {retained / 1024:.1f} | {retained / args.rows:.1f}"
            f" | {peak / 1024:.1f} | {best:.1f} |"
        )
    base = results["dict"][1]
    ratios = ", ".join(
        f"{label} {result[1] / base:.2f}" for label, result in results.items() if label != "dict"
    )
    lines += [
        "",
        f"Retained memory relative to dict: {ratios}",
        f"Python {platform.python_version()}, {platform.platform()}",
    ]
    table = "\n".join(lines) + "\n"
    print(table, end="")
    if args.output is not None:
        args.output.parent.mkdir(parents=True, exist_ok=True)
        args.output.write_text(table, encoding="utf-8", newline="\n")
    return 0


if __name__ == "__main__":
    sys.exit(main())
