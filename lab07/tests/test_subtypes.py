"""Tests for the subtypes, the StockItem protocol and the ordering key."""

import pytest

from kzp_lab07.models import Laptop, Peripheral, StockItem, ranking_key

FIELDS = ("Пристрій", "Ноутбуки", 30000.0, 24, 2)
SUBTYPES = [Laptop, Peripheral]


def highest_support_cost(items: list[StockItem]) -> float:
    """Return the largest support cost, using only protocol members."""
    return max(item.support_cost() for item in items)


class Service:
    """A stock item that does not inherit from Product."""

    name = "Сервіс"
    category = "Послуги"
    price = 100.0
    warranty = 12
    stock = 1
    stock_value = 100.0

    def support_cost(self) -> float:
        """Return a fixed cost."""
        return 5000.0


@pytest.mark.parametrize(("subtype", "expected"), [(Laptop, 1200.0), (Peripheral, 300.0)])
def test_support_cost_depends_on_the_subtype(subtype, expected):
    """The same price and warranty give a different cost per subtype."""
    assert subtype(*FIELDS).support_cost() == pytest.approx(expected)


@pytest.mark.parametrize("subtype", SUBTYPES)
@pytest.mark.parametrize(("price", "warranty"), [(30000.0, 0), (0.0, 24)])
def test_no_price_or_no_warranty_costs_nothing(subtype, price, warranty):
    """A zero price or a zero warranty gives a zero support cost."""
    assert subtype("A", "B", price, warranty, 1).support_cost() == 0.0


def test_different_subtypes_are_not_equal():
    """The concrete type takes part in equality."""
    assert Laptop(*FIELDS) != Peripheral(*FIELDS)


@pytest.mark.parametrize("subtype", SUBTYPES)
def test_same_subtype_and_state_are_equal(subtype):
    """Two objects of one subtype with the same state are equal."""
    assert subtype(*FIELDS) == subtype(*FIELDS)


@pytest.mark.parametrize(("subtype", "prefix"), [(Laptop, "Laptop("), (Peripheral, "Peripheral(")])
def test_repr_names_the_concrete_class(subtype, prefix):
    """The debug form starts with the subtype name."""
    assert repr(subtype(*FIELDS)).startswith(prefix)


@pytest.mark.parametrize("subtype", SUBTYPES)
def test_subtype_inherits_validation(subtype):
    """A subtype rejects a bad value with the base message."""
    with pytest.raises(ValueError, match="поле stock не може бути від'ємним"):
        subtype("A", "B", 1.0, 1, -1)


def test_mixed_subtypes_share_the_protocol():
    """A function over StockItem accepts both subtypes."""
    assert highest_support_cost([Peripheral(*FIELDS), Laptop(*FIELDS)]) == pytest.approx(1200.0)


def test_protocol_accepts_an_unrelated_class():
    """Matching members are enough; inheritance is not needed."""
    assert highest_support_cost([Laptop(*FIELDS), Service()]) == 5000.0


def test_ranking_key_orders_by_value_then_name_then_category():
    """The most valuable item is first, ties go by name and category."""
    a_a = Peripheral("A", "A", 25.0, 0, 4)
    a_b = Laptop("A", "B", 50.0, 0, 2)
    b_a = Peripheral("B", "A", 100.0, 0, 1)
    b_b = Laptop("B", "B", 10.0, 0, 10)
    top = Laptop("Z", "Z", 1000.0, 0, 1)
    assert sorted([b_b, b_a, a_b, a_a, top], key=ranking_key) == [top, a_a, a_b, b_a, b_b]
