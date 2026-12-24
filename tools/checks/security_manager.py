#!/usr/bin/env python3
"""Fail when a file uses Java's SecurityManager (issue #1437).

Java 18 and later refuse ``System.setSecurityManager`` unless a launch option allows it, and Java 24
removed the feature: the call always throws, and starting with ``-Djava.security.manager`` stops the JVM.
Core 5.0 runs on Java 21 and 25, so nothing in the repository may depend on it. The check reads every
tracked file of the kinds below, on a pull request too, so there is no ``--base`` mode:

* **Java sources:** the names ``SecurityManager``, ``getSecurityManager``, ``setSecurityManager`` and
  ``AccessController`` in code. Comments and string literals don't count.
* **Java sources, launch scripts, poms, workflows and property files:** the two settings that turn one
  on, ``java.security.manager`` and ``org.osgi.framework.security`` (Felix, in Protégé 4.1). In Java
  sources a string literal counts here, a comment doesn't.

Bundled jars are not read: ``docs/design/java-21-inventory.md`` lists those that name these classes.
Exceptions are in ``tools/checks/allowlist.toml`` (``[security_manager]``), each with its reason.

Usage, from the repository root: ``python3 tools/checks/security_manager.py``.
"""

from __future__ import annotations

import re
import sys

import common

#: What Java code may not name.
CALLS = re.compile(r"\b(?:[gs]etSecurityManager|SecurityManager|AccessController)\b")

#: Settings that install a security manager when a program starts. No word boundary before ``java``: in the
#: option it follows ``-D``.
SETTINGS = re.compile(r"java\.security\.manager\b|\borg\.osgi\.framework\.security\b")

#: Files other than Java sources that can hold a launch setting.
LAUNCH_FILES = ["*.sh", "*.bat", "*.cmd", "*.ps1", "*pom.xml", "*.yml", "*.yaml", "*.properties", "*.args", "*.launch"]

#: A comment, a text block, a string or a character literal. The first that starts wins, so ``//`` in a string
#: is no comment. The text block comes before the string, whose pattern would take its first two quotes.
TOKEN = re.compile(r"//[^\n]*|/\*.*?\*/|\"\"\"(?:\\.|[^\\])*?\"\"\"|\"(?:\\.|[^\"\\\n])*\"|'(?:\\.|[^'\\\n])*'", re.S)


def blank(text: str, strings: bool) -> str:
    """Java source with its comments blanked out (and its literals too if ``strings``); line breaks stay."""
    def spaces(m: re.Match[str]) -> str:
        token = m.group(0)
        if token[0] != "/" and not strings:
            return token
        return re.sub(r"[^\n]", " ", token)
    return TOKEN.sub(spaces, text)


def scan(path: str, text: str) -> list[tuple[int, str]]:
    """Uses in one file, as ``[(line number, what)]``."""
    if path.endswith(".java"):
        texts = [(CALLS, blank(text, strings=True)), (SETTINGS, blank(text, strings=False))]
    else:
        texts = [(SETTINGS, text)]
    return sorted((t.count("\n", 0, m.start()) + 1, m.group(0)) for rx, t in texts for m in rx.finditer(t))


def check(files: list[str], allowed: list[str], read=common.read_text) -> list[common.Problem]:
    """Problems in ``files``, and allow-list entries that no longer name a file with a use."""
    problems: list[common.Problem] = []
    used = set()
    for path in files:
        if not path.endswith(".java") and not common.matches(path, LAUNCH_FILES):
            continue
        text = read(path)
        if text is None or not (CALLS.search(text) or SETTINGS.search(text)):
            continue
        found = scan(path, text)
        if found and path in allowed:
            used.add(path)
            continue
        problems += [(path, line, f"uses {what}, which Java 24 and later don't support") for line, what in found]
    problems += [("tools/checks/allowlist.toml", 0, f"[security_manager] entry no longer needed: {p}")
                 for p in allowed if p not in used]
    return problems


def main() -> int:
    allowed = common.load_allowlist("security_manager").get("files", [])
    return common.report(
        check(common.tracked_files(), allowed),
        "SecurityManager",
        "Remove the use: a security manager can't be installed on Java 24 and later (#1437).",
    )


if __name__ == "__main__":
    sys.exit(main())
