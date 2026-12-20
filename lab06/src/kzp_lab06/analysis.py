"""Selection, grouping and summary of the store records."""

import math
from collections import defaultdict
from collections.abc import Callable, Iterable, Sequence
from dataclasses import dataclass
from fractions import Fraction

Record = dict[str, object]

_FIELDS = ("name", "category", "price", "warranty", "stock")


@dataclass(frozen=True)
class Summary:
    """Result of the analysis of the records in stock."""

    count: int
    categories: tuple[str, ...]
    value_by_category: dict[str, float]
    top_record: Record | None
    top_record_value: float
    top_category: str | None
    top_category_value: float


def select_records(
    records: Sequence[Record],
    min_stock: int = 0,
    *predicates: Callable[[Record], bool],
    **equals: object,
) -> list[Record]:
    """Keep records with stock above min_stock that match every predicate and field value."""
    for name in equals:
        if name not in _FIELDS:
            raise ValueError(f"Unknown field: {name}")
    return [
        record
        for record in records
        if record["stock"] > min_stock
        and all(predicate(record) for predicate in predicates)
        and all(record[name] == value for name, value in equals.items())
    ]


def categories_of(records: Iterable[Record]) -> set[str]:
    """Return the categories of the records."""
    return {record["category"] for record in records}


def stock_value(record: Record) -> float:
    """Return price multiplied by stock."""
    return record["price"] * record["stock"]


def stock_value_by_category(records: Iterable[Record]) -> dict[str, float]:
    """Return the total stock value per category, categories sorted."""
    values: defaultdict[str, list[float]] = defaultdict(list)
    for record in records:
        values[record["category"]].append(stock_value(record))
    return {category: math.fsum(values[category]) for category in sorted(values)}


def summarize(records: Sequence[Record]) -> Summary:
    """Select the records in stock and summarize them."""
    selected = select_records(records)
    totals = stock_value_by_category(selected)
    top_record = min(
        selected,
        key=lambda record: (-stock_value(record), record["name"], record["category"]),
        default=None,
    )
    top_category = min(totals, key=lambda category: (-totals[category], category), default=None)
    return Summary(
        count=len(selected),
        categories=tuple(sorted(categories_of(selected))),
        value_by_category=totals,
        top_record=top_record,
        top_record_value=0.0 if top_record is None else stock_value(top_record),
        top_category=top_category,
        top_category_value=0.0 if top_category is None else totals[top_category],
    )


def summarize_stream(records: Iterable[Record]) -> Summary:
    """Summarize the records in stock in one pass, without keeping them."""
    count = 0
    exact: defaultdict[str, Fraction] = defaultdict(Fraction)
    top_key = None
    top_record = None
    for record in records:
        if record["stock"] <= 0:
            continue
        count += 1
        value = stock_value(record)
        # An exact total rounds to the same float as math.fsum over all the values.
        exact[record["category"]] += Fraction(value)
        key = (-value, record["name"], record["category"])
        if top_key is None or key < top_key:
            top_key, top_record = key, record
    totals = {category: float(exact[category]) for category in sorted(exact)}
    top_category = min(totals, key=lambda category: (-totals[category], category), default=None)
    return Summary(
        count=count,
        categories=tuple(totals),
        value_by_category=totals,
        top_record=top_record,
        top_record_value=0.0 if top_record is None else stock_value(top_record),
        top_category=top_category,
        top_category_value=0.0 if top_category is None else totals[top_category],
    )
