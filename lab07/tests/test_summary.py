"""Tests of the frozen StockSummary."""

from dataclasses import FrozenInstanceError, fields, replace
from types import MappingProxyType

import pytest

from kzp_lab07.models import StockSummary

VALUES = {
    "count": 2,
    "categories": ("a",),
    "value_by_category": MappingProxyType({"a": 3.0}),
    "total_value": 3.0,
    "top_item_name": "N",
    "top_item_category": "a",
    "top_item_value": 2.0,
    "top_category": "a",
    "top_category_value": 3.0,
}

OTHER_VALUES = [
    ("count", 3),
    ("categories", ("b",)),
    ("value_by_category", MappingProxyType({"a": 4.0})),
    ("total_value", 4.0),
    ("top_item_name", None),
    ("top_item_category", "b"),
    ("top_item_value", 1.0),
    ("top_category", None),
    ("top_category_value", 1.0),
]


def make():
    """Build a summary with all fields."""
    return StockSummary(**VALUES)


def test_fields_are_in_the_declared_order():
    """The positional order is part of the contract."""
    assert [field.name for field in fields(StockSummary)] == list(VALUES)


def test_construction_keeps_every_value():
    """Each field returns what was given."""
    summary = make()

    assert {name: getattr(summary, name) for name in VALUES} == VALUES


@pytest.mark.parametrize("name", VALUES)
def test_field_cannot_be_assigned(name):
    """The summary is frozen."""
    with pytest.raises(FrozenInstanceError):
        setattr(make(), name, VALUES[name])


def test_equal_fields_mean_equal_summaries():
    """Two summaries with the same values are equal."""
    assert make() == make()


@pytest.mark.parametrize(("name", "value"), OTHER_VALUES)
def test_any_different_field_means_unequal(name, value):
    """Every field takes part in equality."""
    assert make() != replace(make(), **{name: value})


def test_mapping_proxy_cannot_be_changed():
    """The totals are read-only through the summary."""
    with pytest.raises(TypeError):
        make().value_by_category["a"] = 0.0


def test_summary_is_unhashable():
    """The mapping has no hash, so the summary has none either."""
    with pytest.raises(TypeError):
        hash(make())


def test_repr_names_the_class():
    """The debug form starts with the class name."""
    assert repr(make()).startswith("StockSummary(")
