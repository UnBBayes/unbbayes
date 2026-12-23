#!/usr/bin/env python3
"""Fail on SourceForge links outside an explicit allow-list (#1123).

Since #1122 the current releases, the issue tracker and the docs are on GitHub. SourceForge links stay
only where they are history or attribution, or where GitHub has no copy of a file yet (#190). This check
keeps it that way: it scans ``docs/**/*.md``, ``README.md`` and ``mkdocs.yml`` for links to
``sourceforge.net`` or ``sf.net`` (any subdomain) and prints ``file:line: url`` for every link that no
entry of ``ALLOW`` covers. It exits with 1 if it found one, or if an exact entry no longer matches any
link (so the list shrinks when a link is removed).

Run from the repository root (CI does, in .github/workflows/docs.yml)::

    python3 tools/docs/check_sourceforge_links.py

Tests: ``python3 -m unittest discover tools/docs``.

A link is a URL with a scheme (``https://sourceforge.net``) or a host followed by a path
(``sourceforge.net/projects/x``). The bare name in prose ("access to sourceforge.net") is not a link.
"""

from __future__ import annotations

import argparse
import re
import sys
from dataclasses import dataclass
from fnmatch import fnmatchcase
from pathlib import Path

# Files scanned, as globs relative to the repository root.
SCANNED = ("docs/**/*.md", "README.md", "mkdocs.yml")

# A SourceForge URL: optional scheme, optional subdomains, then sourceforge.net or sf.net. It needs a
# scheme or a "/" after the host to count as a link; it ends at white space or Markdown/HTML delimiters.
LINK = re.compile(
    r"(?:(?P<scheme>[a-z][a-z0-9+.-]*:)?//)?"
    r"(?<![\w.-])(?P<host>(?:[\w-]+\.)*(?:sourceforge|sf)\.net)\b"
    r"(?P<path>/[^\s<>()\[\]\"'`]*)?",
    re.IGNORECASE,
)

# Punctuation that ends a sentence rather than the URL, as in "see <url>." or "at https://x/y, and".
TRAILING = ".,;:!?*_"


@dataclass(frozen=True)
class Allow:
    """One allow-list entry.

    ``paths`` are globs relative to the repository root (``fnmatch``, so ``*`` also crosses ``/``).
    ``url`` is a regular expression that must match the whole URL, without its scheme
    (``sourceforge.net/projects/unbbayes/``). ``line`` is an optional regular expression the line must
    also contain, for allowing a kind of line (the wiki "Source:" lines) rather than one link.
    ``exact`` entries name specific links; the check fails when one of them matches nothing, so stale
    entries are removed. Pattern entries (``exact=False``) may match nothing.
    """

    paths: tuple[str, ...]
    url: str
    reason: str
    line: str | None = None
    exact: bool = True

    def matches(self, path: str, url: str, text: str) -> bool:
        return (
            any(fnmatchcase(path, glob) for glob in self.paths)
            and re.fullmatch(self.url, url, re.IGNORECASE) is not None
            and (self.line is None or re.search(self.line, text) is not None)
        )


def _files(*suffixes: str) -> str:
    """An exact-URL pattern for one or more paths under sourceforge.net/projects/unbbayes/files/."""
    alternatives = "|".join(re.escape(s) for s in suffixes)
    return r"sourceforge\.net/projects/unbbayes/files/(?:" + alternatives + ")"


PLUGINS = "UnBBayes%20Plugin%20Framework/"
MEBN = PLUGINS + "Plugins/Probabilistic%20Networks/MEBN/"
WIKI = "docs/wiki/"

# The allow-list. Keep it tight: a new "download from SourceForge" link must fail. Each entry says why it
# is allowed; the PR body of #1442 (#1122) lists the same links.
ALLOW: tuple[Allow, ...] = (
    # --- Allowed by pattern ---------------------------------------------------------------------------
    Allow(
        paths=("docs/project/sourceforge/*",),
        url=r".*",
        reason="History: the archived SourceForge project pages (#305) link to SourceForge by nature.",
        exact=False,
    ),
    Allow(
        paths=("docs/project/history.md", "docs/pt/historia.md"),
        url=r"sourceforge\.net/projects/unbbayes/",
        reason="History: the History page (#151) cites the paper's 2002 reference to the SourceForge project page "
               "and says where the project grew up.",
        exact=False,
    ),
    Allow(
        paths=("docs/get-started/downloads.md",),
        url=r"sourceforge\.net/projects/unbbayes/files/.*",
        reason="History: the legacy-release list names each file's original SourceForge folder (#190), and the "
               "page points to the read-only SourceForge files area as a fallback mirror.",
        exact=False,
    ),
    Allow(
        paths=(WIKI + "*.md",),
        url=r"sourceforge\.net/p/unbbayes/wiki/[^/]+/",
        line=r"^> \*\*Source:\*\* ",
        reason="Attribution: each wiki page's 'Source:' line names the SourceForge page it was copied from.",
        exact=False,
    ),
    Allow(
        paths=(WIKI + "*.md",),
        url=r"sourceforge\.net/p/unbbayes/wiki/[^/]+/",
        line=r"comment\(s\) on SourceForge; they were not copied",
        reason="Attribution: the wiki comments were not copied; the line links to the original page.",
        exact=False,
    ),
    Allow(
        paths=("docs/**",),
        url=r"jpf\.sourceforge\.net/.*",
        reason="Third party: the Java Plugin Framework's own site, not the UnBBayes project.",
        exact=False,
    ),
    # --- History and attribution ----------------------------------------------------------------------
    Allow(
        paths=("README.md",),
        url=r"sourceforge\.net/projects/unbbayes/",
        reason="History: 'Former project page (read-only archive, mailing lists)'.",
    ),
    Allow(
        paths=("docs/index.md",),
        url=r"sourceforge\.net/p/unbbayes/wiki/",
        reason="History: 'These pages replace the SourceForge wiki'.",
    ),
    Allow(
        paths=("docs/project/contributing-docs.md", WIKI + "README.md"),
        url=r"sourceforge\.net/p/unbbayes/wiki/browse_pages/",
        reason="History: where the wiki copy was imported from (#145).",
    ),
    Allow(
        paths=(WIKI + "license.md",),
        url=r"sourceforge\.net/p/unbbayes/discussion/",
        reason="History: the old discussion forum, still online (read-only).",
    ),
    Allow(
        paths=("docs/project/svn-history.md",),
        url=r"svn\.code\.sf\.net/p/unbbayes/code",
        reason="History: the address of the SourceForge SVN repository the GitHub history came from.",
    ),
    # --- Contact and data source ----------------------------------------------------------------------
    Allow(
        paths=(WIKI + "license.md",),
        url=r"sourceforge\.net/u/mladeira/profile/send_message",
        reason="Contact: commercial licensing. Only a maintainer can say what replaces it (open review note).",
    ),
    Allow(
        paths=("docs/research/strategy/mebn-adoption.md",),
        url=_files(PLUGINS + "Plugins/Probabilistic%20Networks"),
        reason="Data source: Appendix A's script reads SourceForge download statistics.",
    ),
    # --- Older versions, up to 4.22.18 (no GitHub copy yet, #190) ---------------------------------------
    Allow(
        paths=(
            "docs/get-started/install.md",
            "docs/pt/instalar.md",
            "docs/project/whats-new/index.md",
            "docs/pt/novidades/index.md",
            WIKI + "home.md",
        ),
        url=_files(""),
        reason="Older versions: releases up to 4.22.18 (2020) are only on SourceForge (#190).",
    ),
    Allow(
        paths=(WIKI + "using-unbbayes-as-api.md",),
        url=_files(
            PLUGINS,
            PLUGINS + "Core/",
            MEBN,
            MEBN + "1.18.X/",
            MEBN + "PR-OWL2/",
            MEBN + "PR-OWL2/1.2.X/unofficial_versions/",
        ),
        reason="Older versions: the core and plug-in folders this page was written for (#190).",
    ),
    Allow(
        paths=(WIKI + "installation-instruction-of-unbbayes-mebn-plug-in-and-links-to-tutorials.md",),
        url=r"sourceforge\.net/projects/unbbayes/|"
        + _files(
            MEBN,
            MEBN + "1.18.X/",
            MEBN + "1.18.X/unbbayes.prs.mebn-1.18.14-dist.zip/download",
            MEBN + "PR-OWL2/1.2.X/unofficial_versions/",
        ),
        reason="Older versions: the 'Older releases' section and the old MEBN and PR-OWL 2 folders (#190).",
    ),
    Allow(
        paths=(WIKI + "dynamic-recursive-models-in-unbbayes-mebn.md",),
        url=_files(MEBN),
        reason="Older versions of the MEBN plug-in (#190).",
    ),
    Allow(
        paths=(WIKI + "unbbayes-learning.md",),
        url=_files(PLUGINS + "Plugins/Learning/"),
        reason="Older versions of the Learning plug-in (#190).",
    ),
    Allow(
        paths=(WIKI + "a-tutorial-on-how-to-create-monte-carlo-samples.md",),
        url=_files(PLUGINS + "Plugins/Simulation/"),
        reason="Older versions of the Simulation plug-in (#190).",
    ),
    # --- Files with no GitHub copy yet (#190) -----------------------------------------------------------
    Allow(
        paths=(WIKI + "installation-instruction-of-unbbayes-mebn-plug-in-and-links-to-tutorials.md",),
        url=_files(
            MEBN + "1.14.X/Tutorial_MEBN_SimpleVehicleID.pdf/download",
            MEBN + "PR-OWL2/PR-OWL_2_Tutorial_Patient_Diagnosis.pdf/download",
            MEBN + "PR-OWL2/VehicleIDPO%20Tutorial_120304_v7.pdf/download",
        ),
        reason="Tutorials: the MEBN and PR-OWL 2 PDF tutorials are only on SourceForge (#190).",
    ),
    Allow(
        paths=(WIKI + "a-tutorial-on-how-to-create-monte-carlo-samples.md",),
        url=_files(PLUGINS + "Plugins/Simulation/Monte%20Carlo/UnBBayesMonteCarloSamplingTutorial.pdf/download"),
        reason="Tutorials: the Monte Carlo PDF tutorial is only on SourceForge (#190).",
    ),
    Allow(
        paths=(WIKI + "unbbayes-mebn-lpd-script.md",),
        url=_files(MEBN + "1.18.X/simpleSoftEvidence.doc/download"),
        reason="Tutorials: the simpleSoftEvidence.doc example is only on SourceForge (#190).",
    ),
    Allow(
        paths=(WIKI + "compatibility-issue-of-openjdk-and-jpf.md",),
        url=_files(PLUGINS + "misc/jpf-1.5.jar/download", PLUGINS + "misc/older/jpf-1.5.jar/download"),
        reason="Workaround: the patched jpf-1.5.jar is only on SourceForge (#190).",
    ),
)


@dataclass(frozen=True)
class Link:
    path: str
    line: int
    url: str


def find_links(text: str, path: str) -> list[Link]:
    """Every SourceForge link in ``text``, with its 1-based line number. ``url`` has no scheme."""
    links = []
    for number, line in enumerate(text.splitlines(), start=1):
        for match in LINK.finditer(line):
            if match.group("path") is None and match.group(0).find("//") < 0:
                continue  # "sourceforge.net" in prose, not a link
            url = (match.group("host") + (match.group("path") or "")).rstrip(TRAILING)
            links.append(Link(path, number, url))
    return links


def check(files: dict[str, str], allow: tuple[Allow, ...] = ALLOW) -> tuple[list[Link], list[Allow]]:
    """Check ``files`` (repository-relative path -> text).

    Returns the links no entry allows, and the exact entries that allowed nothing.
    """
    used: set[int] = set()
    denied = []
    for path in sorted(files):
        lines = files[path].splitlines()
        for link in find_links(files[path], path):
            text = lines[link.line - 1]
            hits = [i for i, entry in enumerate(allow) if entry.matches(path, link.url, text)]
            if hits:
                used.update(hits)
            else:
                denied.append(link)
    unused = [entry for i, entry in enumerate(allow) if entry.exact and i not in used]
    return denied, unused


def read_files(root: Path) -> dict[str, str]:
    """The scanned files under ``root``, as repository-relative POSIX path -> text."""
    found = {}
    for pattern in SCANNED:
        for file in sorted(root.glob(pattern)):
            if file.is_file():
                found[file.relative_to(root).as_posix()] = file.read_text(encoding="utf-8")
    return found


def main(argv: list[str] | None = None) -> int:
    parser = argparse.ArgumentParser(description=__doc__.split("\n")[0])
    parser.add_argument("--root", type=Path, default=Path.cwd(), help="repository root (default: .)")
    args = parser.parse_args(argv)

    denied, unused = check(read_files(args.root))
    for link in denied:
        print(f"{link.path}:{link.line}: SourceForge link not allowed: {link.url}")
    for entry in unused:
        print(f"tools/docs/check_sourceforge_links.py: allow-list entry matches no link, remove it: "
              f"{', '.join(entry.paths)} {entry.url}")
    if denied:
        print(
            "\nLink to GitHub instead (releases: https://github.com/UnBBayes/unbbayes/releases). If the link "
            "must stay (history, or a file with no GitHub copy yet), add it to ALLOW in "
            "tools/docs/check_sourceforge_links.py with its reason. See docs/project/contributing-docs.md."
        )
    if denied or unused:
        return 1
    print(f"No SourceForge links outside the allow-list ({len(ALLOW)} entries).")
    return 0


if __name__ == "__main__":
    sys.exit(main())
