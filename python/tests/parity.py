"""Reads the shared parity corpus (``testdata/parity/``, format version 1; issue #1321).

The same rules as the Java runner (``src/test/java/unbbayes/parity/ParityCorpus.java``), so a case
that one side accepts the other accepts too. The comparison is

    |actual - expected| <= tolerance * max(1, |expected|)

(absolute for probabilities, relative for large expected utilities). The pytest runner over the
client (#1355) feeds the client's results to :func:`compare`; until then the tests check the corpus
itself.
"""

from __future__ import annotations

import json
import math
import os
from pathlib import Path
from typing import Any

#: The corpus format this reader understands.
FORMAT = 1

#: The tolerance of a case that gives none.
DEFAULT_TOLERANCE = 1e-9

#: Where a case's expected numbers came from.
SOURCES = frozenset({"engine", "hand"})

_KEYS = frozenset(
    {
        "format",
        "id",
        "description",
        "network",
        "evidence",
        "tolerance",
        "source",
        "checked",
        "expected",
    }
)
_EXPECTED_KEYS = frozenset({"beliefs", "probabilityOfEvidence", "expectedUtilities"})


class CorpusError(ValueError):
    """A case file that does not follow the format."""


def repo_root() -> Path:
    """The repository root: two levels above this package's ``tests`` folder."""
    return Path(__file__).resolve().parents[2]


def corpus_dir() -> Path:
    """``UNBBAYES_PARITY_DIR`` if set, else ``testdata/parity`` under the repository root."""
    override = os.environ.get("UNBBAYES_PARITY_DIR")
    return Path(override).resolve() if override else repo_root() / "testdata" / "parity"


def network_root() -> Path:
    """The folder that case ``network`` paths are relative to: the repository root.

    With ``UNBBAYES_PARITY_DIR`` set, that is two levels above the corpus folder, matching
    the repository's own ``testdata/parity`` layout.
    """
    return corpus_dir().parents[1]


def case_files() -> list[Path]:
    """Every ``cases/*.json``, sorted by name. Raises when the folder is missing."""
    cases = corpus_dir() / "cases"
    if not cases.is_dir():
        raise FileNotFoundError(f"no parity corpus at {cases} (set UNBBAYES_PARITY_DIR)")
    return sorted(cases.glob("*.json"))


def _require(condition: bool, message: str) -> None:
    if not condition:
        raise CorpusError(message)


def _is_number(value: Any) -> bool:
    return isinstance(value, (int, float)) and not isinstance(value, bool)


def read(path: Path) -> dict[str, Any]:
    """Reads one case file and checks it against format version 1."""
    spec = json.loads(path.read_text(encoding="utf-8"))
    where = f"{path.name}: "
    _require(isinstance(spec, dict), where + "a case is a JSON object")
    for key in spec:
        _require(key in _KEYS, where + f'unknown key "{key}"')
    _require(spec.get("format") == FORMAT, where + f'"format" must be {FORMAT}')
    _require(spec.get("id") == path.stem, where + f'"id" must be the file name, {path.stem}')
    network = spec.get("network")
    _require(isinstance(network, str) and network != "", where + '"network" is required')
    _require(
        (network_root() / network).is_file(),
        where + f"no network file {network} under {network_root()}",
    )
    _require(isinstance(spec.get("evidence", {}), dict), where + '"evidence" must be an object')
    tolerance = spec.get("tolerance", DEFAULT_TOLERANCE)
    _require(
        _is_number(tolerance) and tolerance > 0, where + '"tolerance" must be a positive number'
    )
    _require(spec.get("source") in SOURCES, where + f'"source" must be one of {sorted(SOURCES)}')
    expected = spec.get("expected")
    _require(isinstance(expected, dict), where + '"expected" is required')
    for key in expected:
        _require(key in _EXPECTED_KEYS, where + f'unknown key "expected.{key}"')
    beliefs = expected.get("beliefs")
    _require(
        isinstance(beliefs, dict) and len(beliefs) > 0,
        where + '"expected.beliefs" needs at least one node',
    )
    return spec


def tolerance(spec: dict[str, Any]) -> float:
    """The case's tolerance, or :data:`DEFAULT_TOLERANCE`."""
    return float(spec.get("tolerance", DEFAULT_TOLERANCE))


def compare(expected: Any, actual: Any, tol: float, path: str = "") -> list[str]:
    """One line per difference between ``actual`` and ``expected``; empty when they agree.

    Walks ``expected``: every key it has must be in ``actual``; keys only in ``actual`` are not
    checked, so a hand-made case may check a few nodes.
    """
    problems: list[str] = []
    if isinstance(expected, dict):
        if not isinstance(actual, dict):
            return [f"{path}: expected an object, got {actual!r}"]
        for key in sorted(expected):
            child = f"{path}.{key}" if path else key
            if key not in actual:
                problems.append(f"{child}: missing")
            else:
                problems.extend(compare(expected[key], actual[key], tol, child))
    elif _is_number(expected):
        if not _is_number(actual):
            return [f"{path}: expected a number, got {actual!r}"]
        difference = abs(actual - expected)
        # "not <=" also catches NaN
        if not difference <= tol * max(1.0, abs(expected)) or math.isnan(actual):
            problems.append(
                f"{path}: expected {expected!r}, got {actual!r} "
                f"(difference {difference}, tolerance {tol})"
            )
    elif expected != actual:
        problems.append(f"{path}: expected {expected!r}, got {actual!r}")
    return problems
