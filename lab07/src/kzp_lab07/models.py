"""Product model, its subtypes and the view of an item that analysis works with."""

import math
from collections.abc import Mapping
from dataclasses import dataclass
from typing import Protocol


def _text(field: str, value: object) -> str:
    if not isinstance(value, str) or not value.strip():
        raise ValueError(f"поле {field} не може бути порожнім")
    return value


def _not_negative(field: str, value):
    if value < 0:
        raise ValueError(f"поле {field} не може бути від'ємним")
    return value


def _price(value: object) -> float:
    # bool is a subclass of int, so it is excluded explicitly.
    if isinstance(value, bool) or not isinstance(value, int | float):
        raise ValueError("поле price має бути числом")
    try:
        number = float(value)
    except OverflowError as error:
        raise ValueError("поле price має бути скінченним числом") from error
    if not math.isfinite(number):
        raise ValueError("поле price має бути скінченним числом")
    return _not_negative("price", number)


def _whole(field: str, value: object) -> int:
    if isinstance(value, bool) or not isinstance(value, int):
        raise ValueError(f"поле {field} має бути цілим числом")
    return _not_negative(field, value)


class StockItem(Protocol):
    """Read-only view of an item in stock."""

    @property
    def name(self) -> str:
        """Product name."""

    @property
    def category(self) -> str:
        """Product category."""

    @property
    def price(self) -> float:
        """Price of one unit."""

    @property
    def warranty(self) -> int:
        """Warranty in whole months."""

    @property
    def stock(self) -> int:
        """Number of units in stock."""

    @property
    def stock_value(self) -> float:
        """Price multiplied by stock."""

    def support_cost(self) -> float:
        """Support cost of one unit over the whole warranty."""


class Product:
    """A product in stock; subtypes define the support cost."""

    def __init__(self, name: str, category: str, price: float, warranty: int, stock: int) -> None:
        self.name = name
        self.category = category
        self.price = price
        self.warranty = warranty
        self.stock = stock

    @property
    def name(self) -> str:
        """Product name."""
        return self._name

    @name.setter
    def name(self, value: str) -> None:
        """Set a non-blank name."""
        # Write the inner field: assigning self.name here would call this setter again.
        self._name = _text("name", value)

    @property
    def category(self) -> str:
        """Product category."""
        return self._category

    @category.setter
    def category(self, value: str) -> None:
        """Set a non-blank category."""
        self._category = _text("category", value)

    @property
    def price(self) -> float:
        """Price of one unit."""
        return self._price

    @price.setter
    def price(self, value: float) -> None:
        """Set a finite price that is not negative."""
        self._price = _price(value)

    @property
    def warranty(self) -> int:
        """Warranty in whole months."""
        return self._warranty

    @warranty.setter
    def warranty(self, value: int) -> None:
        """Set a warranty that is not negative."""
        self._warranty = _whole("warranty", value)

    @property
    def stock(self) -> int:
        """Number of units in stock."""
        return self._stock

    @stock.setter
    def stock(self, value: int) -> None:
        """Set a stock that is not negative."""
        self._stock = _whole("stock", value)

    @property
    def stock_value(self) -> float:
        """Price multiplied by stock."""
        return self.price * self.stock

    def support_cost(self) -> float:
        """Support cost of one unit over the whole warranty."""
        raise NotImplementedError

    def _support_cost_at(self, rate_per_year: float) -> float:
        return self.price * rate_per_year * (self.warranty / 12)

    def _state(self) -> tuple[str, str, float, int, int]:
        return (self.name, self.category, self.price, self.warranty, self.stock)

    def __str__(self) -> str:
        return f"{self.name} ({self.category}): {self.price:.2f} грн, залишок {self.stock}"

    def __repr__(self) -> str:
        return (
            f"{type(self).__name__}(name={self.name!r}, category={self.category!r}, "
            f"price={self.price!r}, warranty={self.warranty!r}, stock={self.stock!r})"
        )

    # Defining __eq__ alone leaves the class unhashable, which is intended for a mutable object.
    def __eq__(self, other: object) -> bool:
        if not isinstance(other, Product):
            return NotImplemented
        return type(self) is type(other) and self._state() == other._state()


class Laptop(Product):
    """A laptop."""

    SUPPORT_RATE_PER_YEAR = 0.02

    def support_cost(self) -> float:
        """Support cost of one laptop over the whole warranty."""
        return self._support_cost_at(self.SUPPORT_RATE_PER_YEAR)


class Peripheral(Product):
    """Any product that is not a laptop."""

    SUPPORT_RATE_PER_YEAR = 0.005

    def support_cost(self) -> float:
        """Support cost of one peripheral over the whole warranty."""
        return self._support_cost_at(self.SUPPORT_RATE_PER_YEAR)


def ranking_key(item: StockItem) -> tuple[float, str, str]:
    """Order items by stock value, largest first, then by name and category."""
    return (-item.stock_value, item.name, item.category)


@dataclass(frozen=True)
class StockSummary:
    """Result of the analysis of the items in stock."""

    count: int
    categories: tuple[str, ...]
    value_by_category: Mapping[str, float]
    total_value: float
    top_item_name: str | None
    top_item_category: str | None
    top_item_value: float
    top_category: str | None
    top_category_value: float
