#!/usr/bin/env python3
"""Fail when a test run compared two different nodes with one name through ``Node.equals`` (issue #37).

In Core 5.0 a node is to be equal only to itself. Code that means "the node with this name in the other network" says so with
``unbbayes.prs.SameName``. Until that switch, a program that runs with the environment variable ``UNBBAYES_EQUAL_BY_NAME`` set to a
folder notes there every place that still relies on the name (``unbbayes.prs.EqualByName``). This check reads that folder.

A place whose nearest caller is a test class (one whose source is below ``src/test/java``, or a class inside one) doesn't count: a
few tests compare such nodes on purpose. The name alone doesn't tell: ``ContingencyTest`` of the learning module is a program class. **No place is only an answer if somebody counted:** without a ``.loaded`` file the check fails too. A module that is
tested alone can use a published core, which has no counter.

Usage: ``UNBBAYES_EQUAL_BY_NAME=/tmp/names mvn test``, then ``python3 tools/checks/equal_by_name.py /tmp/names``.
"""

from __future__ import annotations

import collections
import pathlib
import re
import subprocess
import sys

ROOT = pathlib.Path(__file__).resolve().parents[2]
TESTS = "src/test/java/"


def test_classes(root: pathlib.Path = ROOT) -> set[str]:
    """The classes whose source file is below a ``src/test/java`` of the repository."""
    files = subprocess.run(["git", "-C", str(root), "ls-files", "-z", "--cached", "--others", "--exclude-standard", "*.java"],
                           capture_output=True, check=True, encoding="utf-8").stdout.split("\0")
    return {file.split(TESTS, 1)[1][:-len(".java")].replace("/", ".") for file in files if TESTS in file}


def places(folder: pathlib.Path, tests: set[str]) -> dict[str, set[str]]:
    """Each place outside the tests (class#method:line, how it compared), with its callers."""
    found: dict[str, set[str]] = collections.defaultdict(set)
    for path in sorted(folder.rglob("*.txt")):
        for line in path.read_text(encoding="utf-8").splitlines():
            how, _, callers = line.partition("\t")
            place, _, rest = callers.partition(" < ")
            if place and re.split(r"[$#]", place, maxsplit=1)[0] not in tests:
                found[f"{place} ({how})"].add(rest)
    return dict(found)


def main(arguments: list[str]) -> int:
    if len(arguments) != 1:
        print("usage: equal_by_name.py <folder>", file=sys.stderr)
        return 2
    folder = pathlib.Path(arguments[0])
    programs = len(list(folder.rglob("*.loaded")))
    if not programs:
        print(f"equal_by_name: nobody counted: {folder} has no .loaded file. Was UNBBAYES_EQUAL_BY_NAME set, and is this "
              "the core that is tested?")
        return 1
    found = places(folder, test_classes())
    for place, callers in sorted(found.items()):
        print(f"equal_by_name: {place}\n    called by {sorted(callers)[0] or '-'}")
    if found:
        print(f"equal_by_name: {len(found)} place(s) compare two different nodes by their name. Use unbbayes.prs.SameName "
              "where the node of another network is meant (#37).")
        return 1
    print(f"equal_by_name: no place, counted in {programs} program(s)")
    return 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
