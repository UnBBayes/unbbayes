#!/usr/bin/env python3
"""Every version that a module says is on Maven Central must be there (#2979).

Incremental Junction Tree's README and notes said that 1.0.5 was on Maven Central; it was never uploaded, so whoever
copied the dependency got a build error. This asks Maven Central for each claimed version. A claim is one of:

- a ``<dependency>`` on ``org.unbbayes`` with a version, or a coordinate, in a module's README that mentions Maven Central;
- a coordinate such as ``org.unbbayes:unbbayes.metaphor:1.3.0`` in a line about Maven Central in the newest section of a
  module's RELEASE.txt. Older sections are not read: they stay as they shipped.

A sentence that gives no coordinate can't be checked, and is not reported. Run it after the versions of a release are
published, before its notes go out: a version that is still to be uploaded is reported as missing.

    python3 tools/release/check_central.py

Standard library only; needs the network. Exit 1 if a version is missing. If Maven Central can't be reached, it only
warns: that says nothing about the version.
"""
from __future__ import annotations

import re
import sys
import urllib.error
import urllib.request
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
CENTRAL = "https://repo1.maven.org/maven2"
GROUP = "org.unbbayes"

#: group:artifact:version; the version starts with a digit and doesn't take the full stop of its sentence
COORDINATE = re.compile(re.escape(GROUP) + r":([\w.-]+):(\d[\w-]*(?:\.[\w-]+)*)")
DEPENDENCY = re.compile(r"<dependency>(.*?)</dependency>", re.S)
#: the first line of a version's section in a RELEASE.txt: "... VERSION 1.0.5", or Monte Carlo's "Version 1.2.1"
SECTION = re.compile(r"^(?:.*\bVERSION|Version) \d", re.M)
ABOUT_CENTRAL = re.compile(r"\bMaven\s+Central\b", re.I)


def newest_section(notes: str) -> str:
    """The text of a RELEASE.txt up to its second version heading."""
    starts = [m.start() for m in SECTION.finditer(notes)]
    return notes[:starts[1]] if len(starts) > 1 else notes


def claims_in_readme(text: str) -> set[tuple[str, str]]:
    """``(artifact, version)`` of each org.unbbayes dependency or coordinate, if the README mentions Maven Central."""
    if not ABOUT_CENTRAL.search(text):
        return set()
    found = set(COORDINATE.findall(text))
    for block in DEPENDENCY.findall(text):
        tag = {name: value.strip() for name, value in re.findall(r"<(groupId|artifactId|version)>([^<]*)</", block)}
        # a placeholder such as <version>${...}</version> claims no version
        if tag.get("groupId") == GROUP and tag.get("artifactId") and tag.get("version", "")[:1].isdigit():
            found.add((tag["artifactId"], tag["version"]))
    return found


def claims_in_notes(text: str) -> set[tuple[str, str]]:
    """``(artifact, version)`` of each coordinate in a line about Maven Central in the newest section."""
    lines = newest_section(text).splitlines()
    return {claim for line in lines if ABOUT_CENTRAL.search(line) for claim in COORDINATE.findall(line)}


def all_claims(root: Path) -> dict[tuple[str, str], list[str]]:
    """Each claimed version, with the files that claim it."""
    found: dict[tuple[str, str], list[str]] = {}
    for folder in sorted((root / "modules").iterdir()):
        for name, read in (("README.txt", claims_in_readme), ("README.md", claims_in_readme),
                           ("RELEASE.txt", claims_in_notes)):
            path = folder / name
            if path.is_file():
                # old files are in ISO-8859-1; what is looked for is ASCII
                for claim in read(path.read_text(encoding="utf-8", errors="replace")):
                    found.setdefault(claim, []).append(path.relative_to(root).as_posix())
    return found


def on_central(artifact: str, version: str) -> bool | None:
    """True or False if Maven Central says so, None if it can't be asked."""
    url = f"{CENTRAL}/{GROUP.replace('.', '/')}/{artifact}/{version}/{artifact}-{version}.pom"
    try:
        with urllib.request.urlopen(urllib.request.Request(url, method="HEAD"), timeout=20):
            return True
    except urllib.error.HTTPError as e:
        return False if e.code == 404 else None
    except OSError:  # no network, a timeout, a refused connection
        return None


def main(root: Path = ROOT, ask=on_central) -> int:
    missing = 0
    claims = sorted(all_claims(root).items())
    for (artifact, version), files in claims:
        there = ask(artifact, version)
        name = f"{GROUP}:{artifact}:{version}"
        if there:
            print(f"ok: {name}")
        elif there is None:
            print(f"warning: could not ask Maven Central for {name}", file=sys.stderr)
        else:
            missing += 1
            print(f"error: {name} is not on Maven Central, but {' and '.join(files)} say(s) so", file=sys.stderr)
    print(f"{len(claims)} version(s) claimed, {missing} missing")
    return 1 if missing else 0


if __name__ == "__main__":
    sys.exit(main())
