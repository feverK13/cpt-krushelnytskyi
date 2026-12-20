"""Tests of the files that the wheel smoke test relies on."""

from pathlib import Path

import pytest

from kzp_lab06.analysis import summarize
from kzp_lab06.errors import DataError
from kzp_lab06.loader import load_records
from kzp_lab06.reporting import render_report

DATA = Path(__file__).parents[1] / "data"
GOLDEN = Path(__file__).parent / "data" / "golden-report.txt"


def test_golden_report_matches_the_sample_file():
    """The committed report is what the sample file renders to, byte for byte."""
    text = render_report(summarize(load_records(DATA / "input.csv")))

    assert GOLDEN.read_bytes() == text.encode("utf-8")


def test_invalid_fixture_reports_the_bad_price():
    """The invalid file fails on its third line."""
    with pytest.raises(DataError) as caught:
        load_records(DATA / "invalid.csv")

    assert str(caught.value) == "Рядок 3: поле price має бути числом"


def test_out_of_stock_fixture_has_an_empty_selection():
    """No record of the file is in stock."""
    records = load_records(DATA / "all-out-of-stock.csv")

    assert len(records) == 2
    assert summarize(records).count == 0
