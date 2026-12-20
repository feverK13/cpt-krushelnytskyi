"""Reading of the store CSV into product objects."""

import csv
import math
from collections import Counter
from collections.abc import Sequence
from pathlib import Path

from kzp_lab07.errors import DataError
from kzp_lab07.models import Laptop, Peripheral, Product

EXPECTED_COLUMNS = ("name", "category", "price", "warranty", "stock")
LAPTOP_CATEGORY = "Ноутбуки"


def make_product(name: str, category: str, price: float, warranty: int, stock: int) -> Product:
    """Build a Laptop for the laptop category and a Peripheral for any other."""
    subtype = Laptop if category == LAPTOP_CATEGORY else Peripheral
    return subtype(name, category, price, warranty, stock)


def load_products(path: Path) -> list[Product]:
    """Return the validated products; a multi-line record is reported by its last physical line."""
    try:
        with path.open("r", encoding="utf-8", newline="") as file:
            reader = csv.DictReader(file, strict=True)
            try:
                _check_header(reader.fieldnames)
                return [_parse_row(row, reader.line_num) for row in reader]
            except csv.Error as error:
                # DictReader.line_num is not updated when the underlying reader raises.
                line = reader.reader.line_num
                raise DataError(f"Рядок {line}: помилка розбору CSV") from error
    except UnicodeDecodeError as error:
        raise DataError(f"Файл не є коректним UTF-8: {path}") from error
    except OSError as error:
        raise DataError(f"Не вдалося прочитати файл: {path}") from error


def _check_header(columns: Sequence[str] | None) -> None:
    if columns is None:
        raise DataError("Файл порожній: немає заголовка CSV")
    problems = {
        "Відсутні стовпці": set(EXPECTED_COLUMNS) - set(columns),
        "Зайві стовпці": set(columns) - set(EXPECTED_COLUMNS),
        "Повторювані стовпці": {name for name, count in Counter(columns).items() if count > 1},
    }
    details = "".join(
        f" {title}: {', '.join(sorted(names))}." for title, names in problems.items() if names
    )
    if details:
        raise DataError(f"Некоректний заголовок CSV.{details}")


def _parse_row(row: dict, line: int) -> Product:
    # DictReader adds surplus values under the None key, right after the last column.
    if None in row:
        raise DataError(f"Рядок {line}: зайві значення після поля {list(row)[-2]}")
    name = _value(row, "name", line)
    category = _value(row, "category", line)
    price = _number_text(row, "price", line)
    warranty = _number_text(row, "warranty", line)
    stock = _number_text(row, "stock", line)
    try:
        product = make_product(
            name,
            category,
            _converted(price, float),
            _converted(warranty, int),
            _converted(stock, int),
        )
    except ValueError as error:
        raise DataError(f"Рядок {line}: {error}") from error
    _check_stock_value(product, line)
    return product


def _converted(text: str, kind: type[float] | type[int]) -> float | int | str:
    try:
        return kind(text)
    except ValueError:
        # The model rejects a string with the right message and keeps the order of the checks.
        return text


def _check_stock_value(product: Product, line: int) -> None:
    message = f"Рядок {line}: вартість запасу (price * stock) виходить за межі допустимих значень"
    try:
        value = product.stock_value
    except OverflowError as error:
        raise DataError(message) from error
    if not math.isfinite(value):
        raise DataError(message)


def _value(row: dict, field: str, line: int) -> str:
    if row[field] is None:
        raise DataError(f"Рядок {line}: відсутнє значення поля {field}")
    return row[field].strip()


def _number_text(row: dict, field: str, line: int) -> str:
    value = _value(row, field, line)
    if not value:
        raise DataError(f"Рядок {line}: відсутнє значення поля {field}")
    return value
