"""Tests of the selection, grouping and summary."""

import math
from copy import deepcopy
from dataclasses import FrozenInstanceError
from pathlib import Path

import pytest

from kzp_lab06.analysis import (
    Summary,
    categories_of,
    select_records,
    stock_value,
    stock_value_by_category,
    summarize,
)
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


def make(name, category, price, stock):
    """Build a record with the fields the analysis reads."""
    return {"name": name, "category": category, "price": price, "warranty": 12, "stock": stock}


def test_stock_value_is_price_times_stock():
    """The value of one stock line."""
    assert stock_value(make("N", "C", 1500.5, 8)) == 12004.0


def test_sample_totals_by_category(sample):
    """Totals of the selected sample records."""
    assert stock_value_by_category(select_records(sample)) == {
        "Аксесуари": 0.0,
        "Клавіатури": 30000.0,
        "Миші": 40000.0,
        "Монітори": 8000.0,
        "Ноутбуки": 30000.0,
        "Побутова техніка": 54804.0,
    }


def test_categories_are_in_alphabetical_order():
    """Keys are sorted, not in input order."""
    records = [make("N", "b", 1.0, 1), make("N", "c", 1.0, 1), make("N", "a", 1.0, 1)]

    assert list(stock_value_by_category(records)) == ["a", "b", "c"]


def test_duplicated_categories_are_summed():
    """Records of one category make one total."""
    records = [make("A", "c", 2.0, 3), make("B", "c", 5.0, 2)]

    assert stock_value_by_category(records) == {"c": 16.0}
    assert categories_of(records) == {"c"}


def test_empty_input_has_no_categories():
    """No records give an empty dictionary and set."""
    assert stock_value_by_category([]) == {}
    assert categories_of([]) == set()


def test_zero_price_category_has_zero_total():
    """A free record still lists its category."""
    assert stock_value_by_category([make("N", "c", 0.0, 100)]) == {"c": 0.0}


def test_totals_use_exact_summation():
    """Fractions are added with fsum."""
    records = [make(name, "c", 0.1, 1) for name in "abc"]

    total = stock_value_by_category(records)["c"]

    assert total == math.fsum([0.1, 0.1, 0.1])
    assert total == pytest.approx(0.3)


def test_grouping_walks_a_one_shot_iterable_once():
    """A generator is enough as input."""
    records = (make(name, "c", 1.0, 1) for name in "ab")

    assert stock_value_by_category(records) == {"c": 2.0}


def test_sample_summary(sample):
    """The sample gives different answers to the two readings of the largest value."""
    summary = summarize(sample)

    assert summary.count == 8
    assert summary.categories == (
        "Аксесуари",
        "Клавіатури",
        "Миші",
        "Монітори",
        "Ноутбуки",
        "Побутова техніка",
    )
    assert summary.value_by_category == stock_value_by_category(select_records(sample))
    assert summary.top_record["name"] == "Миша M, бездротова"
    assert summary.top_record_value == 40000.0
    assert summary.top_category == "Побутова техніка"
    assert summary.top_category_value == 54804.0


@pytest.mark.parametrize("records", [[], [make("A", "c", 1.0, 0), make("B", "d", 2.0, 0)]])
def test_empty_selection_summary(records):
    """Nothing in stock gives an empty summary without an error."""
    assert summarize(records) == Summary(0, (), {}, None, 0.0, None, 0.0)


def test_single_record_summary():
    """One record is both the top record and the top category."""
    record = make("A", "c", 2.5, 4)

    assert summarize([record]) == Summary(1, ("c",), {"c": 10.0}, record, 10.0, "c", 10.0)


def test_tied_records_are_ordered_by_name():
    """Equal values are resolved by the smaller name."""
    records = [make("b", "x", 10.0, 1), make("a", "y", 5.0, 2)]

    assert summarize(records).top_record["name"] == "a"


def test_tied_records_with_equal_names_are_ordered_by_category():
    """Equal values and names are resolved by the smaller category."""
    records = [make("a", "y", 10.0, 1), make("a", "x", 5.0, 2)]

    assert summarize(records).top_record["category"] == "x"


def test_tied_categories_are_ordered_by_name():
    """Equal totals are resolved alphabetically."""
    records = [make("n", "b", 10.0, 1), make("m", "a", 10.0, 1)]

    assert summarize(records).top_category == "a"


def test_summary_is_frozen(sample):
    """Fields of the summary cannot be assigned."""
    with pytest.raises(FrozenInstanceError):
        summarize(sample).count = 0


def test_summarize_does_not_change_the_input(sample):
    """The loaded records stay the same."""
    before = deepcopy(sample)

    summarize(sample)

    assert sample == before
