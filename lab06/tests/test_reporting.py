"""Tests of the report text and file."""

from pathlib import Path

import pytest

from kzp_lab06.analysis import summarize
from kzp_lab06.errors import DataError
from kzp_lab06.loader import load_records
from kzp_lab06.reporting import render_report, write_report

SAMPLE = Path(__file__).parents[1] / "data" / "input.csv"

SAMPLE_REPORT = """\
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
"""

EMPTY_REPORT = """\
Звіт про залишки товарів
Кількість товарів у наявності: 0
Категорій: 0
Вартість запасу за категоріями:
  немає даних
Найбільша вартість запасу, окремий товар: немає даних
Найбільша вартість запасу, категорія: немає даних
"""


@pytest.fixture
def summary():
    """Summary of the sample file."""
    return summarize(load_records(SAMPLE))


def test_sample_report_is_the_golden_text(summary):
    """The sample file renders to the expected report."""
    assert render_report(summary) == SAMPLE_REPORT


def test_header_only_file_renders_the_empty_report(tmp_path):
    """Without records every block says there is no data."""
    path = tmp_path / "empty.csv"
    path.write_bytes(b"name,category,price,warranty,stock\n")

    assert render_report(summarize(load_records(path))) == EMPTY_REPORT


def test_report_ends_with_one_line_feed(summary):
    """Line ends are LF and there is one final line break."""
    text = render_report(summary)

    assert text.endswith("\n")
    assert not text.endswith("\n\n")
    assert "\r" not in text


def test_numbers_have_two_decimals():
    """A value with one decimal is padded."""
    record = {"name": "N", "category": "C", "price": 1500.5, "warranty": 1, "stock": 1}

    text = render_report(summarize([record]))

    assert "  C: 1500.50\n" in text
    assert text.count("1500.50") == 3


def test_written_bytes_are_utf8_with_lf(tmp_path, summary):
    """The file has no BOM and no carriage returns."""
    path = tmp_path / "report.txt"

    write_report(summary, path)

    assert path.read_bytes() == render_report(summary).encode("utf-8")
    assert b"\r" not in path.read_bytes()


def test_missing_parent_directories_are_created(tmp_path, summary):
    """The report can go into a new directory."""
    path = tmp_path / "new" / "deeper" / "report.txt"

    write_report(summary, path)

    assert path.read_text(encoding="utf-8") == SAMPLE_REPORT


def test_existing_file_is_overwritten(tmp_path, summary):
    """Old content does not stay."""
    path = tmp_path / "report.txt"
    path.write_text("old " * 1000, encoding="utf-8")

    write_report(summary, path)

    assert path.read_text(encoding="utf-8") == SAMPLE_REPORT


def test_directory_as_output_is_rejected(tmp_path, summary):
    """A write error is wrapped with its cause."""
    with pytest.raises(DataError) as caught:
        write_report(summary, tmp_path)

    assert str(caught.value) == f"Не вдалося записати файл: {tmp_path}"
    assert isinstance(caught.value.__cause__, OSError)
