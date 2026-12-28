#!/usr/bin/env python3
"""Release-note fragments (#2797): one small file per change, put together when a component is released.

A pull request adds ``release-notes/<component>/<issue>.<type>[.<word>].md`` (the format is in ``release-notes/README.md``)
instead of editing ``RELEASE.txt``, ``src/changes/changes.xml`` and ``tools/release/versions.txt``. This script::

    fragments.py check [--base HEAD^1]           # every fragment can be assembled; the new ones name a real issue (gh)
    fragments.py next [COMPONENT ...]            # the version the pending fragments lead to
    fragments.py assemble COMPONENT ... | --all [--branch release/4.51.1] [--dry-run] [--allow-major]
    fragments.py sync --from release/4.51.1 COMPONENT ... [--dry-run]

``assemble`` runs in the release prep pull request on main, before the branch is cut, or on a release branch (``--branch``)
for fixes picked there. It writes the component's ``RELEASE.txt`` section, its ``changes.xml`` entries, its ``versions.txt``
line and, if the version changed, the poms and descriptors (``set_versions.apply``). It moves the fragments, name and text,
to ``release-notes/assembled/<component>-<version>.txt``.

``sync`` runs on main, before the tag, for what was assembled on a release branch: main gets the branch's section and
entries, and loses exactly the recorded fragments. Nothing is ever matched by issue number: an issue can ship in parts.

Everything is worked out before the first file is written, so a run that stops changes nothing. A second run finds
nothing to do. Only the standard library, git, and gh for ``check --base``.
"""

import argparse
import difflib
import re
import subprocess
import sys
from collections import namedtuple
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
import check_version_steps as steps  # noqa: E402
import set_versions as sv  # noqa: E402

FOLDER = "release-notes"
ASSEMBLED = FOLDER + "/assembled"
NAMES = FOLDER + "/names.tsv"
VERSIONS = "tools/release/versions.txt"
CHANGES = "src/changes/changes.xml"
REPO = "UnBBayes/unbbayes"

#: type -> (list in RELEASE.txt, type in changes.xml, how far it raises the version: 0 nothing .. 3 major)
TYPES = {"feature": ("FEATURE LIST", "add", 2), "fix": ("BUG LIST", "fix", 1), "breaking": ("FEATURE LIST", "update", 3),
         "api": ("API CHANGES (source and binary)", None, 0), "note": (None, None, 0)}
#: the parts of a section, in the order in which a new one is put; NOTES has no rows and stays below every list
LISTS = ("FEATURE LIST", "BUG LIST", "KNOWN LIMITS", "API CHANGES", "NOTES")
TABLE = "Number\tRequest ID\tSummary"
REQUEST_IDS = ("Request IDs are GitHub issues of https://github.com/UnBBayes/unbbayes. Changes to tests, the build or the "
               "docs are not counted.")
DEV = "Rommel Carvalho"  # the dev of every entry of changes.xml so far; a fragment may name another

_NAME = re.compile(r"(\d+)\.([a-z]+)(?:\.([a-z0-9][a-z0-9-]*))?\.md")
_FIELD = re.compile(r"(changes\.xml|also|dev):[ \t]*(.*)")
_ROW = re.compile(r"(\d+)\t([^\t]*)\t(\t?)")
_HEADING = re.compile(r"(?:NOTES|[A-Z][A-Z]+ [A-Z][A-Z ]*(?:\(.*\).*)?)\s*$")
_RELEASE = re.compile(r"[ \t]*<release version=\"([^\"]+)\" date=\"([^\"]*)\".*?</release>[ \t]*\r?\n", re.S)
_ACTION = re.compile(r"[ \t]*<action\b[^>]*\bissue=\"([^\"]*)\"[^>]*>(.*?)</action>[ \t]*\r?\n", re.S)

#: the line above each fragment in an assembled list
_SHIPPED = "==== "

Fragment = namedtuple("Fragment", "path component issue type text changes also dev source")


class Stop(Exception):
    """Nothing was written; the message says what a person has to decide or correct."""


# ---------------------------------------------------------------- reading

def parse(path, text):
    """The ``Fragment`` in ``text``, whose name is ``path`` (``release-notes/<component>/<issue>.<type>.md``)."""
    parts = path.split("/")
    name = _NAME.fullmatch(parts[-1])
    if len(parts) != 3 or not name:
        raise Stop(f"{path}: the name must be {FOLDER}/<component>/<issue>.<type>.md, or <issue>.<type>.<word>.md")
    if name.group(2) not in TYPES:
        raise Stop(f"{path}: no type {name.group(2)!r}; use {', '.join(TYPES)}")
    fields, key = {"": []}, ""
    for line in text.lstrip("\ufeff").splitlines():
        field = _FIELD.match(line)
        if field:
            key, line = field.groups()
            if key in fields:
                raise Stop(f"{path}: two {key}: lines")
            fields[key] = []
        fields[key].append(line)
    fields = {k: " ".join(" ".join(v).split()) for k, v in fields.items()}
    if not fields[""]:
        raise Stop(f"{path}: no text")
    if [k for k, v in fields.items() if not v]:
        raise Stop(f"{path}: an empty field")
    if "\t" in text:
        raise Stop(f"{path}: has a tab, which separates the columns of RELEASE.txt")
    if any(line.startswith(_SHIPPED) for line in text.splitlines()):
        raise Stop(f"{path}: a line can't start with {_SHIPPED!r}, which separates the fragments of an assembled list")
    also = [n for n in re.split(r"[,\s]+", fields.get("also", "")) if n]
    if not all(n.isdigit() for n in also):
        raise Stop(f"{path}: also: takes issue numbers, such as 'also: 3049, 3050'")
    kind = name.group(2)
    if TYPES[kind][1] is None and "changes.xml" in fields:
        raise Stop(f"{path}: a {kind} has no changes.xml entry")
    return Fragment(path, parts[1], name.group(1), kind, fields[""], fields.get("changes.xml"), also, fields.get("dev", DEV),
                    _plain(text))


def _plain(text):
    """``text`` without what an editor or git may change: line endings, and blanks at the end of a line or of the file."""
    return sv._normalized(text.lstrip("\ufeff"))


def load(root):
    """``([Fragment], [problem])`` of every pending fragment, by path."""
    found, problems = [], []
    folder = root / FOLDER
    for path in sorted(folder.rglob("*")) if folder.is_dir() else []:
        rel = path.relative_to(root).as_posix()
        if path.is_dir() or rel in (NAMES, FOLDER + "/README.md") or rel.startswith(ASSEMBLED + "/") or path.name == ".DS_Store":
            continue
        try:
            found.append(parse(rel, path.read_text(encoding="utf-8")))
        except UnicodeDecodeError:
            problems.append(f"{rel}: not UTF-8")
        except Stop as stop:
            problems.append(str(stop))
    return found, problems


Component = namedtuple("Component", "name notes members")


def components(root):
    """``{artifactId: Component}``: each component that can have fragments, with its RELEASE.txt and every artifact of
    versions.txt that shares it and so its version (SBN's plug-in, parent and command line), in that file's order."""
    versions = sv.read_versions(root / VERSIONS)
    notes_of = {}
    for pom in sv._files(root, "pom.xml"):
        artifact, _ = sv._project(sv._read(pom))
        notes = root / "RELEASE.txt" if artifact == sv.CORE else sv._notes_for(root, pom.parent)
        if artifact in versions and artifact != "unbbayes.modules" and notes is not None and notes.is_file():
            notes_of.setdefault(artifact, notes.relative_to(root).as_posix())
    shared = {}
    for artifact in versions:
        if artifact in notes_of:
            shared.setdefault(notes_of[artifact], []).append(artifact)
    return {members[0]: Component(members[0], notes, members) for notes, members in shared.items()}


def names(root):
    """``{artifactId: name in changes.xml}`` of ``release-notes/names.tsv``."""
    lines = (root / NAMES).read_text(encoding="utf-8").splitlines()
    return dict(line.split("\t") for line in lines if line.strip() and not line.startswith("#"))


def assembled(root, ref=None):
    """``{(component, version): {path: text}}`` of the lists in ``release-notes/assembled``, in the tree or at ``ref``. They
    keep each fragment's text: a pull request that picks and assembles a fix is squashed, so git may never have had it."""
    if ref:
        listing = sv._git(root, "ls-tree", "-r", "--name-only", ref, "--", ASSEMBLED) or ""
        texts = {p: sv._git(root, "show", f"{ref}:{p}").encode("latin-1").decode("utf-8") for p in listing.splitlines()}
    else:
        texts = {p.relative_to(root).as_posix(): p.read_text(encoding="utf-8") for p in sorted((root / ASSEMBLED).glob("*.txt"))}
    out = {}
    for path, text in texts.items():
        name = re.fullmatch(r"(.+)-(\d+\.\d+\.\d+)\.txt", path.split("/")[-1])
        if not name:
            raise Stop(f"{path}: the name must be <component>-<version>.txt")
        entries = out.setdefault(name.groups(), {})
        for part in re.split(f"^{_SHIPPED}", text, flags=re.M)[1:]:
            fragment, _, shipped = part.partition("\n")
            entries[fragment.strip()] = _plain(shipped)
    return out


def in_merge_order(root, fragments):
    """``fragments`` in the order in which this branch's first-parent history got them, then by issue number: main's
    merges, or the picks on a release branch. Files that aren't committed yet come last."""
    added, commit = {}, 0
    for line in (sv._git(root, "log", "--first-parent", "-m", "--no-renames", "--diff-filter=A", "--format=tformat:commit", "--name-only",
                         "--reverse", "--", FOLDER) or "").splitlines():
        if line == "commit":
            commit += 1
        elif line:
            added[line] = commit
    return sorted(fragments, key=lambda f: (added.get(f.path, commit + 1), int(f.issue), f.path))


# ---------------------------------------------------------------- versions

#: the plug-in whose version a product's release branch is named after: ``release/mebn-1.23.1``
PRODUCTS = {None: sv.CORE, "mebn": "unbbayes.prs.mebn", "learning": "unbbayes.learning", "mebn-learning": "unbbayes.learning.mebn"}


def shipped_by(branch, component):
    """The version of ``component`` that the name of the release ``branch`` gives, or None: ``release/4.51.1`` names the
    core's. ``release/plugins-4.50.0-p3`` names none: there versions.txt has them."""
    product, version = sv.branch_release(branch) or ("", None)
    return version if PRODUCTS.get(product) == component else None


def released(root, branch=None):
    """``{artifactId: [(version, ref)]}``: every released version and the tag or cut branch it is from, oldest first,
    without ``branch`` itself."""
    steps.ROOT = root
    base = steps.last_core_tag()
    if base is None:
        raise Stop("no final core tag v<x.y.z> here; fetch the tags first")
    sources = [(base, steps.read_versions(steps.git("show", f"{base}:{VERSIONS}")))]
    sources += [(tag, steps.final_pom_versions(tag)) for tag in steps.tags_since(base)]
    sources += [(re.sub(r"^refs/(?:remotes/origin|heads)/", "", ref), steps.final_pom_versions(ref))
                for ref, _ in sv.cut_branches(root, branch)]
    out = {}
    for ref, versions in sources:
        for artifact, version in versions.items():
            if steps.parse(version):
                out.setdefault(artifact, []).append((version, ref))
    # the first ref that has a version is the one that released it: sorted() keeps the order of equal keys
    return {a: sorted(v, key=lambda pair: sv._version_key(pair[0])) for a, v in out.items()}


def _raised(version, by):
    x, y, z = steps.parse(version)
    return [f"{x}.{y}.{z}", f"{x}.{y}.{z + 1}", f"{x}.{y + 1}.0", f"{x + 1}.0.0"][by]


Next = namedtuple("Next", "version base ref")


def next_version(component, fragments, current, history, branch=None, allow_major=False):
    """The ``Next`` version of ``component``: the last released one raised by its fragments' highest type, or the number in
    versions.txt (``current``) when that is higher, because someone raised it by hand. On a release ``branch`` the version
    is the branch's, and a fragment that asks for more is an error."""
    by = max((TYPES[f.type][2] for f in fragments), default=0)
    target = (shipped_by(branch, component) or current) if branch else None
    older = [(v, ref) for v, ref in history if target is None or sv._version_key(v) < sv._version_key(target)]
    if not older:
        return Next(target or current, None, None)
    base = older[-1][0]
    ref = next(r for v, r in older if v == base)
    wanted = _raised(base, by)
    most = [f.path for f in fragments if TYPES[f.type][2] == by]
    if by == 3 and not allow_major:
        raise Stop(f"{component}: {', '.join(most)} asks for {wanted}; a major needs --allow-major (docs/design/versioning.md section 2)")
    if target:
        if sv._version_key(wanted) > sv._version_key(target):
            raise Stop(f"{component}: {', '.join(most)} asks for {wanted}, but {branch} ships {target}; what goes into "
                       f"this release is the Uber TL's decision")
        return Next(target, base, ref)
    return Next(max(wanted, current, key=sv._version_key), base, ref)


# ---------------------------------------------------------------- RELEASE.txt (read as latin-1, so byte for byte)

def _bytes(text):
    """UTF-8 ``text`` as ``set_versions._read`` shows it (one character per byte)."""
    return text.encode("utf-8").decode("latin-1")


def _spans(text):
    """``[(version, start, end)]`` of the sections of a RELEASE.txt."""
    headers = list(sv._NOTES_HEADER.finditer(text))
    ends = [h.start() for h in headers[1:]] + [len(text)]
    return [(h.group(1), h.start(), end) for h, end in zip(headers, ends)]


def _heading(line):
    """The entry of ``LISTS`` that ``line`` opens, or None."""
    return next((name for name in LISTS if line.startswith(name)), None) if _HEADING.match(line) else None


def _add_rows(lines, kind, rows, tabs):
    """Add ``[(ids, text)]`` to the list ``kind`` of a section's ``lines``, numbered on from the rows it has."""
    name = _heading(kind)
    at = next((i for i, line in enumerate(lines) if _heading(line) == name), None)
    if at is None:
        rank = LISTS.index(name)
        at = next((i for i, line in enumerate(lines) if _heading(line) and LISTS.index(_heading(line)) > rank), None)
        if at is None:
            while lines and not lines[-1].strip():
                lines.pop()
            lines += ["", kind, TABLE]
            at = len(lines) - 2
        else:
            lines[at:at] = [kind, TABLE, ""]
    end = at + 1
    number = 0
    for i in range(at + 1, len(lines)):
        if _heading(lines[i]):
            break
        row = _ROW.match(lines[i])
        if row:
            number = int(row.group(1))
        if lines[i].strip():
            end = i + 1
    lines[end:end] = [f"{number + i}\t{ids}\t{tabs}{_bytes(text)}" for i, (ids, text) in enumerate(rows, 1)]


def ids_of(fragment):
    return ", ".join([fragment.issue] + fragment.also)


def add_to_notes(text, component, version, base, ref, fragments, warn):
    """RELEASE.txt's ``text`` with ``fragments`` in the section of ``version``, which is made, whole, if it isn't there."""
    spans = _spans(text)
    if not spans:
        raise Stop(f"{component}: its RELEASE.txt has no section header 'VERSION x.y.z' over a line of dashes; write the first one by hand")
    eol = "\r\n" if text[spans[0][1]:].split("\n", 1)[0].endswith("\r") else "\n"
    newest, start, end = spans[0]
    if newest != version and version in [v for v, _, _ in spans]:
        raise Stop(f"{component}: RELEASE.txt has a {version} section below the {newest} one")
    lines = text[start:end].replace("\r\n", "\n").split("\n")
    gap = len(lines) - len("\n".join(lines).rstrip().split("\n")) - 1 if len(spans) > 1 else 2
    tabs = next((m.group(3) for m in map(_ROW.match, lines) if m), "\t")
    if newest != version:
        retitle = base is None or sv._version_key(newest) > sv._version_key(base)
        if retitle and sv._version_key(newest) > sv._version_key(version):
            raise Stop(f"{component}: RELEASE.txt already has {newest}, above {version}")
        old = lines
        lines = [re.sub(re.escape(newest) + r"(\s*)$", version, lines[0])] + lines[1:]
        if not retitle:  # the newest section was released: open the next one above it
            request = next((line for line in old[2:] if line.startswith("Request IDs are GitHub issues")), REQUEST_IDS)
            lines = lines[:2] + [request]
            if component != sv.CORE and base:
                lines.append(f"Base: {base} ({ref})." if ref.startswith("release/") else f"Base: {base}, released in {ref}.")
            for line in old[2:]:
                if line.startswith("Needs "):
                    warn(f"{component}: the {newest} section says {line[:100]!r}; the new one says it only if a note does")
            start = end = spans[0][1]
    while lines and not lines[-1].strip():
        lines.pop()
    top = next((i for i, line in enumerate(lines) if not line.strip()), len(lines))
    lines[top:top] = [_bytes(f.text) for f in fragments if f.type == "note" and _bytes(f.text) not in lines]
    for kind in dict.fromkeys(TYPES[t][0] for t in TYPES if TYPES[t][0]):
        rows = [(ids_of(f), ("Breaking: " if f.type == "breaking" and not f.text.startswith("Breaking") else "") + f.text)
                for f in fragments if TYPES[f.type][0] == kind]
        if rows:
            _add_rows(lines, kind, rows, tabs)
    last = end == len(text)
    return text[:start] + eol.join(lines) + eol * (1 if last else gap + 1) + text[end:]


def section_rows(section):
    """``{list: [request ids]}`` of a RELEASE.txt section."""
    out, name = {}, None
    for line in section.replace("\r\n", "\n").split("\n"):
        name = _heading(line) or name
        row = _ROW.match(line)
        if row and name:
            out.setdefault(name, []).append(row.group(2).strip())
    return out


# ---------------------------------------------------------------- changes.xml

def _xml(text):
    """``text`` for changes.xml: escaped, and in ASCII, which its declared ISO-8859-1 and every reader agree on."""
    text = text.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
    return text.encode("ascii", "xmlcharrefreplace").decode("ascii")


def actions(fragments, versions, labels):
    """The ``<action>`` elements of ``fragments``, in their order. Plug-ins with the same issue, type and text share one:
    "Plug-ins MEBN 1.24.0 and PR-OWL 2 1.2.16: ...", in the order of ``versions``, ``{component: version}``."""
    groups = {}
    for f in fragments:
        kind = TYPES[f.type][1]
        if kind and f.changes != "none":
            key = (kind, ids_of(f), f.dev, f.changes or f.text, f.component if f.component == sv.CORE else None)
            groups.setdefault(key, []).append(f.component)
    out = []
    for (kind, ids, dev, text, core), owners in groups.items():
        if not core:
            missing = [c for c in owners if c not in labels]
            if missing:
                raise Stop(f"{NAMES}: no name for {', '.join(missing)}")
            owners = [f"{labels[c]} {versions[c]}" for c in versions if c in owners]
            text = ("Plug-in " if len(owners) == 1 else "Plug-ins ") + \
                " and ".join(filter(None, [", ".join(owners[:-1]), owners[-1]])) + ": " + text
        if not text.endswith(f"({ids})"):
            text += f" ({ids})"
        out.append(f'\t\t\t<action dev="{_xml(dev).replace(chr(34), "&quot;")}" type="{kind}" issue="{ids}">\n\t\t\t\t{_xml(text)}\n\t\t\t</action>\n')
    return out


def _squeezed(text):
    return " ".join(text.split())


def add_actions(text, new, release=None):
    """changes.xml's ``text`` with the ``new`` actions at the end of the open release: the first one, which must be
    ``release`` (if given) and unreleased. An entry that is there already isn't added again."""
    first = _RELEASE.search(text)
    if not first or first.group(2) != "unreleased" or (release and first.group(1) != release):
        raise Stop(f"{CHANGES}: the first <release> must be {release or 'the open one'}, with date=\"unreleased\"; open it first "
                   f"(README.txt, step 12b)")
    eol = "\r\n" if "\r\n" in first.group(0) else "\n"
    there = {_squeezed(m.group(2)) for m in _ACTION.finditer(first.group(0))}
    new = [a for a in new if _squeezed(_ACTION.match(a).group(2)) not in there]
    at = first.start() + first.group(0).rindex("</release>")
    at = text.rindex("\n", 0, at) + 1
    return text[:at] + "".join(new).replace("\n", eol) + text[at:]


# ---------------------------------------------------------------- versions.txt

def _count(rows, one, many):
    ids = ", ".join("#" + n for row in rows for n in re.findall(r"\d+", row))
    return f"{len(rows)} {one if len(rows) == 1 else many} ({ids})" if rows else None


def set_line(text, component, nxt, section):
    """versions.txt's ``text`` with the version of ``component`` and, for a plug-in, a comment that counts the rows of its
    ``section`` of RELEASE.txt."""
    version, comment = nxt.version, ""
    name = component.name
    if name != sv.CORE and nxt.base:
        rows = section_rows(section)
        counted = list(filter(None, [_count(rows.get("FEATURE LIST", []), "feature", "features"),
                                     _count(rows.get("BUG LIST", []), "bug", "bugs")]))
        plain = version == _raised(nxt.base, 2 if rows.get("FEATURE LIST") else 1)
        # "(released)" is what tools/checks/test_version_steps.py checks; a number raised further by hand isn't one step
        comment = f"# {nxt.base} ({'released' if plain else 'last release'}) + {', '.join(counted) or 'no counted change'}"
        if not plain:
            comment += "; raised further by hand or for a breaking change"
    for member in component.members:
        line = re.search(rf"^{re.escape(member)}[ \t]+(\S+[ \t]*)([^\r\n]*)", text, re.M)
        rest = comment if comment and member == name else line.group(2)
        width = max(len(line.group(1)) if line.group(2) else 8, len(version) + 1)  # keep the comments' column
        text = text[:line.start(1)] + (version.ljust(width) + rest if rest else version) + text[line.end():]
    return text


# ---------------------------------------------------------------- writing

class Edits:
    """The files a run changes, held back until all of them are known."""

    def __init__(self, root):
        self.root, self.texts, self.deleted, self.poms = root, {}, [], {}

    def read(self, path):
        if path not in self.texts:
            self.texts[path] = sv._read(self.root / path) if (self.root / path).is_file() else ""
        return self.texts[path]

    def record(self, component, version, entries):
        """Add ``{fragment path: text}`` to the list of what ``version`` shipped."""
        path = f"{ASSEMBLED}/{component}-{version}.txt"
        have = self.read(path)
        self.texts[path] = have + "".join(f"{_SHIPPED}{p}\n{_bytes(text)}\n" for p, text in entries.items()
                                          if f"{_SHIPPED}{p}\n" not in have)

    def finish(self, dry_run, out):
        for path, text in self.texts.items():
            old = sv._read(self.root / path) if (self.root / path).is_file() else ""
            if old == text:
                continue
            if dry_run:
                show = [t.encode("latin-1").decode("utf-8", "replace").replace("\r\n", "\n").splitlines() for t in (old, text)]
                print("\n".join(difflib.unified_diff(*show, path, path, lineterm="", n=1)), file=out)
            else:
                (self.root / path).parent.mkdir(parents=True, exist_ok=True)
                sv._write(self.root / path, text)
                print(f"changed {path}", file=out)
        for path in self.deleted:
            print(("would delete " if dry_run else "deleted ") + path, file=out)
            if not dry_run:
                (self.root / path).unlink()
        if self.poms:
            sv.apply(self.root, self.poms, check=dry_run, out=out)


def _pom_versions(root, component, version):
    """What ``set_versions.apply`` needs to give ``component`` its new ``version``: each member with the qualifier
    (-SNAPSHOT, -rc1 or none) its pom has now."""
    qualifier = {}
    for pom in sv._files(root, "pom.xml"):
        artifact, declared = sv._project(sv._read(pom))
        found = sv._QUALIFIER.search(declared or "")
        qualifier.setdefault(artifact, found.group(0) if found else "")
    members = component.members + (["unbbayes.modules"] if component.name == sv.CORE else [])
    return {m: version + qualifier.get(m, "") for m in members}


def _known(root, asked, known):
    unknown = [c for c in asked if c not in known]
    if unknown:
        raise Stop(f"{', '.join(unknown)}: not a component with its own RELEASE.txt; use one of {', '.join(sorted(known))}")


def assemble(root, asked=None, branch=None, dry_run=False, allow_major=False, out=sys.stdout, err=sys.stderr):
    """Put the pending fragments of the ``asked`` components (None: all of them) into the notes; return 0."""
    fragments, problems = load(root)
    known = components(root)
    problems += component_problems(fragments, known, assembled(root))
    if problems:
        raise Stop("\n".join(problems))
    _known(root, asked or [], known)
    fragments = in_merge_order(root, [f for f in fragments if asked is None or f.component in asked])
    if not fragments:
        print("nothing to assemble", file=out)
        return 0
    current, history = sv.read_versions(root / VERSIONS), released(root, branch)
    edits, versions = Edits(root), {}
    for name in [c for c in known if any(f.component == c for f in fragments)]:
        component, own = known[name], [f for f in fragments if f.component == name]
        nxt = next_version(name, own, current[name], history.get(name, []), branch, allow_major)
        shipped = next((ref for version, ref in history.get(name, []) if version == nxt.version), None)
        if shipped:
            raise Stop(f"{name}: {nxt.version} is already released ({shipped}), and {', '.join(f.path for f in own)} "
                       f"{'does' if len(own) == 1 else 'do'}n't ask for a new version. Leave this component out until it has a fix or a "
                       f"feature, or raise its number by hand in {VERSIONS}")
        versions[name] = nxt.version
        print(f"{name}: {nxt.base or 'first release'} -> {nxt.version}, {len(own)} fragment(s)", file=out)
        notes = add_to_notes(edits.read(component.notes), name, nxt.version, nxt.base, nxt.ref, own,
                             lambda line: print("note: " + line, file=err))
        edits.texts[component.notes] = notes
        section = next(notes[start:end] for v, start, end in _spans(notes) if v == nxt.version)
        edits.texts[VERSIONS] = set_line(edits.read(VERSIONS), component, nxt, section)
        if nxt.version != current[name]:
            edits.poms.update(_pom_versions(root, component, nxt.version))
        edits.record(name, nxt.version, {f.path: f.source for f in own})
        edits.deleted += [f.path for f in own]
    labels = names(root)
    # the core's own entries belong to the core's version; a plug-in's go to whatever core release is open
    edits.texts[CHANGES] = add_actions(edits.read(CHANGES), actions(fragments, versions, labels), versions.get(sv.CORE))
    edits.finish(dry_run, out)
    if sv.CORE in edits.poms:
        print("note: the core's version changed: see README.txt, step 12, for the descriptors to keep and the baseline to regenerate", file=err)
    return 0


# ---------------------------------------------------------------- sync

def _extra(here, there):
    """What ``here`` has more of than ``there``: ``{list: [ids]}`` values compared as multisets."""
    out = []
    for name, ids in here.items():
        left = list(there.get(name, []))
        for i in ids:
            if i in left:
                left.remove(i)
            else:
                out.append(f"{name.lower()}: {i}")
    return out


def copy_section(text, theirs, version, what):
    """RELEASE.txt's ``text`` with the ``version`` section of ``theirs``, in the place of its own or in version order."""
    source = next((theirs[s:e] for v, s, e in _spans(theirs) if v == version), None)
    if source is None:
        raise Stop(f"{what}: the release branch has no {version} section")
    spans = _spans(text)
    eol = "\r\n" if spans and text[spans[0][1]:].split("\n", 1)[0].endswith("\r") else "\n"
    source = source.replace("\r\n", "\n").replace("\n", eol)
    own = next(((s, e) for v, s, e in spans if v == version), None)
    if own:
        more = _extra(section_rows(text[slice(*own)]), section_rows(source))
        if more:
            raise Stop(f"{what}: main's {version} section has entries that the release branch doesn't: {'; '.join(more)}. "
                       f"Move them to the next version first")
        tail = re.search(r"\s*$", text[slice(*own)]).group(0)
        return text[:own[0]] + source.rstrip() + tail + text[own[1]:]
    at = next((s for v, s, _ in spans if sv._version_key(v) < sv._version_key(version)), len(text))
    gap = re.search(r"\s*$", text[spans[0][1]:spans[0][2]]).group(0) if len(spans) > 1 else eol * 3
    return text[:at] + source.rstrip() + gap + text[at:]


def copy_release(text, theirs, version):
    """changes.xml's ``text`` with the ``<release>`` of ``version`` as ``theirs`` has it."""
    source = next((m.group(0) for m in _RELEASE.finditer(theirs) if m.group(1) == version), None)
    if source is None:
        raise Stop(f"{CHANGES}: the release branch has no <release version=\"{version}\">")
    releases = list(_RELEASE.finditer(text))
    own = next((m for m in releases if m.group(1) == version), None)
    if own:
        more = _extra(*({"entry": [m.group(1) for m in _ACTION.finditer(r)]} for r in (own.group(0), source)))
        if more:
            raise Stop(f"{CHANGES}: main's {version} has entries that the release branch doesn't: {'; '.join(more)}")
        return text[:own.start()] + source + text[own.end():]
    at = next((m.start() for m in releases if steps.parse(m.group(1)) and sv._version_key(m.group(1)) < sv._version_key(version)), None)
    if at is None:
        raise Stop(f"{CHANGES}: no older release to put {version} above")
    return text[:at] + source + text[at:]


def sync(root, ref, asked, dry_run=False, out=sys.stdout):
    """Bring what was assembled on the release branch or tag ``ref`` to main, for the ``asked`` components; return 0."""
    for name in (f"refs/remotes/origin/{ref}", f"refs/tags/{ref}", ref):
        if sv._git(root, "rev-parse", "--verify", "--quiet", name + "^{commit}"):
            ref = name
            break
    else:
        raise Stop(f"no {ref} here; fetch it first")
    known = components(root)
    _known(root, asked, known)
    here, there = assembled(root), assembled(root, ref)
    edits, versions, shipped = Edits(root), {}, []
    for (name, version), entries in sorted(there.items(), key=lambda item: list(known).index(item[0][0]) if item[0][0] in known else -1):
        new = {p: text for p, text in entries.items() if p not in here.get((name, version), {})}
        if name not in asked or not new:
            continue
        if name in versions:
            raise Stop(f"{name}: {ref} assembled both {versions[name]} and {version} that main lacks; sync the older branch first")
        versions[name] = version
        print(f"{name} {version}: {len(new)} fragment(s) shipped on {ref}", file=out)
        notes = known[name].notes
        edits.texts[notes] = copy_section(edits.read(notes), sv._git(root, "show", f"{ref}:{notes}") or "", version, name)
        for path, text in new.items():
            if (root / path).is_file():
                if _plain((root / path).read_text(encoding="utf-8")) != text:
                    raise Stop(f"{path}: main's text isn't the one that shipped in {version}; give main's change a file of its own")
                edits.deleted.append(path)
            shipped.append(parse(path, text))
        edits.record(name, version, new)
        if sv._version_key(sv.read_versions(root / VERSIONS)[name]) < sv._version_key(version):
            raise Stop(f"{name}: main's versions.txt is below {version}; set it first (README.txt, step 12)")
    if not versions:
        print("nothing to sync", file=out)
        return 0
    if sv.CORE in versions:
        edits.texts[CHANGES] = copy_release(edits.read(CHANGES), sv._git(root, "show", f"{ref}:{CHANGES}") or "", versions[sv.CORE])
    plugins = [f for f in shipped if f.component != sv.CORE]
    if plugins:
        edits.texts[CHANGES] = add_actions(edits.read(CHANGES), actions(plugins, versions, names(root)))
    edits.finish(dry_run, out)
    return 0


# ---------------------------------------------------------------- checks

def component_problems(fragments, known, lists):
    """What is wrong with ``fragments`` besides their format: the component, and a name that shipped already."""
    owner = {m: c.name for c in known.values() for m in c.members}
    shipped = {p: f"{c} {v}" for (c, v), entries in lists.items() for p in entries}
    out = []
    for f in fragments:
        if f.component not in known:
            out.append(f"{f.path}: " + (f"use {owner[f.component]}, whose RELEASE.txt it shares" if f.component in owner else
                                        f"{f.component} isn't in {VERSIONS} with a RELEASE.txt"))
        if f.path in shipped:
            out.append(f"{f.path}: a fragment of this name shipped in {shipped[f.path]}; add a word to the name")
    return out


def issue_problem(number, repo=REPO):
    """``(error, warning)``: whether ``number`` is an issue of ``repo``; a warning when GitHub doesn't answer."""
    try:
        done = subprocess.run(["gh", "api", f"repos/{repo}/issues/{number}", "--jq", "has(\"pull_request\")"],
                              capture_output=True, text=True, timeout=30)
    except (OSError, subprocess.TimeoutExpired):
        return None, f"can't ask GitHub about #{number}"
    if done.returncode == 0:
        return (f"#{number} is a pull request; name the issue", None) if done.stdout.strip() == "true" else (None, None)
    if "HTTP 404" in done.stderr or "HTTP 410" in done.stderr:
        return f"there is no issue #{number}", None
    return None, f"can't ask GitHub about #{number}"


def check(root, base=None, repo=REPO, ask=issue_problem, out=sys.stdout, err=sys.stderr, target=None):
    """Print what would stop an assembly; return the exit code. ``base``: also ask GitHub about the issues of the
    fragments added since that ref. ``target``: the branch or tag checked, or the branch a pull request goes into. A release
    cut before there were fragments has neither them nor ``names.tsv``, and passes (#3279)."""
    fragments, problems = load(root)
    if not (root / NAMES).is_file():
        if sv.is_release(target) and not fragments and not problems:
            print("release-note fragments: no fragments in this tree", file=out)
            return 0
        raise Stop("\n".join(problems + [f"{NAMES} is missing"]))
    known = components(root)
    problems += component_problems(fragments, known, assembled(root))
    labels = names(root)
    problems += [f"{NAMES}: no name for {c}" for c in sorted({f.component for f in fragments} & set(known) - set(labels) - {sv.CORE})]
    if base:
        diff = sv._git(root, "diff", "--name-only", "--no-renames", "--diff-filter=A", base, "--", FOLDER)
        if diff is None:
            problems.append(f"can't compare with {base}")
        added = set((diff or "").splitlines())
        for number in sorted({n for f in fragments if f.path in added for n in [f.issue] + f.also}, key=int):
            error, warning = ask(number, repo)
            if error:
                problems.append(f"{error} ({', '.join(f.path for f in fragments if f.path in added and number in [f.issue] + f.also)})")
            if warning:
                print(f"warning: {warning}", file=out)
    for line in problems:
        print(f"error: {line}", file=err)
    if not problems:
        print(f"release-note fragments: {len(fragments)} pending, all of them can be assembled", file=out)
    return 1 if problems else 0


def pending_for(root, target):
    """``(errors, notes)`` for the release branch or tag ``target``: the pending fragments of what it ships, which must be
    assembled before the tag, and those of plug-ins that a core release only carries, as published before (#2856)."""
    fragments, problems = load(root)
    target = re.sub(r"^refs/(?:heads|tags)/", "", target or "")
    core = sv.is_core_release(target)
    poms = dict(sv._project(sv._read(pom)) for pom in sv._files(root, "pom.xml"))
    errors, notes = list(problems), []
    for name in sorted({f.component for f in fragments}):
        paths = ", ".join(f.path for f in fragments if f.component == name)
        if core and name != sv.CORE:
            notes.append(f"{name} has changes that aren't released ({paths}): this core release must carry its published ZIP")
        elif core or shipped_by(target, name) or steps.parse(poms.get(name) or ""):  # a final version: this branch releases it
            errors.append(f"{name}: not assembled yet: {paths} (tools/release/fragments.py assemble)")
    return errors, notes


def main(argv=None):
    parser = argparse.ArgumentParser(description=__doc__.split("\n\n")[0])
    parser.add_argument("--root", default=Path(__file__).resolve().parents[2], type=Path)
    commands = parser.add_subparsers(dest="command", required=True)
    p = commands.add_parser("check", help="can every fragment be assembled?")
    p.add_argument("--base", help="also check the issue numbers of the fragments added since this ref (needs gh)")
    p.add_argument("--repo", default=REPO)
    p.add_argument("--target", help="the branch or tag checked, or the branch a pull request goes into")
    p = commands.add_parser("next", help="the version the pending fragments lead to")
    p.add_argument("component", nargs="*")
    p = commands.add_parser("assemble", help="put the fragments into the notes")
    p.add_argument("component", nargs="*")
    p.add_argument("--all", action="store_true", help="every component with fragments")
    p.add_argument("--branch", help="the release branch this is for, when it isn't main")
    p.add_argument("--allow-major", action="store_true")
    p.add_argument("--dry-run", action="store_true", help="print the changes, write nothing")
    p = commands.add_parser("sync", help="bring a release branch's assembled notes to main")
    p.add_argument("component", nargs="+")
    p.add_argument("--from", dest="ref", required=True)
    p.add_argument("--dry-run", action="store_true")
    args = parser.parse_args(argv)
    root = args.root.resolve()
    try:
        if args.command == "check":
            return check(root, args.base, args.repo, target=args.target)
        if args.command == "sync":
            return sync(root, args.ref, args.component, args.dry_run)
        if args.command == "assemble":
            if bool(args.component) == args.all:
                parser.error("name the components, or --all")
            return assemble(root, None if args.all else args.component, args.branch, args.dry_run, args.allow_major)
        fragments, problems = load(root)
        if problems:
            raise Stop("\n".join(problems))
        known, current, history = components(root), sv.read_versions(root / VERSIONS), released(root)
        _known(root, args.component, known)
        for name in args.component or sorted({f.component for f in fragments} & set(known)):
            own = [f for f in fragments if f.component == name]
            nxt = next_version(name, own, current[name], history.get(name, []), allow_major=True)
            print(f"{name} {nxt.version}  (last release {nxt.base or 'none'}, {len(own)} pending)")
        return 0
    except Stop as stop:
        print("\n".join(f"error: {line}" for line in str(stop).splitlines()), file=sys.stderr)
        return 1


if __name__ == "__main__":
    sys.exit(main())
