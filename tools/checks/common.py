"""Shared helpers for the fast PR checks (issue #1509).

The three checks (``private_paths.py``, ``doc_links.py``, ``release_kit.py``) each run in two modes:

* ``--base <commit>``: only what a pull request changes. The workflow passes the merge commit's first
  parent, so the diff is exactly the PR's changes on top of the current base branch.
* ``--all``: every tracked file, run on pushes to ``main`` and on manual dispatch, so a change to
  the allow-list or the rules is tested against the whole tree.

The allow-list lives in one place, ``tools/checks/allowlist.toml``. Each check also reports allow-list
entries that match no tracked file, so the list shrinks when the file it names is removed.

Only the standard library is used (``tomllib`` needs Python 3.11 or later), so a check starts in well
under a second and the workflow needs no install step.
"""

from __future__ import annotations

import os
import subprocess
import sys
import tomllib
from fnmatch import fnmatchcase
from pathlib import Path

#: Repository root: this file is ``tools/checks/common.py``.
ROOT = Path(__file__).resolve().parents[2]

#: The single allow-list for every check.
ALLOWLIST = ROOT / "tools" / "checks" / "allowlist.toml"


def git(*args: str) -> str:
    """Run git in the repository root and return its standard output as text."""
    return subprocess.run(
        ["git", *args], cwd=ROOT, check=True, capture_output=True, text=True
    ).stdout


def load_allowlist(section: str, path: Path = ALLOWLIST) -> dict:
    """Return one section of the allow-list (an empty dict when the section is missing)."""
    with path.open("rb") as f:
        return tomllib.load(f).get(section, {})


def matches(path: str, globs: list[str]) -> bool:
    """True when ``path`` matches any glob (fnmatch rules: ``*`` also matches ``/``)."""
    return any(fnmatchcase(path, g) for g in globs)


def tracked_files() -> list[str]:
    """Every file git tracks, as repository-relative POSIX paths."""
    return [p for p in git("ls-files", "-z").split("\0") if p]


def changed_files(base: str) -> list[str]:
    """Files added, copied, modified or renamed between ``base`` and the working tree's HEAD."""
    out = git("diff", "--name-only", "--diff-filter=ACMR", "-z", base, "HEAD")
    return [p for p in out.split("\0") if p]


def added_lines(base: str) -> dict[str, list[tuple[int, str]]]:
    """Lines a change adds, per file: ``{path: [(line number, text), ...]}``.

    Parsed from ``git diff -U0``, whose hunk headers (``@@ -a,b +c,d @@``) give the first new line
    number. Removed lines and context are ignored: a check on a PR only blames what the PR adds.
    """
    out = git("diff", "-U0", "--no-color", "--no-ext-diff", "--diff-filter=ACMR", base, "HEAD")
    result: dict[str, list[tuple[int, str]]] = {}
    path = None
    line_no = 0
    for raw in out.splitlines():
        if raw.startswith("+++ "):
            # "+++ b/path" for a text file; "+++ /dev/null" never occurs with ACMR.
            path = raw[6:] if raw.startswith("+++ b/") else None
            if path is not None:
                result.setdefault(path, [])
        elif raw.startswith("@@"):
            # "@@ -12,3 +14,5 @@": the new side starts at line 14.
            new_side = raw.split(" ")[2]
            line_no = int(new_side[1:].split(",")[0])
        elif raw.startswith("+") and path is not None:
            result[path].append((line_no, raw[1:]))
            line_no += 1
    return result


def read_text(path: str) -> str | None:
    """A tracked file's text, or None when it is binary or not UTF-8 (those are skipped)."""
    data = (ROOT / path).read_bytes()
    if b"\0" in data[:8192]:
        return None
    try:
        return data.decode("utf-8")
    except UnicodeDecodeError:
        return data.decode("latin-1")


def unused_entries(globs: list[str], files: list[str]) -> list[str]:
    """Allow-list globs that match none of ``files`` (reported in ``--all`` mode only)."""
    return [g for g in globs if not any(fnmatchcase(f, g) for f in files)]


#: A problem found by a check: (path, line or 0 for the whole file, message).
Problem = tuple[str, int, str]


def report(problems: list[Problem], name: str, fix: str) -> int:
    """Print each problem as ``path:line: message`` and return the exit code (1 if any).

    Inside GitHub Actions each problem is also printed as an ``::error`` annotation, so it shows on
    the PR's "Files changed" tab next to the line.
    """
    in_actions = os.environ.get("GITHUB_ACTIONS") == "true"
    for path, line, message in problems:
        where = f"{path}:{line}" if line else path
        print(f"{where}: {message}")
        if in_actions:
            loc = f"file={path},line={line}" if line else f"file={path}"
            print(f"::error {loc},title={name}::{message}")
    if problems:
        print(f"\n{name}: {len(problems)} problem(s). {fix}", file=sys.stderr)
        return 1
    print(f"{name}: OK")
    return 0
