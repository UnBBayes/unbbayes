#!/usr/bin/env python3
"""Which core the module shards of the Build workflow test on (#2684).

Most plug-in modules are pinned to a released core (``<unbbayes.core.release>`` in their POM), so their tests also ran on
that old core and missed what the branch's core does better or breaks. The Uber TL's ruling on #2684:

* a pull request that changes anything under ``modules/``: the pinned core;
* any other pull request, and the merge queue: the branch's own core (the version of the root POM);
* everything else (main, nightly, release branches and tags, pull requests into a release branch): the pinned core.

So every module change is tested on both before it merges: on the pinned core in its pull request, on the branch's own in the
queue. Anything unknown, a diff that cannot be read included, takes the pinned core. The POMs do not change: the shards
still build the modules on the pinned core, and only the test command gets ``-Dunbbayes.core.release=<version>``.

Usage::

    shard_core.py choose --event E --ref REF --base-ref REF [--base REV --head REV] [--github-output FILE]
    shard_core.py args CHOICE            # the Maven argument for the test command, or nothing
    shard_core.py check CHOICE MODULES   # after the tests: fail if a pinned module ran on another core
"""

import argparse
import os
import re
import subprocess
import sys
import xml.etree.ElementTree as ET
from pathlib import Path

OWN = "own"
PINNED = "pinned"
PROPERTY = "unbbayes.core.release"
#: The core's jar on a test class path: .../org/unbbayes/unbbayes/<version>/unbbayes-<version>.jar (not the -tests jar).
CORE_JAR = re.compile(r"/org/unbbayes/unbbayes/([^/]+)/unbbayes-\1\.jar$")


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


def _children(element, name):
    return [c for c in element if c.tag.rsplit("}", 1)[-1] == name]


def _text(element, name):
    found = _children(element, name)
    return (found[0].text or "").strip() if found else None


def own_version(root):
    """The version of the core in this checkout, from the root POM."""
    version = _text(ET.parse(Path(root) / "pom.xml").getroot(), "version")
    if not version or "${" in version:
        raise ValueError("the root pom.xml has no plain <version>: %r" % version)
    return version


def pinned_version(pom):
    """The core release a module is pinned to, or None if its core dependency does not use the property."""
    project = ET.parse(pom).getroot()
    pinned = any(_text(d, "artifactId") == "unbbayes" and _text(d, "version") == "${%s}" % PROPERTY
                 for ds in _children(project, "dependencies") for d in _children(ds, "dependency"))
    values = [_text(p, PROPERTY) for p in _children(project, "properties")]
    return values[0] if pinned and values else None


def maven_args(root, choice):
    return "-D%s=%s" % (PROPERTY, own_version(root)) if choice == OWN else ""


def tested_versions(module):
    """The core versions on the class paths of a module's Surefire reports, and the number of reports."""
    versions, reports = set(), sorted((Path(module) / "target" / "surefire-reports").glob("TEST-*.xml"))
    for report in reports:
        for _, element in ET.iterparse(report):
            if element.tag == "property" and element.get("name") in ("surefire.test.class.path", "java.class.path"):
                for entry in (element.get("value") or "").split(os.pathsep):
                    match = CORE_JAR.search(entry)
                    if match:
                        versions.add(match.group(1))
            if element.tag == "properties":
                break
    return versions, len(reports)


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
            lines.append("%s: no test ran" % name)
        elif versions == {expected}:
            lines.append("%s: tested on core %s" % (name, expected))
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
