#!/usr/bin/env python3
"""Which core the module shards of the Build workflow test on (#2684, #3186).

Most plug-in modules are pinned to a released core (``<unbbayes.core.release>`` in their POM), so their tests also ran on
that old core: a change in the core that broke a module stayed green (#2923). The Uber TL's rulings on #2684 and #3186:

* a pull request that changes anything under ``modules/``: the pinned core;
* any other pull request, and the merge queue: the branch's own core (the version of the root POM);
* everything else (main, nightly, release branches and tags, pull requests into a release branch): the pinned core.

So every module change is tested on both before it merges: on the pinned core in its pull request, on the branch's own in the
queue. Anything unknown, a diff that cannot be read included, takes the pinned core. The POMs do not change: the shards
still build the modules on the pinned core, and only the test command gets ``-Dunbbayes.core.release=<version>``.
The nightly job of ``own_core.py`` (#3046) runs the same modules on main's own core; both scripts share their helpers.

Usage::

    shard_core.py choose --event E --ref REF --base-ref REF [--base REV --head REV] [--github-output FILE]
    shard_core.py args CHOICE            # the Maven argument for the test command, or nothing
    shard_core.py check CHOICE MODULES   # after the tests: fail if a pinned module ran on another core, and explain
                                         # a module's failed tests when they ran on the branch's own core
"""

import argparse
import subprocess
import sys
import xml.etree.ElementTree as ET
from pathlib import Path

from own_core import PROPERTY, _children, _text, is_pinned, own_version, tested_versions

OWN = "own"
PINNED = "pinned"


def choose(event, ref, base_ref, files):
    """``(OWN or PINNED, reason)``; ``files`` are the changed paths, or None when they could not be read."""
    base = base_ref[len("refs/heads/"):] if base_ref.startswith("refs/heads/") else base_ref
    if event not in ("pull_request", "merge_group"):
        return PINNED, "event %s on %s" % (event or "unknown", ref or "an unknown ref")
    if not base or base.startswith("release/"):
        return PINNED, "the base branch is %s" % (base or "unknown")
    if event == "merge_group":
        return OWN, "merge queue"
    if not files:
        return PINNED, "the changed files could not be read"
    touched = [f for f in files if f.startswith("modules/")]
    if touched:
        return PINNED, "the pull request changes %s" % touched[0]
    return OWN, "the pull request changes nothing under modules/"


def changed_files(root, base, head):
    """The paths that differ between two commits, a moved file under both its names; None if git fails."""
    out = subprocess.run(["git", "-C", str(root), "diff", "--name-only", "--no-renames", base, head],
                         capture_output=True, text=True)
    return [line for line in out.stdout.splitlines() if line] if out.returncode == 0 else None


def pinned_version(pom):
    """The core release a module is pinned to, or None if its core dependency does not use the property."""
    if not is_pinned(pom):
        return None
    values = [_text(p, PROPERTY) for p in _children(ET.parse(pom).getroot(), "properties")]
    return values[0] if values else None


def maven_args(root, choice):
    return "-D%s=%s" % (PROPERTY, own_version(root)) if choice == OWN else ""


def failed_classes(module):
    """The simple names of the module's test classes with a failure or an error, from its Surefire reports."""
    failed = []
    for report in sorted((Path(module) / "target" / "surefire-reports").glob("TEST-*.xml")):
        _, suite = next(ET.iterparse(report, events=("start",)))
        if int(suite.get("failures") or 0) + int(suite.get("errors") or 0):
            failed.append((suite.get("name") or report.stem).rsplit(".", 1)[-1])
    return failed


def explain(name, own, pinned, failed):
    """What to do about a module that failed on the branch's own core: look at the core first, not at the module."""
    return ("::error title=%s fails on this branch's core::%s failed on core %s, the core of this branch, not on core %s, "
            "which the module's pom.xml asks for. If this pull request leaves modules/ alone, the module is the same as on "
            "main, so look at the change in the core first. To see whether it passes on the core it asks for: "
            "mvn -Dmaven.repo.local=/tmp/m2-pinned -DskipTests install, then mvn -Dmaven.repo.local=/tmp/m2-pinned "
            "-f modules/pom.xml -pl %s -am -Dsurefire.failIfNoSpecifiedTests=false -Dtest=%s test"
            % (name, ", ".join(failed), own, pinned, name, ",".join(failed)))


def check(root, choice, modules):
    """``(lines to print, whether all is well)`` for the shard's modules (folder names under modules/)."""
    lines, ok = [], True
    for name in modules:
        folder = Path(root) / "modules" / name
        pinned = pinned_version(folder / "pom.xml")
        if pinned is None:
            continue
        expected = own_version(root) if choice == OWN else pinned
        versions, reports = tested_versions(folder)
        if not reports:
            lines.append("%s: no test ran" % name + (
                " (if it did not compile, that was on core %s, not on its pinned %s)" % (expected, pinned) if choice == OWN else ""))
        elif versions == {expected}:
            lines.append("%s: tested on core %s" % (name, expected))
            failed = failed_classes(folder) if choice == OWN else []
            if failed:  # the test step has failed already: this only says why
                lines.append(explain(name, expected, pinned, failed))
        else:
            ok = False
            lines.append("::error::%s: expected the tests to run on core %s, found %s"
                         % (name, expected, ", ".join(sorted(versions)) or "no core jar on their class path"))
    return lines or ["no module of this shard is pinned to a released core"], ok


def main(argv=None):
    ap = argparse.ArgumentParser(description=__doc__.split("\n")[0])
    ap.add_argument("--root", default=".")
    sub = ap.add_subparsers(dest="command", required=True)
    c = sub.add_parser("choose")
    c.add_argument("--event", default="")
    c.add_argument("--ref", default="")
    c.add_argument("--base-ref", default="")
    c.add_argument("--base")
    c.add_argument("--head", default="HEAD")
    c.add_argument("--github-output")
    a = sub.add_parser("args")
    a.add_argument("choice")
    k = sub.add_parser("check")
    k.add_argument("choice")
    k.add_argument("modules", help="the shard's modules, separated by commas")
    args = ap.parse_args(argv)
    if args.command == "args":
        print(maven_args(args.root, args.choice))
        return 0
    if args.command == "check":
        lines, ok = check(args.root, args.choice, [m for m in args.modules.split(",") if m])
        print("\n".join(lines))
        return 0 if ok else 1
    files = changed_files(args.root, args.base, args.head) if args.base else None
    choice, reason = choose(args.event, args.ref, args.base_ref, files)
    print("The module shards test on the %s core: %s" % ("branch's own" if choice == OWN else "pinned", reason))
    if args.github_output:
        with open(args.github_output, "a") as f:
            f.write("core=%s\n" % choice)
    return 0


if __name__ == "__main__":
    sys.exit(main())
