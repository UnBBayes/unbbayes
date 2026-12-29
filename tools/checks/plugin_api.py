#!/usr/bin/env python3
"""Fail when a change to the core breaks the plug-ins that are made for it (issue #1048).

The plug-in API is every public or protected class, method and field in the packages that plug-ins use, and the extension points
in the core's ``plugin.xml``. The packages, the release to compare with and the breaks we accepted are in ``plugin_api.toml``.

* ``plugin_api.py compare --jar target/unbbayes-*.jar`` compares the built core with that release's download, using japicmp. A
  break that isn't accepted fails, and so does an accepted one that isn't there (any more). An addition passes. With
  ``--summary FILE`` it also appends the result there as Markdown, with a table for the migration guide.
* ``plugin_api.py packages`` fails when a plug-in in ``modules/`` or ``plugins/`` uses a package of the core that isn't on the list.
  It reads only sources and needs no build.

What it can't see: a method that is still there but now behaves differently; and a member that a class no longer inherits from a type
outside the list, when another parent of the class, on the list, has a break of its own (``broken_above`` then takes both for one).
"""

from __future__ import annotations

import argparse
import hashlib
import io
import re
import subprocess
import sys
import tempfile
import time
import tomllib
import urllib.request
import xml.etree.ElementTree as ET
import zipfile
from pathlib import Path

import common

CONFIG = common.ROOT / "tools" / "checks" / "plugin_api.toml"

RELEASE = "https://github.com/UnBBayes/unbbayes/releases/download/v{0}/unbbayes-{0}.zip"

JAPICMP = "com/github/siom79/japicmp/japicmp/0.23.1/japicmp-0.23.1-jar-with-dependencies.jar"
JAPICMP_SHA256 = "f2300a8531b68e25b678247874a1eae13a07d6842a4a1236845481fc90c5c6c7"
#: Maven Central and Google's copy of it, for when the first doesn't answer.
MAVEN = ["https://repo1.maven.org/maven2/", "https://maven-central.storage-download.googleapis.com/maven2/"]

#: What japicmp calls a change, in words for a plug-in author. Any other type is shown in japicmp's own words.
WORDS = {
    "CLASS_REMOVED": "the class is gone",
    "METHOD_REMOVED": "the method is gone",
    "FIELD_REMOVED": "the field is gone",
    "CONSTRUCTOR_REMOVED": "the constructor is gone",
    "METHOD_RETURN_TYPE_CHANGED": "it returns another type",
    "METHOD_LESS_ACCESSIBLE": "it is less visible",
    "METHOD_ADDED_TO_INTERFACE": "a new method that every implementation must have",
    "METHOD_ABSTRACT_ADDED_TO_CLASS": "a new method that every subclass must have",
    "METHOD_NOW_ABSTRACT": "every subclass must now have it",
    "METHOD_NOW_FINAL": "a subclass can't override it any more",
    "CLASS_NOW_FINAL": "it can't have subclasses any more",
}


def fetch(urls: list[str], sha256: str, pause: float = 10) -> bytes:
    """The file at the first of ``urls`` that answers with the right content; each one is tried three times, with ``pause`` seconds
    before the second round and twice as long before the third."""
    problems = []
    for attempt, url in enumerate(urls * 3):
        if attempt and attempt % len(urls) == 0:
            time.sleep(pause * (attempt // len(urls)))
        try:
            with urllib.request.urlopen(url, timeout=60) as answer:
                data = answer.read()
        except OSError as e:
            problems.append(f"{url}: {e}")
            continue
        if hashlib.sha256(data).hexdigest() == sha256:
            return data
        problems.append(f"{url}: other content than expected (SHA-256)")
    raise SystemExit("plugin_api: can't download what it compares with\n  " + "\n  ".join(problems))


def incompatible(element: ET.Element) -> list[str]:
    """The types of the changes at ``element`` itself that break compiled plug-ins or their sources."""
    return [c.get("type", "?") for c in element.findall("compatibilityChanges/compatibilityChange")
            if "false" in (c.get("binaryCompatible"), c.get("sourceCompatible"))]


def parents(element: ET.Element) -> set[str]:
    """The class's superclass and interfaces, in the old release and now."""
    names = {s.get(side) for s in element.findall("superclass") for side in ("superclassOld", "superclassNew")}
    return (names | {i.get("fullyQualifiedName") for i in element.findall("interfaces/interface")}) - {None, "n.a."}


def package(name: str) -> str:
    return name.rpartition(".")[0]


def breaks(report: ET.Element, packages: set[str]) -> dict[str, str]:
    """The breaks in japicmp's report in these packages: ``{what: why}``, one for each class or member."""
    classes = {c.get("fullyQualifiedName", "?"): c for c in report.iter("class")}
    direct: dict[str, list[str]] = {}
    inherited: dict[str, list[str]] = {}
    for name, c in classes.items():
        if package(name) not in packages:
            continue
        own = [t for t in incompatible(c) if not t.endswith("_IN_SUPERCLASS")]
        if any(t.endswith("_IN_SUPERCLASS") for t in incompatible(c)):
            inherited[name] = [t for t in incompatible(c) if t.endswith("_IN_SUPERCLASS")]
        if "CLASS_REMOVED" in own:  # what it had is gone with it
            direct[name] = ["CLASS_REMOVED"]
            continue
        for part in c.findall("superclass") + c.findall("interfaces/interface"):
            own += incompatible(part)
        if own:
            direct[name] = own
        for member in c.findall("fields/field") + c.findall("methods/method") + c.findall("constructors/constructor"):
            types = incompatible(member) + [t for part in member if part.tag != "compatibilityChanges" for t in incompatible(part)]
            if types:
                arguments = ", ".join(p.get("type", "?") for p in member.findall("parameters/parameter"))
                direct[f"{name}.{member.get('name')}" + ("" if member.tag == "field" else f"({arguments})")] = types

    def broken_above(name: str, seen: set[str]) -> bool:
        """Whether a listed parent has a break of its own: then the same break isn't told again for each subclass."""
        for p in parents(classes[name]) if name in classes else ():
            if p not in seen and (any(d == p or d.startswith(p + ".") for d in direct) or broken_above(p, seen | {p})):
                return True
        return False

    direct.update({n: t for n, t in inherited.items() if n not in direct and not broken_above(n, {n})})
    return {what: "; ".join(dict.fromkeys(WORDS.get(t, t.lower().replace("_", " ")) for t in types)) for what, types in direct.items()}


def extension_points(descriptor: str) -> dict[str, dict[str, bool]]:
    """The extension points of a ``plugin.xml``: ``{id: {parameter: whether a plug-in must give it}}``."""
    return {p.get("id", "?"): {d.get("id", "?"): d.get("multiplicity", "one") in ("one", "one-or-more") for d in p.iter("parameter-def")}
            for p in ET.fromstring(descriptor).iter("extension-point")}


def extension_breaks(old: str, new: str) -> dict[str, str]:
    """What changed in the extension points so that a plug-in's ``plugin.xml`` no longer fits: ``{what: why}``."""
    before, now, found = extension_points(old), extension_points(new), {}
    for point, parameters in before.items():
        if point not in now:
            found[f"extension point {point}"] = "it is gone"
            continue
        for name in sorted(parameters.keys() - now[point].keys()):
            found[f"extension point {point}, parameter {name}"] = "it is gone"
        for name, needed in now[point].items():
            if needed and not parameters.get(name, False):
                found[f"extension point {point}, parameter {name}"] = "every plug-in must now give it"
    return found


def verdict(found: dict[str, str], config: dict) -> list[str]:
    """The problems: breaks nobody accepted, and accepted ones without an issue, with another reason, or that aren't there."""
    problems, accepted = [], {}
    for entry in config.get("accepted", []):
        accepted[entry.get("break")] = entry
        if not isinstance(entry.get("issue"), int):
            problems.append(f"accepted without an issue: {entry.get('break')}")
        if entry.get("break") not in found:
            problems.append(f"accepted, but there is no such break: {entry.get('break')}")
        elif entry.get("why") != found[entry["break"]]:  # what was accepted is this change, not any change of this member
            problems.append(f"accepted for another reason: {entry['break']} (accepted: {entry.get('why', 'no `why` given')}; "
                            f"now: {found[entry['break']]})")
    if accepted and config["next"].split(".")[0] == config["baseline"].split(".")[0]:
        problems.append(f"{config['next']} has the major number of {config['baseline']}: it can't break the plug-in API")
    return problems + [f"breaks plug-ins: {what} ({why})" for what, why in sorted(found.items()) if what not in accepted]


def table(found: dict[str, str], config: dict) -> str:
    """The breaks as a Markdown table, as the migration guide needs them."""
    accepted = {e.get("break"): e for e in config.get("accepted", [])}
    rows = [f"| `{what}` | {why} | {accepted.get(what, {}).get('instead', '')} | "
            + (f"#{accepted[what].get('issue')} |" if what in accepted else "**not accepted** |") for what, why in sorted(found.items())]
    head = f"### Plug-in API against {config['baseline']}: {len(found)} break{'' if len(found) == 1 else 's'}\n"
    return head + ("\n| What | Why it breaks | Instead | Issue |\n|---|---|---|---|\n" + "\n".join(rows) + "\n" if rows else "")


def compare(jar: Path, config: dict) -> dict[str, str]:
    """Runs japicmp on the baseline's core and ``jar``; the breaks it finds, and those of the extension points."""
    with tempfile.TemporaryDirectory() as folder:
        tmp = Path(folder)
        (tmp / "japicmp.jar").write_bytes(fetch([m + JAPICMP for m in MAVEN], JAPICMP_SHA256))
        release = zipfile.ZipFile(io.BytesIO(fetch([RELEASE.format(config["baseline"])], config["sha256"])))
        libraries = []
        for name in release.namelist():
            if re.fullmatch(r"[^/]+/unbbayes\.jar", name):
                (tmp / "old.jar").write_bytes(release.read(name))
            elif re.fullmatch(r"[^/]+/lib/[^/]+\.jar", name):
                libraries.append(tmp / name.rpartition("/")[2])
                libraries[-1].write_bytes(release.read(name))
        path = ":".join(map(str, libraries))
        subprocess.run(["java", "-jar", tmp / "japicmp.jar", "-o", tmp / "old.jar", "-n", jar, "-a", "protected", "--ignore-missing-classes",
                        "--old-classpath", path, "--new-classpath", path, "-x", tmp / "report.xml"], check=True, stdout=subprocess.DEVNULL)
        report = ET.parse(tmp / "report.xml").getroot()
        if next(report.iter("class"), None) is None:
            raise SystemExit("plugin_api: japicmp compared no class")
        descriptor = next(n for n in release.namelist() if n.endswith("/plugins/unbbayes.core/plugin.xml"))
        old = release.read(descriptor).decode()
    found = breaks(report, set(config["packages"]))
    return found | extension_breaks(old, (common.ROOT / "plugins" / "unbbayes.core" / "plugin.xml").read_text())


def used_packages(files: dict[str, str], core: set[str]) -> dict[str, str]:
    """The core's packages that these sources name, each with one file that does. ``core``: the core's classes."""
    packages, used = {package(c) for c in core}, {}
    for path, text in files.items():
        for m in re.finditer(r"\bunbbayes(?:\.\w+)+(\.\*)?", text):
            name = m.group(0)
            if m.group(1):  # import unbbayes.prs.*
                if package(name) in packages:
                    used.setdefault(package(name), path)
                continue
            while name and name not in core:  # a nested class or a member: its class is further left
                name = package(name)
            if name:
                used.setdefault(package(name), path)
    return used


def unlisted(listed: set[str]) -> list[str]:
    """Problems with the list: packages that a plug-in uses and that aren't on it, and those that the core doesn't have."""
    tracked = [f for f in common.tracked_files() if f.endswith(".java")]
    root = "src/main/java/"
    core = {f[len(root):-5].replace("/", ".") for f in tracked if f.startswith(root)}
    files = {f: (common.ROOT / f).read_text(errors="replace") for f in tracked
             if f.startswith(("modules/", "plugins/")) and "/test/" not in f and "/mvn_lib/" not in f}
    used = used_packages(files, core)
    return ([f"{p} is used by {used[p]} and isn't on the list" for p in sorted(used.keys() - listed)]
            + [f"{p} is on the list, and the core has no such package" for p in sorted(listed - {package(c) for c in core})])


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__.split("\n")[0])
    commands = parser.add_subparsers(dest="command", required=True)
    commands.add_parser("packages")
    comparing = commands.add_parser("compare")
    comparing.add_argument("--jar", type=Path, required=True)
    comparing.add_argument("--summary", type=Path)
    args = parser.parse_args()
    config = tomllib.loads(CONFIG.read_text())
    if args.command == "packages":
        problems = unlisted(set(config["packages"]))
    else:
        found = compare(args.jar, config)
        problems = verdict(found, config)
        print(table(found, config))
        if args.summary:
            with args.summary.open("a") as f:
                f.write(table(found, config))
    for p in problems:
        print(f"::error file=tools/checks/plugin_api.toml,title=Plug-in API::{p}")
    if problems:
        print(f"{len(problems)} problem(s). Keep the old class or method beside the new one if you can. A break that Core {config['next']} "
              "should have goes into `accepted` in tools/checks/plugin_api.toml, with the reason in brackets as `why` and its issue; a missing package goes into `packages`.")
        return 1
    print("plugin_api: OK")
    return 0


if __name__ == "__main__":
    sys.exit(main())
