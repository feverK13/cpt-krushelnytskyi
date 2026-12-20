"""Tests of the row generator and the single-pass summary."""

import inspect
import random

import pytest
from test_loader import HEADER, HUGE, SAMPLE, TOO_LARGE, record, write

from kzp_lab06.analysis import summarize, summarize_stream
from kzp_lab06.errors import DataError
from kzp_lab06.loader import iter_records, load_records
from kzp_lab06.reporting import render_report


def assert_same_summary(records):
    """The single pass and the basic path give the same summary and report."""
    expected = summarize(records)
    actual = summarize_stream(iter(records))

    assert actual == expected
    assert render_report(actual) == render_report(expected)
    return actual


def test_summarize_stream_of_the_sample():
    """The sample gives the same tops as the basic path."""
    summary = assert_same_summary(load_records(SAMPLE))

    assert summary.count == 8
    assert summary.top_record["name"] == "Миша M, бездротова"
    assert summary.top_category == "Побутова техніка"


@pytest.mark.parametrize(
    "records",
    [
        [],
        [record("N", "C", 1.0, 1, 0), record("M", "D", 2.0, 1, 0)],
        [record("N", "C", 1.5, 1, 3)],
        [record("B", "C", 5.0, 1, 2), record("A", "C", 10.0, 1, 1)],
        [record("N", "D", 10.0, 1, 1), record("N", "C", 10.0, 1, 1)],
        [record("N", "C", 0.0, 1, 1), record("M", "B", 0.0, 1, 1)],
    ],
    ids=["empty", "all-out-of-stock", "one", "name-tie", "category-tie", "zero-values"],
)
def test_summarize_stream_equals_summarize(records):
    """Edge cases and ties are resolved as in the basic path."""
    assert_same_summary(records)


def test_summarize_stream_adds_fractional_prices_like_fsum():
    """The totals are the same floats, not merely close ones."""
    records = [record(f"N{number}", "C", 0.1, 1, 1) for number in range(10)]

    assert assert_same_summary(records).value_by_category == {"C": 1.0}


def test_summarize_stream_equals_summarize_on_random_records():
    """A fixed seed gives a repeatable mix of categories and stocks."""
    generator = random.Random(12345)
    records = [
        record(
            f"N{generator.randrange(50)}",
            f"C{generator.randrange(5)}",
            generator.randrange(100_000) / 100,
            12,
            generator.randrange(21),
        )
        for _ in range(300)
    ]

    assert_same_summary(records)


def test_summarize_stream_reads_a_generator_once():
    """The input is consumed in a single pass."""
    records = (item for item in load_records(SAMPLE))

    assert summarize_stream(records) == summarize(load_records(SAMPLE))
    assert next(records, None) is None


def test_an_overflowing_category_total_fails_in_both_paths():
    """Each value is finite, their sum is not."""
    records = [record("N", "C", 1e308, 1, 1), record("M", "C", 1e308, 1, 1)]

    with pytest.raises(OverflowError):
        summarize(records)
    with pytest.raises(OverflowError):
        summarize_stream(records)


def test_iter_records_gives_the_same_rows_as_load_records():
    """Both functions read the sample file alike."""
    assert list(iter_records(SAMPLE)) == load_records(SAMPLE)


def test_iter_records_is_a_generator():
    """The rows are produced on demand."""
    records = iter_records(SAMPLE)

    assert inspect.isgenerator(records)
    records.close()


def test_a_bad_row_fails_only_when_it_is_requested(tmp_path):
    """The rows before the bad one are already delivered."""
    records = iter_records(write(tmp_path, HEADER + "N,C,1,1,1\nN,C,x,1,1\n"))

    assert next(records)["name"] == "N"
    with pytest.raises(DataError) as caught:
        next(records)

    assert str(caught.value) == "Рядок 3: поле price має бути числом"


@pytest.mark.parametrize(
    ("text", "message"),
    [
        ("", "Файл порожній: немає заголовка CSV"),
        ("name,category,price,warranty\n", "Некоректний заголовок CSV. Відсутні стовпці: stock."),
        (HEADER + "N,C,abc,1,1\n", "Рядок 2: поле price має бути числом"),
        (HEADER + "N,C,1,1,1,extra\n", "Рядок 2: зайві значення після поля stock"),
        (HEADER + f"N,C,1,1,{HUGE}\n", TOO_LARGE),
        (HEADER + '"N,C,1,1,1\n', "Рядок 2: помилка розбору CSV"),
    ],
)
def test_iter_records_reports_the_loader_messages(tmp_path, text, message):
    """The messages do not depend on how the file is read."""
    with pytest.raises(DataError) as caught:
        list(iter_records(write(tmp_path, text)))

    assert str(caught.value) == message


def test_iter_records_rejects_invalid_utf8(tmp_path):
    """Bytes in another encoding keep the decode error as the cause."""
    path = tmp_path / "data.csv"
    path.write_bytes(HEADER.encode("utf-8") + "Миша,C,1,1,1\n".encode("cp1251"))

    with pytest.raises(DataError) as caught:
        list(iter_records(path))

    assert str(caught.value) == f"Файл не є коректним UTF-8: {path}"
    assert isinstance(caught.value.__cause__, UnicodeDecodeError)


def test_iter_records_rejects_a_missing_file(tmp_path):
    """The file is opened on the first request, and the OS error is the cause."""
    path = tmp_path / "missing.csv"
    records = iter_records(path)

    with pytest.raises(DataError) as caught:
        next(records)

    assert str(caught.value) == f"Не вдалося прочитати файл: {path}"
    assert isinstance(caught.value.__cause__, OSError)


def test_closing_the_generator_early_closes_the_file(tmp_path):
    """An abandoned read does not keep the file open."""
    path = write(tmp_path, HEADER + "N,C,1,1,1\nN,C,1,1,1\n")
    records = iter_records(path)
    next(records)

    records.close()

    # Windows refuses to delete an open file.
    path.unlink()
    assert list(records) == []
