"""Tests of the command line interface."""

import os
import subprocess
import sys
from pathlib import Path

import pytest
from test_reporting import EMPTY_REPORT, LEGACY, SAMPLE, SAMPLE_REPORT, SAMPLE_SUPPORT

from kzp_lab07 import cli
from kzp_lab07.cli import main

DATA = SAMPLE.parent
HEADER = "name,category,price,warranty,stock\n"
SAME_FILE = "Помилка: вхідний і вихідний файли збігаються\n"


def write_csv(tmp_path: Path, text: str, name: str = "data.csv") -> Path:
    """Write an input file."""
    path = tmp_path / name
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


@pytest.mark.parametrize("options", [[], ["--support"]], ids=["default", "support"])
@pytest.mark.parametrize(
    ("text", "message"),
    [
        (HEADER + "N,C,x,1,1\n", "Помилка: Рядок 2: поле price має бути числом\n"),
        ("", "Помилка: Файл порожній: немає заголовка CSV\n"),
    ],
)
def test_bad_input_gives_code_2_and_no_report(tmp_path, capsys, options, text, message):
    """A data error is reported on stderr and nothing is written."""
    output = tmp_path / "report.txt"
    source = write_csv(tmp_path, text)

    code = main([str(source), str(output), *options])

    assert code == 2
    assert capsys.readouterr() == ("", message)
    assert list(tmp_path.iterdir()) == [source]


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


def test_input_used_as_the_temporary_file_is_rejected(tmp_path, capsys):
    """An input named like the temporary file of the output is not destroyed."""
    path = write_csv(tmp_path, HEADER, "report.txt.tmp")

    assert main([str(path), str(tmp_path / "report.txt")]) == 2
    assert capsys.readouterr().err == SAME_FILE
    assert path.read_text(encoding="utf-8") == HEADER


def test_directory_as_output_gives_code_2(tmp_path, capsys):
    """An unwritable output is a data error."""
    target = tmp_path / "directory"
    target.mkdir()

    assert main([str(SAMPLE), str(target)]) == 2
    assert capsys.readouterr().err == f"Помилка: Не вдалося записати файл: {target}\n"


@pytest.mark.parametrize("argv", [[], ["only-input"], ["a", "b", "c"], ["a", "b", "--stream"]])
def test_wrong_arguments_exit_with_2(argv):
    """argparse handles argument errors; --stream is gone."""
    with pytest.raises(SystemExit) as caught:
        main(argv)

    assert caught.value.code == 2


def test_version_is_printed(capsys):
    """--version shows the program name and version."""
    with pytest.raises(SystemExit) as caught:
        main(["--version"])

    assert caught.value.code == 0
    assert capsys.readouterr().out.startswith("kzp-lab07 ")


def test_help_mentions_the_support_option(capsys):
    """-h describes --support."""
    with pytest.raises(SystemExit) as caught:
        main(["-h"])

    assert caught.value.code == 0
    text = " ".join(capsys.readouterr().out.split())
    assert "--support додати вартість складу та вартість підтримки" in text


def test_unexpected_exception_gives_code_1(tmp_path, monkeypatch, capsys):
    """The top-level handler reports the type and message."""

    def boom(products):
        raise RuntimeError("boom")

    monkeypatch.setattr(cli, "summarize", boom)

    assert main([str(SAMPLE), str(tmp_path / "report.txt")]) == 1
    assert capsys.readouterr() == ("", "Неочікувана помилка: RuntimeError: boom\n")


@pytest.mark.parametrize("position", [0, 1, 2], ids=["before", "between", "after"])
def test_support_option_appends_the_section(tmp_path, position):
    """The default report stays, then a blank line and the section."""
    output = tmp_path / "report.txt"
    argv = [str(SAMPLE), str(output)]
    argv.insert(position, "--support")

    assert main(argv) == 0
    assert output.read_bytes() == f"{SAMPLE_REPORT}\n{SAMPLE_SUPPORT}".encode()


def test_huge_warranty_fails_only_with_support(tmp_path, capsys):
    """The known limit is reported as an unexpected error and writes nothing."""
    source = write_csv(tmp_path, f"{HEADER}N,C,1,1{'0' * 400},1\n")
    output = tmp_path / "report.txt"

    assert main([str(source), str(output), "--support"]) == 1
    assert capsys.readouterr().err.startswith("Неочікувана помилка: OverflowError: ")
    assert not output.exists()
    assert main([str(source), str(output)]) == 0


def test_invalid_fixture_gives_code_2(tmp_path, capsys):
    """The invalid sample names its third line and writes nothing."""
    output = tmp_path / "report.txt"

    assert main([str(DATA / "invalid.csv"), str(output)]) == 2
    assert capsys.readouterr().err == "Помилка: Рядок 3: поле price має бути числом\n"
    assert not output.exists()


@pytest.mark.parametrize(
    ("name", "expected"),
    [
        ("input.csv", LEGACY.read_bytes()),
        ("all-out-of-stock.csv", EMPTY_REPORT.encode("utf-8")),
    ],
)
def test_fixture_gives_the_expected_report(tmp_path, name, expected):
    """The sample files give the reports of Lab 6."""
    output = tmp_path / "report.txt"

    assert main([str(DATA / name), str(output)]) == 0
    assert output.read_bytes() == expected


def test_module_run_writes_utf8_to_a_non_utf8_console(tmp_path):
    """python -m kzp_lab07 prints Cyrillic even if the console encoding is cp1251."""
    output = tmp_path / "звіт з пробілом.txt"

    result = subprocess.run(
        [sys.executable, "-m", "kzp_lab07", str(SAMPLE), str(output)],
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
