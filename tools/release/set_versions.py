#!/usr/bin/env python3
"""Set the version of the core and of each plug-in everywhere it is written (#475).

UnBBayes numbers each component ``major.features.bugs`` (see README.txt, "CREATING A
RELEASE"). A version is written in several places, and a plug-in whose jar name in
``plugin.xml`` does not match the jar the build makes fails to load (#453). This script
reads a versions file and updates, for every artifact it lists:

* the artifact's own ``<version>`` in its ``pom.xml``;
* every ``<dependency>`` and ``<parent>`` on that artifact in any ``pom.xml``;
* every ``<artifactId>-<old version>.jar`` path in a ``plugin.xml``;
* ``<unbbayes.core.version>``, the core that a module is built with, where the pom writes the number (#1438);
* for the core (artifact ``unbbayes``) also ``src/main/resources/application.properties``
  and the ``version`` attribute of ``plugins/unbbayes.core/plugin.xml``;
* for a module, the ``version`` attribute (numeric part only) of its own plug-in's
  ``plugin.xml``: the descriptor in the module whose code library is the module's jar
  (``<artifactId>-<old>.jar``). The plug-in check (``PluginDescriptorCheck``, #332) expects
  that version to be the pom's version without ``-SNAPSHOT``, so the tool and the check agree.

Vendored Maven repositories (``mvn_lib``, ``lib/repository``) are left alone.

Usage::

    tools/release/set_versions.py tools/release/versions.txt            # write
    tools/release/set_versions.py tools/release/versions.txt --suffix -SNAPSHOT
    tools/release/set_versions.py tools/release/versions.txt --check    # list only
    tools/release/set_versions.py tools/release/versions.txt --check-notes  # RELEASE.txt agrees (#1403)
    tools/release/set_versions.py tools/release/versions.txt --check-poms   # each pom has its versions.txt number (#2874)
    tools/release/set_versions.py tools/release/versions.txt --check-core-version --target release/4.54.0
        # on a release: the core that modules are built with, <unbbayes.core.version>, is this tree's core (#4169)
    tools/release/set_versions.py tools/release/versions.txt --check-frozen [--tag v4.49.0]  # (#1556)
    tools/release/set_versions.py tools/release/versions.txt --check-frozen --tag plugins-v4.49.0-p1 [--shipped FILE]
        # a product tag: only the modules whose -dist.zip its GitHub release published are frozen
        # (#2289), the core's included when the tag publishes the core's -dist.zip (#2356)
    tools/release/set_versions.py tools/release/versions.txt --check-frozen --target release/4.51.1
        # on a release branch or tag, a section may also be the copy the branch got at its cut (#3170)
    tools/release/set_versions.py tools/release/versions.txt --check-frozen-pr [--base HEAD^1] [--target release/4.50]
        # a PR must not edit a section frozen at any final tag since v4.49.0 or on a cut release/* branch (#2444);
        # a section that becomes exactly the cut branch's passes, so main can take it before the tag (#3112)
    tools/release/set_versions.py tools/release/versions.txt --compare-notes release/4.51.1
        # before a release is tagged: does GitHub's main have the notes that the tag will freeze? Names each difference (#3112)
    tools/release/set_versions.py tools/release/versions.txt --check-shipped-notes [--shipped-all FILE]
        # every current and every shipped version has a RELEASE.txt section (#2319), and on a release branch or tag
        # no release-note fragment of what it ships is left (#2797)

The versions file has one ``artifactId version`` pair per line; ``#`` starts a comment, and
``@core`` as a version means the core's version (for the ``unbbayes.modules`` aggregator).
``--suffix`` is appended to every version (``-SNAPSHOT`` on main); ``--core-suffix``
overrides it for the core only (``-rc1`` on a release branch, with ``--suffix ''``).
Files keep their line endings and encoding (many module files are CRLF and Latin-1).
"""

import argparse
import difflib
import re
import subprocess
import sys
from pathlib import Path

CORE = "unbbayes"
# build outputs; vendored Maven repositories, whose poms describe old jars and must keep
# their versions; and generationOfPOPlugin, which is not in the modules build and reuses
# the artifactId of pomcPlugin (unbbayes.model.umpst) with another version
SKIP_DIRS = {"target", ".git", "node_modules", "site", "mvn_lib", "repository",
             "generationOfPOPlugin"}


def read_versions(path):
    """Return the ``{artifactId: version}`` map of a versions file."""
    versions = {}
    for number, line in enumerate(Path(path).read_text(encoding="utf-8").splitlines(), 1):
        line = line.split("#", 1)[0].strip()
        if not line:
            continue
        parts = line.split()
        if len(parts) != 2:
            raise ValueError(f"{path}:{number}: expected 'artifactId version', got {line!r}")
        versions[parts[0]] = parts[1]
    return versions


def _files(root, name):
    """Yield every file called ``name`` under ``root``, skipping build outputs."""
    for path in sorted(root.rglob(name)):
        if not SKIP_DIRS.intersection(path.relative_to(root).parts):
            yield path


def _read(path):
    # latin-1 maps every byte to one character, so writing it back is byte-exact
    with open(path, encoding="latin-1", newline="") as f:
        return f.read()


def _write(path, text):
    with open(path, "w", encoding="latin-1", newline="") as f:
        f.write(text)


_BLOCK = re.compile(r"<(dependency|parent)>.*?</\1>", re.S)
_ARTIFACT = re.compile(r"<artifactId>\s*([^<\s]+)\s*</artifactId>")
_VERSION = re.compile(r"(<version>)\s*([^<\s]+)\s*(</version>)")
#: the core version as a pom property, for poms that are not modules of the reactor (web/server)
_CORE_PROPERTY = re.compile(r"(<unbbayes\.version>)\s*([^<\s]+)\s*(</unbbayes\.version>)")
#: the MCP module's version as a pom property, for the same poms (web/server depends on the module, #851)
_MCP_PROPERTY = re.compile(r"(<unbbayes\.mcp\.version>)\s*([^<\s]+)\s*(</unbbayes\.mcp\.version>)")
_MCP = "unbbayes-mcp"


def update_pom(text, versions):
    """Return ``(new text, old versions found)`` for one pom.

    The project's own version is the first ``<version>`` outside every ``<parent>``,
    ``<dependency>`` and ``<plugin>`` block, read with the first ``<artifactId>`` there.
    """
    found = {}

    def block(match):
        body = match.group(0)
        artifact = _ARTIFACT.search(body)
        if not artifact or artifact.group(1) not in versions:
            return body
        version = _VERSION.search(body)
        if not version or version.group(2).startswith("${"):
            return body
        found.setdefault(artifact.group(1), set()).add(version.group(2))
        return body[:version.start(2)] + versions[artifact.group(1)] + body[version.end(2):]

    text = _BLOCK.sub(block, text)

    # a pom outside the reactor (web/server, #716) names the core through a property,
    # <unbbayes.version>, which its dependency block reads as ${unbbayes.version} (#781 follow-up)
    if CORE in versions:
        def prop(match):
            found.setdefault(CORE, set()).add(match.group(2))
            return match.group(1) + versions[CORE] + match.group(3)
        text = _CORE_PROPERTY.sub(prop, text)
        # and the modules that are released on another core than they are built with, through <unbbayes.core.version>. A number in a comment
        # is history and stays; so does the release profile's ${unbbayes.core.release}
        text = re.sub(r"<!--.*?-->|" + _BUILD_CORE.pattern,
                      lambda m: m.group(0) if m.group(1) is None else m.group(0).replace(m.group(1), versions[CORE]), text, flags=re.S)
    # and the MCP module through <unbbayes.mcp.version>, read as ${unbbayes.mcp.version} (#851)
    if _MCP in versions:
        def mcp_prop(match):
            found.setdefault(_MCP, set()).add(match.group(2))
            return match.group(1) + versions[_MCP] + match.group(3)
        text = _MCP_PROPERTY.sub(mcp_prop, text)

    # the project's own coordinates: mask nested blocks so their tags aren't picked
    masked = re.sub(r"<(parent|dependencies|dependencyManagement|build|profiles|"
                    r"reporting|repositories|pluginRepositories|modules)>.*?</\1>",
                    lambda m: " " * len(m.group(0)), text, flags=re.S)
    artifact = _ARTIFACT.search(masked)
    version = _VERSION.search(masked)
    if artifact and version and artifact.group(1) in versions:
        found.setdefault(artifact.group(1), set()).add(version.group(2))
        text = text[:version.start(2)] + versions[artifact.group(1)] + text[version.end(2):]
    return text, found


#: the root element's ``version`` attribute (the plug-in's own version, not an ``<import>``'s)
_PLUGIN_VERSION = re.compile(r'(<plugin\s[^>]*?\bversion=")[^"]*(")')


def update_plugin_xml(text, versions, old_versions, core_version=None, is_core=False,
                      own_artifact=None):
    """Return the ``plugin.xml`` text with jar paths (and the core's version) updated.

    ``old_versions`` maps each artifact to the versions the poms had, so that only
    ``<artifactId>-<old>.jar`` paths of a version this repository built are renamed.
    ``own_artifact`` is the artifactId of the module the descriptor is in: when the
    descriptor's code library is that module's jar (it is the module's own plug-in, not a
    development copy of another plug-in), the descriptor's ``version`` becomes the numeric
    part of the module's new version, as the plug-in check expects (#332).
    """
    own_renamed = False
    for artifact, new in versions.items():
        for old in old_versions.get(artifact, ()):
            renamed = text.replace(f'path="{artifact}-{old}.jar"', f'path="{artifact}-{new}.jar"')
            if renamed != text and artifact == own_artifact and artifact != CORE:
                own_renamed = True
            text = renamed
    if own_renamed:
        numeric = re.match(r"\d+(\.\d+)*", versions[own_artifact]).group(0)
        text = _PLUGIN_VERSION.sub(lambda m: m.group(1) + numeric + m.group(2), text, count=1)
    if is_core and core_version:
        numeric = re.match(r"\d+(\.\d+)*", core_version).group(0)
        text = re.sub(r'(<plugin\s+id="unbbayes\.util\.extension\.core"\s+version=")[^"]*"',
                      lambda m: m.group(1) + numeric + '"', text, count=1)
    return text


def update_properties(text, version):
    """Return ``application.properties`` with its ``version=`` line set."""
    return re.sub(r"(?m)^version=.*?(\r?)$", lambda m: f"version={version}{m.group(1)}", text)


def _project(text):
    """Return ``(artifactId, version)`` of a pom's project; the version may come from its parent."""
    masked = re.sub(r"<(dependencies|dependencyManagement|build|profiles|reporting|"
                    r"repositories|pluginRepositories|modules)>.*?</\1>",
                    lambda m: " " * len(m.group(0)), text, flags=re.S)
    parent = re.search(r"<parent>.*?</parent>", masked, re.S)
    parent_version = None
    if parent:
        found = _VERSION.search(parent.group(0))
        parent_version = found and found.group(2)
        masked = masked[:parent.start()] + " " * len(parent.group(0)) + masked[parent.end():]
    artifact = _ARTIFACT.search(masked)
    version = _VERSION.search(masked)
    return (artifact and artifact.group(1),
            version.group(2) if version else parent_version)


def _own_artifact(root, xml):
    """Return the artifactId of the nearest pom above a ``plugin.xml`` (its module), or None."""
    for folder in xml.parents:
        pom = folder / "pom.xml"
        if pom.is_file():
            return _project(_read(pom))[0]
        if folder == root:
            break
    return None


def mismatches(root):
    """Return ``(pom, artifactId, wanted, declared)`` for every dependency on a module of
    this repository whose literal version differs from that module's own version.

    Such a dependency builds only while Maven's cache still holds the old jar, so it
    passes on a developer's machine and fails on a clean one (CI).
    """
    poms = list(_files(root, "pom.xml"))
    own = {}
    for pom in poms:
        artifact, version = _project(_read(pom))
        if artifact and version:
            own[artifact] = version
    found = []
    for pom in poms:
        for block in re.finditer(r"<dependency>.*?</dependency>", _read(pom), re.S):
            artifact = _ARTIFACT.search(block.group(0))
            version = _VERSION.search(block.group(0))
            if (artifact and version and artifact.group(1) in own
                    and not version.group(2).startswith("${")
                    and version.group(2) != own[artifact.group(1)]):
                found.append((pom.relative_to(root), artifact.group(1),
                              own[artifact.group(1)], version.group(2)))
    return found


_LIBRARY_PATH = re.compile(r'\bpath="([^"]+)\.jar"')


def stale_library_paths(root):
    """Return ``(plugin.xml, jar path)`` for every descriptor that names an older jar of its own module.

    A descriptor is the module's own when its library is ``<artifactId>-<version>.jar`` of the
    nearest pom above it (a development copy of another plug-in names another artifact and is
    left alone, pinned to the version it was written for). If that version is not the module's
    version, the plug-in ZIP ships a jar the descriptor does not name and the plug-in cannot load
    (#1448: umpst, prs.sbn and prowl2rl were missed when their descriptors sat deeper than
    ``modules/<m>/plugins/<m>/``).
    """
    own = {}
    for pom in _files(root, "pom.xml"):
        artifact, version = _project(_read(pom))
        if artifact and version:
            own[artifact] = version
    found = []
    for xml in _files(root, "plugin.xml"):
        artifact = _own_artifact(root, xml)
        if artifact is None or artifact not in own or artifact == CORE:
            continue
        for match in _LIBRARY_PATH.finditer(_read(xml)):
            base = match.group(1)
            if base.startswith(artifact + "-") and base[len(artifact) + 1:] != own[artifact]:
                found.append((xml.relative_to(root), base + ".jar"))
    return found


# The first section header of a RELEASE.txt: the newest section, released or next. A header is a
# line that ends in "VERSION x.y.z", underlined by a line of dashes:
#     UNBBAYES PLUGIN - SBN VERSION 0.2.0
#     ----------------------------
# Anchoring on both keeps "VERSION n" in prose (an intro line, a summary) from counting, and
# skips headers where the number is not the plug-in's ("XMLBIF VERSION 0.7 I/O" names the format).
_NOTES_HEADER = re.compile(r"^[^\r\n]*\bVERSION[ \t]+(\d+(?:\.\d+)*)[ \t]*\r?\n-{3,}", re.MULTILINE)

# Components whose RELEASE.txt cannot agree with versions.txt, and why. The core is left out
# because its RELEASE.txt section is written by the release work (#1027), after versions.txt
# already names the next version (README.txt, "CREATING A RELEASE", step 12).
NOTES_EXEMPT = {
    "unbbayes": "the core's notes are written when its release is cut",
    "unbbayes.modules": "the aggregator has no notes",
    # released as 1.2.0, the base its pom had at the SVN import; its RELEASE.txt stops at 1.1.0
    "unbbayes.simulation.likelihoodweighting.inference": "base 1.2.0 from the pom at the SVN import (#475)",
}


def _next_patch(version):
    """Return ``version`` with its patch raised by one (``0.1.3`` -> ``0.1.4``; ``1.1`` -> ``1.1.1``)."""
    parts = [int(p) for p in version.split(".")]
    parts += [0] * (3 - len(parts))
    parts[2] += 1
    return ".".join(str(p) for p in parts)


def release_notes_mismatches(root, versions):
    """Return ``(artifactId, versions.txt version, RELEASE.txt version, folder)`` for every plug-in
    module whose RELEASE.txt disagrees with the versions file (#1403).

    After a release, versions.txt names each plug-in at its released number with the patch
    raised by one: the placeholder for a fixes-only release (README.txt, "CREATING A RELEASE",
    step 12). Any other next number (a new minor for a feature, a major) must be explained by a
    RELEASE.txt section for it, the newest one in the file. So a module agrees when versions.txt
    names either the version of its newest RELEASE.txt section, or that version with the patch
    raised by one. #1403 is the case this catches: a feature (#561) merged, the version was not
    raised for it, and nothing said so.

    Modules without a RELEASE.txt, or whose RELEASE.txt has no numbered header, are skipped,
    as are the components in ``NOTES_EXEMPT``. ``versions`` is the map of ``read_versions``
    (no suffix).
    """
    found = []
    for pom in _files(root, "pom.xml"):
        artifact, _ = _project(_read(pom))
        notes = pom.parent / "RELEASE.txt"
        if artifact not in versions or artifact in NOTES_EXEMPT or not notes.is_file():
            continue
        header = _NOTES_HEADER.search(_read(notes))
        if not header:
            continue
        newest, wanted = header.group(1), versions[artifact]
        if wanted not in (newest, _next_patch(newest)):
            found.append((artifact, wanted, newest, pom.parent.relative_to(root).as_posix()))
    return found


#: what a pom may add to its versions.txt number: ``-SNAPSHOT`` on main, ``-rc1`` on a release branch
_QUALIFIER = re.compile(r"-[A-Za-z][A-Za-z0-9.]*$")


def pom_version_mismatches(root, versions):
    """Return ``(pom, artifactId, versions.txt version, pom version)`` for every pom whose own
    version is not the one the versions file names, qualifiers such as ``-SNAPSHOT`` aside (#2874).

    ``--check-frozen`` and ``check_version_steps.py`` read released numbers from the poms at a tag. At
    v4.50.0 the PR-OWL 2 RL pom still said 1.0.9-SNAPSHOT while versions.txt said 1.0.10, which is
    what shipped; so the 1.0.10 notes were not frozen and a later fix was added to them.

    A pom with no line in the versions file (a pinned or vendored module) is skipped. ``versions``
    is the map of ``read_versions``; ``@core`` stands for the core's version, as in ``resolve``.
    """
    wanted = resolve(versions)
    found = []
    for pom in _files(root, "pom.xml"):
        artifact, version = _project(_read(pom))
        if artifact in wanted and version and _QUALIFIER.sub("", version) != wanted[artifact]:
            found.append((pom.relative_to(root).as_posix(), artifact, wanted[artifact], version))
    return found


#: the core that a module is built with, where a pom writes the number; the ``release`` profile names another property here
_BUILD_CORE = re.compile(r"<unbbayes\.core\.version>\s*([^<\s$]+)\s*</unbbayes\.core\.version>")


def ships_core(target):
    """True when ``target`` is a release branch or tag of the core, a release candidate's too: ``release/5.0.0``,
    ``refs/tags/v5.0.0-rc1``. ``is_core_release`` leaves out the candidates, which freeze no notes."""
    return re.fullmatch(r"(?:refs/heads/)?release/\d[^/]*|(?:refs/tags/)?v\d[^/]*", target or "") is not None


def core_version_problems(root, target):
    """Return ``(pom, version, core)`` for every pom that is built with the wrong core on the release ``target`` (#4169):
    ``version`` is its ``unbbayes.core.version``, ``core`` the version in the root pom.

    - **A release of the core:** every module names this tree's core. In release/4.54.0 (#4168) three still said
      4.54.0-SNAPSHOT and one 4.53.0. Maven doesn't notice, because the ``release`` profile replaces the property.
    - **Any other release:** a module may also name another core with a final number, as a plug-in made for an older core
      does. This tree's core may be a SNAPSHOT there: the branch is cut from main, and the plug-in's ZIP is built with
      the ``release`` profile. A SNAPSHOT of another core is a leftover.

    The poms are found by the property, so a new module is checked too."""
    core = _project(_read(Path(root) / "pom.xml"))[1]
    found = []
    for pom in _files(root, "pom.xml"):
        for version in _BUILD_CORE.findall(re.sub(r"<!--.*?-->", "", _read(pom), flags=re.S)):
            final = re.fullmatch(r"\d+(?:\.\d+)*", version) is not None
            if version != core and (ships_core(target) or not final):
                found.append((pom.relative_to(root).as_posix(), version, core))
    return found


# ---------------------------------------------------------------- released sections stay frozen (#1556)

#: today's known edits under released headers, one ``path version reason`` per line; each line goes
#: when its entries move to the next section (#1556)
FROZEN_EXCEPTIONS = Path(__file__).resolve().parent / "frozen-notes-exceptions.txt"


def _version_key(version):
    """``"1.2"`` -> ``(1, 2, 0)``, for comparing versions of two or three parts."""
    parts = [int(p) for p in version.split(".")]
    return tuple(parts + [0] * (3 - len(parts)))


def _normalized(text):
    """``text`` with ``\n`` line endings, no trailing blanks on a line and no trailing blank lines."""
    lines = [line.rstrip() for line in text.replace("\r\n", "\n").replace("\r", "\n").split("\n")]
    while lines and not lines[-1]:
        lines.pop()
    return "\n".join(lines)


def notes_sections(text):
    """Return ``[(version, section text)]`` of a RELEASE.txt, newest first: each section runs from its
    header (``_NOTES_HEADER``) to the next one, normalized by ``_normalized``. Text above the
    first header is not a section."""
    headers = list(_NOTES_HEADER.finditer(text))
    return [(h.group(1), _normalized(text[h.start():headers[i + 1].start() if i + 1 < len(headers) else len(text)]))
            for i, h in enumerate(headers)]


def _git(root, *args):
    """Run ``git`` in ``root``; return its output as text (latin-1, byte-exact), or None if it failed."""
    done = subprocess.run(["git", "-C", str(root), *args], capture_output=True)
    return done.stdout.decode("latin-1") if done.returncode == 0 else None


def latest_release_tag(root):
    """The newest final ``v*`` tag (no ``-rc``/``-alpha`` part) in ``root``'s repository, or None."""
    tags = (_git(root, "tag", "-l", "v*") or "").split()
    finals = [t for t in tags if re.fullmatch(r"v\d+(\.\d+)*", t)]
    return max(finals, key=lambda t: _version_key(t[1:]), default=None)


def read_frozen_exceptions(path):
    """Return ``(tag, {(path, version): reason})`` from an exceptions file.

    A ``tag <name>`` line says which release tag the cases were found against (the file's other
    lines are ``path version reason``). A ``#`` starts a comment only at the start of a line, so
    a reason keeps its issue numbers ("(#2060)").
    """
    tag, found = None, {}
    if not Path(path).is_file():
        return tag, found
    for number, line in enumerate(Path(path).read_text(encoding="utf-8").splitlines(), 1):
        line = line.strip()
        if not line or line.startswith("#"):
            continue
        parts = line.split(None, 2)
        if parts[0] == "tag" and len(parts) == 2:
            tag = parts[1]
            continue
        if len(parts) < 3:
            raise ValueError(f"{path}:{number}: expected 'path version reason', got {line!r}")
        found[(parts[0], parts[1])] = parts[2]
    if found and not tag:
        raise ValueError(f"{path}: has cases but no 'tag <name>' line saying which tag they were found against")
    return tag, found


#: a plug-in's release asset, ``<artifactId>-<version>-dist.zip`` (#2289)
_DIST_ASSET = re.compile(r"(.+)-(\d+(?:\.\d+)*)-dist\.zip")


def is_core_tag(tag):
    """True for a final core release tag (``v4.49.0``), which ships every plug-in; False for a
    product tag such as ``plugins-v4.49.0-p1``, which ships only the plug-ins among its assets (#2289)."""
    return re.fullmatch(r"v\d+(\.\d+)*", tag) is not None


def shipped_from_assets(names):
    """``{artifactId: version}`` of the module ZIPs (``-dist.zip``) among a release's asset names (#2289).

    ``unbbayes.prs.mebn-1.20.20-dist.zip`` -> ``{"unbbayes.prs.mebn": "1.20.20"}``. The core's
    ``unbbayes-4.49.0-dist.zip``, which a product tag such as ``learning-v1.15.0`` publishes beside its plug-in,
    counts too: ``{"unbbayes": "4.49.0"}`` (#2356). Other assets (``SHA256SUMS.txt``, a core release's
    ``unbbayes-4.49.0.zip``, ``unbbayes-mcp-1.2.1.zip``) are left out."""
    found = {}
    for name in names:
        match = _DIST_ASSET.fullmatch(name.strip())
        if match:
            found[match.group(1)] = match.group(2)
    return found


def release_assets(root, tag, repo="UnBBayes/unbbayes"):
    """The asset names of ``tag``'s GitHub release in ``repo`` (``gh release view``), or None if they
    can't be read. ``repo`` is explicit: a checkout need not have a GitHub remote.

    A tag whose release GitHub does not show ("release not found") has published nothing yet: the release is a
    draft, which a pull request's read-only token can't see, or it was never made. That is an empty list, with one
    line saying so, and not an error: nothing is frozen at a release nobody can download. Any other failure (no
    ``gh``, bad credentials, a rate limit) is still None, so a check can't pass because GitHub was out of reach."""
    done = subprocess.run(["gh", "release", "view", tag, "-R", repo, "--json", "assets", "--jq", ".assets[].name"],
                          cwd=str(root), capture_output=True, text=True)
    if done.returncode == 0:
        return done.stdout.split()
    if "release not found" in (done.stderr or "").lower():
        print(f"{tag}: no published GitHub release (a draft, or none yet); it counts as not published, "
              f"so nothing is frozen at it")
        return []
    return None


# ---------------------------------------------------------------- every shipped version has a section (#2319)

#: a module ZIP on a release: the core's ``unbbayes-4.49.0.zip`` (or ``-dist.zip``) and a plug-in's
#: ``unbbayes.prs.mebn-1.20.20-dist.zip``. ``unbbayes-mcp-1.2.1.zip`` and ``unbbayes-web-1.0.0-compose.zip`` don't match:
#: the MCP server and the web version keep their own changelogs.
_MODULE_ZIP = re.compile(r"(unbbayes(?:\.[A-Za-z0-9_.]+?)?)-(\d+(?:\.\d+)*)(?:-dist)?\.zip")


#: the baseline of --check-shipped-notes (the Uber TL's ruling on #2319): every version shipped in this release or
#: a later one needs a RELEASE.txt section; older releases aren't checked (their gaps are #2321). --since all widens it.
SHIPPED_SINCE = "v4.49.0"


def _in_scope(tag, since):
    """True when a release ``tag`` counts for --check-shipped-notes by its name: a core ``v*`` tag at or after
    ``since``, or any product tag. ``since`` None: all. Product tags published before the baseline are left out by
    ``published_assets``, which knows the publish dates."""
    if since is None or not re.fullmatch(r"v\d+(\.\d+)*", tag):
        return True
    return _version_key(tag[1:]) >= _version_key(since[1:])


def shipped_module_versions(records, since=SHIPPED_SINCE):
    """``{artifactId: {version: [tags]}}`` from ``(tag, asset name)`` records of published releases whose tag is in
    scope (``_in_scope``, #2319)."""
    found = {}
    for tag, name in records:
        if not _in_scope(tag, since):
            continue
        match = _MODULE_ZIP.fullmatch(name.strip())
        if match:
            found.setdefault(match.group(1), {}).setdefault(match.group(2), []).append(tag)
    return found


def published_assets(root, repo="UnBBayes/unbbayes", since=SHIPPED_SINCE):
    """``[(tag, asset name)]`` of every published final release of ``repo`` (drafts and pre-releases left out) that
    was published no earlier than the ``since`` release (None: all), or None if GitHub can't be read. Release
    candidates are left out: what they ship is checked when the final ships."""
    done = subprocess.run(["gh", "api", "--paginate", f"repos/{repo}/releases", "--jq",
                           '.[] | select(.draft|not) | select(.prerelease|not) | .tag_name as $t '
                           '| .published_at as $p | .assets[] | "\\($t) \\($p) \\(.name)"'],
                          cwd=str(root), capture_output=True, text=True)
    if done.returncode != 0:
        return None
    rows = [line.split(None, 2) for line in done.stdout.splitlines() if len(line.split(None, 2)) == 3]
    return assets_since(rows, since)


def assets_since(rows, since):
    """``[(tag, asset name)]`` of ``(tag, published_at, asset name)`` rows published at or after the ``since`` tag's
    release (ISO times compare as text). None, or a baseline that isn't among the rows, keeps every row."""
    baseline = min((p for t, p, _ in rows if t == since), default=None) if since else None
    return [(t, name) for t, p, name in rows if baseline is None or p >= baseline]


# ---------------------------------------------------------------- a core release may carry an older plug-in (#2856)

def is_core_release(ref):
    """True when ``ref`` is a core release branch (``release/4.51.0``) or a final core tag (``v4.51.0``), with or
    without ``refs/heads/`` or ``refs/tags/``; False for main, a product's branch or tag, and None (#2856).

    A core release carries each plug-in as last published when it was cut. A plug-in may be released again before the
    core is, so there, and only there, ``versions.txt`` may name an older version than the newest released one."""
    name = re.sub(r"^refs/(?:heads|tags)/", "", ref or "")
    release = branch_release(name)
    return is_core_tag(name) or (release is not None and release[0] is None)


def is_release(ref):
    """True when ``ref`` is any release branch (``release/...``) or release tag (``v4.51.0``, ``learning-v1.15.0``,
    ``plugins-v4.49.0-p1``, ``web-v1.0.0-rc1``), with or without ``refs/heads/`` or ``refs/tags/``; False for main, any
    other branch, and None (#3065).

    Another plug-in may be published between a release branch's cut and its tag, whatever product it releases."""
    ref = ref or ""
    if re.match(r"(?:refs/heads/)?release/.", ref):
        return True
    return re.fullmatch(r"(?:refs/tags/)?(?:[a-z]+-)*v\d+(?:\.\d+)*(?:-[A-Za-z0-9.]+)?", ref) is not None


def not_carried(root, versions, path, version):
    """True when the notes at ``path`` lack their whole ``version`` section because the tree carries an older release
    of that module (#2856): every artifact of ``versions`` (versions.txt) with its notes in that file is older than
    ``version``. False when the file is gone, when the section is there, or when a version has two sections in the file
    (a frozen section relabelled as another version is an edit, not a removal)."""
    notes = root / path
    if not notes.is_file():
        return False
    present = [v for v, _ in notes_sections(_read(notes))]
    if version in present or len(present) != len(set(present)):
        return False
    carried = []
    for pom in _files(root, "pom.xml"):
        artifact, _ = _project(_read(pom))
        if re.fullmatch(r"\d+(\.\d+)*", versions.get(artifact) or "") and _notes_for(root, pom.parent) == notes:
            carried.append(versions[artifact])
    return bool(carried) and all(_version_key(v) < _version_key(version) for v in carried)


def lines_left_of(root, ref, path, version):
    """The lines of the ``version`` section of ``path`` at ``ref`` that are still in the file now, though its other
    sections at ``ref`` don't have them (#2856). Any such line means that the section was not removed as a whole: only
    its header was deleted or renamed, or part of it stays. Rulers and list headings, which every section has, and
    blank lines are not counted."""
    sections = notes_sections(_git(root, "show", f"{ref}:{path}") or "")
    others = {line for v, text in sections if v != version for line in text.split("\n")}
    now = set(_normalized(_read(root / path)).split("\n"))
    return [line for v, text in sections if v == version for line in text.split("\n")[1:]
            if line in now and line not in others and not re.fullmatch(r"\s*|-+|[A-Z][A-Z ()/]*|Number\tRequest.*", line)]


#: a module whose notes are another's, because its jar is in that one's ZIP and it has that one's number (#2967)
_NOTES_OF = {"modules/unbbayes.prs.mebn.editor": "modules/unbbayes.prs.mebn"}


def _notes_for(root, folder):
    """The RELEASE.txt of the module in ``folder``: its own, or the nearest one above it inside the module
    (``modules/unbbayes.prs.sbn/RELEASE.txt`` for ``modules/unbbayes.prs.sbn/plugin``), never the core's; or None.
    A module of ``_NOTES_OF`` has the other module's."""
    folder = Path(folder)
    for module, other in _NOTES_OF.items():
        if folder == Path(root) / module:
            folder = Path(root) / other
    while True:
        if (folder / "RELEASE.txt").is_file():
            return folder / "RELEASE.txt"
        if folder == root or folder.parent == root or folder.parent.name == "modules":
            return None
        folder = folder.parent


def missing_notes_sections(root, versions, shipped, release=False, skipped=None, scope=None):
    """``(folder, artifactId, version, why)`` for each module version with no RELEASE.txt section (#2319).

    Every version that shipped in a ZIP gets a section, even one that only says it was released with a core
    release (the Uber TL's ruling, 2026-12-17, #2318): ``why`` is ``"current"`` for the version ``versions``
    (versions.txt) names, or ``"shipped in <tags>"`` for one from ``shipped`` (``shipped_module_versions``).
    A module's notes are its folder's RELEASE.txt or the nearest one above it in the module (``_notes_for``); a
    module with a version to check and no notes reports ``"no RELEASE.txt"``. The aggregator
    ``unbbayes.modules`` has no notes and ships no ZIP; it is left out. Shipped artifacts with no pom in the tree
    any more (a removed module) are left out too.

    ``release`` (``is_release``, #2856, #3065): a shipped version newer than the one ``versions`` names is not asked
    for, because this release carries the older one. Each one let through is appended to ``skipped`` (a list), if given,
    as a line to print.

    ``scope``: a predicate on the artifactId; only the modules it keeps are asked for. A product's release branch asks for
    that product's own (#3279): ``release/mebn-1.23.2`` was red for Learning 0.2.0, published after its cut."""
    found = []
    for pom in _files(root, "pom.xml"):
        artifact, _ = _project(_read(pom))
        if artifact is None or artifact == "unbbayes.modules" or (scope is not None and not scope(artifact)):
            continue
        wanted = {}
        if artifact in versions:
            wanted[versions[artifact]] = ["current"]
        for version, tags in shipped.get(artifact, {}).items():
            if release and artifact in versions and _version_key(version) > _version_key(versions[artifact]):
                if skipped is not None:
                    skipped.append(f"note: {artifact} {version} (shipped in {', '.join(sorted(set(tags)))}) needs no section: "
                                   f"this release carries {versions[artifact]} (#2856, #3065)")
                continue
            wanted.setdefault(version, []).append("shipped in " + ", ".join(sorted(set(tags))))
        wanted = {v: "; ".join(w) for v, w in wanted.items()}
        if not wanted:
            continue
        notes = _notes_for(root, pom.parent)
        folder = (notes.parent if notes else pom.parent).relative_to(root).as_posix() or "."
        if notes is None:
            found.append((folder, artifact, ", ".join(sorted(wanted, key=_version_key)), "no RELEASE.txt"))
            continue
        headers = {m.group(1) for m in _NOTES_HEADER.finditer(_read(notes))}
        for version, why in sorted(wanted.items(), key=lambda kv: _version_key(kv[0])):
            if version not in headers:
                found.append((folder, artifact, version, why))
    return found


def _sections_now(root, path, ref=None):
    """``notes_sections`` of the notes at ``path``, in the working tree or at the git ``ref``; ``[]`` when they aren't there."""
    if ref:
        return notes_sections(_git(root, "show", f"{ref}:{path}") or "")
    return notes_sections(_read(root / path)) if (root / path).is_file() else []


def frozen_notes_changes(root, tag, shipped=None, release_of=None, now_ref=None):
    """Return ``(path, version, problem)`` for each released RELEASE.txt section that changed since
    ``tag`` (#1556). ``problem`` is ``"changed"`` or ``"removed"``.

    ``--check-notes`` reads only the newest header, so an entry added under an already released
    header (core bugs 86-90 under 4.48.85, NoisyMax bug 5 under 0.1.4) passed unnoticed. Here every
    section that the tag's RELEASE.txt has, for a version the tag released, must be in the file
    now with the same text (up to line endings and trailing blanks). The released version is the
    number in the ``pom.xml`` next to the notes at the tag, without its suffix: a release builds
    the plug-ins with ``--suffix ''``, so v4.49.0 shipped incrementalJT 1.0.5 from a
    ``1.0.5-SNAPSHOT`` pom. Sections up to that number are frozen. Notes with no ``pom.xml``
    beside them have every section frozen. Sections newer than the tag are free.

    ``shipped`` (``{artifactId: version}``, from ``shipped_from_assets``) is for a tag that released
    only some modules, such as ``plugins-v4.49.0-p1`` (#2289): then only the notes of a module
    whose ``-dist.zip`` the tag published are checked, up to the version it published, and every other
    RELEASE.txt (the modules it didn't ship, notes with no pom) is left alone. That includes the core's
    notes when the tag publishes the core's ``-dist.zip``: ``learning-v1.15.0`` publishes
    ``unbbayes-4.49.0-dist.zip``, so the core's sections up to 4.49.0 are frozen at it (#2356). None
    (a core ``v*`` tag) means every plug-in at the tag was released.

    ``release_of`` is ``(product, version)`` for a cut ``release/*`` branch that is not tagged yet (#2444;
    ``branch_release``): only the section of that release is frozen, in the notes of the module it ships: the core's
    (``unbbayes``) for ``release/4.50.0``, the module whose artifact name has the product as a word
    (``unbbayes.learning`` for ``release/learning-1.16.0``) otherwise. Other sections on the branch, such as a
    plug-in's next section being written on main, stay free: plug-ins carried by a core release ship first in
    their own releases, whose tags freeze them. A plug-ins release (``("plugins", "4.50.0-p3")``) ships many
    modules, and its name has none of their versions (#3079): there, each module whose pom has a final version on the branch
    has the section of that version frozen. A ``-SNAPSHOT`` pom there freezes nothing yet.

    ``now_ref`` compares the notes at that git ref instead of the working tree's (#3112).
    """
    found = []
    listing = _git(root, "ls-tree", "-r", "--name-only", tag)
    if listing is None:
        raise ValueError(f"no tag {tag} in {root}; fetch it first (git fetch origin tag {tag})")
    for path in listing.splitlines():
        parts = path.split("/")
        if parts[-1] != "RELEASE.txt" or SKIP_DIRS.intersection(parts):
            continue
        folder = "/".join(parts[:-1])
        pom = _git(root, "show", f"{tag}:{folder + '/' if folder else ''}pom.xml")
        artifact, released = _project(pom) if pom else (None, None)
        if shipped is not None:
            if artifact not in shipped:
                continue  # the tag didn't publish this plug-in: nothing of it was released here
            released = shipped[artifact]
        sections = notes_sections(_git(root, "show", f"{tag}:{path}") or "")
        if release_of:
            product, wanted = release_of
            if product == "plugins":
                ships, wanted = artifact != "unbbayes", released  # a SNAPSHOT version matches no section header
            else:
                ships = artifact == "unbbayes" if product is None else product in re.split(r"[._-]", artifact or "")
            sections = [(v, t) for v, t in sections if ships and v == wanted]
        elif released:
            number = re.match(r"\d+(?:\.\d+)*", released)
            if not number:
                continue
            sections = [(v, t) for v, t in sections if _version_key(v) <= _version_key(number.group(0))]
        now = dict(_sections_now(root, path, now_ref))
        for version, text in sections:
            if version not in now:
                found.append((path, version, "removed"))
            elif now[version] != text:
                found.append((path, version, "changed"))
    return found


def merge_base_on_github(root, name, repo):
    """The merge base of ``main`` and the branch or tag ``name``, asked of GitHub, or None. A shallow checkout has no
    history to find it in."""
    done = subprocess.run(["gh", "api", f"repos/{repo}/compare/main...{name}?per_page=1", "--jq", ".merge_base_commit.sha"],
                          cwd=str(root), capture_output=True, text=True)
    sha = done.stdout.strip()
    return sha if done.returncode == 0 and re.fullmatch(r"[0-9a-f]{40}", sha) else None


def find_cut(root, target, repo="UnBBayes/unbbayes"):
    """The commit where the release branch or tag ``target`` left main (their merge base), or None if it can't be
    found (#3170). The commit is in the repository when this returns it.

    A full clone finds it itself. A shallow one, as in CI, asks GitHub and fetches only that commit."""
    name = re.sub(r"^refs/(?:heads|tags)/", "", target)
    if (_git(root, "rev-parse", "--is-shallow-repository") or "").strip() == "true":
        cut = merge_base_on_github(root, name, repo)
        if cut and _git(root, "cat-file", "-e", f"{cut}^{{commit}}") is None:
            _git(root, "fetch", "--quiet", "--no-tags", "--depth=1", "origin", cut)
    else:
        # a branch as GitHub has it; a tag has no remote-tracking ref
        remote = f"refs/remotes/origin/{name}"
        ref = remote if _git(root, "rev-parse", "--verify", "--quiet", remote) else f"refs/tags/{name}"
        cut = (_git(root, "merge-base", "refs/remotes/origin/main", ref) or "").strip()
    # without the commit, every section would look missing at the cut
    return cut if cut and _git(root, "cat-file", "-e", f"{cut}^{{commit}}") is not None else None


def check_frozen(root, tag, exceptions, err=sys.stderr, exceptions_tag=None, shipped=None, target=None,
                 repo="UnBBayes/unbbayes", out=sys.stdout):
    """Report released sections changed since ``tag`` that ``exceptions`` does not cover, and
    exceptions that no longer match a change (their line should go); return the exit code.

    ``exceptions`` hold only for the tag they were found against (``exceptions_tag``). Against a
    newer tag they are ignored with a warning, not failed as stale: the sections they excuse are
    what that tag released, so nothing differs any more, and main must not turn red on the day
    the next release is tagged. Their lines can then be deleted. ``shipped`` is passed on to
    ``frozen_notes_changes`` (#2289).

    ``target`` is the branch or tag being checked, or the branch a pull request goes into. On a release branch or tag
    (``is_release``), a section that differs from ``tag`` passes if it is exactly the copy the branch got at its cut
    (``find_cut``), or is missing in both: the branch changed nothing, and ``tag`` came after the cut (the Uber TL's
    ruling on #3170; ``plugins-v4.50.0-p3``, cut before v4.51.0 and tagged after it, failed). Each one is a line in
    ``out``. If the cut can't be found, nothing is let through. Anywhere else, ``target`` changes nothing.
    """
    if exceptions and exceptions_tag != tag:
        print(f"warning: {FROZEN_EXCEPTIONS.name} lists cases found against {exceptions_tag}, not {tag}; "
              f"they are ignored, and their lines can be deleted", file=err)
        exceptions = {}
    status = 0
    changes = frozen_notes_changes(root, tag, shipped)
    seen = set()
    cut = None
    if is_release(target) and any((path, version) not in exceptions for path, version, _ in changes):
        cut = find_cut(root, target, repo)
        if cut is None:
            print(f"warning: can't find where {target} was cut from main, so every section must be as in {tag} (#3170)",
                  file=err)
    for path, version, problem in changes:
        if (path, version) in exceptions:
            seen.add((path, version))
            continue
        if cut and dict(_sections_now(root, path)).get(version) == dict(_sections_now(root, path, cut)).get(version):
            print(f"note: {path}: the {version} section isn't the one released in {tag}, but it is as {target} got it "
                  f"at its cut from main ({cut[:9]}), so it passes (#3170)", file=out)
            continue
        status = 1
        print(f"error: {path}: the {version} section, released in {tag}, was {problem}; put new entries "
              f"under the next version's section instead (#1556)", file=err)
    for path, version in sorted(set(exceptions) - seen):
        status = 1
        print(f"error: {FROZEN_EXCEPTIONS.name}: {path} {version} no longer differs from {tag}; "
              f"remove its line", file=err)
    return status

# ---------------------------------------------------------------- a PR must not edit a frozen section (#2444)

#: a final tag of any product: ``v4.49.0``, ``plugins-v4.49.0-p2``, ``learning-v1.15.0``, ``docs-v4.49.0.1``; no rc/alpha
_FINAL_TAG = re.compile(r"(?:[a-z][a-z0-9-]*-)?v\d+\.\d+\.\d+(?:-p\d+|\.\d+)?")


def sections_touched(root, base):
    """``{(path, version)}`` of the RELEASE.txt sections whose text differs between ``base`` (a git ref) and the
    working tree: the sections a pull request changes (``base`` is ``HEAD^1`` on the merge commit CI checks out)."""
    touched = set()
    for path in (_git(root, "diff", "--name-only", base) or "").splitlines():
        if path.split("/")[-1] != "RELEASE.txt" or SKIP_DIRS.intersection(path.split("/")):
            continue
        before = dict(notes_sections(_git(root, "show", f"{base}:{path}") or ""))
        now_file = root / path
        after = dict(notes_sections(_read(now_file))) if now_file.is_file() else {}
        touched |= {(path, v) for v in set(before) | set(after) if before.get(v) != after.get(v)}
    return touched


#: a cut release branch: ``release/4.50.0`` (the core) or ``release/web-1.1.0`` (a product and its version)
_RELEASE_BRANCH = re.compile(r"release/(?:([a-z][a-z0-9-]*?)-)?v?(\d+\.\d+\.\d+)")
#: a cut plug-ins release, which ships many modules: ``release/plugins-4.50.0-p3`` (tag ``plugins-v4.50.0-p3``)
_BUNDLE_BRANCH = re.compile(r"release/(plugins)-v?(\d+\.\d+\.\d+-p\d+)")


def branch_release(branch):
    """``(product, version)`` of what a ``release/*`` branch ships: ``release/4.50.0`` -> ``(None, "4.50.0")`` (the
    core), ``release/web-1.1.0`` -> ``("web", "1.1.0")``, ``release/plugins-4.50.0-p3`` -> ``("plugins", "4.50.0-p3")``
    (the ``p3`` plug-ins release for core 4.50.0; the module versions are in its poms); None for a name that doesn't
    say (#2444)."""
    match = _RELEASE_BRANCH.fullmatch(branch) or _BUNDLE_BRANCH.fullmatch(branch)
    return (match.group(1), match.group(2)) if match else None


def cut_branches(root, skip_branch=None):
    """``[(ref, (product, version))]``: every cut ``release/*`` branch, on origin or local, tagged or not, whose name
    says what it ships (``branch_release``), except ``skip_branch``. ``--check-frozen-pr`` (#2444) and
    ``check_version_steps.py`` (#2849) both read this list, so they agree on what is cut."""
    lines = (_git(root, "for-each-ref", "--format=%(refname)", "refs/remotes/origin/release", "refs/heads/release") or "").splitlines()
    branches = {re.sub(r"^refs/(?:remotes/origin|heads)/", "", line) for line in lines}
    out = []
    for branch in sorted(branches - {skip_branch}):
        release = branch_release(branch)
        if release:  # a branch whose name doesn't say what it ships, such as release/4.50.0-commit, doesn't count
            out.append((next(r for r in (f"refs/remotes/origin/{branch}", f"refs/heads/{branch}") if r in lines), release))
    return out


def frozen_refs(root, since, repo="UnBBayes/unbbayes", skip_branch=None, assets=None):
    """``([(ref, kind, shipped)], [error])``: what a section can be frozen at (#2444). ``kind`` is ``"tag"`` or
    ``"branch"``. Tags: every final tag of any product (``_FINAL_TAG``) made at or after the ``since`` tag; a core ``v*``
    tag ships every plug-in (``shipped`` None), a product tag only the modules whose ``-dist.zip`` its release
    published (``assets``, default ``release_assets``; a tag with none, such as ``web-v*``, freezes nothing). Branches:
    ``cut_branches``, except ``skip_branch`` (the branch the PR targets: its own pull requests write that release's
    notes)."""
    assets = assets or release_assets
    refs, errors = [], []
    dates = {}
    for line in (_git(root, "for-each-ref", "--format=%(refname:short) %(creatordate:unix)", "refs/tags") or "").splitlines():
        name, _, stamp = line.rpartition(" ")
        dates[name] = int(stamp)
    floor = dates.get(since)
    for tag in sorted(dates):
        if not _FINAL_TAG.fullmatch(tag) or (floor is not None and dates[tag] < floor):
            continue
        if is_core_tag(tag):
            refs.append((tag, "tag", None))
            continue
        names = assets(root, tag, repo)
        if names is None:
            errors.append(f"can't read the assets of {tag}'s GitHub release (gh release view)")
            continue
        shipped = shipped_from_assets(names)
        if shipped:
            refs.append((tag, "tag", shipped))
    refs += [(ref, "branch", release) for ref, release in cut_branches(root, skip_branch)]
    return refs, errors


def frozen_pr_problems(root, base, refs, exceptions=None, skipped=None, carried=None):
    """Lines to print: each section the working tree changes against ``base`` that is frozen at one of ``refs``
    (``frozen_refs``), by ``frozen_notes_changes``; empty when the pull request only adds sections or edits free ones.

    ``exceptions`` is ``(tag, {(path, version): reason})`` from ``read_frozen_exceptions`` (#2321, the Uber TL's ruling):
    a section frozen at that tag is let through only when its exact ``path`` and ``version`` are listed; another
    version of a listed file, or the same pair frozen at any other ref, still fails. Each case let through is
    appended to ``skipped`` (a list), if given, as a line to print.

    ``carried`` is versions.txt (``read_versions``) when the pull request targets a core release branch, else None
    (#2856): there a frozen section may be missing as a whole when that file names an older version of the module
    (``not_carried``) and nothing of the section is left in it (``lines_left_of``). An edit inside a frozen section
    still fails. These are reported in ``skipped`` too.

    A section that the change makes exactly the cut branch's, all of it, is no problem: ``frozen_notes_changes`` reports
    only differences. So main can take the final section before the tag (#3112). Once the tag exists it counts as well."""
    touched = sections_touched(root, base)
    exceptions_tag, listed = exceptions or (None, {})
    problems = []
    for ref, kind, shipped in refs:
        for path, version, problem in frozen_notes_changes(root, ref, None if kind == "branch" else shipped, release_of=shipped if kind == "branch" else None):
            if (path, version) in touched and kind == "tag" and ref == exceptions_tag and (path, version) in listed:
                if skipped is not None:
                    skipped.append(f"note: {path}: the {version} section differs from {ref}, a case listed in "
                                   f"{FROZEN_EXCEPTIONS.name}: {listed[(path, version)]}")
                continue
            if (path, version) in touched:
                if carried is not None and problem == "removed" and not_carried(root, carried, path, version) \
                        and not lines_left_of(root, ref, path, version):
                    if skipped is not None:
                        skipped.append(f"note: {path}: no {version} section (frozen at {ref}): this core release carries "
                                       f"an older version of the module (#2856)")
                    continue
                where = f"released in {ref}" if kind == "tag" else f"already on the cut release branch {re.sub(r'^refs/(?:remotes/origin|heads)/', '', ref)}"
                problems.append(f"error: {path}: this change edits the {version} section, {where}; raise the module's "
                                f"version in versions.txt and put the entries under the new version's section (#2444)")
    return problems


def unread_release_branches(root):
    """Lines to print when the cut ``release/*`` branches can't be trusted to be all here (#3112): origin can't be
    asked, or it has one that wasn't fetched. A missing branch would freeze nothing, and the check would pass without a
    word. Empty when ``root`` has no origin (a test repository, a plain copy)."""
    if _git(root, "remote", "get-url", "origin") is None:
        return []
    listing = _git(root, "ls-remote", "--heads", "origin", "refs/heads/release/*")
    if listing is None:
        return ["can't ask origin for its release branches (git ls-remote)"]
    here = set((_git(root, "for-each-ref", "--format=%(refname)", "refs/remotes/origin/release") or "").split())
    branches = [line.split("refs/heads/", 1)[1] for line in listing.splitlines() if "refs/heads/" in line]
    return [f"{branch} is on origin but wasn't fetched (git fetch origin '+refs/heads/release/*:refs/remotes/origin/release/*')"
            for branch in branches if branch_release(branch) and f"refs/remotes/origin/{branch}" not in here]


def compare_notes(root, branch, main="main", out=sys.stdout):
    """Compare the notes that a tag on the release ``branch`` would freeze with those on ``main`` and print each
    difference; return the exit code (#3112). The captain runs it before the technical go: once the tag exists,
    ``--check-frozen`` fails on every change into main until the two are equal, as v4.51.0 did.

    Both sides are fetched from origin, so the working tree doesn't matter. A core branch is compared as its ``v*``
    tag will be: the sections of the core and of every plug-in, up to the versions in the branch's poms, and the core's
    section of the version in the branch's name, which the pom has only after the release commit. Another product's
    branch freezes only what it ships (``branch_release``). ``changes.xml`` isn't compared: no check freezes it."""
    release = branch_release(branch)
    if release is None:
        print(f"error: {branch} is not a release branch whose name says what it ships, such as release/4.51.1", file=sys.stderr)
        return 1
    refs = {}
    for name in (branch, main):
        refs[name] = f"refs/remotes/origin/{name}"
        if _git(root, "fetch", "--quiet", "--no-tags", "origin", f"+refs/heads/{name}:{refs[name]}") is None:
            print(f"error: can't fetch {name} from origin; nothing was compared", file=sys.stderr)
            return 1
        print(f"{name}: {(_git(root, 'rev-parse', refs[name]) or '').strip()}", file=out)
    core = release[0] is None
    if core and release[1] not in dict(_sections_now(root, "RELEASE.txt", refs[branch])):
        print(f"error: {branch} has no {release[1]} section in RELEASE.txt yet; there is nothing to compare", file=sys.stderr)
        return 1
    changes = frozen_notes_changes(root, refs[branch], release_of=release, now_ref=refs[main])
    if core:
        changes += [c for c in frozen_notes_changes(root, refs[branch], now_ref=refs[main]) if c not in changes]
    for path, version, problem in changes:
        there = dict(_sections_now(root, path, refs[branch]))[version].split("\n")
        here = dict(_sections_now(root, path, refs[main])).get(version, "").split("\n") if problem == "changed" else []
        print(f"\n{path}: the {version} section " + ("differs" if problem == "changed" else f"is missing on {main}"), file=out)
        for line in list(difflib.unified_diff(here, there, main, branch, lineterm="", n=0)):
            print(line, file=out)
    if changes:
        print(f"\n{len(changes)} section(s) differ. Before the tag, make them equal: --check-frozen-pr lets a "
              f"pull request into main change such a section to exactly the one on {branch} (#3112)", file=out)
        return 1
    print(f"equal: {main} has every section that a tag on {branch} would freeze", file=out)
    return 0


def apply(root, versions, check=False, out=sys.stdout):
    """Update every file under ``root``; return the list of files changed (or to change)."""
    changed = []
    old_versions = {}

    for pom in _files(root, "pom.xml"):
        text = _read(pom)
        new, found = update_pom(text, versions)
        for artifact, olds in found.items():
            old_versions.setdefault(artifact, set()).update(olds)
        if new != text:
            changed.append(pom)
            if not check:
                _write(pom, new)

    core_version = versions.get(CORE)
    for xml in _files(root, "plugin.xml"):
        text = _read(xml)
        # only the core's own manifest: the copies in modules/*/plugins/unbbayes.core
        # are development stand-ins, each pinned to the core version it was written for
        new = update_plugin_xml(text, versions, old_versions, core_version,
                                is_core=xml == root / "plugins/unbbayes.core/plugin.xml",
                                own_artifact=_own_artifact(root, xml))
        if new != text:
            changed.append(xml)
            if not check:
                _write(xml, new)

    props = root / "src/main/resources/application.properties"
    if core_version and props.exists():
        text = _read(props)
        new = update_properties(text, core_version)
        if new != text:
            changed.append(props)
            if not check:
                _write(props, new)

    for artifact in sorted(versions):
        if artifact not in old_versions:
            print(f"warning: no pom declares or uses {artifact}", file=out)
    for path in changed:
        print(("would change " if check else "changed ") + str(path.relative_to(root)), file=out)
    if not check:
        for pom, artifact, wanted, declared in mismatches(root):
            print(f"warning: {pom} uses {artifact} {declared}, but the module is {wanted};"
                  " add it to the versions file", file=out)
    return changed


def resolve(versions, suffix="", core_suffix=None):
    """Return the versions to write: ``suffix`` appended, ``@core`` replaced by the core's.

    ``core_suffix`` (when not None) is appended to the core instead of ``suffix``, and
    so to every artifact whose version is ``@core`` (the modules aggregator).
    """
    core = versions.get(CORE)
    core_full = None if core is None else core + (suffix if core_suffix is None else core_suffix)
    out = {}
    for artifact, version in versions.items():
        if version == "@core":
            if core_full is None:
                raise ValueError(f"{artifact} is @core but the file has no '{CORE}' line")
            out[artifact] = core_full
        elif artifact == CORE:
            out[artifact] = core_full
        else:
            out[artifact] = version + suffix
    return out


def missing_whats_new(root, core):
    """The *What's new* pages that a final release of ``core`` lacks (#5135).

    A final version ending in ``.0``, from 5.0.0 on, has a page in English and one in Portuguese, which the
    program's Start page opens. A release candidate, a snapshot or a repair such as 5.0.1 has none. This is
    checked where the version is written, because a release build reuses an earlier run and skips the tests.
    """
    final = re.fullmatch(r"(\d+)\.\d+\.0", core or "")
    if not final or int(final.group(1)) < 5:
        return []
    pages = [f"docs/project/whats-new/{core}.md", f"docs/pt/novidades/{core}.md"]
    return [page for page in pages if not (root / page).is_file()]


def main(argv=None):
    parser = argparse.ArgumentParser(description=__doc__.split("\n\n")[0])
    parser.add_argument("versions", help="file of 'artifactId version' lines")
    parser.add_argument("--root", default=Path(__file__).resolve().parents[2], type=Path,
                        help="repository root (default: this script's repository)")
    parser.add_argument("--suffix", default="", help="appended to every version, e.g. -SNAPSHOT")
    parser.add_argument("--core-suffix", default=None,
                        help="appended to the core's version instead of --suffix, e.g. -rc1")
    parser.add_argument("--check", action="store_true", help="list the files, change nothing")
    parser.add_argument("--check-notes", action="store_true",
                        help="only check that each plug-in's RELEASE.txt agrees with the versions file (#1403)")
    parser.add_argument("--check-poms", action="store_true",
                        help="only check that each pom's own version is its versions-file number, "
                             "-SNAPSHOT or -rc<n> aside (#2874)")
    parser.add_argument("--check-core-version", action="store_true",
                        help="only check that the modules are built with the right core on the release --target (#4169)")
    parser.add_argument("--check-frozen", action="store_true",
                        help="only check that RELEASE.txt sections released at --tag are unchanged (#1556)")
    parser.add_argument("--tag", default=None,
                        help="with --check-frozen: the release tag to compare with (default: the newest final v* tag)")
    parser.add_argument("--shipped", default=None, type=Path,
                        help="with --check-frozen and a non-core tag (plugins-v*): a file of the tag's release "
                             "asset names, one per line, instead of reading them with gh (#2289)")
    parser.add_argument("--check-frozen-pr", action="store_true",
                        help="fail if the change since --base edits a RELEASE.txt section frozen at any release tag "
                             "since --since or on any cut release/* branch (#2444); reads release assets with gh")
    parser.add_argument("--compare-notes", metavar="BRANCH", default=None,
                        help="compare the RELEASE.txt sections that a tag on this release/* branch would freeze with those on "
                             "main, both fetched from origin, and name each difference (#3112)")
    parser.add_argument("--main", default="main",
                        help="with --compare-notes: another branch to compare instead of main, such as a pull request's")
    parser.add_argument("--base", default="HEAD^1", help="with --check-frozen-pr: the ref the change starts from")
    parser.add_argument("--target", default=None,
                        help="with --check-frozen-pr: the release/* branch the PR targets (skipped: its own PRs write its "
                             "notes); on a core release (release/x.y.z) a section newer than the version versions.txt carries may "
                             "be missing (#2856). With --check-shipped-notes: the branch or tag checked; on any release branch "
                             "or tag, newer published versions than the one versions.txt carries aren't asked for (#3065), and on a "
                             "product's only its own modules are (#3279). "
                             "With --check-frozen: the branch or tag checked; on a release branch or tag, a section may be "
                             "the copy it got at its cut from main (#3170)")
    parser.add_argument("--check-shipped-notes", action="store_true",
                        help="only check that every versions.txt version and every version a published release "
                             "shipped in a ZIP has a RELEASE.txt section (#2319); reads the releases with gh")
    parser.add_argument("--shipped-all", default=None, type=Path,
                        help="with --check-shipped-notes: a file of 'tag asset-name' lines instead of reading GitHub")
    parser.add_argument("--since", default=SHIPPED_SINCE,
                        help="with --check-shipped-notes: the oldest core v* tag to count (default %(default)s); "
                             "'all' counts every release")
    parser.add_argument("--repo", default="UnBBayes/unbbayes",
                        help="with --check-frozen: the GitHub repository whose release or merge base to read")
    parser.add_argument("--exceptions", default=FROZEN_EXCEPTIONS, type=Path,
                        help="with --check-frozen and --check-frozen-pr: known cases, one 'path version reason' per line "
                             "(--check-frozen-pr lets through only those exact pairs, at the file's tag: #2321)")
    args = parser.parse_args(argv)

    root = args.root.resolve()
    if args.compare_notes:
        return compare_notes(root, args.compare_notes, args.main)
    if args.check_shipped_notes:
        if args.shipped_all:
            records = [tuple(line.split(None, 1)) for line in args.shipped_all.read_text(encoding="utf-8").splitlines()
                       if len(line.split(None, 1)) == 2]
        else:
            records = published_assets(root, args.repo, None if args.since == "all" else args.since)
            if records is None:
                print("error: can't read the published releases (gh api); pass --shipped-all", file=sys.stderr)
                return 1
        since = None if args.since == "all" else args.since
        skipped = []
        scope = None
        if is_release(args.target):  # a product's branch or tag is asked for its own modules, as its version steps are (#3279)
            import check_version_steps as steps  # imports this module
            scope = steps.branch_scope([steps.tag_branch(args.target)])
        missing = missing_notes_sections(root, read_versions(args.versions), shipped_module_versions(records, since),
                                         is_release(args.target), skipped, scope)
        pending = []
        if is_release(args.target):  # what this release ships must be assembled (#2797)
            import fragments  # imports this module
            pending, carried = fragments.pending_for(root, args.target)
            skipped += [f"note: {line}" for line in carried]
        for line in skipped:
            print(line)
        for line in pending:
            print(f"error: {line}", file=sys.stderr)
        for folder, artifact, version, why in missing:
            print(f"error: {folder}/RELEASE.txt: no section for {artifact} {version} ({why}); every version that "
                  f"ships gets one, even 'released with UnBBayes <core>, no changes' (#2319, #2318)", file=sys.stderr)
        return 1 if missing or pending else 0
    if args.check_frozen_pr:
        refs, errors = frozen_refs(root, args.since if args.since != "all" else None, args.repo, args.target)
        errors += unread_release_branches(root)
        skipped = []
        problems = frozen_pr_problems(root, args.base, refs, read_frozen_exceptions(args.exceptions), skipped,
                                      read_versions(args.versions) if is_core_release(args.target) else None)
        for line in skipped:
            print(line)
        for line in errors:
            print(f"error: {line}; the check can't tell what is frozen", file=sys.stderr)
        for line in problems:
            print(line, file=sys.stderr)
        return 1 if errors or problems else 0
    if args.check_frozen:
        tag = args.tag or latest_release_tag(root)
        if not tag:
            print("error: no final v* tag to compare with; fetch one or pass --tag", file=sys.stderr)
            return 1
        shipped = None
        if not is_core_tag(tag):
            # a product tag published only some plug-ins: only their sections are frozen (#2289)
            names = (args.shipped.read_text(encoding="utf-8").split() if args.shipped
                     else release_assets(root, tag, args.repo))
            if names is None:
                print(f"error: can't read the assets of {tag}'s GitHub release (gh release view); "
                      f"pass --shipped with its asset names", file=sys.stderr)
                return 1
            shipped = shipped_from_assets(names)
            if not shipped:
                # mcp-v*, web-v*: no module ZIP, so nothing is frozen at this tag; say so rather than pass silently
                print(f"{tag} published no module ZIPs (-dist.zip); nothing is frozen at it (#2356)")
        exceptions_tag, exceptions = read_frozen_exceptions(args.exceptions)
        if shipped is not None and exceptions_tag != tag:
            # the file's cases belong to a core tag, which a product tag doesn't make stale: skip them quietly
            exceptions, exceptions_tag = {}, tag
        return check_frozen(root, tag, exceptions, exceptions_tag=exceptions_tag, shipped=shipped,
                            target=args.target, repo=args.repo)
    if args.check_poms:
        drifted = pom_version_mismatches(root, read_versions(args.versions))
        for pom, artifact, wanted, declared in drifted:
            print(f"error: {pom}: {artifact} is {declared}, but {args.versions} names {wanted}; "
                  f"correct the wrong one (on main, write the poms from {args.versions} with "
                  f"'python3 tools/release/set_versions.py {args.versions} --suffix=-SNAPSHOT') (#2874)",
                  file=sys.stderr)
        return 1 if drifted else 0
    if args.check_core_version:
        if not args.target:
            parser.error("--check-core-version needs --target")
        wrong = core_version_problems(root, args.target)
        for pom, version, core in wrong:
            allowed = core if ships_core(args.target) else f"{core} or a released core"
            print(f"error: {pom}: unbbayes.core.version is {version}, but on {args.target} it must be {allowed} (#4169)",
                  file=sys.stderr)
        return 1 if wrong else 0
    if args.check_notes:
        # report every disagreement, then fail if there was any
        mismatches_found = release_notes_mismatches(root, read_versions(args.versions))
        for artifact, wanted, newest, folder in mismatches_found:
            print(f"error: {folder}/RELEASE.txt: newest section is {newest}, but {args.versions} names "
                  f"{artifact} {wanted}; add a {wanted} section, or set {newest} or {_next_patch(newest)}",
                  file=sys.stderr)
        return 1 if mismatches_found else 0

    versions = resolve(read_versions(args.versions), args.suffix, args.core_suffix)
    missing = missing_whats_new(root, versions.get(CORE))
    for page in missing:
        print(f"error: {page} is missing; a final {versions[CORE]} can't go out without it (#5135)", file=sys.stderr)
    if missing:
        return 1
    apply(root, versions, check=args.check)
    if not args.check:
        stale = stale_library_paths(root)
        for xml, jar in stale:
            print(f"error: {xml} names {jar}, but its module is built as another version", file=sys.stderr)
        if stale:
            return 1
    return 0


if __name__ == "__main__":
    sys.exit(main())
