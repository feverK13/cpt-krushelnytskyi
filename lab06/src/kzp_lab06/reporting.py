"""Formatting and writing of the report."""

from pathlib import Path

from kzp_lab06.analysis import Summary
from kzp_lab06.errors import DataError

_NO_DATA = "немає даних"


def render_report(summary: Summary) -> str:
    """Return the report text with LF line ends and a final line break."""
    categories = [
        f"  {category}: {summary.value_by_category[category]:.2f}"
        for category in summary.categories
    ]
    top_record = _NO_DATA
    if summary.top_record is not None:
        record = summary.top_record
        top_record = f"{record['name']} ({record['category']}), {summary.top_record_value:.2f}"
    top_category = _NO_DATA
    if summary.top_category is not None:
        top_category = f"{summary.top_category}, {summary.top_category_value:.2f}"
    lines = [
        "Звіт про залишки товарів",
        f"Кількість товарів у наявності: {summary.count}",
        f"Категорій: {len(summary.categories)}",
        "Вартість запасу за категоріями:",
        *(categories or [f"  {_NO_DATA}"]),
        f"Найбільша вартість запасу, окремий товар: {top_record}",
        f"Найбільша вартість запасу, категорія: {top_category}",
    ]
    return "\n".join(lines) + "\n"


def write_report(summary: Summary, path: Path) -> None:
    """Write the report as UTF-8 with LF line ends, creating parent directories."""
    text = render_report(summary)
    try:
        path.parent.mkdir(parents=True, exist_ok=True)
        with path.open("w", encoding="utf-8", newline="\n") as file:
            file.write(text)
    except OSError as error:
        raise DataError(f"Не вдалося записати файл: {path}") from error
