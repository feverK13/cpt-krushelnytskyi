"""Command line interface: read, analyse, write."""

import argparse
import sys
from collections.abc import Sequence
from importlib.metadata import version
from pathlib import Path

from kzp_lab07.analysis import (
    select_in_stock,
    summarize,
    support_cost_by_category,
    total_support_cost,
)
from kzp_lab07.errors import DataError
from kzp_lab07.loader import load_products
from kzp_lab07.reporting import (
    render_report,
    render_support_section,
    temporary_path,
    write_report,
)


def main(argv: Sequence[str] | None = None) -> int:
    """Run the command: return 0 on success, 2 on a data error, 1 on an unexpected error."""
    for stream in (sys.stdout, sys.stderr):
        if hasattr(stream, "reconfigure"):
            stream.reconfigure(encoding="utf-8")
    args = _parser().parse_args(argv)
    try:
        # The writer also truncates its temporary file, so that one must not be the input either.
        targets = (args.output, temporary_path(args.output))
        if any(_same_file(args.input, target) for target in targets):
            print("Помилка: вхідний і вихідний файли збігаються", file=sys.stderr)
            return 2
        write_report(_report_text(args.input, args.support), args.output)
        print(f"Звіт записано: {args.output}")
        return 0
    except DataError as error:
        print(f"Помилка: {error}", file=sys.stderr)
        return 2
    except Exception as error:
        print(f"Неочікувана помилка: {type(error).__name__}: {error}", file=sys.stderr)
        return 1


def _report_text(source: Path, support: bool) -> str:
    products = load_products(source)
    summary = summarize(products)
    report = render_report(summary)
    if not support:
        return report
    selected = select_in_stock(products)
    section = render_support_section(
        summary.total_value, support_cost_by_category(selected), total_support_cost(selected)
    )
    return f"{report}\n{section}"


def _parser() -> argparse.ArgumentParser:
    parser = argparse.ArgumentParser(
        prog="kzp-lab07",
        description="Звіт про залишки товарів із CSV-файлу.",
        add_help=False,
    )
    parser.add_argument("input", type=Path, help="вхідний CSV-файл")
    parser.add_argument("output", type=Path, help="файл звіту")
    parser.add_argument(
        "--support",
        action="store_true",
        help="додати вартість складу та вартість підтримки",
    )
    parser.add_argument("-h", "--help", action="help", help="показати довідку та вийти")
    parser.add_argument(
        "--version",
        action="version",
        version=f"%(prog)s {version('kzp-lab07')}",
        help="показати версію та вийти",
    )
    return parser


def _same_file(source: Path, target: Path) -> bool:
    if source.resolve() == target.resolve():
        return True
    # resolve() misses hard links and, on macOS, names that differ only in case.
    return source.exists() and target.exists() and source.samefile(target)
