#!/usr/bin/env python3
"""Fail when a module can get log4j 1.x again (issue #1382).

log4j 1.x reached its end of life in 2015 and has open CVEs. The core has been without it since 4.50.0: it logs through SLF4J
and Log4j 2, and its ``log4j-1.2-api`` keeps old ``org.apache.log4j`` calls working. The core's own build refuses log4j 1.x
(enforcer, #1735). The modules have no common parent, so this check reads their ``pom.xml`` files and looks for the ways
it came in:

* a dependency on ``log4j:log4j``, or on an SLF4J binding for it (``slf4j-log4j12``, ``slf4j-reload4j``, ``reload4j``);
* ``commons-logging`` 1.1, the one version that brings log4j 1.2.12 with it;
* a core older than 4.50.0, in ``unbbayes.core.release`` or as the dependency's version.

A comment and an ``<exclusion>`` don't count. The old copies in ``mvn_lib/`` folders are not built and not read. The check can't
see what another library brings: ``mvn dependency:tree -Dincludes=log4j:log4j`` does. Exceptions are in
``tools/checks/allowlist.toml`` (``[log4j1]``), each with its reason.

Usage, from the repository root: ``python3 tools/checks/log4j1.py``.
"""

from __future__ import annotations

import re
import sys

import common

#: Artifacts that are log4j 1.x or need it.
BANNED = {"log4j:log4j", "org.slf4j:slf4j-log4j12", "org.slf4j:slf4j-reload4j", "ch.qos.reload4j:reload4j"}

#: The first core without log4j 1.x.
CLEAN_CORE = (4, 50)

DEPENDENCY = re.compile(r"<dependency>.*?</dependency>", re.S)

#: What is blanked out before reading: a comment, and the libraries that a dependency leaves out.
IGNORED = re.compile(r"<!--.*?-->|<exclusions>.*?</exclusions>", re.S)

CORE_PIN = re.compile(r"<unbbayes\.core\.release>\s*([^<\s]+)")


def value(tag: str, text: str) -> str:
    """The text of the first ``<tag>`` in ``text``, or an empty string."""
    m = re.search(rf"<{tag}>\s*(.*?)\s*</{tag}>", text, re.S)
    return m.group(1) if m else ""


def old_core(version: str) -> bool:
    """Whether this core still brings log4j 1.x. A property such as ``${unbbayes.version}`` says nothing here."""
    m = re.match(r"(\d+)\.(\d+)", version)
    return bool(m) and (int(m.group(1)), int(m.group(2))) < CLEAN_CORE


def scan(text: str) -> list[tuple[int, str]]:
    """The ways log4j 1.x comes in through one pom, as ``[(line number, what)]``."""
    text = IGNORED.sub(lambda m: re.sub(r"[^\n]", " ", m.group(0)), text)
    found = []
    for m in DEPENDENCY.finditer(text):
        name = value("groupId", m.group(0)) + ":" + value("artifactId", m.group(0))
        version = value("version", m.group(0))
        line = text.count("\n", 0, m.start()) + 1
        if name in BANNED:
            found.append((line, f"depends on {name}"))
        elif name == "commons-logging:commons-logging" and version == "1.1":
            found.append((line, "depends on commons-logging 1.1, which brings log4j 1.2.12"))
        elif name == "org.unbbayes:unbbayes" and old_core(version):
            found.append((line, f"is built with core {version}, which brings log4j 1.2.17"))
    for m in CORE_PIN.finditer(text):
        if old_core(m.group(1)):
            found.append((text.count("\n", 0, m.start()) + 1, f"is built with core {m.group(1)}, which brings log4j 1.2.17"))
    return sorted(found)


def check(files: list[str], allowed: list[str], read=common.read_text) -> list[common.Problem]:
    """Problems in the poms among ``files``, and allow-list entries that no longer name a pom with one."""
    problems: list[common.Problem] = []
    used = set()
    for path in files:
        if path.split("/")[-1] != "pom.xml" or "/mvn_lib/" in path:
            continue
        found = scan(read(path) or "")
        if found and path in allowed:
            used.add(path)
            continue
        problems += [(path, line, what) for line, what in found]
    problems += [("tools/checks/allowlist.toml", 0, f"[log4j1] entry no longer needed: {p}")
                 for p in allowed if p not in used]
    return problems


def main() -> int:
    allowed = common.load_allowlist("log4j1").get("files", [])
    return common.report(
        check(common.tracked_files(), allowed),
        "log4j 1.x",
        "Use a core from 4.50.0 on, which brings SLF4J, Log4j 2 and log4j-1.2-api (#1382).",
    )


if __name__ == "__main__":
    sys.exit(main())
