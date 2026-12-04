#!/usr/bin/env python3
"""Render the release announcement from templates, with the numbers in tools/release/versions.txt (#406).

Each release candidate that fixes bugs raises the core number (4.37.52, then 4.37.56, then 4.37.57), so the
release notes, the what's-new pages and the news post are written once, as templates in ``templates/``,
and this script fills in the numbers:

    python3 tools/release/announce/render.py           # write the rendered files
    python3 tools/release/announce/render.py --check   # fail if a rendered file is out of date (CI)

Placeholders:

``{{core}}``
    the core version, e.g. ``4.37.57``.
``{{plugin:<artifactId>}}``
    a plug-in's version, e.g. ``{{plugin:unbbayes.prs.mebn}}`` -> ``1.20.18``.
``{{features}}``, ``{{feature_first}}``, ``{{feature_last}}``
    how many features the core gained since the previous release (``PREVIOUS``), and their numbers.
``{{bugs}}``, ``{{bug_first}}``, ``{{bug_last}}``
    the same for bug fixes. Versions are ``major.features.bugs``, counted since the first release
    (CONTRIBUTING.md, "Names and versions"), so these come from the two version numbers.
``{{previous}}``
    the previous release, ``PREVIOUS``.
``{{plugin_table}}``
    the table of plug-in ZIPs, from ``plugins.tsv``.

An unknown placeholder or plug-in is an error, so a typo cannot reach a published page. Each rendered file
starts with a comment that names its template: edit the template, then run this script.
"""

import argparse
import re
import sys
from pathlib import Path

HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE.parent))
import set_versions  # noqa: E402  (tools/release/set_versions.py: read_versions, resolve)

#: The release the counts start from: the last one on SourceForge.
PREVIOUS = "4.22.18"

#: Template (in ``templates/``) -> rendered file, relative to the repository root.
OUTPUTS = {
    "release-notes.md": "tools/release/announce/release-notes.md",
    "announcement-en.md": "tools/release/announce/announcement-en.md",
    "announcement-pt.md": "tools/release/announce/announcement-pt.md",
    "whats-new-en.md": "docs/project/whats-new.md",
    "whats-new-pt.md": "docs/pt/novidades.md",
    "news-en.md": "docs/news/2026-12-new-editor.md",
    "news-pt.md": "docs/pt/noticia-2026-12-editor-novo.md",
}

PLACEHOLDER = re.compile(r"\{\{\s*([a-z_]+)(?::([A-Za-z0-9_.\-]+))?\s*\}\}")


def _parse(version):
    """Return ``(major, features, bugs)`` of a ``major.features.bugs`` version."""
    match = re.fullmatch(r"(\d+)\.(\d+)\.(\d+)", version)
    if not match:
        raise ValueError(f"expected a major.features.bugs version, got {version!r}")
    return tuple(int(part) for part in match.groups())


def counts(core, previous=PREVIOUS):
    """Return the count placeholders for the features and bugs added from ``previous`` to ``core``."""
    major, features, bugs = _parse(core)
    old_major, old_features, old_bugs = _parse(previous)
    if major != old_major or features < old_features or bugs < old_bugs:
        raise ValueError(f"core {core} does not follow the previous release {previous}")
    return {
        "features": str(features - old_features),
        "feature_first": str(old_features + 1),
        "feature_last": str(features),
        "bugs": str(bugs - old_bugs),
        "bug_first": str(old_bugs + 1),
        "bug_last": str(bugs),
    }


def read_plugins(path):
    """Return the rows of ``plugins.tsv``: ``(artifactId, tier, [needs], label or None)``."""
    rows = []
    for number, line in enumerate(Path(path).read_text(encoding="utf-8").splitlines(), 1):
        if not line.strip() or line.startswith("#"):
            continue
        parts = line.split("\t")
        if len(parts) not in (3, 4) or parts[1] not in ("supported", "experimental"):
            raise ValueError(f"{path}:{number}: expected 'artifactId<TAB>tier<TAB>needs[<TAB>label]', got {line!r}")
        needs = [] if parts[2] == "-" else parts[2].split(",")
        rows.append((parts[0], parts[1], needs, parts[3] if len(parts) == 4 else None))
    return rows


def _version(versions, artifact):
    if artifact not in versions:
        raise KeyError(f"no version for plug-in {artifact!r} in versions.txt")
    return versions[artifact]


def plugin_table(rows, versions):
    """Return the Markdown table of plug-in ZIPs, with the versions filled in."""
    lines = ["| Plug-in ZIP | Tier | Also install |", "|---|---|---|"]
    for artifact, tier, needs, label in rows:
        zip_name = f"`{artifact}-{_version(versions, artifact)}-dist.zip`"
        if label:
            zip_name += f" ({label})"
        for need in needs:
            _version(versions, need)  # a plug-in it needs must exist too
        also = ", ".join(f"`{need}`" for need in needs) or "—"
        lines.append(f"| {zip_name} | {tier} | {also} |")
    return "\n".join(lines)


def render(template, versions, plugins):
    """Return ``template`` with every placeholder replaced; raise on an unknown one."""
    core = versions[set_versions.CORE]
    values = {"core": core, "previous": PREVIOUS, **counts(core)}

    def replace(match):
        name, argument = match.group(1), match.group(2)
        if name == "plugin" and argument:
            return _version(versions, argument)
        if name == "plugin_table" and argument is None:
            return plugin_table(plugins, versions)
        if name in values and argument is None:
            return values[name]
        raise KeyError(f"unknown placeholder {match.group(0)}")

    return PLACEHOLDER.sub(replace, template)


def header(template_name, output):
    """The comment at the top of a rendered file."""
    note = (f"Generated by tools/release/announce/render.py from templates/{template_name}, "
            f"with the versions in tools/release/versions.txt. Edit the template, not this file.")
    return f"<!-- {note} -->\n"


def build(root, versions_file=None):
    """Return ``{output path: rendered text}`` for every template."""
    root = Path(root)
    versions = set_versions.resolve(set_versions.read_versions(
        versions_file or root / "tools/release/versions.txt"))
    announce = root / "tools/release/announce"
    plugins = read_plugins(announce / "plugins.tsv")
    out = {}
    for template_name, output in OUTPUTS.items():
        template = (announce / "templates" / template_name).read_text(encoding="utf-8")
        out[root / output] = header(template_name, output) + render(template, versions, plugins)
    return out


def main(argv=None):
    parser = argparse.ArgumentParser(description=__doc__.split("\n\n")[0])
    parser.add_argument("--check", action="store_true",
                        help="write nothing; exit 1 if a rendered file differs from its template")
    parser.add_argument("--root", default=HERE.parents[2], type=Path, help="repository root")
    parser.add_argument("--versions", type=Path, help="versions file (default: tools/release/versions.txt)")
    args = parser.parse_args(argv)

    stale = []
    for path, text in build(args.root, args.versions).items():
        current = path.read_text(encoding="utf-8") if path.exists() else None
        if current == text:
            continue
        stale.append(path)
        if not args.check:
            path.parent.mkdir(parents=True, exist_ok=True)
            path.write_text(text, encoding="utf-8")
        print(("out of date: " if args.check else "wrote ") + str(path.relative_to(args.root)))
    if args.check and stale:
        print("Run python3 tools/release/announce/render.py and commit the result.")
        return 1
    return 0


if __name__ == "__main__":
    sys.exit(main())
