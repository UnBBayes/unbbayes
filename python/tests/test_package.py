"""The package skeleton itself (#1354)."""

from __future__ import annotations

import tomllib
from pathlib import Path

import unbbayes


def test_version_matches_pyproject() -> None:
    pyproject = Path(__file__).resolve().parents[1] / "pyproject.toml"
    with pyproject.open("rb") as file:
        assert unbbayes.__version__ == tomllib.load(file)["project"]["version"]


def test_package_is_typed() -> None:
    assert (Path(unbbayes.__file__).parent / "py.typed").is_file()
