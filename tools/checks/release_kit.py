#!/usr/bin/env python3
"""Fail when a release's REVIEW file does not account for the whole release kit (issue #1509).

Every release ships a review kit (Rommel, 2026-12-12: standard for every release): what's-new and
changelog, a tutorial, a user guide or reference docs, a news post with pictures, screenshots and
worked examples, a try-it build, a test list, ``REVIEW.md``, all behind one review hub. An item that
does not apply is marked so, with a reason; it is never just left out.

This check reads each ``REVIEW*.md`` file a pull request adds or changes (``--base``), or every one
(``--all``), and requires:

1. a heading that contains **Release kit** (any level, any case);
2. in that section, a mention of each kit item (the names in ``KIT_ITEMS``; synonyms allowed);
3. every table row or list item in that section that says "not applicable" (or "N/A") gives a
   reason after it, at least a few words.

It checks the shape, not the quality: whether a tutorial is good is the reviewer's call.

Exceptions (REVIEW files written before the rule) live in ``tools/checks/allowlist.toml``
(``[release_kit]``).

Usage, from the repository root::

    python3 tools/checks/release_kit.py --base origin/main
    python3 tools/checks/release_kit.py --all

Tests: ``python3 -m unittest discover tools/checks``.
"""

from __future__ import annotations

import argparse
import re
import sys

import common

#: Files this check reads: REVIEW.md, REVIEW-1.0.0.md ... at any depth (case-sensitive).
REVIEW_GLOBS = ["REVIEW*.md", "*/REVIEW*.md"]

#: The kit items, each with the words that count as naming it (regexes, case-insensitive).
KIT_ITEMS: list[tuple[str, str]] = [
    ("what's-new and changelog", r"what['’]?s[ -]new|changelog|release notes"),
    ("tutorial", r"tutorial"),
    ("user guide or reference docs", r"user guide|reference doc"),
    ("news post with pictures", r"news"),
    ("screenshots and worked examples", r"screenshot|worked example"),
    ("try-it build", r"try[ -]it"),
    ("test list", r"test list"),
    ("review hub", r"review hub|\bhub\b"),
]

HEADING = re.compile(r"^(#{1,6})\s+(.*)$")
NOT_APPLICABLE = re.compile(r"\b(?:not applicable|n/a)\b[\s:.,;—–()-]*(?P<rest>.*)", re.IGNORECASE)
#: A reason needs at least this many words after "not applicable".
MIN_REASON_WORDS = 3


def kit_section(text: str) -> tuple[int, list[tuple[int, str]]] | None:
    """The "Release kit" section: (heading line number, [(line number, line)]), or None.

    The section runs to the next heading of the same or a higher level.
    """
    lines = text.splitlines()
    start = level = None
    body: list[tuple[int, str]] = []
    for no, line in enumerate(lines, start=1):
        h = HEADING.match(line)
        if start is None:
            if h and re.search(r"release kit", h.group(2), re.IGNORECASE):
                start, level = no, len(h.group(1))
            continue
        if h and len(h.group(1)) <= level:
            break
        body.append((no, line))
    return None if start is None else (start, body)


def check_text(path: str, text: str) -> list[common.Problem]:
    """Problems with one REVIEW file's kit section."""
    section = kit_section(text)
    if section is None:
        return [(path, 1, "no 'Release kit' section: add one that lists every kit item, "
                          "present or not applicable with a reason")]
    heading_line, body = section
    joined = "\n".join(line for _, line in body)
    problems: list[common.Problem] = []
    for name, rx in KIT_ITEMS:
        if not re.search(rx, joined, re.IGNORECASE):
            problems.append((path, heading_line, f"release kit: no line for '{name}' "
                                                 "(say where it is, or why it does not apply)"))
    for no, line in body:
        m = NOT_APPLICABLE.search(line)
        if m:
            reason = re.sub(r"[|*_`]", " ", m.group("rest"))
            if len(reason.split()) < MIN_REASON_WORDS:
                problems.append((path, no, "release kit: 'not applicable' needs a reason after it"))
    return problems


def main(argv: list[str] | None = None) -> int:
    parser = argparse.ArgumentParser(description=__doc__.split("\n\n")[0])
    mode = parser.add_mutually_exclusive_group(required=True)
    mode.add_argument("--base", help="check only the REVIEW files changed since this commit")
    mode.add_argument("--all", action="store_true", help="check every tracked REVIEW file")
    args = parser.parse_args(argv)
    skipped = common.load_allowlist("release_kit").get("files", [])

    tracked = common.tracked_files()
    candidates = common.changed_files(args.base) if args.base else tracked
    problems: list[common.Problem] = []
    for path in candidates:
        if common.matches(path, REVIEW_GLOBS) and not common.matches(path, skipped):
            text = common.read_text(path)
            if text is not None:
                problems += check_text(path, text)
    if args.all:
        problems += [("tools/checks/allowlist.toml", 0, f"[release_kit] entry matches no file: {g}")
                     for g in common.unused_entries(skipped, tracked)]

    return common.report(
        problems,
        "Release kit",
        "Add a 'Release kit' section to the REVIEW file with one line per item: where it is, "
        "or 'not applicable' and why (see CONTRIBUTING.md, 'Fast PR checks').",
    )


if __name__ == "__main__":
    sys.exit(main())
