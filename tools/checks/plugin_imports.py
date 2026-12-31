#!/usr/bin/env python3
"""Fail when a plug-in that ships doesn't say which core it needs (issue #3167).

Core 5.0 refuses the plug-ins made for 4.x. That works only if each plug-in's ``plugin.xml`` says what it was made for::

    <import plugin-id="unbbayes.util.extension.core" plugin-version="4.49.0" match="compatible"/>

``compatible`` means the same major version, and at least that version. The check fails for an import of the core
without a version or with another ``match``, and for a descriptor that doesn't import the core at all: importing
MEBN alone says nothing about the core. docs/developer/plugins.md tells plug-in authors what to write.

**Which descriptors:** those that a ``dist.xml`` puts into a ZIP, for the core and for the modules in ``modules/pom.xml``.
The other ``plugin.xml`` files are copies that let a module run on its own from a development folder, or belong to old
modules that are no longer built. None of them ever gets a new version, so they aren't checked.

**Which version:** for the modules listed as ``same_core_as_release``, exactly the released core in their ``pom.xml``
(``unbbayes.core.release``). Learning 1.17.0 asked for a core that it couldn't run on (#3072). The copy of the core's
descriptor in the module has the same version, or the module's IDE launcher would refuse its own plug-in.

The plug-ins that don't meet the rule yet are in ``tools/checks/allowlist.toml`` (``[plugin_imports]``). Each one
changes its import, and leaves the list, with its next version. An entry that is no longer needed fails the check, so
the list only gets shorter.

Usage, from the repository root: ``python3 tools/checks/plugin_imports.py``. It always reads every descriptor.
"""

from __future__ import annotations

import posixpath
import re
import sys
import xml.etree.ElementTree as ElementTree

import common

CORE = "unbbayes.util.extension.core"
MODULES = "modules/pom.xml"
CORE_DIST = "src/assembly/dist.xml"
WANTED = f'<import plugin-id="{CORE}" plugin-version="4.x.y" match="compatible"/>'


def parse(path: str) -> ElementTree.Element:
    """The root element of a tracked XML file (from its bytes, so that its own encoding counts)."""
    return ElementTree.fromstring((common.ROOT / path).read_bytes())


def pattern(glob: str) -> re.Pattern[str]:
    """An Ant pattern as Maven's assembly plug-in reads it: ``**/`` is any folders, ``*`` stays in one folder."""
    if glob.endswith("/"):
        glob += "**"
    out = ""
    for part in re.split(r"(\*\*/|\*\*|\*|\?)", glob):
        out += {"**/": "(?:.*/)?", "**": ".*", "*": "[^/]*", "?": "[^/]"}.get(part, re.escape(part))
    return re.compile(out)


def children(element: ElementTree.Element, name: str) -> list[ElementTree.Element]:
    """The child elements with a name, with or without a namespace."""
    return [e for e in element if isinstance(e.tag, str) and e.tag.split("}")[-1] == name]


def globs(file_set: ElementTree.Element, group: str, item: str) -> list[re.Pattern[str]]:
    return [pattern((e.text or "").strip()) for g in children(file_set, group) for e in children(g, item)]


def shipped(files: list[str], read=parse) -> list[str]:
    """The ``plugin.xml`` files that the ``dist.xml`` of the core or of a built module puts into a ZIP."""
    built = tuple(f"modules/{(e.text or '').strip()}/" for group in children(read(MODULES), "modules")
                  for e in children(group, "module"))
    descriptors = [f for f in files if posixpath.basename(f) == "plugin.xml"]
    found = set()
    for dist in files:
        if posixpath.basename(dist) != "dist.xml" or not (dist == CORE_DIST or dist.startswith(built)):
            continue
        # a module's dist.xml is in its folder; the core's is in src/assembly, and its folders start at the root
        base = "" if dist == CORE_DIST else posixpath.dirname(dist)
        for file_set in (e for e in read(dist).iter() if isinstance(e.tag, str) and e.tag.split("}")[-1] == "fileSet"):
            directory = "".join((e.text or "").strip() for e in children(file_set, "directory"))
            folder = posixpath.normpath(posixpath.join(base, directory))
            prefix = "" if folder == "." else folder + "/"
            includes = globs(file_set, "includes", "include") or [pattern("**")]
            excludes = globs(file_set, "excludes", "exclude")
            for path in descriptors:
                name = path[len(prefix):]
                if path.startswith(prefix) and any(p.fullmatch(name) for p in includes) \
                        and not any(p.fullmatch(name) for p in excludes):
                    found.add(path)
    return sorted(found)


def fault(plugin: ElementTree.Element) -> str | None:
    """What is wrong with a descriptor's import of the core, or None."""
    if plugin.get("id") == CORE:
        return None
    imports = [e for e in plugin.iter("import") if e.get("plugin-id") == CORE]
    if not imports:
        return "doesn't import the core"
    for element in imports:
        if not element.get("plugin-version"):
            return "imports the core without a version"
        if element.get("match") != "compatible":
            return f'imports the core with match="{element.get("match")}"' if element.get("match") \
                else "imports the core without a match"
    return None


def check(files: list[str], allowed: list[str], read=parse) -> list[common.Problem]:
    """Descriptors that break the rule and aren't listed, and entries that are no longer needed."""
    faults = {path: fault(read(path)) for path in shipped(files, read)}
    problems: list[common.Problem] = [(path, 0, what) for path, what in faults.items() if what and path not in allowed]
    problems += [("tools/checks/allowlist.toml", 0, f"[plugin_imports] entry no longer needed: {path}")
                 for path in allowed if not faults.get(path)]
    return problems


def check_release_core(files: list[str], modules: list[str], read=parse) -> list[common.Problem]:
    """Descriptors of these modules that ask for another core than the one their releases are built and tested on."""
    problems: list[common.Problem] = []
    paths = shipped(files, read)
    for module in modules:
        properties = [p for group in children(read(f"{module}/pom.xml"), "properties")
                      for p in children(group, "unbbayes.core.release")]
        if not properties:
            problems.append((f"{module}/pom.xml", 0, "has no unbbayes.core.release"))
            continue
        # a descriptor names no -SNAPSHOT: while the pin is one (until a 5.0 is out), its number is what counts
        core = (properties[0].text or "").strip().removesuffix("-SNAPSHOT")
        own = [path for path in paths if path.startswith(module + "/")]
        if not own:
            problems.append((f"{module}/dist.xml", 0, "ships no plugin.xml"))
        for path in own:
            for element in read(path).iter("import"):
                if element.get("plugin-id") == CORE and element.get("plugin-version") != core:
                    problems.append((path, 0, f"asks for core {element.get('plugin-version')}, "
                                              f"but unbbayes.core.release in {module}/pom.xml is {core}"))
        copy = f"{module}/plugins/unbbayes.core/plugin.xml"
        if copy in files and read(copy).get("version") != core:
            problems.append((copy, 0, f"is version {read(copy).get('version')}, "
                                      f"but unbbayes.core.release in {module}/pom.xml is {core}"))
    return problems


def main() -> int:
    lists = common.load_allowlist("plugin_imports")
    files = common.tracked_files()
    return common.report(
        check(files, lists.get("files", [])) + check_release_core(files, lists.get("same_core_as_release", [])),
        "plug-in imports",
        f"Write {WANTED} with a core version the plug-in is tested with (docs/developer/plugins.md, #3167).",
    )


if __name__ == "__main__":
    sys.exit(main())
