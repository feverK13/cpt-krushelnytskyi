"""Selection, grouping and summary of the store records."""

from collections.abc import Callable, Sequence

Record = dict[str, object]

_FIELDS = ("name", "category", "price", "warranty", "stock")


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
