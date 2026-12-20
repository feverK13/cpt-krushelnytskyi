"""Smoke test for the package skeleton."""

from importlib.metadata import version

import kzp_lab07


def test_package_has_docstring():
    """The package imports and documents itself."""
    assert kzp_lab07.__doc__


def test_package_version():
    """The installed distribution reports the release version."""
    assert version("kzp-lab07") == "1.6.0"
