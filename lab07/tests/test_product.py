"""Tests for the Product base class."""

import math
import re

import pytest

from kzp_lab07.models import Product

FIELDS = {
    "name": "Ноутбук A",
    "category": "Ноутбуки",
    "price": 30000.0,
    "warranty": 24,
    "stock": 2,
}

ACCEPTED = [
    ("name", "x"),
    ("category", "x"),
    ("price", 0),
    ("price", 0.0),
    ("price", 1e300),
    ("warranty", 0),
    ("warranty", 1_000_000),
    ("stock", 0),
    ("stock", 10**12),
]

NOT_TEXT = ["", "   ", "\t\n", None, 5, True]
NOT_WHOLE = [1.0, 1.5, math.nan, math.inf, "1", None, True, False]

REJECTED = [
    *[
        (field, value, f"поле {field} не може бути порожнім")
        for field in ("name", "category")
        for value in NOT_TEXT
    ],
    *[("price", value, "поле price має бути числом") for value in ("1", None, True, False)],
    *[
        ("price", value, "поле price має бути скінченним числом")
        for value in (math.nan, math.inf, -math.inf, 10**400, -(10**400))
    ],
    *[("price", value, "поле price не може бути від'ємним") for value in (-1, -0.01)],
    *[
        (field, value, f"поле {field} має бути цілим числом")
        for field in ("warranty", "stock")
        for value in NOT_WHOLE
    ],
    ("warranty", -1, "поле warranty не може бути від'ємним"),
    ("stock", -1, "поле stock не може бути від'ємним"),
]


def make(**changes):
    """Build a valid product with some fields replaced."""
    return Product(**(FIELDS | changes))


@pytest.mark.parametrize(("field", "value"), ACCEPTED)
def test_constructor_accepts_valid_value(field, value):
    """A valid or boundary value is readable through the property."""
    assert getattr(make(**{field: value}), field) == value


@pytest.mark.parametrize(("field", "value"), ACCEPTED)
def test_reassignment_is_visible(field, value):
    """A valid new value replaces the old one."""
    product = make()
    setattr(product, field, value)
    assert getattr(product, field) == value


@pytest.mark.parametrize(("field", "value", "message"), REJECTED)
def test_constructor_rejects_value(field, value, message):
    """The constructor validates through the setters."""
    with pytest.raises(ValueError, match=re.escape(message)):
        make(**{field: value})


@pytest.mark.parametrize(("field", "value", "message"), REJECTED)
def test_rejected_assignment_keeps_old_value(field, value, message):
    """A rejected assignment raises and changes nothing."""
    product = make()
    with pytest.raises(ValueError, match=re.escape(message)):
        setattr(product, field, value)
    assert getattr(product, field) == FIELDS[field]


def test_int_price_is_stored_as_float():
    """An integer price becomes a float."""
    assert type(make(price=5).price) is float


def test_stock_value_is_price_times_stock():
    """The stock value follows the current price and stock."""
    product = make(price=1500.5, stock=4)
    assert product.stock_value == 6002.0
    product.stock = 0
    assert product.stock_value == 0.0
    assert type(product.stock_value) is float


def test_stock_value_is_read_only():
    """The stock value cannot be assigned."""
    with pytest.raises(AttributeError):
        make().stock_value = 1.0


def test_str_shows_price_with_two_decimals():
    """The short text form is meant for people."""
    assert str(make()) == "Ноутбук A (Ноутбуки): 30000.00 грн, залишок 2"


def test_repr_shows_class_and_quoted_values():
    """The debug form lists every field with repr of its value."""
    name = "Миша 'M'"
    assert repr(make(name=name)) == (
        f"Product(name={name!r}, category='Ноутбуки', price=30000.0, warranty=24, stock=2)"
    )


def test_equal_state_means_equal():
    """Two objects with the same five values are equal."""
    assert make() == make()


@pytest.mark.parametrize(
    ("field", "value"),
    [("name", "B"), ("category", "Миші"), ("price", 1.0), ("warranty", 12), ("stock", 3)],
)
def test_any_different_field_means_unequal(field, value):
    """Every field takes part in equality."""
    assert make() != make(**{field: value})


def test_foreign_object_is_not_implemented():
    """Comparison with another type is left to the other side."""
    assert (make() == "text") is False
    assert make().__eq__("text") is NotImplemented


def test_product_is_unhashable():
    """A mutable object with value equality has no hash."""
    with pytest.raises(TypeError):
        hash(make())


def test_base_support_cost_is_not_implemented():
    """Only subtypes know their support rate."""
    with pytest.raises(NotImplementedError):
        make().support_cost()
