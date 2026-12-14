"""The evaluation plan is frozen: its text and its hash change together, and only by an amendment.

``docs/evaluation-plan.md`` is the pre-registered plan, frozen at version 1.0 on 13 December 2026 and
changed since only by amendments (version 1.1 is amendment 1; issues #1719 and #1721). ``docs/evaluation-plan.sha256`` holds its
SHA-256 in the format of ``shasum -a 256``, and ``docs/evaluation-plan-freeze.md`` is the record of the
freeze and the rule for amendments.

These tests fail when the plan is edited without its hash, when its text changes without a new version
number, or when the freeze record loses a version. They also pin two rules of the plan with worked
examples, so that every implementation can be compared with the same numbers: the seed rule (section 1,
rule 2) and the two sections set apart for rehearsing the authors' brief (section 2.2).
"""

import hashlib
import re
from pathlib import Path

DOCS = Path(__file__).resolve().parents[1] / "docs"
PLAN = DOCS / "evaluation-plan.md"
SIDECAR = DOCS / "evaluation-plan.sha256"
RECORD = DOCS / "evaluation-plan-freeze.md"

#: SHA-256 of the plan at each version. An amendment adds its version here; no entry is ever changed.
VERSIONS = {
    "1.0": "871afdbc09f8a63f6ecb9cc6b2850ce5892ddba7445a35fb8f617a04f75a470d",
    "1.1": "2c4aa8463310fe251006ca25372fdb3d4c0791e28146bd3ec419be91beb4265f",
}

#: An invented commit SHA for the examples of the seed rule. It is no run freeze.
EXAMPLE_COMMIT = "0123456789abcdef0123456789abcdef01234567"


def seed_base(run_freeze_commit: str, data_set: str) -> int:
    """Base seed of a confirmation data set: the reference form of the plan's rule (section 1, rule 2).

    The first eight hexadecimal digits of the SHA-256 of ``<run-freeze commit>:<data set>``, read as an
    integer. The commit is the one that the merge of the run-freeze pull request creates, as 40 lower-case
    hexadecimal digits, so the seeds do not exist while the code can still change. Item ``i`` of the data
    set uses ``seed_base(...) + i``.
    """
    return int(hashlib.sha256(f"{run_freeze_commit}:{data_set}".encode()).hexdigest()[:8], 16)


def rehearsal_sections(plan_v1_0_sha256: str = VERSIONS["1.0"]) -> list[str]:
    """The two sections (letters A to U) set apart for rehearsing the authors' brief (plan, section 2.2).

    The letters with the two smallest SHA-256 values of ``<hash of the plan at 1.0>:C-indep/rehearsal:<letter>``,
    smallest first. They are known from the start on purpose: they are never test areas.
    """
    letters = "ABCDEFGHIJKLMNOPQRSTU"
    ranked = sorted(
        letters, key=lambda x: hashlib.sha256(f"{plan_v1_0_sha256}:C-indep/rehearsal:{x}".encode()).hexdigest()
    )
    return ranked[:2]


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


def test_text_belongs_to_its_version():
    """The plan states its version, and its bytes are those recorded for that version."""
    head = PLAN.read_text(encoding="utf-8")[:400]
    version = re.search(r"\*\*Version (\d+\.\d+)[.,]", head)
    assert version, "the plan's header no longer states its version"
    assert version.group(1) in VERSIONS, "a new version of the plan: add it, with its hash, to VERSIONS"
    assert plan_sha256() == VERSIONS[version.group(1)], (
        f"the text of version {version.group(1)} changed: an amendment needs a new version number"
    )
    assert version.group(1) == list(VERSIONS)[-1], "the plan is not at the latest version of VERSIONS"


def test_freeze_record_keeps_every_version():
    """The record lists every version with its hash; earlier versions are never dropped."""
    record = RECORD.read_text(encoding="utf-8")
    for version, sha in VERSIONS.items():
        assert f"| {version} |" in record
        assert sha in record, f"docs/evaluation-plan-freeze.md has lost the hash of version {version}"


def test_seed_rule_examples():
    """The worked examples of docs/evaluation-plan-freeze.md: three data set names and their base seeds."""
    assert seed_base(EXAMPLE_COMMIT, "G-main/200") == 3194605989
    assert seed_base(EXAMPLE_COMMIT, "G-shift/200") == 200889611
    assert seed_base(EXAMPLE_COMMIT, "C-indep/areas") == 1939927546
    # every example of the record's table is checked here, so the two cannot drift apart
    record = RECORD.read_text(encoding="utf-8")
    assert EXAMPLE_COMMIT in record
    rows = re.findall(r"^\| `([^`]+)` \| (\d+) \|$", record, flags=re.MULTILINE)
    assert len(rows) == 3
    for data_set, seed in rows:
        assert seed_base(EXAMPLE_COMMIT, data_set) == int(seed)


def test_rehearsal_sections():
    """The two sections set apart for the rehearsal follow from the hash of version 1.0: J and C."""
    assert rehearsal_sections() == ["J", "C"]
    assert "**J and C**" in RECORD.read_text(encoding="utf-8")
    plan = " ".join(PLAN.read_text(encoding="utf-8").split())
    assert "J (information and communication) and C (manufacturing)" in plan
