#!/usr/bin/env python3
"""Fail on broken relative links in Markdown files outside the docs site (issue #1509).

The docs site (``docs/``) is built by MkDocs with ``--strict``, which already fails on a broken link
or anchor there. Markdown elsewhere (``README.md``, ``CONTRIBUTING.md``, module READMEs, REVIEW and
release notes, ``testdata/parity/README.md`` ...) is read on github.com, and nothing checked its
links until now. This check resolves each relative link in those files:

* ``[text](path)``, ``[text](path#anchor)``, ``[text](#anchor)``, ``<a href="...">`` and reference
  definitions (``[id]: path``);
* the target must be a tracked file or folder (relative to the file, or to the repository root when
  it starts with ``/``, as on github.com);
* an anchor into a Markdown file must match one of its headings, slugged as GitHub does (lower
  case, punctuation dropped, spaces to ``-``, repeats numbered ``-1``, ``-2`` ...).

Links with a scheme (``https:``, ``mailto:``) are left to the weekly external-link job in
``docs.yml``. Code spans and fenced code blocks are skipped.

On a pull request (``--base``) only the Markdown files the PR adds or changes are checked; with
``--all`` every tracked Markdown file outside ``docs/``. ``--docs-changed`` prints whether the PR
touches the docs site, which the workflow uses to decide whether to run ``mkdocs build --strict``.

Usage, from the repository root::

    python3 tools/checks/doc_links.py --base origin/main
    python3 tools/checks/doc_links.py --all

Tests: ``python3 -m unittest discover tools/checks``.
"""

from __future__ import annotations

import argparse
import re
import sys
from pathlib import PurePosixPath
from urllib.parse import unquote

import common

#: Folder MkDocs builds with --strict; its pages are left to that build.
DOCS_DIR = "docs/"

#: Paths whose change means the docs site must be rebuilt with --strict.
DOCS_SITE_GLOBS = ["docs/*", "mkdocs.yml", "tools/mkdocs/*"]

FENCE = re.compile(r"^\s*(```|~~~)")
INLINE_CODE = re.compile(r"`+[^`]*`+")
#: [text](target "title") — the target stops at whitespace or the closing parenthesis; <target> form too.
INLINE_LINK = re.compile(r"!?\[(?:[^\[\]]|\[[^\]]*\])*\]\(\s*(<[^>]*>|[^)\s]+)(?:\s+[\"'(][^)]*)?\)")
REF_DEF = re.compile(r"^\s{0,3}\[[^\]]+\]:\s*(<[^>]*>|\S+)")
HTML_HREF = re.compile(r"""<a\s[^>]*?href\s*=\s*["']([^"']+)["']""", re.IGNORECASE)
HEADING = re.compile(r"^\s{0,3}(#{1,6})\s+(.*?)\s*#*\s*$")
HTML_ID = re.compile(r"""<a\s[^>]*?(?:id|name)\s*=\s*["']([^"']+)["']""", re.IGNORECASE)
SCHEME = re.compile(r"^[A-Za-z][A-Za-z0-9+.-]*:")


def github_slug(heading: str) -> str:
    """The anchor GitHub gives a heading, before repeats are numbered.

    GitHub lower-cases the text, drops markup and every character that is not a letter, digit,
    space, ``-`` or ``_``, then turns each space into ``-``.
    """
    text = re.sub(r"!?\[([^\]]*)\]\([^)]*\)", r"\1", heading)  # links keep their text
    text = re.sub(r"<[^>]+>", "", text)  # inline HTML
    text = text.replace("`", "").lower()
    text = re.sub(r"[^\w\- ]", "", text)
    return text.replace(" ", "-")


def strip_code(text: str) -> list[tuple[int, str]]:
    """The lines of a Markdown text outside fenced code, with code spans blanked; numbered from 1."""
    lines: list[tuple[int, str]] = []
    in_fence = None
    for no, line in enumerate(text.splitlines(), start=1):
        m = FENCE.match(line)
        if m:
            if in_fence is None:
                in_fence = m.group(1)
            elif m.group(1) == in_fence:
                in_fence = None
            continue
        if in_fence is None:
            lines.append((no, INLINE_CODE.sub(lambda c: " " * len(c.group(0)), line)))
    return lines


def anchors(text: str) -> set[str]:
    """Every anchor a Markdown file offers on github.com: heading slugs (numbered) and HTML ids."""
    seen: dict[str, int] = {}
    result: set[str] = set()
    for _, line in strip_code(text):
        h = HEADING.match(line)
        if h:
            slug = github_slug(h.group(2))
            n = seen.get(slug, 0)
            result.add(slug if n == 0 else f"{slug}-{n}")
            seen[slug] = n + 1
        result.update(HTML_ID.findall(line))
    return result


def links(text: str) -> list[tuple[int, str]]:
    """The link targets in a Markdown text, as ``[(line number, target)]``."""
    found: list[tuple[int, str]] = []
    for no, line in strip_code(text):
        for rx in (INLINE_LINK, HTML_HREF):
            for m in rx.finditer(line):
                found.append((no, m.group(1).strip("<>")))
        m = REF_DEF.match(line)
        if m:
            found.append((no, m.group(1).strip("<>")))
    return found


def check_file(path: str, text: str, tracked: set[str], folders: set[str],
               read=common.read_text) -> list[common.Problem]:
    """Broken relative links in one Markdown file.

    ``tracked`` and ``folders`` are the repository's files and folders; ``read`` returns another
    file's text (for anchors into it).
    """
    problems: list[common.Problem] = []
    here = PurePosixPath(path).parent
    for no, target in links(text):
        if not target or SCHEME.match(target) or target.startswith("//"):
            continue
        raw_path, _, anchor = target.partition("#")
        raw_path = unquote(raw_path.split("?")[0])
        if raw_path:
            joined = raw_path[1:] if raw_path.startswith("/") else str(here / raw_path)
            resolved = _normalise(joined)
            if resolved is None or (resolved not in tracked and resolved.rstrip("/") not in folders):
                problems.append((path, no, f"broken link: {target} (no file {resolved or joined})"))
                continue
        else:
            resolved = path
        if anchor and resolved.lower().endswith(".md") and resolved in tracked:
            other = text if resolved == path else read(resolved) or ""
            if unquote(anchor).lower() not in {a.lower() for a in anchors(other)}:
                problems.append((path, no, f"broken anchor: {target} (no heading #{anchor} in {resolved})"))
    return problems


def _normalise(path: str) -> str | None:
    """Resolve ``.`` and ``..`` in a repository-relative path; None when it leaves the repository."""
    parts: list[str] = []
    for part in path.split("/"):
        if part in ("", "."):
            continue
        if part == "..":
            if not parts:
                return None
            parts.pop()
        else:
            parts.append(part)
    return "/".join(parts)


def main(argv: list[str] | None = None) -> int:
    parser = argparse.ArgumentParser(description=__doc__.split("\n\n")[0])
    mode = parser.add_mutually_exclusive_group(required=True)
    mode.add_argument("--base", help="check only the Markdown files changed since this commit")
    mode.add_argument("--all", action="store_true", help="check every tracked Markdown file")
    parser.add_argument("--docs-changed", action="store_true",
                        help="with --base: print docs_changed=true|false and exit")
    args = parser.parse_args(argv)
    allow = common.load_allowlist("doc_links")
    skipped = allow.get("files", [])

    tracked_list = common.tracked_files()
    candidates = common.changed_files(args.base) if args.base else tracked_list
    if args.docs_changed:
        changed = any(common.matches(p, DOCS_SITE_GLOBS) for p in candidates)
        print(f"docs_changed={'true' if changed else 'false'}")
        return 0

    tracked = set(tracked_list)
    folders = {str(p) for f in tracked_list for p in PurePosixPath(f).parents if str(p) != "."}
    problems: list[common.Problem] = []
    for path in candidates:
        if not path.lower().endswith(".md") or path.startswith(DOCS_DIR) or common.matches(path, skipped):
            continue
        text = common.read_text(path)
        if text is not None:
            problems += check_file(path, text, tracked, folders)
    if args.all:
        problems += [("tools/checks/allowlist.toml", 0, f"[doc_links] entry matches no file: {g}")
                     for g in common.unused_entries(skipped, tracked_list)]

    return common.report(
        problems,
        "Doc links",
        "Fix the path or the anchor (anchors follow the heading text, as on github.com). "
        "Links into docs/ are checked by mkdocs build --strict (see CONTRIBUTING.md, 'Fast PR checks').",
    )


if __name__ == "__main__":
    sys.exit(main())
