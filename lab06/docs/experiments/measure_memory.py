"""Compare the peak memory and the time of the basic and the streaming analysis.

Run from lab06/ with the package installed (pip install -e ".[dev]"):

    python docs/experiments/measure_memory.py
    python docs/experiments/measure_memory.py --rows 500000 --repeats 5 --output reports/memory.md

The numbers depend on the machine and the Python version.
"""

import argparse
import csv
import itertools
import platform
import sys
import tempfile
import time
import tracemalloc
from collections.abc import Callable
from pathlib import Path

from kzp_lab06.analysis import Summary, summarize, summarize_stream
from kzp_lab06.loader import EXPECTED_COLUMNS, iter_records, load_records
from kzp_lab06.reporting import render_report

TEMPLATES = (
    ("Laptop", "Laptops", "30000.0", 24, 1),
    ("Office laptop", "Laptops", "20000.0", 24, 0),
    ("Monitor", "Monitors", "8000.0", 36, 2),
    ("Mouse", "Mice", "800.0", 12, 50),
    ("Keyboard", "Keyboards", "3000.0", 12, 10),
    ("Vacuum cleaner", "Appliances", "12000.0", 24, 3),
    ("Kettle", "Appliances", "1500.5", 12, 8),
    ("Toaster", "Appliances", "1700.3", 12, 0),
    ("Case", "Accessories", "0.1", 0, 100),
    ("Cable", "Accessories", "149.9", 6, 25),
)


def write_rows(path: Path, rows: int) -> None:
    """Write the CSV row by row, never holding the whole file in memory."""
    templates = itertools.islice(itertools.cycle(TEMPLATES), rows)
    with path.open("w", encoding="utf-8", newline="") as file:
        writer = csv.writer(file, lineterminator="\n")
        writer.writerow(EXPECTED_COLUMNS)
        for number, (name, category, price, warranty, stock) in enumerate(templates, 1):
            writer.writerow((f"{name} {number}", category, price, warranty, stock))


def basic(path: Path) -> Summary:
    """Load all records, then summarize them."""
    return summarize(load_records(path))


def stream(path: Path) -> Summary:
    """Summarize the records while reading them."""
    return summarize_stream(iter_records(path))


def measure(
    scenario: Callable[[Path], Summary], path: Path, repeats: int
) -> tuple[Summary, float, float]:
    """Return the summary, the peak memory in KiB and the best time in ms."""
    tracemalloc.start()
    summary = scenario(path)
    peak = tracemalloc.get_traced_memory()[1]
    tracemalloc.stop()
    # Timed separately: tracing slows the code down.
    times = []
    for _ in range(repeats):
        started = time.perf_counter()
        scenario(path)
        times.append(time.perf_counter() - started)
    return summary, peak / 1024, min(times) * 1000


def positive(text: str) -> int:
    """Parse a whole number above zero."""
    number = int(text)
    if number <= 0:
        raise argparse.ArgumentTypeError("must be above zero")
    return number


def main() -> int:
    """Run both scenarios and print the table; return 1 if their results differ."""
    parser = argparse.ArgumentParser(description=__doc__.partition("\n")[0])
    parser.add_argument("--rows", type=positive, default=200_000, help="data rows in the CSV")
    parser.add_argument("--repeats", type=positive, default=3, help="timed runs per scenario")
    parser.add_argument("--output", type=Path, help="also write the table to this Markdown file")
    args = parser.parse_args()

    with tempfile.TemporaryDirectory() as directory:
        path = Path(directory) / "data.csv"
        write_rows(path, args.rows)
        basic_summary, basic_peak, basic_time = measure(basic, path, args.repeats)
        stream_summary, stream_peak, stream_time = measure(stream, path, args.repeats)

    same_report = render_report(basic_summary) == render_report(stream_summary)
    if basic_summary != stream_summary or not same_report:
        print("The basic and the streaming results differ", file=sys.stderr)
        return 1

    lines = [
        "| Scenario | Rows | Peak memory, KiB | Best time, ms |",
        "|---|---|---|---|",
        f"| basic | {args.rows} | {basic_peak:.1f} | {basic_time:.1f} |",
        f"| stream | {args.rows} | {stream_peak:.1f} | {stream_time:.1f} |",
        "",
        f"Python {platform.python_version()}, {platform.platform()}",
        f"Peak memory ratio, basic / stream: {basic_peak / stream_peak:.1f}",
    ]
    table = "\n".join(lines) + "\n"
    print(table, end="")
    if args.output is not None:
        args.output.parent.mkdir(parents=True, exist_ok=True)
        args.output.write_text(table, encoding="utf-8", newline="\n")
    return 0


if __name__ == "__main__":
    sys.exit(main())
