#!/usr/bin/env python3
"""The nightly test of the pinned plug-in modules on main's own core (#3046).

Most plug-in modules are pinned to a released core (``<unbbayes.core.release>`` in their POM), so a change in main's core
that breaks one of them does not show in their tests until the pin moves (#2851). Once a night the job
``modules-own-core`` of build.yml runs their tests with ``-Dunbbayes.core.release=<the version in the root POM>``. Nothing
else changes: every other run, the nightly module shards included, tests them on the pinned core.

Usage::

    own_core.py modules   # the pinned modules of modules/pom.xml, separated by commas, for `mvn -pl`
    own_core.py args      # the Maven argument that selects main's own core
    own_core.py check     # after the tests: print the core each module ran on; fail if it is not main's own
"""

import argparse
import os
import re
import sys
import xml.etree.ElementTree as ET
from pathlib import Path

PROPERTY = "unbbayes.core.release"
#: The core's jar on a test class path: .../org/unbbayes/unbbayes/<version>/unbbayes-<version>.jar (not the -tests jar).
CORE_JAR = re.compile(r"/org/unbbayes/unbbayes/([^/]+)/unbbayes-\1\.jar$")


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


def is_pinned(pom):
    """Whether a module's core dependency takes its version from the property."""
    project = ET.parse(pom).getroot()
    return any(_text(d, "artifactId") == "unbbayes" and _text(d, "version") == "${%s}" % PROPERTY
               for ds in _children(project, "dependencies") for d in _children(ds, "dependency"))


def pinned_modules(root):
    """The pinned modules, in the order of modules/pom.xml."""
    folder = Path(root) / "modules"
    names = [(m.text or "").strip() for ms in _children(ET.parse(folder / "pom.xml").getroot(), "modules")
             for m in _children(ms, "module")]
    return [name for name in names if is_pinned(folder / name / "pom.xml")]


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


def check(root):
    """``(lines to print, whether every pinned module that ran tests ran them on main's own core)``."""
    expected = own_version(root)
    lines, ok, tested = [], True, 0
    for name in pinned_modules(root):
        versions, reports = tested_versions(Path(root) / "modules" / name)
        if not reports:
            lines.append("%s: no test ran" % name)
        elif versions == {expected}:
            tested += 1
            lines.append("%s: tested on core %s" % (name, expected))
        else:
            ok = False
            lines.append("::error::%s: expected the tests to run on core %s, found %s"
                         % (name, expected, ", ".join(sorted(versions)) or "no core jar on their class path"))
    if ok and not tested:
        ok = False
        lines.append("::error::no pinned module ran a test")
    return lines, ok


def main(argv=None):
    ap = argparse.ArgumentParser(description=__doc__.split("\n")[0])
    ap.add_argument("--root", default=".")
    ap.add_argument("command", choices=["modules", "args", "check"])
    args = ap.parse_args(argv)
    if args.command == "modules":
        print(",".join(pinned_modules(args.root)))
    elif args.command == "args":
        print("-D%s=%s" % (PROPERTY, own_version(args.root)))
    else:
        lines, ok = check(args.root)
        print("\n".join(lines))
        return 0 if ok else 1
    return 0


if __name__ == "__main__":
    sys.exit(main())
