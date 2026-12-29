"""The texts of the plug-ins' pages, plugin-pages/, are complete in English and Portuguese (#4065).

The form is in ``plugin-pages/README.md``. Every plug-in of ``release-notes/names.tsv`` has a folder there, or is
in ``plugin-pages/missing.txt``. That list can only get shorter: with ``--base <commit>``, a name that isn't in that
commit's list fails, and so does a name whose texts are there.

Whether a text is good is for its reviewer. This finds what is missing, not in the form, or contradicts the repository: the
tier in ``tools/release/announce/plugins.tsv``, and pages and headings that don't exist.
"""

from __future__ import annotations

import argparse
import json
import re
import subprocess
import sys
from pathlib import Path

import common
from doc_links import anchors

sys.path.insert(0, str(Path(__file__).resolve().parents[1] / "release"))
import plugin_pictures  # noqa: E402

FOLDER = "plugin-pages"
MISSING = "missing.txt"
PLUGINS = "release-notes/names.tsv"
#: supported or experimental; MEBN Learning isn't in it, because it has releases of its own
TIERS = "tools/release/announce/plugins.tsv"
LANGUAGES = ("en", "pt")
THEMES = ("learn", "models", "calculate", "tools")
NEEDED = ("format", "theme", "status", "name", "sentence", "goodFor", "where")
OPTIONAL = ("experimental", "tutorial", "alsoNeeds", "goodToKnow", "reads", "replacedBy", "screenshots")
SENTENCE = 110  # characters: one or two lines in the window
ICONS = ("icon-light.svg", "icon-dark.svg")

_VERSION = re.compile(r"\d+(\.\d+)+")
_MARKUP = re.compile(r"</?[A-Za-z!]|&\w+;|\*\*|__|`|\]\(|[\r\n\t]")
_END = re.compile(r"[.!?…][”\")]*(?=\s|$)")


class Page:
    """Reads one plug-in's folder and collects what is wrong with it."""

    def __init__(self, folder: Path, plugins: set[str], tiers: dict[str, str], root: Path):
        self.folder, self.plugins, self.tiers, self.root, self.problems = folder, plugins, tiers, root, []

    def wrong(self, what: str) -> None:
        self.problems.append(f"{FOLDER}/{self.folder.name}: {what}")

    def read(self, path: Path) -> dict | None:
        try:
            data = json.loads(path.read_text(encoding="utf-8"), object_pairs_hook=self.once)
        except (OSError, ValueError) as e:
            self.wrong(f"{path.name} can't be read: {e}")
            return None
        if not isinstance(data, dict):
            self.wrong(f"{path.name} is not a JSON object")
            return None
        return data

    @staticmethod
    def once(pairs: list) -> dict:
        """JSON readers keep the last of two equal names without a word."""
        names = [name for name, _ in pairs]
        twice = sorted({name for name in names if names.count(name) > 1})
        if twice:
            raise ValueError(f"twice in one object: {', '.join(twice)}")
        return dict(pairs)

    def fields(self, data: object, where: str, needed: tuple, optional: tuple = ()) -> bool:
        """True if data is an object with the needed fields; names the missing and the unknown ones."""
        if not isinstance(data, dict):
            self.wrong(f"{where} is not an object with {', '.join(needed)}")
            return False
        for name in needed:
            if name not in data:
                self.wrong(f"{where} has no {name!r}")
        for name in data:
            if name not in needed + optional:
                self.wrong(f"{where} has an unknown field {name!r}")
        return all(name in data for name in needed)

    def text(self, value: object, where: str) -> bool:
        if not isinstance(value, str) or not value.strip():
            self.wrong(f"{where} has no text")
            return False
        if value != value.strip() or "  " in value:
            self.wrong(f"{where} has spaces that don't belong there")
        if _MARKUP.search(value):
            self.wrong(f"{where} is not plain text: {_MARKUP.search(value).group()!r}")
        return True

    def both(self, data: object, where: str, optional: tuple = ()) -> bool:
        """A text in both languages."""
        return self.fields(data, where, LANGUAGES, optional) and all(
            [self.text(data[language], f"{where}.{language}") for language in LANGUAGES])

    def lists(self, data: object, where: str) -> bool:
        """A list of texts in both languages, equally long."""
        if not self.fields(data, where, LANGUAGES):
            return False
        for language in LANGUAGES:
            if not isinstance(data[language], list) or not data[language]:
                self.wrong(f"{where}.{language} is not a list of texts")
                return False
        if len(data["en"]) != len(data["pt"]):
            self.wrong(f"{where} has {len(data['en'])} in English and {len(data['pt'])} in Portuguese")
        return all([self.text(t, f"{where}.{language}") for language in LANGUAGES for t in data[language]])

    def links(self, data: object, where: str) -> None:
        """Pages of this repository, each perhaps with a heading."""
        if not self.both(data, where):
            return
        for language in LANGUAGES:
            path, _, heading = data[language].partition("#")
            page = self.root / path
            if not path.startswith("docs/") or not path.endswith(".md") or ".." in path or not page.is_file():
                self.wrong(f"{where}.{language}: there is no page {path}")
            elif heading and heading not in anchors(page.read_text(encoding="utf-8")):
                self.wrong(f"{where}.{language}: {path} has no heading #{heading}")
            elif (language == "pt") != path.startswith("docs/pt/"):
                self.wrong(f"{where}.{language}: {path} is in the other language")

    def check(self) -> list[str]:
        name = self.folder.name
        if name not in self.plugins:
            self.wrong(f"no such plug-in in {PLUGINS}; the folder has the name of the ZIP without the version")
        data = self.read(self.folder / "page.json")
        if data is not None:
            self.fields(data, "page.json", NEEDED, OPTIONAL)
            self.page(data)
        shown = self.screenshots(data or {})
        there = [icon for icon in ICONS if (self.folder / icon).is_file()]
        if len(there) == 1:
            self.wrong(f"has {there[0]} only; the small picture is needed in light and dark")
        for path in sorted(self.folder.rglob("*")):
            relative = path.relative_to(self.folder).as_posix()
            if relative.startswith("whats-new/") and path.is_file():
                self.whats_new(path)
            elif relative.startswith("screenshots/") and relative not in shown:
                self.wrong(f"{relative} isn't in page.json")
            elif relative not in ("page.json", "whats-new", "screenshots") + ICONS and relative not in shown:
                self.wrong(f"{relative} doesn't belong here")
        return self.problems

    def page(self, data: dict) -> None:
        if data.get("format") != 1 or isinstance(data.get("format"), bool):
            self.wrong("format is not 1")
        if "theme" in data and data["theme"] not in THEMES:
            self.wrong(f"theme is not one of {', '.join(THEMES)}")
        tier = self.tiers.get(self.folder.name)
        if "status" in data and data["status"] not in ("supported", "experimental"):
            self.wrong("status is not supported or experimental")
        elif "status" in data and tier and data["status"] != tier:
            self.wrong(f"status is {data['status']!r}, but {TIERS} says {tier!r}")
        if (data.get("status") == "experimental") != ("experimental" in data):
            self.wrong("the text 'experimental' belongs to a plug-in with that status, and only there")
        for field in ("name", "sentence", "experimental"):
            if field in data and self.both(data[field], field) and field == "sentence":
                for language in LANGUAGES:
                    if len(data[field][language]) > SENTENCE:
                        self.wrong(f"sentence.{language} has {len(data[field][language])} characters, more than {SENTENCE}")
        if "goodFor" in data and self.lists(data["goodFor"], "goodFor"):
            for language in LANGUAGES:
                paragraphs = data["goodFor"][language]
                count = len(_END.findall(" ".join(paragraphs)))
                if not 2 <= count <= 4 or len(paragraphs) > 2:
                    self.wrong(f"goodFor.{language} has {count} sentences in {len(paragraphs)} paragraphs, "
                               "not two to four in one or two")
        if "where" in data and self.fields(data["where"], "where", ("place",), ("item",)):
            for field, value in data["where"].items():
                self.both(value, f"where.{field}")
        if "tutorial" in data:
            self.links(data["tutorial"], "tutorial")
        if "alsoNeeds" in data and self.fields(data["alsoNeeds"], "alsoNeeds", ("what", "beforeInstall", "howTo")):
            self.both(data["alsoNeeds"]["what"], "alsoNeeds.what")
            self.both(data["alsoNeeds"]["beforeInstall"], "alsoNeeds.beforeInstall")
            self.links(data["alsoNeeds"]["howTo"], "alsoNeeds.howTo")
        if "goodToKnow" in data:
            notes = data["goodToKnow"]
            if not isinstance(notes, list) or not 1 <= len(notes) <= 3:
                self.wrong("goodToKnow is not a list of one to three sentences")
            else:
                for number, note in enumerate(notes, 1):
                    self.both(note, f"goodToKnow {number}", ("upTo",))
                    if isinstance(note, dict) and "upTo" in note and not _VERSION.fullmatch(str(note["upTo"])):
                        self.wrong(f"goodToKnow {number}: upTo is not a version")
        if "reads" in data and not (isinstance(data["reads"], list) and data["reads"]
                                    and all(re.fullmatch(r"\.\w+", str(ending)) for ending in data["reads"])):
            self.wrong("reads is not a list of file endings such as .net")
        if "replacedBy" in data and (data["replacedBy"] not in self.plugins or data["replacedBy"] == self.folder.name):
            self.wrong("replacedBy is not another plug-in")

    def screenshots(self, data: dict) -> set[str]:
        """The paths of all pictures that page.json names, if they can all be used."""
        if "screenshots" not in data:
            return set()
        try:
            plugin_pictures.read(self.folder, data["screenshots"])
        except plugin_pictures.Wrong as wrong:
            self.wrong(str(wrong))
            return {path.relative_to(self.folder).as_posix() for path in self.folder.glob("screenshots/*")}  # one problem at a time
        for number, each in enumerate(data["screenshots"], 1):
            self.both(each["caption"], f"screenshot {number}: caption")
        return {path for each in data["screenshots"] for path in each["file"].values()}

    def whats_new(self, path: Path) -> None:
        if path.suffix != ".json" or not _VERSION.fullmatch(path.stem) or path.parent != self.folder / "whats-new":
            self.wrong(f"whats-new/{path.name} is not named after a version")
            return
        data = self.read(path)
        if data is not None and self.lists(data, f"whats-new/{path.name}") and max(map(len, data.values())) > 3:
            self.wrong(f"whats-new/{path.name} has more than three sentences")


def names(text: str) -> list[str]:
    return [line.strip() for line in text.splitlines() if line.strip() and not line.startswith("#")]


def check(root: Path, before: list[str] | None = None) -> list[str]:
    """Every problem in root's plugin-pages; before is the list of missing texts that the base commit has, if it has one."""
    plugins = {row.split("\t")[0] for row in names((root / PLUGINS).read_text(encoding="utf-8"))}
    tiers = {row.split("\t")[0]: row.split("\t")[1] for row in names((root / TIERS).read_text(encoding="utf-8"))}
    file = root / FOLDER / MISSING
    missing = names(file.read_text(encoding="utf-8")) if file.is_file() else []
    folders = sorted(path for path in (root / FOLDER).iterdir() if path.is_dir())
    problems = [problem for folder in folders for problem in Page(folder, plugins, tiers, root).check()]
    have = {folder.name for folder in folders}
    for name in sorted(plugins - have - set(missing)):
        problems.append(f"{FOLDER}/{name}: no texts for this plug-in's page")
    for name in missing:
        if name in have:
            problems.append(f"{FOLDER}/{MISSING}: {name} has its texts; take it out of the list")
        elif name not in plugins:
            problems.append(f"{FOLDER}/{MISSING}: {name} is not a plug-in of {PLUGINS}")
        elif before is not None and name not in before:
            problems.append(f"{FOLDER}/{MISSING}: {name} is new here; the list only gets shorter, so write its texts")
    return problems


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__.splitlines()[0])
    mode = parser.add_mutually_exclusive_group()
    mode.add_argument("--base", help="the commit whose list of missing texts is compared")
    mode.add_argument("--all", action="store_true", help="without a comparison")
    args = parser.parse_args()
    before = None
    if args.base:
        old = subprocess.run(["git", "show", f"{args.base}:{FOLDER}/{MISSING}"], cwd=common.ROOT, capture_output=True, text=True)
        before = names(old.stdout) if old.returncode == 0 else None
    problems = check(common.ROOT, before)
    for problem in problems:
        print(problem)
    if problems:
        print(f"Plug-in pages: {len(problems)} problem(s). The form is in {FOLDER}/README.md.")
    else:
        print("Plug-in pages: OK")
    return 1 if problems else 0


if __name__ == "__main__":
    sys.exit(main())
