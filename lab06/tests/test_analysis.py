"""Tests of the selection, grouping and summary."""

from copy import deepcopy
from pathlib import Path

import pytest

from kzp_lab06.analysis import select_records
from kzp_lab06.loader import load_records

SAMPLE = Path(__file__).parents[1] / "data" / "input.csv"


@pytest.fixture
def sample():
    """Records of the sample file."""
    return load_records(SAMPLE)


def names(records):
    """Names of the records in order."""
    return [record["name"] for record in records]


def test_default_selection_keeps_records_in_stock_in_order(sample):
    """Without arguments the records with stock above zero are kept."""
    assert names(select_records(sample)) == [
        "Ноутбук A",
        "Монітор X",
        "Миша M, бездротова",
        "Клавіатура K",
        "Пилосос V",
        "Чайник T",
        "Чайник T",
        "Чохол",
    ]


def test_min_stock_is_exclusive(sample):
    """A record with stock equal to min_stock is dropped."""
    assert names(select_records(sample, 10)) == ["Миша M, бездротова", "Чохол"]


def test_negative_min_stock_keeps_zero_stock(sample):
    """min_stock below zero keeps the record that the default drops."""
    assert "Ноутбук B" not in names(select_records(sample))
    assert "Ноутбук B" in names(select_records(sample, min_stock=-1))


def test_one_predicate(sample):
    """A predicate narrows the selection."""
    selected = select_records(sample, 0, lambda record: record["price"] > 10000)

    assert names(selected) == ["Ноутбук A", "Пилосос V"]


def test_all_predicates_must_hold(sample):
    """Two predicates are combined with AND."""
    selected = select_records(
        sample,
        0,
        lambda record: record["price"] > 1000,
        lambda record: record["warranty"] == 12,
    )

    assert names(selected) == ["Клавіатура K", "Чайник T", "Чайник T"]


def test_keyword_filters_by_field_value(sample):
    """A keyword keeps the records with that field value."""
    assert names(select_records(sample, category="Ноутбуки")) == ["Ноутбук A"]


def test_keyword_and_predicate_are_combined(sample):
    """Keyword and predicate both apply."""
    selected = select_records(
        sample, 0, lambda record: record["price"] < 1600, category="Побутова техніка"
    )

    assert selected == [sample[6]]


@pytest.mark.parametrize("records", [[], [{"stock": 1}]])
def test_unknown_keyword_is_rejected_before_the_records(records):
    """An unknown field name fails even without records."""
    with pytest.raises(ValueError) as caught:
        select_records(records, color="red")

    assert str(caught.value) == "Unknown field: color"


def test_selection_does_not_change_the_input(sample):
    """The list and its records stay the same."""
    before = deepcopy(sample)

    select_records(sample, 0, lambda record: record["price"] > 0, category="Миші")

    assert sample == before


def test_empty_input_gives_empty_selection():
    """No records give an empty list."""
    assert select_records([]) == []
