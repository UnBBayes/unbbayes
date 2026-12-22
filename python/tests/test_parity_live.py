"""The parity corpus through the Python client, against a real server (#1355; ADR #1315 section 6).

Every case opens its network with :func:`unbbayes.open`, runs ``ops`` as one batch, runs each
``expect`` entry's action, and compares with the recorded numbers by the corpus rules
(:func:`parity.compare`), exactly as the Java and REST runners do. Skipped unless
``UNBBAYES_LIVE_URL`` names a server.
"""

from __future__ import annotations

import os
from pathlib import Path
from typing import Any

import pytest

import parity
import unbbayes

URL = os.environ.get("UNBBAYES_LIVE_URL")

CASES = parity.case_files()


def _actual(net: unbbayes.Network, entry: dict[str, Any]) -> dict[str, Any]:
    """The entry's action, run through the client, in the shape the corpus records."""
    args = entry.get("args") or {}
    if entry["action"] == "query":
        beliefs = net.query(args.get("targets"), evidence=args.get("evidence"))
        return {"beliefs": dict(beliefs), "probabilityOfEvidence": beliefs.probability_of_evidence}
    if entry["action"] == "expected_utilities":
        return {"expectedUtilities": net.expected_utilities()}
    raise AssertionError(f"no comparison for {entry['action']}")


def _failure(
    path: Path, spec: dict[str, Any], i: int, entry: dict[str, Any], problems: list[str]
) -> str:
    """Names the case, the network, the evidence and the nodes (in each problem's path)."""
    args = entry.get("args") or {}
    return (
        f"{path.name} entry {i}: network {spec['network']}, ops {spec.get('ops') or []}, "
        f"evidence {args.get('evidence') or {}}: " + "; ".join(problems)
    )


@pytest.mark.skipif(not URL, reason="UNBBAYES_LIVE_URL is not set")
@pytest.mark.parametrize("path", CASES, ids=[p.stem for p in CASES])
def test_case_gives_the_recorded_numbers_through_the_client(path: Path) -> None:
    spec = parity.read(path)
    with unbbayes.Client(URL) as client:
        net = unbbayes.open(parity.network_root() / spec["network"], client=client)
        try:
            if spec.get("ops"):
                net.batch(spec["ops"])
            for i, entry in enumerate(parity.expects(spec)):
                problems = parity.compare(
                    parity.recorded(entry), _actual(net, entry), parity.tolerance(entry)
                )
                assert not problems, _failure(path, spec, i, entry, problems)
        finally:
            net.delete()


def test_a_failure_names_the_network_the_evidence_and_the_node() -> None:
    message = _failure(
        Path("asia-xray.json"),
        {"network": "bn/net/asia.net"},
        0,
        {"action": "query", "args": {"evidence": {"X": "yes"}}},
        ["beliefs.L.yes: expected 0.4887, got 0.5 (difference 0.0113, tolerance 1e-09)"],
    )
    assert "bn/net/asia.net" in message
    assert "{'X': 'yes'}" in message
    assert "beliefs.L.yes" in message
