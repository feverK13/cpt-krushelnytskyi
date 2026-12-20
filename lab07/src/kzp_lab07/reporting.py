"""Formatting of the report and its writing through a temporary file."""

import os
from collections.abc import Mapping
from pathlib import Path
from types import TracebackType
from typing import Self

from kzp_lab07.errors import DataError
from kzp_lab07.models import StockSummary

_NO_DATA = "немає даних"


def render_report(summary: StockSummary) -> str:
    """Return the report text with LF line ends and a final line break."""
    categories = [
        f"  {category}: {summary.value_by_category[category]:.2f}"
        for category in summary.categories
    ]
    top_item = _NO_DATA
    if summary.top_item_name is not None:
        top_item = (
            f"{summary.top_item_name} ({summary.top_item_category}), {summary.top_item_value:.2f}"
        )
    top_category = _NO_DATA
    if summary.top_category is not None:
        top_category = f"{summary.top_category}, {summary.top_category_value:.2f}"
    lines = [
        "Звіт про залишки товарів",
        f"Кількість товарів у наявності: {summary.count}",
        f"Категорій: {len(summary.categories)}",
        "Вартість запасу за категоріями:",
        *(categories or [f"  {_NO_DATA}"]),
        f"Найбільша вартість запасу, окремий товар: {top_item}",
        f"Найбільша вартість запасу, категорія: {top_category}",
    ]
    return "\n".join(lines) + "\n"


def render_support_section(
    total_value: float, by_category: Mapping[str, float], total_support: float
) -> str:
    """Return the support section with LF line ends and a final line break."""
    categories = [f"  {category}: {value:.2f}" for category, value in by_category.items()]
    lines = [
        f"Загальна вартість складу: {total_value:.2f}",
        "Вартість підтримки за категоріями:",
        *(categories or [f"  {_NO_DATA}"]),
        f"Загальна вартість підтримки: {total_support:.2f}",
    ]
    return "\n".join(lines) + "\n"


def temporary_path(path: Path) -> Path:
    """Return the file that ReportWriter fills before it replaces the target."""
    # Not with_name: it raises ValueError for a path without a name, such as ".".
    return path.parent / f"{path.name}.tmp"


class ReportWriter:
    """Write into a temporary file and move it over the target only after a clean block."""

    def __init__(self, path: Path) -> None:
        self._path = path
        self._temporary = temporary_path(path)
        self._file = None

    @property
    def closed(self) -> bool:
        """Tell whether the file is closed."""
        return self._file is None or self._file.closed

    def __enter__(self) -> Self:
        self._path.parent.mkdir(parents=True, exist_ok=True)
        self._file = self._temporary.open("w", encoding="utf-8", newline="\n")
        return self

    def write(self, text: str) -> None:
        """Add the text to the report."""
        self._file.write(text)

    def __exit__(
        self,
        exc_type: type[BaseException] | None,
        exc: BaseException | None,
        traceback: TracebackType | None,
    ) -> bool:
        try:
            self._file.close()
            if exc_type is None:
                os.replace(self._temporary, self._path)
        finally:
            # After a successful replace there is nothing left to remove.
            self._temporary.unlink(missing_ok=True)
        return False


def write_report(text: str, path: Path) -> None:
    """Write the text as UTF-8 with LF line ends, or leave the target as it was."""
    try:
        with ReportWriter(path) as writer:
            writer.write(text)
    except OSError as error:
        raise DataError(f"Не вдалося записати файл: {path}") from error
