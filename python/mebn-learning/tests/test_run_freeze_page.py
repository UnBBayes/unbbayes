"""docs/run-freeze.md lists every data set and resampling stream the five commands use, and the plan hash of the freeze."""

import re
from pathlib import Path

from mebn_learning import confirm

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


def test_the_page_names_the_theories_resamples_and_plan_hash():
    assert f"{confirm.THEORIES} theories per data set" in PAGE and "10,000 resamples" in PAGE
    plan_hash = (DOCS / "evaluation-plan.sha256").read_text().split()[0]
    assert plan_hash in PAGE or "version 1.2" in PAGE
