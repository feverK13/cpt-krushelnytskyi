"""Tests of the CSV loader."""

import csv
from pathlib import Path

import pytest

from kzp_lab06.errors import DataError
from kzp_lab06.loader import EXPECTED_COLUMNS, load_records

SAMPLE = Path(__file__).parents[1] / "data" / "input.csv"
HEADER = "name,category,price,warranty,stock\n"


def write(tmp_path: Path, text: str) -> Path:
    """Write the exact bytes of the text to a CSV file."""
    path = tmp_path / "data.csv"
    path.write_bytes(text.encode("utf-8"))
    return path


def message_of(path: Path) -> str:
    """Return the message of the DataError raised for the file."""
    with pytest.raises(DataError) as caught:
        load_records(path)
    return str(caught.value)


def record(name, category, price, warranty, stock):
    """Build an expected record."""
    return dict(zip(EXPECTED_COLUMNS, (name, category, price, warranty, stock), strict=True))


def test_expected_columns():
    """The columns are listed in the file order."""
    assert EXPECTED_COLUMNS == ("name", "category", "price", "warranty", "stock")


def test_sample_file_loads_all_records():
    """The sample file gives nine records with typed values."""
    records = load_records(SAMPLE)

    assert len(records) == 9
    for item in records:
        assert [type(item[column]) for column in EXPECTED_COLUMNS] == [str, str, float, int, int]
    assert records[0] == record("Ноутбук A", "Ноутбуки", 30000.0, 24, 1)
    assert records[3] == record("Миша M, бездротова", "Миші", 800.0, 12, 50)
    assert records[6] == record("Чайник T", "Побутова техніка", 1500.5, 12, 8)
    assert records[1]["stock"] == 0
    assert records[8] == record("Чохол", "Аксесуари", 0.0, 0, 100)


def test_header_only_file_gives_no_records(tmp_path):
    """A file with the header only is valid and empty."""
    assert load_records(write(tmp_path, HEADER)) == []


def test_empty_file_is_rejected(tmp_path):
    """A file without a header is an error."""
    assert message_of(write(tmp_path, "")) == "Файл порожній: немає заголовка CSV"


@pytest.mark.parametrize(
    ("header", "details"),
    [
        ("name,category,price,warranty", "Відсутні стовпці: stock."),
        ("name,category,price,warranty,stock,color", "Зайві стовпці: color."),
        ("name,category,price,warranty,stock,stock", "Повторювані стовпці: stock."),
        (
            "name,price,price,b,a",
            "Відсутні стовпці: category, stock, warranty. Зайві стовпці: a, b."
            " Повторювані стовпці: price.",
        ),
    ],
)
def test_bad_header_is_rejected(tmp_path, header, details):
    """The message lists only the header problems that apply."""
    path = write(tmp_path, header + "\n")

    assert message_of(path) == f"Некоректний заголовок CSV. {details}"


def test_columns_are_matched_by_name(tmp_path):
    """A reordered header loads the same record."""
    path = write(tmp_path, "stock,warranty,price,category,name\n3,12,10.5,C,N\n")

    assert load_records(path) == [record("N", "C", 10.5, 12, 3)]


def test_crlf_file_loads_like_lf(tmp_path):
    """CRLF line endings give the same records."""
    path = write(tmp_path, SAMPLE.read_text(encoding="utf-8").replace("\n", "\r\n"))

    assert load_records(path) == load_records(SAMPLE)


@pytest.mark.parametrize(
    ("field", "name"),
    [
        ('"a, b"', "a, b"),
        ('"a ""b"""', 'a "b"'),
        ('"a\nb"', "a\nb"),
    ],
)
def test_quoted_name_is_read_whole(tmp_path, field, name):
    """Commas, quotes and line breaks survive inside a quoted field."""
    path = write(tmp_path, f"{HEADER}{field},C,1,2,3\n")

    assert load_records(path)[0]["name"] == name


def test_surrounding_spaces_are_stripped(tmp_path):
    """Values are stripped before the checks."""
    path = write(tmp_path, HEADER + "  N  , C ,  1.5 , 2 , 3 \n")

    assert load_records(path) == [record("N", "C", 1.5, 2, 3)]


@pytest.mark.parametrize(
    ("row", "message"),
    [
        ("N,C,abc,1,1", "поле price має бути числом"),
        ("N,C,nan,1,1", "поле price має бути скінченним числом"),
        ("N,C,inf,1,1", "поле price має бути скінченним числом"),
        ("N,C,1,1,1.5", "поле stock має бути цілим числом"),
        ("N,C,1,1,abc", "поле stock має бути цілим числом"),
        ("N,C,1,1.5,1", "поле warranty має бути цілим числом"),
        ("N,C,-0.5,1,1", "поле price не може бути від'ємним"),
        ("N,C,1,-1,1", "поле warranty не може бути від'ємним"),
        ("N,C,1,1,-1", "поле stock не може бути від'ємним"),
        ("  ,C,1,1,1", "поле name не може бути порожнім"),
        ("N,,1,1,1", "поле category не може бути порожнім"),
        ("N,C,1,1", "відсутнє значення поля stock"),
        ("N,C,,1,1", "відсутнє значення поля price"),
        ("N,C,1,1,1,extra", "зайві значення після поля stock"),
    ],
)
def test_bad_row_is_rejected_with_line_and_field(tmp_path, row, message):
    """The message names the line and the field."""
    path = write(tmp_path, f"{HEADER}{row}\n")

    assert message_of(path) == f"Рядок 2: {message}"


def test_line_number_counts_blank_lines(tmp_path):
    """Skipped blank lines still count as file lines."""
    path = write(tmp_path, HEADER + "N,C,1,1,1\n\n\nN,C,x,1,1\n")

    assert message_of(path) == "Рядок 5: поле price має бути числом"


def test_line_number_of_multiline_record_is_its_last_line(tmp_path):
    """A record with a quoted line break reports its last physical line."""
    path = write(tmp_path, HEADER + '"a\nb",C,x,1,1\n')

    assert message_of(path) == "Рядок 3: поле price має бути числом"


def test_first_bad_row_stops_the_load(tmp_path):
    """Later bad rows are not reported."""
    path = write(tmp_path, HEADER + "N,C,1,1,1\nN,C,x,1,1\n,C,1,1,1\n")

    assert message_of(path) == "Рядок 3: поле price має бути числом"


@pytest.mark.parametrize("row", ["N,C,abc,1,1", "N,C,1,1,1.5"])
def test_number_error_keeps_the_cause(tmp_path, row):
    """The conversion error is chained."""
    with pytest.raises(DataError) as caught:
        load_records(write(tmp_path, f"{HEADER}{row}\n"))

    assert isinstance(caught.value.__cause__, ValueError)


@pytest.mark.parametrize("text", [HEADER + '"N,C,1,1,1\n', HEADER + '"N"x,C,1,1,1\n'])
def test_broken_quoting_is_a_parse_error(tmp_path, text):
    """Malformed CSV is reported with the parser error as the cause."""
    with pytest.raises(DataError) as caught:
        load_records(write(tmp_path, text))

    assert str(caught.value) == "Рядок 2: помилка розбору CSV"
    assert isinstance(caught.value.__cause__, csv.Error)


HUGE = "1" + "0" * 400
TOO_LARGE = "Рядок 2: вартість запасу (price * stock) виходить за межі допустимих значень"


def test_infinite_stock_value_is_rejected(tmp_path):
    """A product that becomes infinite is an error without a cause."""
    with pytest.raises(DataError) as caught:
        load_records(write(tmp_path, f"{HEADER}N,C,1e308,1,10\n"))

    assert str(caught.value) == TOO_LARGE
    assert caught.value.__cause__ is None


@pytest.mark.parametrize("price", ["1", "0"])
def test_stock_too_large_for_float_is_rejected(tmp_path, price):
    """A huge stock overflows the multiplication, even with a zero price."""
    with pytest.raises(DataError) as caught:
        load_records(write(tmp_path, f"{HEADER}N,C,{price},1,{HUGE}\n"))

    assert str(caught.value) == TOO_LARGE
    assert isinstance(caught.value.__cause__, OverflowError)
    assert str(caught.value.__cause__) == "int too large to convert to float"


def test_huge_warranty_is_not_part_of_the_stock_value(tmp_path):
    """Warranty does not take part in the check."""
    assert load_records(write(tmp_path, f"{HEADER}N,C,2.5,{HUGE},4\n"))[0]["stock"] == 4


def test_broken_header_is_a_parse_error(tmp_path):
    """A parse error in the header reports the first line."""
    path = write(tmp_path, '"name"x,category\n')

    assert message_of(path) == "Рядок 1: помилка розбору CSV"


@pytest.mark.parametrize("name", ["missing.csv", "."])
def test_unreadable_path_is_rejected(tmp_path, name):
    """A missing file and a directory are reported with the OS error as the cause."""
    path = tmp_path / name

    with pytest.raises(DataError) as caught:
        load_records(path)

    assert str(caught.value) == f"Не вдалося прочитати файл: {path}"
    assert isinstance(caught.value.__cause__, OSError)


def test_invalid_utf8_is_rejected(tmp_path):
    """Bytes in another encoding are reported as not UTF-8."""
    path = tmp_path / "data.csv"
    path.write_bytes(HEADER.encode("utf-8") + "Миша,C,1,1,1\n".encode("cp1251"))

    with pytest.raises(DataError) as caught:
        load_records(path)

    assert str(caught.value) == f"Файл не є коректним UTF-8: {path}"
    assert isinstance(caught.value.__cause__, UnicodeDecodeError)


@pytest.mark.parametrize("row", ["N,C,1,1,1", "N,C,x,1,1"])
def test_input_file_is_not_modified(tmp_path, row):
    """The bytes of the input stay the same after success and failure."""
    path = write(tmp_path, f"{HEADER}{row}\r\n")
    before = path.read_bytes()

    try:
        load_records(path)
    except DataError:
        pass

    assert path.read_bytes() == before
