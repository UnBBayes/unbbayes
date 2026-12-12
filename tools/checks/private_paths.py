#!/usr/bin/env python3
"""Fail on private local paths and secrets in public files (issue #1509).

A machine's private paths and credentials must never reach this public repository. The check
looks for:

* **Private paths:** a maintainer's home folder (``/Users/<name>``, ``C:\\Users\\<name>``), the
  macOS temporary folders (``/private/tmp``, ``/private/var/folders``, ``/var/folders/xx/``) and
  the names of private workspaces. Those names are kept only as SHA-256 hashes
  (``private_name_sha256`` in the allow-list file), so the check never publishes what it guards:
  each word of the text (letters, digits, ``.``, ``_``, ``-``) is lower-cased and hashed. #1432 put such paths in a REVIEW file; this check
  would have caught it before review.
* **Secrets:** well-known token shapes (GitHub, AWS, Anthropic, OpenAI, Slack, Google API keys,
  private-key blocks).

On a pull request (``--base``) only the lines the PR adds are checked, so old files never block an
unrelated change. ``--all`` checks every tracked text file, for pushes to ``main``.

Exceptions live in ``tools/checks/allowlist.toml`` (``[private_paths]``): placeholder user names
such as ``you`` (``/Users/you/...`` in the docs), and whole files that are legacy data. Secrets have
no exceptions: a token in the repository is always a problem (revoke it, then remove it).

Usage, from the repository root::

    python3 tools/checks/private_paths.py --base origin/main
    python3 tools/checks/private_paths.py --all

Tests: ``python3 -m unittest discover tools/checks``.
"""

from __future__ import annotations

import argparse
import hashlib
import re
import sys

import common

#: Private-path patterns: (name shown in the report, literal triggers, regex). A pattern only runs
#: on a text that contains one of its triggers (a fast substring test), which keeps ``--all`` over
#: the ~500 MB tree to a few seconds. A home-folder match is allowed when the user name after it
#: is a placeholder from the allow-list.
PRIVATE_PATHS: list[tuple[str, tuple[str, ...], re.Pattern[str]]] = [
    ("macOS temporary folder", ("/private/", "/var/folders/"),
     re.compile(r"/private/(?:tmp|var/folders)\b|/var/folders/[A-Za-z0-9_+-]{2}/")),
    # The user name stops at a separator, a quote, whitespace or markup.
    ("home folder", ("Users",),
     re.compile(r"(?:(?<![A-Za-z0-9_])/Users/|\b[A-Za-z]:[\\/]Users[\\/])(?P<user>[^/\\\s\"'<>`)\]]+)")),
]

#: Secret patterns: (name, literal triggers, regex). Shapes from each provider's token format.
SECRETS: list[tuple[str, tuple[str, ...], re.Pattern[str]]] = [
    ("GitHub token", ("ghp_", "gho_", "ghu_", "ghs_", "ghr_"), re.compile(r"\bgh[pousr]_[A-Za-z0-9]{36,}\b")),
    ("GitHub fine-grained token", ("github_pat_",), re.compile(r"\bgithub_pat_[A-Za-z0-9_]{50,}\b")),
    ("AWS access key id", ("AKIA", "ASIA"), re.compile(r"\b(?:AKIA|ASIA)[0-9A-Z]{16}\b")),
    ("Anthropic API key", ("sk-ant-",), re.compile(r"\bsk-ant-[A-Za-z0-9_-]{20,}")),
    ("OpenAI API key", ("sk-",), re.compile(r"\bsk-(?!ant-)(?:proj-)?[A-Za-z0-9_-]{32,}")),
    ("Slack token", ("xox",), re.compile(r"\bxox[abposr]-[A-Za-z0-9-]{10,}")),
    ("Google API key", ("AIza",), re.compile(r"\bAIza[0-9A-Za-z_-]{35}\b")),
    ("private key", ("PRIVATE KEY",), re.compile(r"-----BEGIN (?:[A-Z]+ )?PRIVATE KEY-----")),
]


#: A word as private names are matched: path segments and plain words alike.
WORD = re.compile(r"[A-Za-z0-9._-]+")


def name_hash(word: str) -> str:
    """The SHA-256 (hex) of a word, lower-cased and without leading or trailing ``.``, ``_``, ``-``."""
    return hashlib.sha256(word.strip("._-").lower().encode("utf-8")).hexdigest()


def scan_text(text: str, allow: dict, paths: bool = True) -> list[tuple[int, str]]:
    """Problems in a text, as ``[(line number, name)]``; line numbers start at 1.

    Each pattern runs once over the whole text (much faster than line by line on the large legacy
    ontologies); a line number is worked out only for a match. Exact snippets from
    ``allowed_text`` are blanked out first, keeping their length so offsets stay put.
    ``paths=False`` checks secrets only (for allow-listed files).
    """
    for snippet in allow.get("allowed_text", []):
        text = text.replace(snippet, " " * len(snippet))
    placeholders = set(allow.get("placeholder_users", []))
    private_hashes = set(allow.get("private_name_sha256", []))
    found: list[tuple[int, str]] = []

    def line_of(offset: int) -> int:
        return text.count("\n", 0, offset) + 1

    if paths and private_hashes:
        # Hash each distinct word once; look for positions only when one matches (rare).
        hits = {w for w in set(WORD.findall(text)) if name_hash(w) in private_hashes}
        if hits:
            for m in WORD.finditer(text):
                if m.group(0) in hits:
                    # Never echo the name: that would publish it.
                    found.append((line_of(m.start()), "private workspace name"))
    if paths:
        for name, triggers, rx in PRIVATE_PATHS:
            if not any(t in text for t in triggers):
                continue
            for m in rx.finditer(text):
                user = m.groupdict().get("user")
                if user is not None and user in placeholders:
                    continue
                found.append((line_of(m.start()), f"{name} ({m.group(0)})"))
    for name, triggers, rx in SECRETS:
        if not any(t in text for t in triggers):
            continue
        for m in rx.finditer(text):
            # Never echo a secret into a public log: report its kind only.
            found.append((line_of(m.start()), name))
    return sorted(found)


def check(lines: dict[str, list[tuple[int, str]]], allow: dict) -> list[common.Problem]:
    """Problems in ``{path: [(line number, text)]}``, given the ``[private_paths]`` allow-list."""
    skipped = allow.get("files", [])
    problems: list[common.Problem] = []
    for path, numbered in lines.items():
        paths = not common.matches(path, skipped)
        for line_no, text in numbered:
            for _, name in scan_text(text, allow, paths):
                problems.append((path, line_no, name))
    return problems


def check_files(files: list[str], allow: dict) -> list[common.Problem]:
    """Problems in whole tracked files (``--all`` mode); binary files are skipped."""
    skipped = allow.get("files", [])
    problems: list[common.Problem] = []
    for path in files:
        text = common.read_text(path)
        if text is None:
            continue
        for line_no, name in scan_text(text, allow, not common.matches(path, skipped)):
            problems.append((path, line_no, name))
    return problems


def main(argv: list[str] | None = None) -> int:
    parser = argparse.ArgumentParser(description=__doc__.split("\n\n")[0])
    mode = parser.add_mutually_exclusive_group(required=True)
    mode.add_argument("--base", help="check only the lines added since this commit")
    mode.add_argument("--all", action="store_true", help="check every tracked file")
    args = parser.parse_args(argv)
    allow = common.load_allowlist("private_paths")

    if args.base:
        lines = common.added_lines(args.base)
        problems = check(lines, allow)
    else:
        files = common.tracked_files()
        problems = check_files(files, allow)
        problems += [("tools/checks/allowlist.toml", 0, f"[private_paths] entry matches no file: {g}")
                     for g in common.unused_entries(allow.get("files", []), files)]

    return common.report(
        problems,
        "Private paths and secrets",
        "Replace a private path with a placeholder such as /Users/you or a relative path. "
        "Revoke a leaked secret first, then remove it. Legacy data files can be listed in "
        "tools/checks/allowlist.toml, with a reason (see CONTRIBUTING.md, 'Fast PR checks').",
    )


if __name__ == "__main__":
    sys.exit(main())
