"""Selection, grouping and summary of stock items, written against the StockItem protocol."""

import math
from collections.abc import Callable, Iterable
from types import MappingProxyType

from kzp_lab07.models import StockItem, StockSummary, ranking_key


def select_in_stock(items: Iterable[StockItem], min_stock: int = 0) -> list[StockItem]:
    """Keep the items with stock above min_stock, in input order."""
    return [item for item in items if item.stock > min_stock]


def categories_of(items: Iterable[StockItem]) -> set[str]:
    """Return the categories of the items."""
    return {item.category for item in items}


def stock_value_by_category(items: Iterable[StockItem]) -> dict[str, float]:
    """Return the total stock value per category, categories sorted."""
    return _total_by_category(items, lambda item: item.stock_value)


def support_cost_by_category(items: Iterable[StockItem]) -> dict[str, float]:
    """Return the support cost of all units per category, categories sorted."""
    return _total_by_category(items, _support_cost_of_stock)


def total_support_cost(items: Iterable[StockItem]) -> float:
    """Return the support cost of all units."""
    return math.fsum(_support_cost_of_stock(item) for item in items)


def most_valuable(items: Iterable[StockItem]) -> StockItem | None:
    """Return the first item by ranking_key, or None without items."""
    return min(items, key=ranking_key, default=None)


def summarize(items: Iterable[StockItem]) -> StockSummary:
    """Select the items in stock and summarize them."""
    selected = select_in_stock(items)
    totals = stock_value_by_category(selected)
    top_item = most_valuable(selected)
    top_category = min(totals, key=lambda category: (-totals[category], category), default=None)
    return StockSummary(
        count=len(selected),
        categories=tuple(sorted(categories_of(selected))),
        # A frozen dataclass does not protect the content of a dict; the proxy does.
        value_by_category=MappingProxyType(totals),
        total_value=math.fsum(item.stock_value for item in selected),
        top_item_name=None if top_item is None else top_item.name,
        top_item_category=None if top_item is None else top_item.category,
        top_item_value=0.0 if top_item is None else top_item.stock_value,
        top_category=top_category,
        top_category_value=0.0 if top_category is None else totals[top_category],
    )


def _support_cost_of_stock(item: StockItem) -> float:
    return item.support_cost() * item.stock


def _total_by_category(
    items: Iterable[StockItem], term: Callable[[StockItem], float]
) -> dict[str, float]:
    terms: dict[str, list[float]] = {}
    for item in items:
        terms.setdefault(item.category, []).append(term(item))
    return {category: math.fsum(terms[category]) for category in sorted(terms)}
