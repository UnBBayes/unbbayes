"""Reads the shared parity corpus (``testdata/parity/``, format version 1; issue #1321).

A case opens ``network``, runs ``ops`` (``[{action, args}]``, the body of REST v1's batch call) as
one batch, then checks each ``expect`` entry (``{action, args, tolerance, <recorded results>}``).

The same rules as the Java runner (``src/test/java/unbbayes/parity/ParityCorpus.java``), so a case
that one side accepts the other accepts too. The comparison is

    |actual - expected| <= tolerance * max(1, |expected|)

(absolute for probabilities, relative for large expected utilities). The pytest runner over the
client (#1355) sends ``ops`` as one batch call, runs each entry's action and feeds the result to
:func:`compare` with :func:`recorded`; until then the tests check the corpus itself.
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

#: Where a case's recorded numbers came from.
SOURCES = frozenset({"engine", "hand"})

_KEYS = frozenset({"format", "id", "description", "network", "ops", "expect", "source", "checked"})
_OP_KEYS = frozenset({"action", "args"})
_EXPECT_KEYS = frozenset({"action", "args", "tolerance"})

#: Actions an ``ops`` step may not use, because ``ops`` change the session only: ``save_network``
#: writes a file; ``open_network``, ``new_network`` and ``create_network`` replace the case's
#: network; ``undo`` and ``redo`` step outside the batch; ``batch`` does not nest. Same list as the
#: Java runner's ParityCorpus.REFUSED_OPS (checked by the tests).
REFUSED_OPS = frozenset(
    {"save_network", "open_network", "new_network", "create_network", "undo", "redo", "batch"}
)

#: The actions known to change only the in-memory session: the only ones an ``ops`` step may use.
#: Same list as the Java runner's ParityCorpus.SESSION_ONLY (checked by the tests), where a test
#: also fails until every registered action is in one of the two lists.
SESSION_ONLY = frozenset(
    {
        "add_edge", "add_node", "bounds", "check_network", "clear_evidence", "compile",
        "d_separated", "describe_network", "evaluate", "evidence_impact", "expected_utilities",
        "get_cpt", "junction_tree", "layout_network", "move_node", "query", "query_scenarios",
        "remove_edge", "remove_node", "rename_network", "rename_node", "set_cpt",
        "set_cpt_from_counts", "set_cpt_noisy_or", "set_distribution", "set_evidence",
        "set_explanation", "set_hierarchy", "set_node_color", "set_states", "suggest_cpt",
    }
)  # fmt: skip

#: The actions an ``expect`` entry may check in format 1, with the result keys each records; the
#: first is the one an entry must have.
RESULTS: dict[str, tuple[str, ...]] = {
    "expected_utilities": ("expectedUtilities",),
    "query": ("beliefs", "probabilityOfEvidence"),
}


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
    """Reads one case file and checks it against format version 1 (#1329 section 6)."""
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
    _require(spec.get("source") in SOURCES, where + f'"source" must be one of {sorted(SOURCES)}')
    ops = spec.get("ops", [])
    _require(isinstance(ops, list), where + '"ops" must be an array of {action, args}')
    for i, op in enumerate(ops):
        at = where + f"ops[{i}]: "
        _require(isinstance(op, dict), at + "a step is an object {action, args}")
        for key in op:
            _require(key in _OP_KEYS, at + f'unknown key "{key}"')
        _require(
            isinstance(op.get("action"), str) and op["action"] != "", at + '"action" is required'
        )
        _require(
            op["action"] not in REFUSED_OPS,
            at + f"{op['action']} is not allowed: ops change the session only",
        )
        _require(op["action"] in SESSION_ONLY, at + f"unknown action {op['action']}")
        _require(isinstance(op.get("args", {}), dict), at + '"args" must be an object')
    _require("expect" in spec, where + '"expect" is required')
    expect = spec["expect"]
    _require(
        isinstance(expect, dict) or (isinstance(expect, list) and len(expect) > 0),
        where + '"expect" must be an entry or a non-empty array of entries',
    )
    for i, entry in enumerate(expects(spec)):
        at = where + ("expect" + (f"[{i}]" if isinstance(expect, list) else "") + ": ")
        _require(isinstance(entry, dict), at + "an entry is an object")
        results = RESULTS.get(entry.get("action"))
        _require(results is not None, at + f'"action" must be one of {sorted(RESULTS)}')
        for key in entry:
            _require(
                key in _EXPECT_KEYS or key in results,
                at + f'unknown key "{key}" for {entry["action"]}',
            )
        _require(isinstance(entry.get("args", {}), dict), at + '"args" must be an object')
        tol = entry.get("tolerance", DEFAULT_TOLERANCE)
        _require(_is_number(tol) and tol > 0, at + '"tolerance" must be a positive number')
        main = entry.get(results[0])
        _require(
            isinstance(main, dict) and len(main) > 0,
            at + f'"{results[0]}" needs at least one entry',
        )
    return spec


def expects(spec: dict[str, Any]) -> list[dict[str, Any]]:
    """A case's ``expect`` entries: the one object, or each element of the array."""
    expect = spec["expect"]
    return list(expect) if isinstance(expect, list) else [expect]


def tolerance(entry: dict[str, Any]) -> float:
    """An entry's tolerance, or :data:`DEFAULT_TOLERANCE`."""
    return float(entry.get("tolerance", DEFAULT_TOLERANCE))


def recorded(entry: dict[str, Any]) -> dict[str, Any]:
    """An entry's recorded numbers: the entry without ``action``, ``args`` and ``tolerance``."""
    return {key: value for key, value in entry.items() if key not in _EXPECT_KEYS}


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
