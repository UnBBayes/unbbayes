#!/usr/bin/env python3
"""Render the release announcement from templates, with the numbers of the last published release (#406, #781).

The numbers come from ``released-versions.txt`` next to this script: a copy of ``tools/release/versions.txt``
as it was when the last release was published. ``versions.txt`` itself moves on to the next release as soon
as a fix lands (#781), and the published pages must keep naming the release people can download. Publishing
a release copies ``versions.txt`` over ``released-versions.txt`` and runs this script.

Each release candidate that fixes bugs raises the core number (4.37.52, then 4.37.56, then 4.37.57), so the
release notes, the what's-new pages and the news post are written once, as templates in ``templates/``,
and this script fills in the numbers:

    python3 tools/release/announce/render.py           # write the rendered files
    python3 tools/release/announce/render.py --check   # fail if a rendered file is out of date (CI)
    python3 tools/release/announce/render.py --links   # list every link to check before publishing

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
``{{published}}``
    the last release already published on GitHub, ``PUBLISHED`` (4.38.64, 2026-12-06). The notes of a later
    core name what is new since it, so ``{{since_features}}``, ``{{since_feature_first}}``,
    ``{{since_feature_last}}``, ``{{since_bugs}}``, ``{{since_bug_first}}`` and ``{{since_bug_last}}`` count
    from it, like the ones above count from ``PREVIOUS``.
``{{latest_summary}}``, ``{{previous_releases}}``
    in the what's-new index pages only: the newest release's one-line summary and the list of the earlier
    ones, from ``releases.tsv``.
``{{plugin_table}}``
    the table of plug-in ZIPs, from ``plugins.tsv``.
``{{plugin_links}}``
    the same table for a release that attaches no plug-ins (#3344): each row links to the newest published ZIP,
    from ``published.tsv``. ``check_published.py`` compares that file with GitHub.
``{{published_plugin:<artifactId>}}``
    that plug-in's version in ``published.tsv``.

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

#: The last release published on GitHub (2026-12-06): the notes of the next one say what changed since it.
PUBLISHED = "4.38.64"

#: The repository whose releases hold the plug-ins' ZIPs.
REPO = "UnBBayes/unbbayes"

#: The versions of the last published release (#781). Used by default; ``--versions`` overrides it, and
#: ``tools/release/versions.txt`` is the fallback when this file does not exist (as in the tests).
RELEASED_VERSIONS = "released-versions.txt"

#: Template (in ``templates/``) -> rendered file, relative to the repository root.
OUTPUTS = {
    "release-notes.md": "tools/release/announce/release-notes.md",
    "announcement-en.md": "tools/release/announce/announcement-en.md",
    "announcement-pt.md": "tools/release/announce/announcement-pt.md",
    # One frozen page per release: the path has the version in it, so rendering a new release writes a new
    # page and never touches an earlier one (or its pictures, in docs/assets/whats-new/<version>/).
    "whats-new-en.md": "docs/project/whats-new/{core}.md",
    "whats-new-pt.md": "docs/pt/novidades/{core}.md",
    # The indexes list every release in releases.tsv, newest first.
    "whats-new-index-en.md": "docs/project/whats-new/index.md",
    "whats-new-index-pt.md": "docs/pt/novidades/index.md",
}

#: The releases that have a what's-new page: ``releases.tsv`` in this folder.
RELEASES = "releases.tsv"

#: Template -> rendered file in the home-site repository (UnBBayes/unbbayes.github.io), written only when
#: ``--site`` names a checkout of it. The release announcement lives there, with the news and its RSS feed.
SITE_OUTPUTS = {
    "news-release.md": "src/content/news/2026-12-core-stable.md",
}

#: An http(s) link in Markdown or plain text: ends before whitespace, a closing bracket or quote, or ``>``.
LINK = re.compile(r"https?://[^\s)\]>\"'`]+")

PLACEHOLDER = re.compile(r"\{\{\s*([a-z_]+)(?::([A-Za-z0-9_.\-]+))?\s*\}\}")


def _parse(version):
    """Return ``(major, features, bugs)`` of a ``major.features.bugs`` version."""
    match = re.fullmatch(r"(\d+)\.(\d+)\.(\d+)", version)
    if not match:
        raise ValueError(f"expected a major.features.bugs version, got {version!r}")
    return tuple(int(part) for part in match.groups())


def counts(core, previous=PREVIOUS):
    """Return the count placeholders for the features and bugs added from ``previous`` to ``core``.

    A release that adds features can reset the patch number (``4.49.0``, ``4.50.0``: versioning.md section 4), so
    its bug fixes cannot be counted from its number: when the patch is below ``previous``'s, the ``bugs``
    placeholders are empty, and a template for such a release must not use them."""
    major, features, bugs = _parse(core)
    old_major, old_features, old_bugs = _parse(previous)
    if major != old_major or features < old_features or (features == old_features and bugs < old_bugs):
        raise ValueError(f"core {core} does not follow the previous release {previous}")
    out = {
        "features": str(features - old_features),
        "feature_first": str(old_features + 1),
        "feature_last": str(features),
        "bugs": "", "bug_first": "", "bug_last": "",
    }
    if bugs >= old_bugs:
        out.update({"bugs": str(bugs - old_bugs), "bug_first": str(old_bugs + 1), "bug_last": str(bugs)})
    return out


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


def read_published(path):
    """Return ``{artifactId: (version, release tag, SHA-256)}`` from ``published.tsv``."""
    published = {}
    for number, line in enumerate(Path(path).read_text(encoding="utf-8").splitlines(), 1):
        if not line.strip() or line.startswith("#"):
            continue
        parts = line.split("\t")
        if len(parts) != 4 or parts[0] in published:
            raise ValueError(f"{path}:{number}: expected one 'artifactId<TAB>version<TAB>tag<TAB>SHA-256' per plug-in, got {line!r}")
        published[parts[0]] = tuple(parts[1:])
    return published


def zip_url(artifact, version, tag):
    """The address of a plug-in's published ZIP."""
    return f"https://github.com/{REPO}/releases/download/{tag}/{artifact}-{version}-dist.zip"


def plugin_links(rows, published):
    """Return the Markdown table that links to each plug-in's published ZIP (#3344)."""
    lines = ["| Plug-in | Newest version | Tier | Also install |", "|---|---|---|---|"]
    for artifact, tier, needs, label in rows:
        for name in [artifact, *needs]:
            if name not in published:
                raise KeyError(f"no published ZIP for plug-in {name!r} in published.tsv")
        version, tag, _ = published[artifact]
        name = f"`{artifact}`" + (f" ({label})" if label else "")
        also = ", ".join(f"`{need}`" for need in needs) or "—"
        lines.append(f"| {name} | [{version}]({zip_url(artifact, version, tag)}) | {tier} | {also} |")
    return "\n".join(lines)


def read_releases(path):
    """Return the rows of ``releases.tsv``, newest first: ``(version, date_en, date_pt, summary_en, summary_pt)``."""
    rows = []
    for number, line in enumerate(Path(path).read_text(encoding="utf-8").splitlines(), 1):
        if not line.strip() or line.startswith("#"):
            continue
        parts = line.split("\t")
        if len(parts) != 5:
            raise ValueError(f"{path}:{number}: expected 5 tab-separated columns, got {line!r}")
        _parse(parts[0])
        rows.append(tuple(parts))
    return sorted(rows, key=lambda row: _parse(row[0]), reverse=True)


def release_values(releases, core, language):
    """The ``{{latest_summary}}`` and ``{{previous_releases}}`` of an index page, in ``"en"`` or ``"pt"``."""
    column = 1 if language == "en" else 2
    latest = [row for row in releases if row[0] == core]
    if not latest:
        raise ValueError(f"core {core} is not in {RELEASES}: add a line for it")
    older = [row for row in releases if _parse(row[0]) < _parse(core)]
    lines = [f"- [{row[0]}]({row[0]}.md), {row[column]}: {row[column + 2]}" for row in older]
    return {"latest_summary": latest[0][column + 2], "previous_releases": "\n".join(lines) or "None yet."}


def render(template, versions, plugins, extra=None, published=None):
    """Return ``template`` with every placeholder replaced; raise on an unknown one."""
    core = versions[set_versions.CORE]
    values = {"core": core, "previous": PREVIOUS, "published": PUBLISHED, **counts(core), **(extra or {})}
    try:  # only a core newer than PUBLISHED has counts since it
        values.update({"since_" + key: value for key, value in counts(core, PUBLISHED).items()})
    except ValueError:
        pass

    def replace(match):
        name, argument = match.group(1), match.group(2)
        if name == "plugin" and argument:
            return _version(versions, argument)
        if name == "plugin_table" and argument is None:
            return plugin_table(plugins, versions)
        if name == "published_plugin" and argument:
            return (published or {})[argument][0]  # a KeyError, as for an unknown plug-in
        if name == "plugin_links" and argument is None:
            return plugin_links(plugins, published or {})
        if name in values and argument is None:
            return values[name]
        raise KeyError(f"unknown placeholder {match.group(0)}")

    return PLACEHOLDER.sub(replace, template)


def links(text):
    """Return the distinct http(s) links in ``text``, in the order they first appear.

    A sentence's full stop or comma after a bare link is not part of it ("see https://x.org/a." gives
    ``https://x.org/a``), and HTML comments are skipped, so a template's note to the editor is not counted.
    The release captain checks each one before publishing and records "links checked: n of n" (README)."""
    text = re.sub(r"<!--.*?-->", "", text, flags=re.S)
    seen = []
    for match in LINK.finditer(text):
        url = match.group(0).rstrip(".,;:")
        if url not in seen:
            seen.append(url)
    return seen


def header(template_name, output):
    """The comment at the top of a rendered file."""
    note = (f"Generated by tools/release/announce/render.py from templates/{template_name} in UnBBayes/unbbayes, "
            f"with the versions of the last published release. Edit the template, not this file.")
    return f"<!-- {note} -->\n"


def default_versions_file(root):
    """The versions to render with: the pinned copy of the last published release if there is one (#781),
    otherwise ``tools/release/versions.txt``."""
    released = Path(root) / "tools/release/announce" / RELEASED_VERSIONS
    return released if released.exists() else Path(root) / "tools/release/versions.txt"


def with_header(template_name, output, text):
    """Put the header first, or right after the front matter when the file has one (Astro needs it first)."""
    note = header(template_name, output)
    if text.startswith("---\n"):
        end = text.index("\n---\n", 4) + len("\n---\n")
        return text[:end] + "\n" + note + text[end:]
    return note + text


def build(root, versions_file=None, site=None):
    """Return ``{output path: rendered text}`` for every template; the home-site ones only if ``site`` is given."""
    root = Path(root)
    versions = set_versions.resolve(set_versions.read_versions(
        versions_file or default_versions_file(root)))
    announce = root / "tools/release/announce"
    plugins = read_plugins(announce / "plugins.tsv")
    published_file = announce / "published.tsv"
    published = read_published(published_file) if published_file.exists() else {}
    releases_file = announce / RELEASES
    releases = read_releases(releases_file) if releases_file.exists() else []
    core = versions[set_versions.CORE]
    targets = [(name, root / output.format(core=core)) for name, output in OUTPUTS.items()]
    if site is not None:
        targets += [(name, Path(site) / output) for name, output in SITE_OUTPUTS.items()]
    out = {}
    for template_name, path in targets:
        template = (announce / "templates" / template_name).read_text(encoding="utf-8")
        extra = release_values(releases, core, "pt" if template_name.endswith("-pt.md") else "en") \
            if template_name.startswith("whats-new-index-") else None
        out[path] = with_header(template_name, path.name, render(template, versions, plugins, extra, published))
    return out


def main(argv=None):
    parser = argparse.ArgumentParser(description=__doc__.split("\n\n")[0])
    parser.add_argument("--check", action="store_true",
                        help="write nothing; exit 1 if a rendered file differs from its template")
    parser.add_argument("--root", default=HERE.parents[2], type=Path, help="repository root")
    parser.add_argument("--versions", type=Path, help="versions file (default: tools/release/announce/released-versions.txt, "
                             "else tools/release/versions.txt)")
    parser.add_argument("--site", type=Path,
                        help="checkout of UnBBayes/unbbayes.github.io: also render the home-site news post")
    parser.add_argument("--links", action="store_true",
                        help="write nothing; print every link in the rendered files, numbered, to check by hand")
    args = parser.parse_args(argv)

    if args.links:
        # one numbered list across all files, each link once, so "links checked: n of n" has one n
        everything = []
        for path, text in build(args.root, args.versions, args.site).items():
            for url in links(text):
                if url not in everything:
                    everything.append(url)
        for number, url in enumerate(everything, 1):
            print(f"{number:3}. {url}")
        print(f"{len(everything)} links")
        return 0

    stale = []
    for path, text in build(args.root, args.versions, args.site).items():
        current = path.read_text(encoding="utf-8") if path.exists() else None
        if current == text:
            continue
        stale.append(path)
        if not args.check:
            path.parent.mkdir(parents=True, exist_ok=True)
            path.write_text(text, encoding="utf-8")
        shown = path.relative_to(args.root) if path.is_relative_to(args.root) else path
        print(("out of date: " if args.check else "wrote ") + str(shown))
    if args.check and stale:
        print("Run python3 tools/release/announce/render.py and commit the result.")
        return 1
    return 0


if __name__ == "__main__":
    sys.exit(main())
