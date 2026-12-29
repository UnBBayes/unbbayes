#!/usr/bin/env python3
"""The test of MEBN and the Protégé module on the released core (#1438).

Every module is built and tested on main's own core (``unbbayes.core.version`` in its POM). A release is built on a released one
(``unbbayes.core.release``), so a module that uses something new from main's core can't be released before that core is. MEBN 1.27.0,
with the Protégé module, still comes from main and for Core 4.x. Once a night the job ``modules-released-core`` of build.yml builds and
tests both on the released core, so that we notice something new the next morning and not when the release branch is cut. It also runs on
each push to release/mebn-1.*, where no other job tests on the core that MEBN ships with, and by hand (modules-released-core.yml).

When MEBN 1.27.0 is published, the job, its workflow, this script and its test go.

Usage::

    released_core.py modules   # the two modules, separated by commas, for `mvn -pl`
    released_core.py args      # the Maven argument that selects their released core
    released_core.py check     # after the tests: print the core each module ran on; fail if it is not the released one
"""

import argparse
import os
import re
import sys
import xml.etree.ElementTree as ET
from pathlib import Path

MODULES = ("unbbayes.prs.mebn", "unbbayes.gui.mebn.ontology.protege")
#: The core's jar on a test class path: .../org/unbbayes/unbbayes/<version>/unbbayes-<version>.jar (not the -tests jar).
CORE_JAR = re.compile(r"/org/unbbayes/unbbayes/([^/]+)/unbbayes-\1\.jar$")


def _children(element, name):
    return [c for c in element if c.tag.rsplit("}", 1)[-1] == name]


def _text(element, name):
    found = _children(element, name)
    return (found[0].text or "").strip() if found else None


def released_core(root):
    """The released core that both modules name. One Maven command builds them, so it must be the same."""
    found = {name: [_text(p, "unbbayes.core.release")
                    for p in _children(ET.parse(Path(root) / "modules" / name / "pom.xml").getroot(), "properties")]
             for name in MODULES}
    versions = {v[0] if v else None for v in found.values()}
    version = versions.pop()
    if versions or not version or not re.fullmatch(r"\d+(\.\d+)+", version):
        raise ValueError("the modules need one released core in unbbayes.core.release: %r" % found)
    return version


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
    """``(lines to print, whether both modules ran their tests on the released core)``."""
    expected = released_core(root)
    lines, ok = [], True
    for name in MODULES:
        versions, reports = tested_versions(Path(root) / "modules" / name)
        if reports and versions == {expected}:
            lines.append("%s: tested on core %s" % (name, expected))
        else:
            ok = False
            lines.append("::error::%s: expected the tests to run on core %s, found %s" % (
                name, expected, ", ".join(sorted(versions)) or ("no core jar on their class path" if reports else "no test")))
    return lines, ok


def main(argv=None):
    ap = argparse.ArgumentParser(description=__doc__.split("\n")[0])
    ap.add_argument("--root", default=".")
    ap.add_argument("command", choices=["modules", "args", "check"])
    args = ap.parse_args(argv)
    if args.command == "modules":
        print(",".join(MODULES))
    elif args.command == "args":
        print("-Dunbbayes.core.version=%s" % released_core(args.root))
    else:
        lines, ok = check(args.root)
        print("\n".join(lines))
        return 0 if ok else 1
    return 0


if __name__ == "__main__":
    sys.exit(main())
