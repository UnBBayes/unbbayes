"""The shared parity corpus under pytest (issues #1321, #1354; format of #1329 section 6).

Every case must follow format version 1 and be self-consistent. Comparing the cases with the
client's results is #1355; this file covers what needs no server.
"""

from __future__ import annotations

import json
from pathlib import Path

import pytest

import parity

CASES = parity.case_files()


def test_corpus_has_cases() -> None:
    assert CASES, f"no cases in {parity.corpus_dir() / 'cases'}"


def test_readme_states_the_format_version() -> None:
    readme = (parity.corpus_dir() / "README.md").read_text(encoding="utf-8")
    assert f"format version {parity.FORMAT}" in readme


@pytest.mark.parametrize("path", CASES, ids=[p.stem for p in CASES])
class TestCase:
    """One case file."""

    def test_follows_the_format(self, path: Path) -> None:
        parity.read(path)

    def test_beliefs_are_probabilities_that_sum_to_one(self, path: Path) -> None:
        spec = parity.read(path)
        for entry in parity.expects(spec):
            if entry["action"] != "query":
                continue
            tol = max(parity.tolerance(entry), 1e-6)  # engine numbers are floats: about 7 digits
            for node, states in entry["beliefs"].items():
                # the engine's floats can overshoot by a step: after {"not": "yes"} on Smoker it
                # reports P(S = no) = 1.0000001, so the bounds get the same float allowance
                assert all(-tol <= p <= 1 + tol for p in states.values()), (node, states)
                # a hand case may list some states only; a full row must sum to 1
                if spec["source"] == "engine":
                    assert sum(states.values()) == pytest.approx(1, abs=len(states) * tol), node

    def test_recorded_numbers_agree_with_themselves(self, path: Path) -> None:
        # the comparison the client runner will use, applied to the recorded numbers
        for entry in parity.expects(parity.read(path)):
            recorded = parity.recorded(entry)
            assert parity.compare(recorded, recorded, parity.tolerance(entry)) == []

    def test_ops_are_a_batch_body(self, path: Path) -> None:
        # REST v1's batch call takes {"actions": ops} as it is (#1329 section 3)
        for op in parity.read(path).get("ops", []):
            assert set(op) <= {"action", "args"}

    def test_file_is_canonical_for_engine_cases(self, path: Path) -> None:
        # engine cases are written by the Java recorder: sorted keys, tabs, trailing newline
        spec = parity.read(path)
        if spec["source"] != "engine":
            pytest.skip("hand cases are formatted by hand")
        text = path.read_text(encoding="utf-8")
        assert text.endswith("}\n")
        assert list(json.loads(text)) == sorted(spec)
