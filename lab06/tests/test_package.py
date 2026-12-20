"""Smoke test of the package skeleton."""

from importlib.metadata import version

import kzp_lab06


def test_package_has_docstring():
    """The package imports and has a docstring."""
    assert kzp_lab06.__doc__


def test_installed_version_is_the_release():
    """The installed metadata reports the released version."""
    assert version("kzp-lab06") == "1.5.0"
