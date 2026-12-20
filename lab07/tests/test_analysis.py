"""Tests of the selection, grouping and summary."""

import ast
import math
from copy import deepcopy
from dataclasses import FrozenInstanceError
from itertools import permutations
from pathlib import Path

import pytest

from kzp_lab07 import analysis
from kzp_lab07.analysis import (
    categories_of,
    most_valuable,
    select_in_stock,
    stock_value_by_category,
    summarize,
    support_cost_by_category,
    total_support_cost,
)
from kzp_lab07.loader import load_products
from kzp_lab07.models import Laptop, Peripheral, StockSummary

SAMPLE = Path(__file__).parents[1] / "data" / "input.csv"

SAMPLE_CATEGORIES = (
    "Аксесуари",
    "Клавіатури",
    "Миші",
    "Монітори",
    "Ноутбуки",
    "Побутова техніка",
)
SAMPLE_VALUES = dict(
    zip(SAMPLE_CATEGORIES, (0.0, 30000.0, 40000.0, 8000.0, 30000.0, 54804.0), strict=True)
)
SAMPLE_SUPPORT = dict(
    zip(SAMPLE_CATEGORIES, (0.0, 150.0, 200.0, 120.0, 1200.0, 454.02), strict=True)
)
EMPTY = StockSummary(0, (), {}, 0.0, None, None, 0.0, None, 0.0)


@pytest.fixture
def sample():
    """Products of the sample file."""
    return load_products(SAMPLE)


class Service:
    """A stock item that does not inherit from Product."""

    name = "Сервіс"
    category = "Послуги"
    price = 100.0
    warranty = 12
    stock = 3
    stock_value = 300.0

    def support_cost(self) -> float:
        """Return a fixed cost."""
        return 7.0


def make(name, category, price, stock):
    """Build a peripheral with the fields the analysis reads."""
    return Peripheral(name, category, price, 12, stock)


def names(items):
    """Names of the items in order."""
    return [item.name for item in items]


def test_default_selection_keeps_items_in_stock_in_order(sample):
    """Without arguments the items with stock above zero are kept."""
    assert names(select_in_stock(sample)) == [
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
    """An item with stock equal to min_stock is dropped."""
    assert names(select_in_stock(sample, 10)) == ["Миша M, бездротова", "Чохол"]


def test_negative_min_stock_keeps_zero_stock(sample):
    """min_stock below zero keeps the item that the default drops."""
    assert "Ноутбук B" not in names(select_in_stock(sample))
    assert "Ноутбук B" in names(select_in_stock(sample, min_stock=-1))


def test_selection_does_not_change_the_input(sample):
    """The list and its items stay the same."""
    before = deepcopy(sample)

    select_in_stock(sample)

    assert sample == before


def test_empty_input_gives_empty_results():
    """No items give empty results from every function."""
    assert select_in_stock([]) == []
    assert categories_of([]) == set()
    assert stock_value_by_category([]) == {}
    assert support_cost_by_category([]) == {}
    assert total_support_cost([]) == 0.0
    assert most_valuable([]) is None
    assert summarize([]) == EMPTY


def test_nothing_in_stock_gives_an_empty_summary():
    """Items with zero stock add no categories, names or values."""
    items = [make("A", "c", 1.0, 0), Laptop("B", "d", 2.0, 12, 0)]
    selected = select_in_stock(items)

    assert selected == []
    assert summarize(items) == EMPTY
    assert total_support_cost(items) == 0.0


def test_stock_value_is_price_times_stock():
    """The value of one stock line."""
    assert make("N", "C", 1500.5, 8).stock_value == 12004.0


def test_sample_totals_by_category(sample):
    """Totals of the selected sample items."""
    assert stock_value_by_category(select_in_stock(sample)) == SAMPLE_VALUES


def test_categories_are_in_alphabetical_order():
    """Keys are sorted, not in input order."""
    items = [make("N", "b", 1.0, 1), make("N", "c", 1.0, 1), make("N", "a", 1.0, 1)]

    assert list(stock_value_by_category(items)) == ["a", "b", "c"]
    assert list(support_cost_by_category(items)) == ["a", "b", "c"]


def test_duplicated_categories_are_summed():
    """Items of one category make one total."""
    items = [make("A", "c", 2.0, 3), make("B", "c", 5.0, 2)]

    assert stock_value_by_category(items) == {"c": 16.0}
    assert categories_of(items) == {"c"}


def test_equal_items_count_twice():
    """Equality does not merge items."""
    summary = summarize([make("A", "c", 2.0, 3), make("A", "c", 2.0, 3)])

    assert summary.count == 2
    assert summary.total_value == 12.0


def test_zero_price_category_has_zero_total():
    """A free item still lists its category."""
    assert stock_value_by_category([make("N", "c", 0.0, 100)]) == {"c": 0.0}


def test_totals_use_exact_summation():
    """Fractions are added with fsum."""
    items = [make(name, "c", 0.1, 1) for name in "abc"]

    total = stock_value_by_category(items)["c"]

    assert total == math.fsum([0.1, 0.1, 0.1])
    assert total == pytest.approx(0.3)


def test_one_shot_iterables_are_read_once():
    """A generator is enough as input."""

    def items():
        return (make(name, "c", 1.0, 1) for name in "ab")

    assert stock_value_by_category(items()) == {"c": 2.0}
    assert summarize(items()).count == 2


def test_sample_summary(sample):
    """The sample gives different answers to the two readings of the largest value."""
    summary = summarize(sample)

    assert summary.count == 8
    assert summary.categories == SAMPLE_CATEGORIES
    assert summary.value_by_category == SAMPLE_VALUES
    assert summary.total_value == 162804.0
    assert summary.top_item_name == "Миша M, бездротова"
    assert summary.top_item_category == "Миші"
    assert summary.top_item_value == 40000.0
    assert summary.top_category == "Побутова техніка"
    assert summary.top_category_value == 54804.0
    assert most_valuable(select_in_stock(sample)).name == summary.top_item_name


def test_sample_support_cost(sample):
    """Support costs calculated by hand for the sample file."""
    selected = select_in_stock(sample)

    assert support_cost_by_category(selected) == pytest.approx(SAMPLE_SUPPORT)
    assert total_support_cost(selected) == pytest.approx(2124.02)


def test_single_item_summary():
    """One item is both the top item and the top category."""
    item = make("A", "c", 2.5, 4)

    assert summarize([item]) == StockSummary(
        1, ("c",), {"c": 10.0}, 10.0, "A", "c", 10.0, "c", 10.0
    )


def test_tied_items_are_ordered_by_name():
    """Equal values are resolved by the smaller name."""
    items = [make("b", "x", 10.0, 1), make("a", "y", 5.0, 2)]

    assert summarize(items).top_item_name == "a"


def test_tied_items_with_equal_names_are_ordered_by_category():
    """Equal values and names are resolved by the smaller category."""
    items = [make("a", "y", 10.0, 1), make("a", "x", 5.0, 2)]

    assert summarize(items).top_item_category == "x"


def test_tied_categories_are_ordered_by_name():
    """Equal totals are resolved alphabetically."""
    items = [make("n", "b", 10.0, 1), make("m", "a", 10.0, 1)]

    assert summarize(items).top_category == "a"


def test_order_of_the_input_does_not_matter():
    """Every permutation gives the same summary."""
    items = [
        make("b", "y", 10.0, 1),
        make("a", "x", 5.0, 2),
        Laptop("c", "x", 0.1, 24, 1),
        Laptop("d", "z", 0.2, 24, 1),
        make("e", "z", 0.3, 0),
    ]
    expected = summarize(items)

    assert all(summarize(order) == expected for order in permutations(items))


def test_summary_is_frozen(sample):
    """Fields of the summary cannot be assigned."""
    with pytest.raises(FrozenInstanceError):
        summarize(sample).count = 0


def test_summary_totals_cannot_be_changed(sample):
    """The mapping inside the summary is read-only."""
    with pytest.raises(TypeError):
        summarize(sample).value_by_category["Миші"] = 0.0


def test_summarize_does_not_change_the_input(sample):
    """The loaded products stay the same."""
    before = deepcopy(sample)

    summarize(sample)

    assert sample == before


def test_any_class_with_the_protocol_members_works():
    """Inheritance from Product is not needed."""
    service = Service()
    items = [Laptop("L", "Ноутбуки", 100.0, 12, 1), service, Peripheral("P", "Миші", 200.0, 12, 1)]

    assert select_in_stock(items) == items
    assert categories_of(items) == {"Ноутбуки", "Послуги", "Миші"}
    assert stock_value_by_category(items)["Послуги"] == 300.0
    assert most_valuable(items) is service
    assert support_cost_by_category(items)["Послуги"] == 21.0
    assert total_support_cost(items) == pytest.approx(2.0 + 21.0 + 1.0)
    assert summarize(items).top_item_name == "Сервіс"


def test_analysis_knows_only_the_protocol():
    """No type checks, subtype names, file access or printing."""
    tree = ast.parse(Path(analysis.__file__).read_text(encoding="utf-8"))
    nodes = list(ast.walk(tree))
    used = {node.id for node in nodes if isinstance(node, ast.Name)}
    used |= {node.attr for node in nodes if isinstance(node, ast.Attribute)}
    imports = [node for node in nodes if isinstance(node, ast.ImportFrom)]
    modules = {node.module for node in imports}
    modules |= {a.name for node in nodes if isinstance(node, ast.Import) for a in node.names}
    from_models = {
        a.name for node in imports if node.module == "kzp_lab07.models" for a in node.names
    }

    forbidden = {"isinstance", "issubclass", "type", "Laptop", "Peripheral", "Product"}
    assert not used & (forbidden | {"open", "print"})
    assert modules <= {"math", "collections.abc", "typing", "types", "kzp_lab07.models"}
    assert from_models <= {"StockItem", "StockSummary", "ranking_key"}
