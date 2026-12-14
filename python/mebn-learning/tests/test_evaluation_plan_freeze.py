"""The evaluation plan is frozen: its text and its hash change together, and only by an amendment.

``docs/evaluation-plan.md`` is the pre-registered plan, frozen at version 1.0 on 13 December 2026 and
changed since only by amendments (version 1.1 is amendment 1; issues #1719 and #1721).
``docs/evaluation-plan.sha256`` holds its SHA-256 in the format of ``shasum -a 256``, and
``docs/evaluation-plan-freeze.md`` is the record of the freeze and the rule for amendments.

These tests fail when the plan is edited without its hash, when its text changes without a new version
number, or when the freeze record loses a version. In a clone with history they also read each version's
text at the commit that put it on ``main``, so a frozen version cannot be rewritten in place. And they pin
two rules of the plan with worked examples, so that every implementation can be compared with the same
numbers: the seed rule (section 1, rule 2) and the two sections set apart for rehearsing the authors'
brief (section 2.2).
"""

import hashlib
import re
import shutil
import subprocess
from pathlib import Path

import pytest

DOCS = Path(__file__).resolve().parents[1] / "docs"
PLAN = DOCS / "evaluation-plan.md"
SIDECAR = DOCS / "evaluation-plan.sha256"
RECORD = DOCS / "evaluation-plan-freeze.md"

#: SHA-256 of the plan at each version. An amendment adds its version here; no entry is ever changed.
VERSIONS = {
    "1.0": "871afdbc09f8a63f6ecb9cc6b2850ce5892ddba7445a35fb8f617a04f75a470d",
    "1.1": "2c4aa8463310fe251006ca25372fdb3d4c0791e28146bd3ec419be91beb4265f",
}

#: The commit on ``main`` that holds the text of each version: the merge of the pull request that made it.
#: A pull request cannot know its own merge commit, so a version is pinned by the first pull request after
#: its merge, and by the next amendment at the latest. No pin is ever changed.
PINS = {
    "1.0": "7d7fa59acf53e30858cf18bf62e046f33d0bf756",
    "1.1": "e3bf858de6c791c5c6310ffa000032b9e5ddf0fc",
}

#: Where the plan is at the pinned commits, from the root of the repository.
PLAN_IN_REPOSITORY = "python/mebn-learning/docs/evaluation-plan.md"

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


def git(*args: str) -> subprocess.CompletedProcess[bytes] | None:
    """Run ``git`` in the folder of the plan and return the finished process; ``None`` when git is missing."""
    program = shutil.which("git")
    if program is None:
        return None
    return subprocess.run([program, *args], cwd=DOCS, capture_output=True, check=False)


def remote_mains() -> list[str]:
    """The ``main`` branch of every remote this clone knows (``refs/remotes/origin/main`` in an ordinary clone)."""
    refs = git("for-each-ref", "--format=%(refname)", "refs/remotes")
    if refs is None or refs.returncode != 0:
        return []
    return [r for r in refs.stdout.decode().split() if re.fullmatch(r"refs/remotes/[^/]+/main", r)]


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


def test_every_version_but_the_newest_is_pinned():
    """Each version is tied to the commit that put it on main; only the newest may still wait for its pin."""
    versions = list(VERSIONS)
    assert set(PINS) <= set(versions), "PINS names a version that VERSIONS does not have"
    missing = [v for v in versions[:-1] if v not in PINS]
    assert not missing, f"add the merge commit of version {missing} to PINS and to docs/evaluation-plan-freeze.md"
    record = RECORD.read_text(encoding="utf-8")
    for version, commit in PINS.items():
        assert re.fullmatch(r"[0-9a-f]{40}", commit), f"the pin of version {version} is not a full commit SHA"
        assert commit in record, f"docs/evaluation-plan-freeze.md does not name the commit of version {version}"


def test_pinned_commits_hold_the_recorded_text():
    """In a clone with history, the plan at each pinned commit has the recorded hash, and the commit is on main.

    This is what stops a later change from rewriting a frozen version in place. The text of a version is read
    from the history of ``main``, which no pull request can change, and a pin cannot be moved to a commit of
    the pull request itself, because that commit is on no remote's ``main``. Without a remote the commit must
    at least be in the past of ``HEAD``. Skipped where the history is missing: a shallow checkout, as in CI,
    or a source archive.
    """
    mains = remote_mains()
    checked = 0
    for version, commit in PINS.items():
        there = git("cat-file", "-e", f"{commit}^{{commit}}")
        if there is None or there.returncode != 0:
            continue  # no git, or this commit is not in the clone
        blob = git("cat-file", "blob", f"{commit}:{PLAN_IN_REPOSITORY}")
        assert blob.returncode == 0, f"the plan is missing at the pinned commit of version {version}"
        assert hashlib.sha256(blob.stdout).hexdigest() == VERSIONS[version], (
            f"the hash recorded for version {version} is not the hash of the plan at its pinned commit. A frozen "
            "version is never rewritten: a change is an amendment with a new version (docs/evaluation-plan-freeze.md)."
        )
        if mains:
            on_main = any(git("merge-base", "--is-ancestor", commit, ref).returncode == 0 for ref in mains)
            assert on_main, (
                f"the pinned commit of version {version} is on no remote's main. A pin is the merge commit of the "
                "pull request that made the version, and it never changes. If this clone's main is older than "
                "the pin, fetch it."
            )
        else:
            in_past = git("merge-base", "--is-ancestor", commit, "HEAD")
            assert in_past.returncode == 0, f"the pinned commit of version {version} is not in the past of HEAD"
        checked += 1
    if not checked:
        pytest.skip("no pinned commit in this checkout: no git, or a history that does not reach back to it")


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
