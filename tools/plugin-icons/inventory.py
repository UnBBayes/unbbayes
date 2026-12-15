#!/usr/bin/env python3
"""List the icons every plug-in module shows, for the SVG icon work (#478, #1804).

For each Maven module under ``modules/`` the table gives:

* **plugin.xml icons**: the ``<parameter id="icon" value="..."/>`` files a plug-in
  declares for its toolbar button, menu item or tab (the core loads these with
  ``SvgIcons.fromUrl``, so an ``.svg`` there already follows the theme);
* **bundled images**: bitmap and SVG files the module ships, outside tests, examples
  and help pages;
* **image paths in code**: string literals in the module's Java sources that end in an
  image extension (icons the plug-in loads itself, usually with ``new ImageIcon``);
* **core icons**: ``IconController`` getters the plug-in calls, split by whether the
  core already serves that getter as SVG (nothing to do) or still as a bitmap (the core
  must change, or the plug-in must load its own SVG). Getters a plug-in's own
  ``IconController`` subclass overrides count as the plug-in's, not the core's.

The script only reads files. Run it from the repository root::

    python3 tools/plugin-icons/inventory.py            # Markdown table
    python3 tools/plugin-icons/inventory.py --json     # the same data as JSON
"""

from __future__ import annotations

import argparse
import json
import re
import sys
from dataclasses import asdict, dataclass, field
from pathlib import Path

IMAGE_EXTENSIONS = (".gif", ".png", ".jpg", ".jpeg", ".svg", ".ico")

# Folders whose images are not icons the GUI shows: build output, tests, sample
# networks, the HTML help pages' screenshots and design diagrams.
SKIPPED_DIRS = {"target", "test", "examples", "release-examples", "help", "doc", "docs", ".git"}

CORE_ICON_CONTROLLER = Path("src/main/java/unbbayes/controller/IconController.java")

# Which split issue of #478 converts which module (from the issue titles #1805-#1810).
SPLIT_ISSUES = {
    "unbbayes.prs.mebn": 1805,
    "unbbayes.prs.mebn.ontology.prowl2.textmode": 1805,
    "unbbayes.prs.medg": 1805,
    "unbbayes.learning": 1806,
    "unbbayes.learning.incrementalLearning": 1806,
    "unbbayes.simulation.sampling.GibbsSampling": 1807,
    "unbbayes.simulation.likelihoodweighting.inference": 1807,
    "unbbayes.prs.mebn.simulation.sampling.GibbsSampling": 1807,
    "unbbayes.simulation.montecarlo.sampling": 1807,
    "unbbayes.prs.oobn": 1808,
    "unbbayes.oobn.resources.ja": 1808,
    "unbbayes.prs.msbn": 1808,
    "unbbayes.prs.bn.inference.extension.NoisyMax": 1808,
    "unbbayes.pomc/pomcPlugin": 1809,
    "unbbayes.pomc/generationOfPOPlugin": 1809,
    "unbbayes.prs.prm": 1810,
    "unbbayes.prs.prm.ru": 1810,
    "unbbayes.prs.mln": 1810,
    "unbbayes.prs.mebn.ssbn.ssmsbn": 1810,
    "unbbayes.prs.sbn/plugin": 1810,
    "unbbayes.metaphor": 1810,
    "unbbayes.metaphor.afin": 1810,
    "unbbayes.datamining": 1810,
    "unbbayes.plugins.examples.helloworld": 1810,
    "unbbayes.sample.helloworld": 1810,
}

ICON_PARAMETER = re.compile(r'<parameter\s+id="icon"\s+value="([^"]+)"')
IMAGE_LITERAL = re.compile(r'"([^"\s,]*\w\.(?:gif|png|jpe?g|svg|ico))"', re.IGNORECASE)
GETTER_CALL = re.compile(r"\.(get\w*Icon\w*)\(\)")
GETTER_DECLARATION = re.compile(r"public\s+ImageIcon\s+(get\w+)\s*\(\s*\)")


@dataclass
class ModuleIcons:
    """What one module shows; every list is sorted and free of duplicates."""

    module: str
    issue: int | None = None
    plugin_xml_icons: list[str] = field(default_factory=list)
    bundled_bitmaps: list[str] = field(default_factory=list)
    bundled_svgs: list[str] = field(default_factory=list)
    code_image_paths: list[str] = field(default_factory=list)
    core_svg_getters: list[str] = field(default_factory=list)
    core_bitmap_getters: list[str] = field(default_factory=list)
    own_getters: list[str] = field(default_factory=list)

    def is_empty(self) -> bool:
        """True when the module shows no icon at all (left out of the table)."""
        return not (self.plugin_xml_icons or self.bundled_bitmaps or self.bundled_svgs
                    or self.code_image_paths or self.core_svg_getters
                    or self.core_bitmap_getters or self.own_getters)


def core_getters(icon_controller_source: str) -> dict[str, bool]:
    """Map each ``ImageIcon get...()`` of the core ``IconController`` to True when its
    body loads an SVG (calls ``SvgIcons``), False when it is still a bitmap only.

    A getter's body is taken as the text up to the next getter declaration, which is
    good enough for this file: every getter is a short lazy-loading block.
    """
    matches = list(GETTER_DECLARATION.finditer(icon_controller_source))
    result: dict[str, bool] = {}
    for i, match in enumerate(matches):
        end = matches[i + 1].start() if i + 1 < len(matches) else len(icon_controller_source)
        result[match.group(1)] = "SvgIcons." in icon_controller_source[match.end():end]
    return result


def module_dirs(modules_root: Path) -> list[Path]:
    """Every folder under ``modules_root`` with a ``pom.xml``, deepest ones included
    (``unbbayes.pomc/pomcPlugin``), skipping build output."""
    found = []
    for pom in sorted(modules_root.rglob("pom.xml")):
        if not SKIPPED_DIRS.intersection(pom.relative_to(modules_root).parts[:-1]):
            found.append(pom.parent)
    return found


def owned_files(module: Path, all_modules: list[Path]) -> list[Path]:
    """Files of ``module`` that belong to no nested module and to no skipped folder."""
    nested = [m for m in all_modules if m != module and module in m.parents]
    files = []
    for path in module.rglob("*"):
        if not path.is_file():
            continue
        relative = path.relative_to(module)
        if SKIPPED_DIRS.intersection(relative.parts[:-1]):
            continue
        if any(n in path.parents for n in nested):
            continue
        files.append(path)
    return files


def scan_module(module: Path, modules_root: Path, all_modules: list[Path],
                core: dict[str, bool]) -> ModuleIcons:
    """Collect the icons of one module (see the module docstring for the columns)."""
    name = module.relative_to(modules_root).as_posix()
    info = ModuleIcons(module=name, issue=SPLIT_ISSUES.get(name))
    plugin_icons, bitmaps, svgs, literals, calls, own = set(), set(), set(), set(), set(), set()
    java_sources = []
    for path in owned_files(module, all_modules):
        relative = path.relative_to(module).as_posix()
        suffix = path.suffix.lower()
        if path.name == "plugin.xml":
            plugin_icons.update(ICON_PARAMETER.findall(path.read_text(errors="replace")))
        elif suffix == ".svg":
            svgs.add(relative)
        elif suffix in IMAGE_EXTENSIONS:
            bitmaps.add(relative)
        elif suffix == ".java" and "/src/main/java/" in "/" + relative:
            java_sources.append(path)
    for path in java_sources:
        text = path.read_text(errors="replace")
        literals.update(IMAGE_LITERAL.findall(text))
        calls.update(GETTER_CALL.findall(text))
        if path.name == "IconController.java":
            # a plug-in's own subclass: what it declares overrides the core getter
            own.update(GETTER_DECLARATION.findall(text))
    info.plugin_xml_icons = sorted(plugin_icons)
    info.bundled_bitmaps = sorted(bitmaps)
    info.bundled_svgs = sorted(svgs)
    info.code_image_paths = sorted(literals)
    info.own_getters = sorted(own)
    core_calls = {c for c in calls if c in core and c not in own}
    info.core_svg_getters = sorted(c for c in core_calls if core[c])
    info.core_bitmap_getters = sorted(c for c in core_calls if not core[c])
    return info


def inventory(repo_root: Path) -> list[ModuleIcons]:
    """The non-empty rows for every module under ``repo_root/modules``."""
    core = core_getters((repo_root / CORE_ICON_CONTROLLER).read_text(errors="replace"))
    modules_root = repo_root / "modules"
    all_modules = module_dirs(modules_root)
    rows = [scan_module(m, modules_root, all_modules, core) for m in all_modules]
    return [r for r in rows if not r.is_empty()]


def _cell(items: list[str], limit: int = 6) -> str:
    """A table cell listing at most ``limit`` items, then "+n more"."""
    if not items:
        return "—"
    shown = ", ".join(f"`{i}`" for i in items[:limit])
    return shown if len(items) <= limit else f"{shown} +{len(items) - limit} more"


def to_markdown(rows: list[ModuleIcons]) -> str:
    """A Markdown table, one row per module, ordered by split issue then name."""
    lines = [
        "| Module | Issue | plugin.xml icons | Bundled bitmaps | Bundled SVGs | Image paths in code "
        "| Core icons, bitmap in core | Core icons, SVG in core | Own IconController getters |",
        "|---|---|---|---|---|---|---|---|---|",
    ]
    for r in sorted(rows, key=lambda r: (r.issue or 9999, r.module)):
        lines.append("| " + " | ".join([
            f"`{r.module}`",
            f"#{r.issue}" if r.issue else "—",
            _cell(r.plugin_xml_icons),
            str(len(r.bundled_bitmaps)) if r.bundled_bitmaps else "—",
            str(len(r.bundled_svgs)) if r.bundled_svgs else "—",
            _cell(r.code_image_paths),
            _cell(r.core_bitmap_getters),
            _cell(r.core_svg_getters),
            str(len(r.own_getters)) if r.own_getters else "—",
        ]) + " |")
    return "\n".join(lines) + "\n"


def main(argv: list[str] | None = None) -> int:
    parser = argparse.ArgumentParser(description=__doc__.split("\n\n")[0])
    parser.add_argument("--root", type=Path, default=Path("."), help="repository root")
    parser.add_argument("--json", action="store_true", help="print JSON instead of Markdown")
    args = parser.parse_args(argv)
    rows = inventory(args.root)
    if args.json:
        json.dump([asdict(r) for r in rows], sys.stdout, indent=2)
        sys.stdout.write("\n")
    else:
        sys.stdout.write(to_markdown(rows))
    return 0


if __name__ == "__main__":
    sys.exit(main())
