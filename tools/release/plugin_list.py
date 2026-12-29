#!/usr/bin/env python3
"""The published list of plug-ins, which UnBBayes' plug-in manager reads (#4065). Standard library only; needs gh::

    python3 tools/release/plugin_list.py make     # writes plugin-pages/published.json from the releases
    python3 tools/release/plugin_list.py check    # makes it again and fails if the file differs

Nobody types the list. The versions, what they need, their size and their SHA-256 come from the published ZIPs, and the
texts from ``plugin-pages/``. Its form, its address and who publishes it are in ``plugin-pages/README.md``.

It has every published version that is made for UnBBayes 5 or newer, not only the newest: when the newest one asks for
5.1, UnBBayes 5.0 still finds the one before. A version made for UnBBayes 4 isn't in it, because UnBBayes 5 refuses it.
Drafts and pre-releases don't count.
"""

from __future__ import annotations

import argparse
import hashlib
import io
import json
import re
import sys
import urllib.request
import xml.etree.ElementTree as ElementTree
import zipfile
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
sys.path[:0] = [str(Path(__file__).resolve().parent / "announce"), str(Path(__file__).resolve().parent)]
import check_published  # noqa: E402
import plugin_pictures  # noqa: E402
import render  # noqa: E402

FORMAT = 1
FILE = ROOT / "plugin-pages" / "published.json"
FIRST_CORE = "5.0.0"  # the plug-in manager came with it
SINCE = "2026-12-27T12:00:00Z"  # every release before is for UnBBayes 4: 128 ZIPs, 1 GB, that nobody has to read again
CORE = "unbbayes.util.extension.core"  # the plug-in id that stands for UnBBayes itself
#: JPF's ways to compare versions, https://jpf.sourceforge.net/dtd.html: a missing one is "compatible"
SAME_MAJOR = {"compatible": True, "greater-or-equal": False}


class Problem(Exception):
    """Something that must stop the list; its text is for the person who reads the log."""


def read_zip(name: str, version: str, data: bytes, first_core: str = FIRST_CORE) -> dict | None:
    """What a plug-in's ZIP says about itself: the plug-ins in it, the UnBBayes it asks for, and what they need, also what
    comes in the same ZIP: when another ZIP brings a newer version of that, UnBBayes loads the newer one, and this one can stop.
    None if it isn't made for first_core or newer; old ones name no UnBBayes at all."""
    where = f"{name} {version}"
    contains, imports = {}, []
    majors: dict[str, int | None] = {}  # the first number of the UnBBayes that each plug-in names
    with zipfile.ZipFile(io.BytesIO(data)) as file:
        for path in sorted(file.namelist()):
            if not re.fullmatch(r"[^/]+/plugin\.xml", path):
                continue
            text = re.sub(rb"<!DOCTYPE[^>]*>", b"", file.read(path))  # JPF's DTD is on the internet
            root = ElementTree.fromstring(text)
            if not root.get("id") or not root.get("version"):
                raise Problem(f"{where}: {path} has no id or no version")
            if root.get("id") in contains:
                raise Problem(f"{where}: the ZIP has {root.get('id')} twice")
            contains[root.get("id")] = root.get("version")
            own = root.findall("requires/import")
            imports += own
            asked = [needed.get("plugin-version") for needed in own if needed.get("plugin-id") == CORE]
            majors[root.get("id")] = max((check_published.number(least)[0] for least in asked if least), default=None)
    if all(major is None or major < check_published.number(first_core)[0] for major in majors.values()):
        return None
    if len(set(majors.values())) > 1:  # UnBBayes would load some of them and refuse the others
        raise Problem(f"{where}: its plug-ins are for different UnBBayes versions: " + ", ".join(
            f"{plugin} names {'none' if major is None else major}" for plugin, major in sorted(majors.items())))
    if version not in contains.values():
        raise Problem(f"{where}: no plug-in in the ZIP has this version")
    needs: dict[str, dict] = {}
    for needed in imports:
        plugin, least = needed.get("plugin-id"), needed.get("plugin-version")
        if needed.get("optional", "false") not in ("false", "no"):
            raise Problem(f"{where}: {plugin} is optional, which the list can't say")
        match = needed.get("match", "compatible")
        if match not in SAME_MAJOR:
            raise Problem(f"{where}: needs {plugin} with match={match!r}, which the list can't say")
        need = {"from": least, "sameMajor": SAME_MAJOR[match]} if least else {}
        needs[plugin] = stricter(needs.get(plugin, {}), need)
    core = needs.pop(CORE)
    for plugin, need in needs.items():  # another ZIP can have a version that fits, but this one has to work without it
        if plugin in contains and not fits(contains[plugin], need):
            raise Problem(f"{where}: a plug-in in the ZIP needs {asks(plugin, need)}, but the ZIP itself has {contains[plugin]}")
    return {"unbbayes": core, "contains": contains, "needs": dict(sorted(needs.items()))}


def stricter(one: dict, other: dict) -> dict:
    """Two plug-ins of one ZIP can need the same plug-in: the newer version counts, and so does the narrower match."""
    if not one or not other:
        return one or other
    newest = max(one["from"], other["from"], key=check_published.number)
    return {"from": newest, "sameMajor": one["sameMajor"] or other["sameMajor"]}


def fits(version: str, need: dict) -> bool:
    """Whether this version of a needed plug-in is one that the need allows; {} allows every version."""
    if not need:
        return True
    has, least = check_published.number(version), check_published.number(need["from"])
    return has >= least and (has[0] == least[0] or not need["sameMajor"])


def asks(plugin: str, need: dict) -> str:
    """The need in words; it names a version."""
    return f"{plugin} {need['from']} or newer{' with the same first number' if need['sameMajor'] else ''}"


def download(url: str) -> bytes:
    with urllib.request.urlopen(url, timeout=120) as answer:
        return answer.read()


def versions(name: str, found: dict, first_core: str, get) -> list[dict]:
    """The versions of one plug-in that are for the plug-in manager's UnBBayes, newest first."""
    result = []
    for version in sorted(found, key=check_published.number, reverse=True):
        tags = found[version]
        entries = {}
        for tag in sorted(tags):
            if tags[tag] in entries:
                continue
            url = render.zip_url(name, version, tag)
            data = get(url)
            sha = hashlib.sha256(data).hexdigest()
            if sha != tags[tag]:
                raise Problem(f"{name} {version}: the file at {url} isn't the one that GitHub names (SHA-256 {sha})")
            about = read_zip(name, version, data, first_core)
            entries[sha] = about and {"version": version, **about, "file": url, "size": len(data), "sha256": sha}
        if not any(entries.values()):
            if version == max(found, key=check_published.number):
                print(f"{name}: its newest version, {version}, isn't made for UnBBayes {first_core} or newer")
        elif len(entries) > 1:
            raise Problem(f"{name} {version} is on {', '.join(sorted(tags))} with different contents")
        else:
            result += entries.values()
    return result


def make(root: Path, found: dict, first_core: str = FIRST_CORE, get=download, core_plugins: set[str] | None = None) -> dict:
    """The list for the plug-ins of release-notes/names.tsv, from the releases' ZIPs and the texts in plugin-pages."""
    names = [line.split("\t")[0] for line in (root / "release-notes" / "names.tsv").read_text(encoding="utf-8").splitlines()
             if line.strip() and not line.startswith("#")]
    plugins = {}
    for name in sorted(names):
        folder = root / "plugin-pages" / name
        if not (folder / "page.json").is_file():
            raise Problem(f"plugin-pages/{name}/page.json isn't there: every plug-in needs its texts first")
        page = json.loads((folder / "page.json").read_text(encoding="utf-8"))  # with its own format: that of its texts
        if "screenshots" in page:  # UnBBayes finds a picture by its SHA-256, so its path stays here
            try:
                page["screenshots"] = plugin_pictures.read(folder, page["screenshots"])
            except plugin_pictures.Wrong as wrong:
                raise Problem(f"plugin-pages/{name}: {wrong}") from wrong
        entry = {**page, "versions": versions(name, found.get(name, {}), first_core, get)}
        for version in entry["versions"]:
            news = folder / "whats-new" / f"{version['version']}.json"
            if news.is_file():
                version["whatsNew"] = json.loads(news.read_text(encoding="utf-8"))
        plugins[name] = entry
    listed: dict[str, set[str]] = {}
    for entry in plugins.values():
        for version in entry["versions"]:
            for plugin, number in version["contains"].items():
                listed.setdefault(plugin, set()).add(number)
    own = core_plugins if core_plugins is not None else own_plugins(root)
    for name, entry in plugins.items():
        for version in entry["versions"]:
            for needed, need in version["needs"].items():
                if needed in own:
                    continue
                if needed not in listed:
                    raise Problem(f"{name} {version['version']} needs {needed}, which is neither in the list nor in UnBBayes")
                if not any(fits(number, need) for number in listed[needed]):
                    raise Problem(f"{name} {version['version']} needs {asks(needed, need)}, but the list has only "
                                  f"{', '.join(sorted(listed[needed], key=check_published.number))}")
    return {"format": FORMAT, "plugins": plugins}


def own_plugins(root: Path) -> set[str]:
    """The ids of the plug-ins that are parts of UnBBayes itself."""
    return {ElementTree.fromstring(re.sub(r"<!DOCTYPE[^>]*>", "", path.read_text(encoding="utf-8")).encode()).get("id")
            for path in (root / "plugins").glob("*/plugin.xml")}


def recent(releases: list[dict]) -> list[dict]:
    """The releases that can have something for UnBBayes 5."""
    return [release for release in releases if (release.get("published_at") or "") > SINCE]


def text(data: dict) -> str:
    return json.dumps(data, ensure_ascii=False, indent=1) + "\n"


def main(argv: list[str] | None = None) -> int:
    parser = argparse.ArgumentParser(description=__doc__.split("\n\n")[0])
    parser.add_argument("what", choices=("make", "check"))
    parser.add_argument("--repo", default=render.REPO)
    args = parser.parse_args(argv)
    try:
        made = make(ROOT, check_published.zips(recent(check_published.fetch(args.repo))))
    except Problem as problem:
        print(f"::error::{problem}")
        return 1
    new = text(made)
    count = sum(len(plugin["versions"]) for plugin in made["plugins"].values())
    if args.what == "make":
        FILE.write_text(new, encoding="utf-8")
        print(f"{FILE.relative_to(ROOT)}: {count} versions")
        return 0
    if not FILE.is_file() or FILE.read_text(encoding="utf-8") != new:
        print(f"::error::{FILE.relative_to(ROOT)} differs from the published ZIPs or from the texts. Run: "
              "python3 tools/release/plugin_list.py make")
        return 1
    print(f"{FILE.relative_to(ROOT)}: {count} versions, the same as in the published ZIPs")
    return 0


if __name__ == "__main__":
    sys.exit(main())
