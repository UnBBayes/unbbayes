"""The client against a real server, when ``UNBBAYES_LIVE_URL`` names one (#1320).

Skipped otherwise. CI starts the web server and sets it (python-0.1.0); locally, run the server
(``auth.mode=off``) and ``UNBBAYES_LIVE_URL=http://localhost:8080 uv run pytest``.
The Asia beliefs must match the ADR-001 anchor, which brute-force enumeration checked.
"""

from __future__ import annotations

import os
from pathlib import Path

import pytest

import unbbayes

URL = os.environ.get("UNBBAYES_LIVE_URL")
pytestmark = pytest.mark.skipif(not URL, reason="UNBBAYES_LIVE_URL is not set")

ASIA = Path(__file__).resolve().parents[2] / "examples" / "bn" / "net" / "asia.net"


@pytest.fixture
def client():
    with unbbayes.Client(URL) as c:
        yield c


def test_asia_given_a_positive_xray_matches_the_anchor(client):
    net = unbbayes.open(ASIA, client=client)
    try:
        beliefs = net.observe(X="yes").query(["L", "T"])
        assert beliefs["L"]["yes"] == pytest.approx(0.4887, abs=1e-4)
        assert beliefs["T"]["yes"] == pytest.approx(0.0924, abs=1e-4)
    finally:
        net.delete()


def test_build_a_network_and_query_it(client):
    net = unbbayes.new("Rain", client=client)
    try:
        net.add_node("Rain", ["yes", "no"]).add_node("Wet", ["yes", "no"]).add_edge("Rain", "Wet")
        net.set_cpt("Rain", [0.2, 0.8]).set_cpt("Wet", [[0.9, 0.1], [0.1, 0.9]])
        beliefs = net.observe(Wet="yes").query("Rain")
        # P(Rain | Wet) = 0.18 / (0.18 + 0.08)
        assert beliefs["Rain"]["yes"] == pytest.approx(0.18 / 0.26, abs=1e-6)
    finally:
        net.delete()


def test_a_stale_if_match_is_refused(client):
    net = unbbayes.new(client=client)
    try:
        old = net.version
        net.add_node("A", ["a", "b"])
        with pytest.raises(unbbayes.UnBBayesError) as raised:
            net.do("add_node", name="B", states=["a", "b"], if_match=old)
        assert raised.value.code == "stale_version" and raised.value.status == 412
    finally:
        net.delete()
