"""The evaluation plan is frozen: its text and its hash change together, and only by an amendment.

``docs/evaluation-plan.md`` is the pre-registered plan, frozen at version 1.0 on 13 December 2026 and
changed since only by amendments (version 1.1 is amendment 1, issues #1719 and #1721; version 1.2 is
amendment 2, issue #1909; version 1.3 is amendment 3, issue #1982).
``docs/evaluation-plan.sha256`` holds its SHA-256 in the format of ``shasum -a 256``, and
``docs/evaluation-plan-freeze.md`` is the record of the freeze and the rule for amendments.

These tests fail when the plan is edited without its hash, when its text changes without a new version
number, or when the freeze record loses a version or a ruling. In a clone with history they also read each version's
text at the commit that put it on ``main``, so a frozen version cannot be rewritten in place; CI is such a
clone, and there a missing history fails the test where a local shallow clone skips it. And they pin
two rules of the plan with worked examples, so that every implementation can be compared with the same
numbers: the seed rule (section 1, rule 2) and the two sections set apart for rehearsing the authors'
brief (section 2.2).
"""

import hashlib
import os
import re
import shutil
import subprocess
import sys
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
    "1.2": "c4d113f117bc714c4354cf6957ba05e5d05ff140b10f250bf13da4886efbb547",
    "1.3": "4dce8eb782d98923311adc39cd61decc31fc1eab669f4113717600d0b8c8853c",
    "1.4": "0e5c641f34653b3d72036bfcaeb33e2ddbf572d04af567e55bbee2d41baed421",
    "1.5": "c0cff724abdb3093e2c3e4dc8dd24987af36b7a20e7cd9f1b88cf81d3eb4926a",
    "1.6": "ce865ca1cc3ce07d930ae2600760be8171738e0d4614cf29e34678228c29b29b",
    "1.7": "141e046b9c15ed753faa97821bba40b289c5226f6ab7050fdfd2cb86c4e1e36a",
    "1.8": "4f434952dcba34fd5259beaf8eaaf1f3fee58e4de1586cf87c5557a7192b3451",
}

#: The commit on ``main`` that holds the text of each version: the merge of the pull request that made it.
#: A pull request cannot know its own merge commit, so a version is pinned by the first pull request after
#: its merge, and by the next amendment at the latest. No pin is ever changed.
PINS = {
    "1.0": "7d7fa59acf53e30858cf18bf62e046f33d0bf756",
    "1.1": "e3bf858de6c791c5c6310ffa000032b9e5ddf0fc",
    "1.2": "7ea3f64ac4eeb82ea55c8e2d408223cf2b3771bb",
    "1.3": "8f29d3945155903a76e8dc36d7edb34274a7fdf0",
    "1.4": "763ddcb18da9a90c23792fcb0f43f989ea0c022c",
    "1.5": "2bc6ead26401dac1d6e6263e21bba90e6f026036",
    "1.6": "d529cfba4f350e84f49b2ea0bcc924a721221837",
    "1.7": "d58ba540637ce0255052d7ce84ef31d427a5eb57",
}

#: Where the plan is at the pinned commits, from the root of the repository.
PLAN_IN_REPOSITORY = "python/mebn-learning/docs/evaluation-plan.md"

#: The rulings on the measures of H1, H2 and H6 (issue #1719), by the tags that issues, pull requests and code
#: cite. Each has one entry in the record's "Deviations and readings". A later ruling adds its tag; none is removed.
RULINGS = ("Item 6a", "Item 6b", *(f"R{i}" for i in range(1, 23)))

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


def is_shallow() -> bool:
    """True in a clone whose history is cut (``git clone --depth``): what is on ``main`` cannot be decided there."""
    out = git("rev-parse", "--is-shallow-repository")
    return out is not None and out.returncode == 0 and out.stdout.strip() == b"true"


def in_ci() -> bool:
    """True in a run of the continuous integration, which sets ``CI`` (GitHub Actions sets ``CI=true``)."""
    return os.environ.get("CI", "").strip().lower() not in ("", "0", "false")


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


def deviation_entries() -> list[tuple[int, str]]:
    """The numbered entries of the record's "Deviations and readings": (number, first line after the number)."""
    record = RECORD.read_text(encoding="utf-8")
    section = record.split("\n## Deviations and readings\n", 1)[1].split("\n## ", 1)[0]
    return [(int(m.group(1)), m.group(2)) for m in re.finditer(r"^(\d+)\. (.*)$", section, flags=re.MULTILINE)]


def test_deviations_and_readings_are_numbered_without_a_gap():
    # an entry is never removed or reworded (the record says so); a missing number shows a removed one
    numbers = [n for n, _ in deviation_entries()]
    assert numbers == list(range(1, len(numbers) + 1)), numbers
    assert len(numbers) >= 5 + len(RULINGS)  # the five entries of the first record, then the rulings


def test_freeze_record_lists_every_ruling():
    # issues and code say "ruling R10"; the tag must lead to exactly one entry of the record
    lines = [line for _, line in deviation_entries()]
    for tag in RULINGS:
        entries = [line for line in lines if line.startswith(f"**{tag} (")]
        assert len(entries) == 1, f"{tag} has {len(entries)} entries in the freeze record"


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
    at least be in the past of ``HEAD``.

    Where the history is missing (a shallow clone, a source archive) the test is skipped, except in CI. There
    the workflow checks out the whole commit graph (``fetch-depth: 0`` with ``filter: blob:none``), and a shallow
    clone, a missing pinned commit or a missing ``main`` of the remote fails the test: the guard must not go
    quiet in the one place every merge passes through.
    """
    ci = in_ci()
    shallow = is_shallow()
    mains = remote_mains()
    if ci:
        fix = "the workflow must check out with fetch-depth: 0"
        assert shutil.which("git") is not None, "CI has no git, so the pins of the evaluation plan cannot be checked"
        assert not shallow, (
            f"CI checked out a shallow clone, so the pins of the evaluation plan cannot be checked: {fix}"
        )
        assert mains, (
            "CI has no main branch of a remote (refs/remotes/<remote>/main), so the pins of the evaluation plan "
            f"cannot be checked: {fix}"
        )
    elif shallow:
        # a clone without file contents can fetch a pinned commit on demand, but not the history between it and main
        pytest.skip("a shallow clone: its history does not reach the pinned commits")
    checked = 0
    for version, commit in PINS.items():
        there = git("cat-file", "-e", f"{commit}^{{commit}}")
        if there is None or there.returncode != 0:
            assert not ci, (
                f"CI does not have the pinned commit of version {version} ({commit}): the workflow must check out "
                "with fetch-depth: 0"
            )
            continue  # no git, or this commit is not in the clone
        # in a clone without file contents (filter: blob:none) git fetches this one file from the remote here
        blob = git("cat-file", "blob", f"{commit}:{PLAN_IN_REPOSITORY}")
        assert blob.returncode == 0, (
            f"the plan cannot be read at the pinned commit of version {version}: "
            f"{blob.stderr.decode(errors='replace').strip() or 'git gave no reason'}"
        )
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


def _pretend_clone(monkeypatch, *, shallow: bool, mains: list[str]) -> None:
    """Make this module see a clone that is ``shallow`` or not, has ``mains``, and holds no pinned commit."""
    here = sys.modules[__name__]

    def fake_git(*args: str) -> subprocess.CompletedProcess[bytes]:
        if args == ("rev-parse", "--is-shallow-repository"):
            return subprocess.CompletedProcess(args, 0, b"true\n" if shallow else b"false\n", b"")
        return subprocess.CompletedProcess(args, 1, b"", b"")  # every object is missing

    monkeypatch.setattr(here, "git", fake_git)
    monkeypatch.setattr(here, "remote_mains", lambda: mains)


def test_ci_is_read_from_the_environment(monkeypatch):
    monkeypatch.delenv("CI", raising=False)
    assert not in_ci()
    for value, expected in [("true", True), ("TRUE", True), ("1", True), ("false", False), ("0", False), ("", False)]:
        monkeypatch.setenv("CI", value)
        assert in_ci() is expected, value


@pytest.mark.parametrize("shallow", [True, False])
def test_missing_history_skips_locally_and_fails_in_ci(monkeypatch, shallow):
    # a local clone without the pinned commits (shallow, or a main older than the pins): nothing to check
    _pretend_clone(monkeypatch, shallow=shallow, mains=["refs/remotes/origin/main"])
    monkeypatch.delenv("CI", raising=False)
    with pytest.raises(pytest.skip.Exception):
        test_pinned_commits_hold_the_recorded_text()
    # the same clone in CI is a failure that names the fix
    monkeypatch.setenv("CI", "true")
    with pytest.raises(AssertionError, match="fetch-depth: 0"):
        test_pinned_commits_hold_the_recorded_text()


def test_ci_needs_the_main_branch_of_a_remote(monkeypatch):
    # without it nothing can say whether a pin is on main
    _pretend_clone(monkeypatch, shallow=False, mains=[])
    monkeypatch.setenv("CI", "true")
    with pytest.raises(AssertionError, match="no main branch of a remote"):
        test_pinned_commits_hold_the_recorded_text()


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
