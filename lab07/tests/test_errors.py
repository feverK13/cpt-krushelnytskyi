"""Tests of the DataError exception."""

import pytest

from kzp_lab07.errors import DataError


def test_data_error_is_a_value_error():
    """DataError can be handled as a ValueError."""
    assert issubclass(DataError, ValueError)


def test_data_error_keeps_its_message():
    """The message is available through str()."""
    assert str(DataError("Рядок 2: помилка розбору CSV")) == "Рядок 2: помилка розбору CSV"


def test_data_error_keeps_the_cause():
    """Raising from another exception keeps it as the cause."""
    original = OSError("disk")

    with pytest.raises(DataError) as caught:
        raise DataError("wrapped") from original

    assert caught.value.__cause__ is original
