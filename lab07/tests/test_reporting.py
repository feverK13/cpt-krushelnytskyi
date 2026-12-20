"""Tests of the report text, the support section and the report writer."""

from pathlib import Path

import pytest

from kzp_lab07.analysis import (
    select_in_stock,
    summarize,
    support_cost_by_category,
    total_support_cost,
)
from kzp_lab07.errors import DataError
from kzp_lab07.loader import load_products
from kzp_lab07.models import Peripheral
from kzp_lab07.reporting import (
    ReportWriter,
    render_report,
    render_support_section,
    temporary_path,
    write_report,
)

SAMPLE = Path(__file__).parents[1] / "data" / "input.csv"
LEGACY = Path(__file__).parent / "data" / "legacy-report.txt"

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

SAMPLE_SUPPORT = """\
Загальна вартість складу: 162804.00
Вартість підтримки за категоріями:
  Аксесуари: 0.00
  Клавіатури: 150.00
  Миші: 200.00
  Монітори: 120.00
  Ноутбуки: 1200.00
  Побутова техніка: 454.02
Загальна вартість підтримки: 2124.02
"""

EMPTY_SUPPORT = """\
Загальна вартість складу: 0.00
Вартість підтримки за категоріями:
  немає даних
Загальна вартість підтримки: 0.00
"""


@pytest.fixture
def summary():
    """Summary of the sample file."""
    return summarize(load_products(SAMPLE))


def support_section(items):
    """Render the support section of the items in stock."""
    selected = select_in_stock(items)
    return render_support_section(
        summarize(items).total_value,
        support_cost_by_category(selected),
        total_support_cost(selected),
    )


def test_sample_report_is_the_golden_text(summary):
    """The sample file renders to the expected report."""
    assert render_report(summary) == SAMPLE_REPORT


def test_default_report_equals_the_legacy_bytes(summary):
    """The report is byte-identical to the Lab 6 one."""
    assert render_report(summary).encode("utf-8") == LEGACY.read_bytes()


def test_header_only_file_renders_the_empty_report(tmp_path):
    """Without records every block says there is no data."""
    path = tmp_path / "empty.csv"
    path.write_bytes(b"name,category,price,warranty,stock\n")

    assert render_report(summarize(load_products(path))) == EMPTY_REPORT


def test_report_ends_with_one_line_feed(summary):
    """Line ends are LF and there is one final line break."""
    text = render_report(summary)

    assert text.endswith("\n")
    assert not text.endswith("\n\n")
    assert "\r" not in text


def test_numbers_have_two_decimals():
    """A value with one decimal is padded."""
    text = render_report(summarize([Peripheral("N", "C", 1500.5, 1, 1)]))

    assert "  C: 1500.50\n" in text
    assert text.count("1500.50") == 3


def test_written_bytes_are_utf8_with_lf(tmp_path, summary):
    """The file has no BOM and no carriage returns."""
    path = tmp_path / "report.txt"

    write_report(render_report(summary), path)

    assert path.read_bytes() == render_report(summary).encode("utf-8")
    assert b"\r" not in path.read_bytes()


def test_missing_parent_directories_are_created(tmp_path):
    """The report can go into a new directory."""
    path = tmp_path / "new" / "deeper" / "report.txt"

    write_report(SAMPLE_REPORT, path)

    assert path.read_text(encoding="utf-8") == SAMPLE_REPORT


def test_existing_file_is_overwritten(tmp_path):
    """Old content does not stay."""
    path = tmp_path / "report.txt"
    path.write_text("old " * 1000, encoding="utf-8")

    write_report(SAMPLE_REPORT, path)

    assert path.read_text(encoding="utf-8") == SAMPLE_REPORT


def test_directory_as_output_is_rejected(tmp_path):
    """A write error is wrapped with its cause and leaves no temporary file."""
    target = tmp_path / "directory"
    target.mkdir()

    with pytest.raises(DataError) as caught:
        write_report("text\n", target)

    assert str(caught.value) == f"Не вдалося записати файл: {target}"
    assert isinstance(caught.value.__cause__, OSError)
    assert list(tmp_path.iterdir()) == [target]


def test_sample_support_section(summary):
    """The numbers of the sample file, calculated by hand."""
    assert support_section(load_products(SAMPLE)) == SAMPLE_SUPPORT


def test_empty_support_section():
    """Without items the categories say there is no data."""
    assert support_section([]) == EMPTY_SUPPORT


def test_support_categories_keep_the_mapping_order():
    """The section does not sort on its own."""
    text = render_support_section(0.0, {"b": 1.0, "a": 2.0}, 3.0)

    assert "  b: 1.00\n  a: 2.00\n" in text


def test_clean_block_writes_the_target(tmp_path):
    """The bytes are exact and the temporary file is gone."""
    path = tmp_path / "report.txt"

    with ReportWriter(path) as writer:
        writer.write("Звіт\n")
        writer.write("end\n")
        assert writer.closed is False
        assert not path.exists()

    assert writer.closed is True
    assert path.read_bytes() == "Звіт\nend\n".encode()
    assert list(tmp_path.iterdir()) == [path]


def test_temporary_file_is_next_to_the_target(tmp_path):
    """The name of the temporary file is the target name with .tmp."""
    path = tmp_path / "report.txt"

    assert temporary_path(path) == tmp_path / "report.txt.tmp"
    with ReportWriter(path):
        assert temporary_path(path).exists()


def test_exception_in_the_block_propagates_and_leaves_nothing(tmp_path):
    """The file is closed, removed and the target is not created."""
    path = tmp_path / "report.txt"

    with pytest.raises(RuntimeError, match="boom"), ReportWriter(path) as writer:
        writer.write("partial")
        raise RuntimeError("boom")

    assert writer.closed is True
    assert list(tmp_path.iterdir()) == []


def test_exception_keeps_the_existing_target(tmp_path):
    """The old report survives a failed write."""
    path = tmp_path / "report.txt"
    path.write_bytes(b"old\n")

    with pytest.raises(RuntimeError), ReportWriter(path) as writer:
        writer.write("new\n")
        raise RuntimeError("boom")

    assert path.read_bytes() == b"old\n"
    assert list(tmp_path.iterdir()) == [path]


def test_writer_raises_os_error_for_a_directory_target(tmp_path):
    """The context manager itself does not wrap errors."""
    target = tmp_path / "directory"
    target.mkdir()

    with pytest.raises(OSError), ReportWriter(target) as writer:
        writer.write("text\n")

    assert writer.closed is True
    assert list(tmp_path.iterdir()) == [target]
