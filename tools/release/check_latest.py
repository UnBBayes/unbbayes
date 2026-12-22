#!/usr/bin/env python3
"""Only a desktop release (``v4.x.y``) may be GitHub's "latest release" (#2439).

``releases/latest`` is the link visitors follow. On 2026-12-22 GitHub marked ``web-v1.0.0`` latest, so it
sent them to Web instead of Desktop. docs-on-release says every other product publishes with
``--latest=false``; this makes that a check instead of a rule people remember. Two parts:

1. **publish flags** (``--flags``, also run by the unit tests, so every PR): each ``gh release create`` or
   ``gh release edit`` in ``.github/workflows`` must carry ``--latest=false``, or ``--latest`` (the desktop
   release, published by hand, is the only place that omits the false). A new publish path without the flag fails.
2. **post-publish** (``--latest``): reads ``gh api repos/<repo>/releases/latest`` and fails unless it is the
   newest final desktop tag. Run it before and after every publish; the release kit stays open until it passes.

    python3 tools/release/check_latest.py --flags
    python3 tools/release/check_latest.py --latest [--repo UnBBayes/unbbayes]

Standard library plus the ``gh`` CLI (only for ``--latest``). Exit 0 when it passes, 1 otherwise.
"""
from __future__ import annotations

import argparse
import json
import re
import subprocess
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
#: a final desktop tag: v4.49.0 (no prefix, no rc/alpha, no -p<n> plug-in suffix)
DESKTOP_TAG = re.compile(r"^v(\d+)\.(\d+)\.(\d+)$")
#: a ``gh release create|edit`` command, with its backslash-continued lines joined
RELEASE_CMD = re.compile(r"gh release (?:create|edit)\b")


def newest_desktop(tags: list[str]) -> str | None:
    """The highest final desktop tag among ``tags``, or None."""
    found = [(tuple(int(g) for g in m.groups()), t) for t in tags if (m := DESKTOP_TAG.match(t))]
    return max(found)[1] if found else None


def check_latest(latest_tag: str, tags: list[str]) -> str | None:
    """None if ``latest_tag`` is the newest final desktop tag, else the problem in one line."""
    want = newest_desktop(tags)
    if want is None:
        return "no final desktop tag (v<major>.<minor>.<patch>) found to compare with"
    if latest_tag != want:
        return f"GitHub's latest release is {latest_tag}, expected the newest desktop release {want}: " \
               f"run `gh release edit {want} --latest`"
    return None


def release_commands(text: str) -> list[tuple[int, str]]:
    """``(line number, full command)`` of each ``gh release create|edit`` in ``text``, continuations joined."""
    lines = text.splitlines()
    out = []
    for i, line in enumerate(lines):
        if RELEASE_CMD.search(line) and not line.lstrip().startswith("#"):
            cmd, j = line, i
            while cmd.rstrip().endswith("\\") and j + 1 < len(lines):
                j += 1
                cmd += " " + lines[j].strip()
            out.append((i + 1, cmd))
    return out


def check_flags(text: str, name: str) -> list[str]:
    """Problems in one workflow file: each release command without ``--latest=false`` (or ``--latest``)."""
    return [f"{name}:{n}: `gh release` without --latest=false (only the desktop release may be latest, #2439)"
            for n, cmd in release_commands(text) if "--latest" not in cmd]


def flag_problems(root: Path = ROOT) -> list[str]:
    problems = []
    for p in sorted((root / ".github" / "workflows").glob("*.y*ml")):
        problems += check_flags(p.read_text(encoding="utf-8"), str(p.relative_to(root)))
    return problems


def gh_json(*args: str):
    return json.loads(subprocess.run(["gh", *args], check=True, capture_output=True, text=True).stdout)


def main(argv: list[str]) -> int:
    ap = argparse.ArgumentParser(description=__doc__.split("\n")[0])
    mode = ap.add_mutually_exclusive_group(required=True)
    mode.add_argument("--flags", action="store_true", help="every workflow publish carries --latest=false")
    mode.add_argument("--latest", action="store_true", help="GitHub's latest release is the newest desktop one")
    ap.add_argument("--repo", default="UnBBayes/unbbayes")
    a = ap.parse_args(argv)
    if a.flags:
        problems = flag_problems()
    else:
        latest = gh_json("api", f"repos/{a.repo}/releases/latest")["tag_name"]
        tags = [r["tagName"] for r in gh_json("release", "list", "--repo", a.repo, "--limit", "200",
                                                "--json", "tagName")]
        msg = check_latest(latest, tags)
        problems = [msg] if msg else []
    for p in problems:
        print(p)
    if not problems:
        print("ok")
    return 1 if problems else 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
