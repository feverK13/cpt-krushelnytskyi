"""Tests of the command line interface."""

import os
import subprocess
import sys
from pathlib import Path

import pytest
from test_reporting import EMPTY_REPORT, SAMPLE, SAMPLE_REPORT

from kzp_lab06 import cli
from kzp_lab06.cli import main

HEADER = "name,category,price,warranty,stock\n"
SAME_FILE = "Помилка: вхідний і вихідний файли збігаються\n"


def write_csv(tmp_path: Path, text: str) -> Path:
    """Write an input file."""
    path = tmp_path / "data.csv"
    path.write_bytes(text.encode("utf-8"))
    return path


def test_sample_file_gives_the_golden_report(tmp_path, capsys):
    """The report is written and the input stays unchanged."""
    output = tmp_path / "report.txt"
    before = SAMPLE.read_bytes()

    code = main([str(SAMPLE), str(output)])

    assert code == 0
    assert capsys.readouterr() == (f"Звіт записано: {output}\n", "")
    assert output.read_bytes() == SAMPLE_REPORT.encode("utf-8")
    assert SAMPLE.read_bytes() == before


def test_header_only_input_gives_the_empty_report(tmp_path):
    """No records is not an error."""
    output = tmp_path / "report.txt"

    assert main([str(write_csv(tmp_path, HEADER)), str(output)]) == 0
    assert output.read_text(encoding="utf-8") == EMPTY_REPORT


@pytest.mark.parametrize(
    ("text", "message"),
    [
        (HEADER + "N,C,x,1,1\n", "Помилка: Рядок 2: поле price має бути числом\n"),
        ("", "Помилка: Файл порожній: немає заголовка CSV\n"),
    ],
)
def test_bad_input_gives_code_2_and_no_report(tmp_path, capsys, text, message):
    """A data error is reported on stderr and nothing is written."""
    output = tmp_path / "report.txt"

    code = main([str(write_csv(tmp_path, text)), str(output)])

    assert code == 2
    assert capsys.readouterr() == ("", message)
    assert not output.exists()


def test_missing_input_gives_code_2(tmp_path, capsys):
    """A missing input file is a data error."""
    path = tmp_path / "missing.csv"

    assert main([str(path), str(tmp_path / "report.txt")]) == 2
    assert capsys.readouterr().err == f"Помилка: Не вдалося прочитати файл: {path}\n"


def test_same_input_and_output_are_rejected(tmp_path, capsys):
    """The input is not overwritten."""
    path = write_csv(tmp_path, HEADER + "N,C,1,1,1\n")
    before = path.read_bytes()

    assert main([str(path), str(path)]) == 2
    assert capsys.readouterr() == ("", SAME_FILE)
    assert path.read_bytes() == before


def test_same_file_by_relative_and_absolute_path(tmp_path, monkeypatch, capsys):
    """Paths are compared after resolving."""
    path = write_csv(tmp_path, HEADER)
    monkeypatch.chdir(tmp_path)

    assert main([str(path), "data.csv"]) == 2
    assert capsys.readouterr().err == SAME_FILE
    assert path.read_text(encoding="utf-8") == HEADER


def test_hard_link_to_the_input_is_rejected(tmp_path, capsys):
    """Another name of the input file is not overwritten either."""
    path = write_csv(tmp_path, HEADER)
    link = tmp_path / "link.csv"
    os.link(path, link)

    assert main([str(path), str(link)]) == 2
    assert capsys.readouterr().err == SAME_FILE
    assert path.read_text(encoding="utf-8") == HEADER


def test_directory_as_output_gives_code_2(tmp_path, capsys):
    """An unwritable output is a data error."""
    assert main([str(SAMPLE), str(tmp_path)]) == 2
    assert capsys.readouterr().err == f"Помилка: Не вдалося записати файл: {tmp_path}\n"


@pytest.mark.parametrize("argv", [[], ["only-input"], ["a", "b", "c"]])
def test_wrong_number_of_arguments_exits_with_2(argv):
    """argparse handles argument errors."""
    with pytest.raises(SystemExit) as caught:
        main(argv)

    assert caught.value.code == 2


def test_version_is_printed(capsys):
    """--version shows the program name and version."""
    with pytest.raises(SystemExit) as caught:
        main(["--version"])

    assert caught.value.code == 0
    assert capsys.readouterr().out.startswith("kzp-lab06 ")


def test_unexpected_exception_gives_code_1(tmp_path, monkeypatch, capsys):
    """The top-level handler reports the type and message."""

    def boom(records):
        raise RuntimeError("boom")

    monkeypatch.setattr(cli, "summarize", boom)

    assert main([str(SAMPLE), str(tmp_path / "report.txt")]) == 1
    assert capsys.readouterr() == ("", "Неочікувана помилка: RuntimeError: boom\n")


@pytest.mark.parametrize("position", [0, 2], ids=["before", "after"])
def test_stream_option_gives_the_golden_report(tmp_path, capsys, position):
    """Streaming writes the same bytes, wherever the flag stands."""
    output = tmp_path / "report.txt"
    argv = [str(SAMPLE), str(output)]
    argv.insert(position, "--stream")

    assert main(argv) == 0
    assert capsys.readouterr() == (f"Звіт записано: {output}\n", "")
    assert output.read_bytes() == SAMPLE_REPORT.encode("utf-8")


def test_stream_option_does_not_load_all_records(tmp_path, monkeypatch):
    """The basic path is not used with --stream."""

    def boom(path):
        raise AssertionError("load_records was called")

    monkeypatch.setattr(cli, "load_records", boom)

    assert main(["--stream", str(SAMPLE), str(tmp_path / "report.txt")]) == 0


def test_stream_option_reports_bad_input_alike(tmp_path, capsys):
    """A bad row after a good one gives code 2 and no report."""
    path = write_csv(tmp_path, HEADER + "N,C,1,1,1\nN,C,x,1,1\n")
    output = tmp_path / "report.txt"

    assert main(["--stream", str(path), str(output)]) == 2
    assert capsys.readouterr() == ("", "Помилка: Рядок 3: поле price має бути числом\n")
    assert not output.exists()


def test_stream_option_rejects_the_same_file(tmp_path, capsys):
    """The input is not overwritten in streaming mode either."""
    path = write_csv(tmp_path, HEADER)

    assert main(["--stream", str(path), str(path)]) == 2
    assert capsys.readouterr() == ("", SAME_FILE)


@pytest.mark.parametrize("rows", ["", "N,C,1,1,0\nM,D,2,1,0\n"], ids=["header-only", "no-stock"])
def test_stream_option_gives_the_same_empty_report(tmp_path, rows):
    """Both modes write the same bytes when nothing is selected."""
    path = write_csv(tmp_path, HEADER + rows)
    basic = tmp_path / "basic.txt"
    stream = tmp_path / "stream.txt"

    assert main([str(path), str(basic)]) == 0
    assert main(["--stream", str(path), str(stream)]) == 0
    assert stream.read_bytes() == basic.read_bytes() == EMPTY_REPORT.encode("utf-8")


def test_help_mentions_the_stream_option(capsys):
    """-h describes --stream."""
    with pytest.raises(SystemExit) as caught:
        main(["-h"])

    assert caught.value.code == 0
    text = " ".join(capsys.readouterr().out.split())
    assert "--stream обробляти файл потоково, без завантаження всіх записів у пам'ять" in text


def test_module_run_writes_utf8_to_a_non_utf8_console(tmp_path):
    """python -m kzp_lab06 prints Cyrillic even if the console encoding is cp1251."""
    output = tmp_path / "звіт з пробілом.txt"

    result = subprocess.run(
        [sys.executable, "-m", "kzp_lab06", str(SAMPLE), str(output)],
        capture_output=True,
        encoding="utf-8",
        env={**os.environ, "PYTHONIOENCODING": "cp1251"},
        check=False,
    )

    assert (result.returncode, result.stdout, result.stderr) == (
        0,
        f"Звіт записано: {output}\n",
        "",
    )
    assert output.read_bytes() == SAMPLE_REPORT.encode("utf-8")
