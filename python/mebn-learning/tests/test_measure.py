"""The H6 part C measurement harness on a tiny run."""

import json

import numpy as np
import pytest

from mebn_learning.cli import main
from mebn_learning.measure import Settings, _bootstrap_mean, _wilson, render, run_h6c


@pytest.fixture(scope="module")
def tiny_run():
    return run_h6c(Settings(seed0=8300000, theories=2, root_entities=60, test_root_entities=8))


def test_run_has_both_measurements_and_its_seeds(tiny_run):
    assert len(tiny_run["benefit"]) == 2 and tiny_run["settings"]["seed0"] == 8300000
    r = tiny_run["benefit"][0]
    assert r["difference"] == pytest.approx(r["excess_with"] - r["excess_a0"])
    assert r["excess_a0"] > -0.05  # the planted model cannot be beaten by much on its own test data
    assert all({"seed", "family", "chosen", "gain"} <= set(x) for x in tiny_run["false_selection"])


def test_report_states_the_bars_and_that_it_is_not_the_confirmation(tiny_run):
    text = render(tiny_run)
    assert "not the confirmation (#1719)" in text and "interval below -0.10 nats" in text
    assert "at most 5%" in text and "8300000" in text
    # the registered margin is 5 nats; 0, 2 and 10 are reported beside it
    assert "The registered margin is 5 nats" in text and "| 5 (registered) |" in text
    assert all(f"| {m} |" in text for m in ("0", "2", "10"))


def test_unchosen_candidate_means_no_difference(tiny_run):
    for r in tiny_run["benefit"]:
        if not r["chosen"]:
            assert r["difference"] == 0.0


def test_intervals():
    m, lo, hi = _bootstrap_mean(np.array([-0.3, -0.2, -0.4, -0.1]))
    assert lo <= m <= hi and m == pytest.approx(-0.25)
    lo, hi = _wilson(1, 20)
    assert 0 < lo < 0.05 < hi < 0.3 and _wilson(0, 0) == (0.0, 1.0)


def test_cli_measure_writes_report_and_raw(tmp_path):
    out = tmp_path / "m"
    assert main(["measure", "h6c", "--seed0", "8300100", "--theories", "1", "--root-entities", "50",
                 "--test-root-entities", "6", "--out", str(out)]) == 0  # fmt: skip
    assert "H6 part C" in (out / "report.md").read_text()
    assert json.loads((out / "raw.json").read_text())["settings"]["theories"] == 1


def test_cli_measure_requires_seeds():
    with pytest.raises(SystemExit):
        main(["measure", "h6c"])


def test_registered_margin_decides_the_headline_and_the_sweep_lists_the_others(tiny_run):
    from mebn_learning.noisy_or import REGISTERED_MARGIN

    assert REGISTERED_MARGIN == 5.0 and tiny_run["settings"]["margin"] == 5.0
    for r in tiny_run["benefit"]:
        assert r["chosen"] == (r["bic_gain"] is not None and r["bic_gain"] >= 5.0)
    assert all(x["chosen"] == (x["gain"] >= 5.0) for x in tiny_run["false_selection"])
