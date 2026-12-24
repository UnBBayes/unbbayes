"""docs/run-freeze.md lists every data set and resampling stream the five commands use, and the plan hash of the freeze."""

import re
import sys
from pathlib import Path

from mebn_learning import confirm

sys.path.insert(0, str(Path(__file__).parent))
DOCS = Path(__file__).resolve().parents[1] / "docs"
PAGE = (DOCS / "run-freeze.md").read_text()


def _names_in_tables():
    return set(re.findall(r"^\| `([^`]+)` \|", PAGE, flags=re.MULTILINE))


def test_the_page_lists_every_data_set_and_stream_the_commands_use():
    used = {f"G-main/{s}" for s in confirm.GMAIN_SIZES}
    used |= {f"G-shift/{confirm.SHIFT_SIZE}", f"G-out/noisy-or/{confirm.SHIFT_SIZE}"}
    used |= {"bootstrap/H1", "bootstrap/H2", "bootstrap/H6"}
    commands = {"h1", "h2", "h6a", "h6b", "h6c-confirm"}
    listed = _names_in_tables()
    assert used <= listed
    assert not {n for n in listed if "/" in n} - used  # no data set that no command generates
    for c in commands:
        assert f"measure {c} --freeze $FREEZE --jobs 4" in PAGE


def test_the_page_names_the_theories_resamples_and_one_known_plan_version():
    """The page's plan version and hash must be one row of VERSIONS (tests/test_evaluation_plan_freeze.py), so a later
    amendment, which adds a row, does not break the page; that the row is the plan of the run-freeze commit is checked
    once, at the merge."""
    from test_evaluation_plan_freeze import VERSIONS

    assert f"{confirm.THEORIES} theories per data set" in PAGE and "10,000 resamples" in PAGE
    hashes = re.findall(r"[0-9a-f]{64}", PAGE)
    assert len(hashes) == 1 and hashes[0] in VERSIONS.values()
    version = re.search(r"version (1\.\d+)", PAGE).group(1)
    assert VERSIONS[version] == hashes[0]


def test_the_page_names_the_reference_platform_and_the_tolerances_of_the_golden_test():
    from golden_records import NOISY_OR_FIELDS, RTOL, RTOL_NOISY_OR

    assert f"`{confirm.REFERENCE_PLATFORM}`" in PAGE
    assert f"CPython {confirm.REFERENCE_PYTHON}" in PAGE
    assert f"numpy {confirm.REFERENCE_NUMPY}" in PAGE and f"scipy {confirm.REFERENCE_SCIPY}" in PAGE
    assert all(f"`{f}`" in PAGE for f in NOISY_OR_FIELDS)
    assert f"{RTOL:.0e}".replace("e-0", "e-") in PAGE and f"{RTOL_NOISY_OR:.0e}".replace("e-0", "e-") in PAGE
    assert (
        PAGE.count("python3 $HEAVYRUN")
        == 7  # the five commands, the rerun of the second freeze, and one with clean_run
        and "python3 core/heavyrun.py" not in PAGE
    )  # no path that the clone lacks


def test_the_page_states_r17_and_r19():
    assert "nothing the stopped run wrote is read" in PAGE and "stops the run" in PAGE
    for part in ("weak tables and rare subclass", "pgmpy and in bnlearn", "SLIPCOVER", "five mechanisms at 50 and 200"):
        assert part in PAGE
    assert "--out $OUT/" in PAGE and "../out" not in PAGE


def test_the_page_names_the_second_freeze_and_what_it_covers():
    """Ruling R21: one change, one command, the other four commands stand on the first run-freeze commit."""
    assert "Second run freeze: `h6c-confirm` only" in PAGE and "stand on the first run-freeze commit" in PAGE
    assert "measure h6c-confirm --freeze $FREEZE2" in PAGE and "log_probabilities" in PAGE
    for stays in ("the fit", "the choice by BIC", "the margin of 5 nats", "the data sets", "their thresholds"):
        assert stays in PAGE
    assert "full error stream" in PAGE
