"""Tests of the sample files that the legacy report relies on."""

from pathlib import Path

import pytest

from kzp_lab07.analysis import summarize
from kzp_lab07.errors import DataError
from kzp_lab07.loader import load_products
from kzp_lab07.reporting import render_report

DATA = Path(__file__).parents[1] / "data"
LEGACY = Path(__file__).parent / "data" / "legacy-report.txt"


def test_legacy_report_matches_the_sample_file():
    """The committed Lab 6 report is what the sample file renders to, byte for byte."""
    text = render_report(summarize(load_products(DATA / "input.csv")))

    assert LEGACY.read_bytes() == text.encode("utf-8")


def test_invalid_fixture_reports_the_bad_price():
    """The invalid file fails on its third line."""
    with pytest.raises(DataError) as caught:
        load_products(DATA / "invalid.csv")

    assert str(caught.value) == "Рядок 3: поле price має бути числом"


def test_out_of_stock_fixture_has_an_empty_selection():
    """No record of the file is in stock."""
    products = load_products(DATA / "all-out-of-stock.csv")

    assert len(products) == 2
    assert summarize(products).count == 0
