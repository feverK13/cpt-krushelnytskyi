"""Reading and validation of the store CSV."""

import csv
import math
from collections import Counter
from collections.abc import Iterator, Sequence
from pathlib import Path

from kzp_lab06.errors import DataError

EXPECTED_COLUMNS = ("name", "category", "price", "warranty", "stock")


def load_records(path: Path) -> list[dict[str, object]]:
    """Return the validated rows; a multi-line record is reported by its last physical line."""
    return list(iter_records(path))


def iter_records(path: Path) -> Iterator[dict[str, object]]:
    """Yield the validated rows one by one; the file stays open until the generator ends."""
    try:
        with path.open("r", encoding="utf-8", newline="") as file:
            reader = csv.DictReader(file, strict=True)
            try:
                _check_header(reader.fieldnames)
                for row in reader:
                    yield _parse_row(row, reader.line_num)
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


def _parse_row(row: dict, line: int) -> dict[str, object]:
    # DictReader adds surplus values under the None key, right after the last column.
    if None in row:
        raise DataError(f"Рядок {line}: зайві значення після поля {list(row)[-2]}")
    record = {
        "name": _text(row, "name", line),
        "category": _text(row, "category", line),
        "price": _price(row, line),
        "warranty": _whole(row, "warranty", line),
        "stock": _whole(row, "stock", line),
    }
    _check_stock_value(record["price"], record["stock"], line)
    return record


def _check_stock_value(price: float, stock: int, line: int) -> None:
    message = f"Рядок {line}: вартість запасу (price * stock) виходить за межі допустимих значень"
    try:
        value = price * stock
    except OverflowError as error:
        raise DataError(message) from error
    if not math.isfinite(value):
        raise DataError(message)


def _value(row: dict, field: str, line: int) -> str:
    if row[field] is None:
        raise DataError(f"Рядок {line}: відсутнє значення поля {field}")
    return row[field].strip()


def _text(row: dict, field: str, line: int) -> str:
    value = _value(row, field, line)
    if not value:
        raise DataError(f"Рядок {line}: поле {field} не може бути порожнім")
    return value


def _number_text(row: dict, field: str, line: int) -> str:
    value = _value(row, field, line)
    if not value:
        raise DataError(f"Рядок {line}: відсутнє значення поля {field}")
    return value


def _price(row: dict, line: int) -> float:
    text = _number_text(row, "price", line)
    try:
        price = float(text)
    except ValueError as error:
        raise DataError(f"Рядок {line}: поле price має бути числом") from error
    if not math.isfinite(price):
        raise DataError(f"Рядок {line}: поле price має бути скінченним числом")
    return _not_negative(price, "price", line)


def _whole(row: dict, field: str, line: int) -> int:
    text = _number_text(row, field, line)
    try:
        number = int(text)
    except ValueError as error:
        raise DataError(f"Рядок {line}: поле {field} має бути цілим числом") from error
    return _not_negative(number, field, line)


def _not_negative(number, field: str, line: int):
    if number < 0:
        raise DataError(f"Рядок {line}: поле {field} не може бути від'ємним")
    return number
