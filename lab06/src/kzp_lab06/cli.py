"""Command line interface: read, analyse, write."""

import argparse
import sys
from collections.abc import Sequence
from importlib.metadata import version
from pathlib import Path

from kzp_lab06.analysis import summarize, summarize_stream
from kzp_lab06.errors import DataError
from kzp_lab06.loader import iter_records, load_records
from kzp_lab06.reporting import write_report


def main(argv: Sequence[str] | None = None) -> int:
    """Run the command: return 0 on success, 2 on a data error, 1 on an unexpected error."""
    for stream in (sys.stdout, sys.stderr):
        if hasattr(stream, "reconfigure"):
            stream.reconfigure(encoding="utf-8")
    args = _parser().parse_args(argv)
    try:
        if _same_file(args.input, args.output):
            print("Помилка: вхідний і вихідний файли збігаються", file=sys.stderr)
            return 2
        if args.stream:
            summary = summarize_stream(iter_records(args.input))
        else:
            summary = summarize(load_records(args.input))
        write_report(summary, args.output)
        print(f"Звіт записано: {args.output}")
        return 0
    except DataError as error:
        print(f"Помилка: {error}", file=sys.stderr)
        return 2
    except Exception as error:
        print(f"Неочікувана помилка: {type(error).__name__}: {error}", file=sys.stderr)
        return 1


def _parser() -> argparse.ArgumentParser:
    parser = argparse.ArgumentParser(
        prog="kzp-lab06",
        description="Звіт про залишки товарів із CSV-файлу.",
        add_help=False,
    )
    parser.add_argument("input", type=Path, help="вхідний CSV-файл")
    parser.add_argument("output", type=Path, help="файл звіту")
    parser.add_argument(
        "--stream",
        action="store_true",
        help="обробляти файл потоково, без завантаження всіх записів у пам'ять",
    )
    parser.add_argument("-h", "--help", action="help", help="показати довідку та вийти")
    parser.add_argument(
        "--version",
        action="version",
        version=f"%(prog)s {version('kzp-lab06')}",
        help="показати версію та вийти",
    )
    return parser


def _same_file(source: Path, target: Path) -> bool:
    if source.resolve() == target.resolve():
        return True
    # resolve() misses hard links and, on macOS, names that differ only in case.
    return source.exists() and target.exists() and source.samefile(target)
