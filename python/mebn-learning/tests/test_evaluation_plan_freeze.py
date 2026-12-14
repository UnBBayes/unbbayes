"""The evaluation plan is frozen: its text and its hash change together, and only by an amendment.

``docs/evaluation-plan.md`` is the pre-registered plan, frozen at version 1.0 on 13 December 2026 (issues
#1719 and #1721). ``docs/evaluation-plan.sha256`` holds its SHA-256 in the format of ``shasum -a 256``, and
``docs/evaluation-plan-freeze.md`` is the record of the freeze and the rule for amendments.

These tests fail when the plan is edited without its hash, when its text changes while it still says
"Version 1.0", or when the freeze record loses the hash of version 1.0. They also pin the seed rule of
the plan (section 1, rule 2) with worked examples, so that every implementation of the rule can be
compared with the same numbers.
"""

import hashlib
import re
from pathlib import Path

DOCS = Path(__file__).resolve().parents[1] / "docs"
PLAN = DOCS / "evaluation-plan.md"
SIDECAR = DOCS / "evaluation-plan.sha256"
RECORD = DOCS / "evaluation-plan-freeze.md"

#: SHA-256 of the plan at version 1.0. It never changes: the confirmation seeds are derived from it.
PLAN_V1_0_SHA256 = "871afdbc09f8a63f6ecb9cc6b2850ce5892ddba7445a35fb8f617a04f75a470d"


def seed_base(data_set: str, plan_sha256: str = PLAN_V1_0_SHA256) -> int:
    """Base seed of a confirmation data set: the reference form of the plan's rule (section 1, rule 2).

    The first eight hexadecimal digits of the SHA-256 of ``<hash of the plan at 1.0>:<data set>``, read
    as an integer. Item ``i`` of the data set uses ``seed_base(...) + i``.
    """
    return int(hashlib.sha256(f"{plan_sha256}:{data_set}".encode()).hexdigest()[:8], 16)


def plan_sha256() -> str:
    """SHA-256 of the plan's bytes as they are in the checkout."""
    return hashlib.sha256(PLAN.read_bytes()).hexdigest()


def test_plan_matches_its_recorded_hash():
    """The sidecar names the plan and holds the hash of its current bytes."""
    recorded, name = SIDECAR.read_text(encoding="utf-8").split()
    assert name == PLAN.name
    assert recorded == plan_sha256(), (
        "docs/evaluation-plan.md changed without docs/evaluation-plan.sha256. A change to the frozen plan "
        "is an amendment: see docs/evaluation-plan-freeze.md."
    )


def test_version_1_0_text_is_unchanged():
    """While the plan says "Version 1.0" its bytes are those frozen; a change needs a new version."""
    head = PLAN.read_text(encoding="utf-8")[:400]
    version = re.search(r"\*\*Version (\d+\.\d+), frozen on", head)
    assert version, "the plan's header no longer states its version"
    if version.group(1) == "1.0":
        assert plan_sha256() == PLAN_V1_0_SHA256, "the text of version 1.0 changed: give it a new version number"


def test_freeze_record_keeps_every_version():
    """The record lists the hash of version 1.0 (the seeds come from it) and the current hash."""
    record = RECORD.read_text(encoding="utf-8")
    assert PLAN_V1_0_SHA256 in record
    assert plan_sha256() in record, "add a row for the new version to docs/evaluation-plan-freeze.md"


def test_seed_rule_examples():
    """The worked examples of docs/evaluation-plan-freeze.md: three data set names and their base seeds."""
    assert seed_base("G-main/200") == 101349159
    assert seed_base("G-shift/200") == 3357144010
    assert seed_base("C-indep/areas") == 837403742
    # every example of the record's table is checked here, so the two cannot drift apart
    rows = re.findall(r"^\| `([^`]+)` \| (\d+) \|$", RECORD.read_text(encoding="utf-8"), flags=re.MULTILINE)
    assert len(rows) == 3
    for data_set, seed in rows:
        assert seed_base(data_set) == int(seed)
