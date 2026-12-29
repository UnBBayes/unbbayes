#!/usr/bin/env python3
"""Compose the docs site from each product's own release (#2158).

The docs site used to show the tree of whichever tag deployed last, so a deploy for one product rolled the others back
(2026-12-16: docs-v4.49.0.x from release/4.49.0 put back pre-1.15.0 Learning pages and an SBN API tutorial older than
plugins-v4.49.0-p1, #2163). This script builds the source tree for the site from ``tools/mkdocs/site-manifest.json``
instead:

1. the ``site`` tag's whole tree (``git archive``): mkdocs.yml with the nav, the core docs, every page no product claims;
2. for each product, every file under ``docs/`` that matches its ``pages`` globs, as of the product's ``tag``, plus the
   files under ``docs/`` those pages link to (pictures, downloads), from the same tag;
3. each product's nav entries, from the product's own ``mkdocs.yml`` at its tag, merged into the ``site`` tag's nav
   (``merge_nav``, #2302), so a product release that adds pages needs no docs release to put them in the nav. The compose
   fails, naming the path, when two products claim one page, a product's nav section isn't in the site nav, or a nav
   entry names a page that isn't in the composed tree;
4. ``tools/mkdocs/repo_links.py`` from this checkout (main), which stamps every page with the tag it came from and points
   an overlaid page's links to source files at that page's tag;
5. for a product marked ``"unreleased": true`` (its tag has none of its pages yet, #2722), the opposite of 2 and 3: its
   pages, its nav entries and the table rows that link only to them are taken out of the tree (``hide_unreleased``);
6. ``compose-sources.json`` at the root of the tree: the stamp map the hook reads, and what ``check_live.py`` checks.

Then ``mkdocs build --strict`` in the output folder builds the site. Usage (in a full clone, so the tags are there)::

    python3 tools/mkdocs/compose_site.py --out /tmp/composed
    (cd /tmp/composed && mkdocs build --strict --site-dir site)

``--expect-tag <tag>`` fails (exit 3) when a published final release of a product is newer than the tag the manifest
names for it: the release forgot its manifest line. Without ``--out`` it only does that check. Pure logic (``product_of``,
``linked_docs_files``, ``stale_product``, ``undecided``, ``merge_nav``, ``nav_pages``, ``drop_nav_pages``, ``unlink_hidden``) is tested in test_compose_site.py.
"""
import argparse
import fnmatch
import io
import json
import os
import posixpath
import re
import shutil
import subprocess
import sys
import tarfile
from pathlib import Path

HERE = Path(__file__).resolve().parent
MANIFEST = HERE / "site-manifest.json"
SOURCES = "compose-sources.json"

# Inline links and images, [text](target) / ![alt](target), and HTML src/href attributes in the Markdown.
_MD_LINK = re.compile(r'\]\((<[^>]+>|[^)\s]+)')
_HTML_LINK = re.compile(r'(?:src|href)="([^"]+)"')
_SCHEME = re.compile(r'^[a-zA-Z][a-zA-Z0-9+.-]*:')
# A tag that is not a final release: rc, alpha, beta, snapshot.
_PRERELEASE = re.compile(r'-(rc|alpha|beta|snapshot)', re.I)


def git(*args, binary=False):
    """Run git in the current repository; return stdout (bytes when ``binary``)."""
    out = subprocess.run(("git",) + args, check=True, capture_output=True)
    return out.stdout if binary else out.stdout.decode()


def matches(path, globs):
    """True when ``path`` (repository-relative, forward slashes) matches one of ``globs``."""
    return any(fnmatch.fnmatchcase(path, g) for g in globs)


def linked_docs_files(page, markdown, docs_root="docs"):
    """The repository paths under ``docs_root`` that ``page`` links to and that are not Markdown pages.

    ``page`` is the page's repository path (``docs/tutorials/web-build.md``); links inside fenced code are not
    excluded, since an extra file is harmless. Absolute URLs, anchors and paths outside ``docs_root`` are skipped.
    """
    found = set()
    base = posixpath.dirname(page)
    for target in _MD_LINK.findall(markdown) + _HTML_LINK.findall(markdown):
        target = target.strip("<>")
        if _SCHEME.match(target) or target.startswith(("#", "/")):
            continue
        path = target.split("#", 1)[0].split("?", 1)[0]
        if not path or path.endswith(".md"):
            continue
        full = posixpath.normpath(posixpath.join(base, path))
        if full.startswith(docs_root + "/"):
            found.add(full)
    return found


def product_of(tag, manifest):
    """The product whose ``tag_prefix`` the tag starts with, ``"site"`` for a docs or core tag, or None."""
    for p in manifest["products"]:
        if tag.startswith(p["tag_prefix"]):
            return p["name"]
    if any(tag.startswith(x) for x in manifest["site"]["tag_prefixes"]) and re.match(r"^(docs-)?v\d", tag):
        return "site"
    return None


def stale_product(tag, manifest, commit_time):
    """A message when ``tag`` is a final release that the manifest does not reflect yet, else None.

    The manifest reflects it when the product's (or the site's) tag is ``tag`` itself, or a tag made at the same time
    or later (a docs release that carries the product's pages written after its tag). A docs release is also reflected
    when any product names it. ``commit_time(tag)`` gives a tag's commit time in seconds. Pre-releases and tags of no known product never fail.
    """
    if _PRERELEASE.search(tag):
        return None
    name = product_of(tag, manifest)
    if name is None:
        return None
    named = manifest["site"]["tag"] if name == "site" else next(
        p["tag"] for p in manifest["products"] if p["name"] == name)
    if named == tag or commit_time(named) >= commit_time(tag):
        return None
    # A docs release can hold one product's pages only (docs-v4.52.2.2: web, docs-v4.54.0.1: MEBN); then that product names
    # it, and the site tag stays (#4162).
    if tag.startswith("docs-v") and any(p["tag"] == tag for p in manifest["products"]):
        return None
    return ("%s was published, but tools/mkdocs/site-manifest.json still names %s for %s: the live %s docs stay on "
            "the older release. Update that line in a pull request to main, then run Actions -> Docs site." %
            (tag, named, name, name))


def core_version(text):
    """The version in a core or docs tag, or in a ``decide_by``, as three numbers: ``docs-v4.52.0.1`` gives (4, 52, 0)."""
    found = re.search(r"(\d+)\.(\d+)\.(\d+)", text)
    if not found:
        raise ComposeError("%r in site-manifest.json has no version such as 4.53.0" % text)
    return tuple(int(n) for n in found.groups())


def undecided(manifest):
    """One message for each product whose ``decide_by`` core version the site's tag has reached (#1063).

    Such a product takes over pages that the core's tag has too, so a later core release would no longer update them
    and nobody would notice. Naming a version, not a date, makes the core release's own manifest change ask the question.
    """
    site = manifest["site"]["tag"]
    return ["%s: its pages still come from %s, and the site is now at %s. Set its new tag and decide_by in "
            "tools/mkdocs/site-manifest.json, or remove the entry, so that the core's tag gives these pages again."
            % (p["name"], p["tag"], site)
            for p in manifest["products"] if "decide_by" in p and core_version(site) >= core_version(p["decide_by"])]


class ComposeError(SystemExit):
    """A compose that can't give a correct site: the message names the path at fault."""


# ---------------------------------------------------------------- the nav (#2302)

def nav_block(mkdocs_yml):
    """``(start, end)`` character offsets of the top-level ``nav:`` block of an mkdocs.yml text.

    The file can't be read with ``yaml.safe_load`` as a whole (it has ``!!python/name`` tags), so the nav block is cut
    out, read and written back on its own. It runs from the ``nav:`` line to the next top-level key, or the end."""
    start = re.search(r"(?m)^nav:[ \t]*$", mkdocs_yml)
    if not start:
        raise ComposeError("mkdocs.yml has no top-level nav: block")
    after = re.search(r"(?m)^[^\s#-]", mkdocs_yml[start.end():])
    if not after:
        return start.start(), len(mkdocs_yml)
    end = start.end() + after.start()
    # comment lines at column 0 (and blank lines) just before the next key belong to that key, not to the nav
    lead = re.search(r"(?:^(?:#[^\n]*)?\n)*\Z", mkdocs_yml[start.end():end], re.M)
    return start.start(), start.end() + lead.start()


def read_nav(mkdocs_yml):
    """The ``nav`` list of an mkdocs.yml text."""
    import yaml  # PyYAML comes with MkDocs (docs/requirements.txt)
    start, end = nav_block(mkdocs_yml)
    return yaml.safe_load(mkdocs_yml[start:end])["nav"]


def write_nav(mkdocs_yml, nav):
    """``mkdocs_yml`` with its nav block replaced by ``nav``; every line outside the nav block unchanged.

    The nav is written back with ``yaml.safe_dump``, so ``#`` comments *inside* the site's nav block are dropped from
    the composed ``mkdocs.yml`` (#2358). The built site doesn't change, since comments aren't rendered; comments above
    or below the nav block are kept."""
    import yaml
    start, end = nav_block(mkdocs_yml)
    block = yaml.safe_dump({"nav": nav}, allow_unicode=True, sort_keys=False, default_flow_style=False, width=1000)
    return mkdocs_yml[:start] + block + mkdocs_yml[end:]


def _entry(item):
    """``(title, value)`` of a nav item: ``{"Title": "page.md"}``, ``{"Title": [...]}`` or a bare ``"page.md"``."""
    if isinstance(item, dict):
        (title, value), = item.items()
        return title, value
    return None, item


def _key(item):
    """What identifies a nav item across tags: a page's path, or a section's title."""
    title, value = _entry(item)
    return ("section", title) if isinstance(value, list) else ("page", value)


def nav_pages(nav, trail=()):
    """``[(section titles, item)]`` for every page item of ``nav``, in order; ``trail`` is the titles above it."""
    found = []
    for item in nav:
        title, value = _entry(item)
        if isinstance(value, list):
            found += nav_pages(value, trail + (title,))
        else:
            found.append((trail, item))
    return found


def _section(nav, trail):
    """The item list of the section that ``trail`` (a tuple of titles) names in ``nav``, or None."""
    for title in trail:
        for item in nav:
            t, value = _entry(item)
            if t == title and isinstance(value, list):
                nav = value
                break
        else:
            return None
    return nav


def _page_trail(nav, path, trail=()):
    """The trail of section titles under which ``nav`` has a page item for ``path``, or None."""
    for item in nav:
        title, value = _entry(item)
        if isinstance(value, list):
            found = _page_trail(value, path, trail + (title,))
            if found is not None:
                return found
        elif value == path:
            return trail
    return None


def merge_nav(site_nav, product_nav, owns, where="product"):
    """Merge a product's own nav entries into the site's nav (in place) and return the paths merged.

    A product's entries are the page items of ``product_nav`` (its mkdocs.yml at its tag) for which ``owns(path)`` is
    true (its manifest globs). Each goes to the same section of ``site_nav``, named by its trail of section titles,
    after the nearest item before it in the product's section that the site's section also has (or first, if none),
    with the product's title. A page already in that section keeps its place and takes the product's title, so a
    product can rename its pages. Site entries the product's nav doesn't name are kept. Sections belong to the docs
    release, so two things fail, naming the page: a section the site nav doesn't have, and a page the site nav has
    in another section (a product can't move a page between sections; a docs release does that, #2358)."""
    merged = []
    for trail, item in nav_pages(product_nav):
        path = _entry(item)[1]
        if not isinstance(path, str) or _SCHEME.match(path) or not owns("docs/" + path):
            continue
        target = _section(site_nav, trail)
        if target is None:
            raise ComposeError("%s: its nav puts %s under %s, a section the site nav doesn't have"
                               % (where, path, " > ".join(trail) or "the top level"))
        here = [_key(i) for i in target]
        if ("page", path) in here:  # already in this section: keep its place, take the product's title
            target[here.index(("page", path))] = item
            merged.append(path)
            continue
        elsewhere = _page_trail(site_nav, path)
        if elsewhere is not None:
            raise ComposeError("%s: its nav moves %s from %s to %s; move it in a docs release"
                               % (where, path, " > ".join(elsewhere) or "the top level",
                                  " > ".join(trail) or "the top level"))
        siblings = _section(product_nav, trail)
        position = 0
        keys = [_key(i) for i in target]
        for before in reversed(siblings[:siblings.index(item)]):
            if _key(before) in keys:
                position = keys.index(_key(before)) + 1
                break
        target.insert(position, item)
        merged.append(path)
    return merged


# ---------------------------------------------------------------- products not released yet (#2722)

def drop_nav_pages(nav, hidden):
    """``nav`` without the page items whose path is in ``hidden``, and without the sections that this leaves empty."""
    kept = []
    for item in nav:
        title, value = _entry(item)
        if isinstance(value, list):
            inner = drop_nav_pages(value, hidden)
            if inner or not value:
                kept.append({title: inner})
        elif value not in hidden:
            kept.append(item)
    return kept


def unlink_hidden(page, markdown, hidden):
    """``markdown`` (the text of ``page``) without the table rows that link to no other pages than ``hidden`` ones.

    ``page`` and ``hidden`` are repository paths. A row is dropped as a whole because it announces the hidden page. Any
    other link to a hidden page is in text that only its author can reword, so it fails with the page and the line
    (``mkdocs build --strict`` would refuse the broken link later, without the reason). Fenced code is left alone."""
    kept, fence = [], None
    for number, line in enumerate(markdown.splitlines(keepends=True), 1):
        mark = line.lstrip()[:3]
        if mark in ("```", "~~~") and fence in (None, mark):
            fence = None if fence else mark
        elif not fence:
            targets = {t.strip("<>").split("#", 1)[0] for t in _MD_LINK.findall(line) if not _SCHEME.match(t.strip("<>"))}
            pages = {posixpath.normpath(posixpath.join(posixpath.dirname(page), t)) for t in targets if t.endswith(".md")}
            if pages & hidden:
                if line.lstrip().startswith("|") and pages <= hidden:
                    continue
                raise ComposeError("%s, line %d, links to %s, a page of a product that isn't released yet; reword it, "
                                   "or give the link a table row of its own" % (page, number, min(pages & hidden)))
        kept.append(line)
    return "".join(kept)


def hide_unreleased(out, product, nav, pages):
    """Take an unreleased product's pages out of the composed tree ``out``; return ``(nav, hidden)``.

    ``pages`` is the map of the pages that released products put in the tree: claiming one of them fails, as it does
    between two released products. ``hidden`` is the set of repository paths removed."""
    tree = {p.relative_to(out).as_posix() for p in (out / "docs").rglob("*.md")}
    hidden = {p for p in tree if matches(p, product["pages"])}
    for page in sorted(hidden & set(pages)):
        raise ComposeError("%s is claimed by two products, %s (%s) and %s (unreleased); narrow their globs in "
                           "site-manifest.json" % (page, pages[page]["product"], pages[page]["tag"], product["name"]))
    for page in hidden:
        (out / page).unlink()
    for page in sorted(tree - hidden) if hidden else ():
        old = (out / page).read_bytes().decode("utf-8", "surrogateescape")
        new = unlink_hidden(page, old, hidden)
        if new != old:
            (out / page).write_bytes(new.encode("utf-8", "surrogateescape"))
    return drop_nav_pages(nav, {p[len("docs/"):] for p in hidden}), hidden


def extract_tree(tag, out):
    """Write ``tag``'s whole tree into ``out`` (``git archive``)."""
    data = git("archive", "--format=tar", tag, binary=True)
    with tarfile.open(fileobj=io.BytesIO(data)) as tar:
        try:
            tar.extractall(out, filter="data")  # Python 3.12+: refuse links and paths that leave `out`
        except TypeError:
            tar.extractall(out)  # older Python (local runs); the archive is our own tag


def tag_files(tag, root="docs"):
    """Every file path under ``root`` at ``tag``."""
    return [p for p in git("ls-tree", "-r", "--name-only", tag, "--", root).splitlines() if p]


def compose(manifest, out, git_dir):
    """Build the composed source tree in ``out``; return the sources map written to ``compose-sources.json``."""
    for message in undecided(manifest):
        raise ComposeError(message)
    site = manifest["site"]["tag"]
    if out.exists():
        shutil.rmtree(out)
    out.mkdir(parents=True)
    extract_tree(site, out)
    mkdocs_yml = (out / "mkdocs.yml").read_text(encoding="utf-8")
    nav = read_nav(mkdocs_yml)
    pages, files = {}, {}
    for product in manifest["products"]:
        tag = product["tag"]
        at_tag = set(tag_files(tag))
        chosen = sorted(p for p in at_tag if p.endswith(".md") and matches(p, product["pages"]))
        if product.get("unreleased"):  # hidden below, once every released product's pages are in the tree
            if chosen:
                raise ComposeError('%s: %s has its pages (%s); remove "unreleased" from site-manifest.json'
                                   % (product["name"], tag, chosen[0]))
            continue
        if not chosen:  # a wrong tag or glob: never taken for an unreleased product, which would remove live pages
            raise ComposeError('%s: no page at %s matches its globs; check site-manifest.json, or mark the product '
                               '"unreleased": true if its pages are not released yet' % (product["name"], tag))
        for page in chosen:
            if page in pages:
                raise ComposeError("%s is claimed by two products, %s (%s) and %s (%s); narrow their globs in "
                                   "site-manifest.json" % (page, pages[page]["product"], pages[page]["tag"],
                                                           product["name"], tag))
            text = git("show", "%s:%s" % (tag, page), binary=True)
            (out / page).parent.mkdir(parents=True, exist_ok=True)
            (out / page).write_bytes(text)
            pages[page] = {"product": product["name"], "tag": tag}
            for linked in linked_docs_files(page, text.decode("utf-8", "replace")):
                if linked in at_tag:
                    (out / linked).parent.mkdir(parents=True, exist_ok=True)
                    (out / linked).write_bytes(git("show", "%s:%s" % (tag, linked), binary=True))
                    files[linked] = tag
        # The product's own nav entries, from its tag (#2302).
        merge_nav(nav, read_nav(git("show", "%s:mkdocs.yml" % tag)), lambda p, g=product["pages"]: matches(p, g),
                  where="%s (%s)" % (product["name"], tag))
    hidden = {}
    for product in manifest["products"]:
        if product.get("unreleased"):
            nav, gone = hide_unreleased(out, product, nav, pages)
            hidden[product["name"]] = sorted(gone)
    missing = sorted({path for _, item in nav_pages(nav) for path in [_entry(item)[1]]
                      if isinstance(path, str) and not _SCHEME.match(path) and not (out / "docs" / path).is_file()})
    if missing:
        raise ComposeError("the composed nav names page(s) that aren't in the composed tree: %s" % ", ".join(missing))
    (out / "mkdocs.yml").write_text(write_nav(mkdocs_yml, nav), encoding="utf-8")
    # The hook from main: per-page stamps and per-page source links.
    shutil.copy2(HERE / "repo_links.py", out / "tools" / "mkdocs" / "repo_links.py")
    sources = {"site": site, "git_dir": str(git_dir), "pages": pages, "files": files, "hidden": hidden,
               "products": {p["name"]: p["tag"] for p in manifest["products"]}}
    (out / SOURCES).write_text(json.dumps(sources, indent=1, sort_keys=True) + "\n")
    return sources


def main(argv=None):
    ap = argparse.ArgumentParser(description=__doc__.split("\n\n")[0])
    ap.add_argument("--manifest", type=Path, default=MANIFEST)
    ap.add_argument("--out", type=Path, help="folder for the composed tree (replaced); omit to only check --expect-tag")
    ap.add_argument("--expect-tag", default="", help="a just-published release tag the manifest must reflect")
    args = ap.parse_args(argv)
    manifest = json.loads(args.manifest.read_text())
    if not args.out and not args.expect_tag:
        ap.error("give --out, --expect-tag or both")
    if args.out:
        git_dir = Path(git("rev-parse", "--absolute-git-dir").strip())
        sources = compose(manifest, args.out.resolve(), git_dir)
        print("site: %s" % sources["site"])
        for name, tag in sources["products"].items():
            n = sum(1 for v in sources["pages"].values() if v["product"] == name)
            if name in sources["hidden"]:
                print("%-9s %s, unreleased: %d page(s) kept off the site" % (name, tag, len(sources["hidden"][name])))
            else:
                print("%-9s %s, %d page(s)" % (name, tag, n))
    if args.expect_tag:
        stale = stale_product(args.expect_tag, manifest, lambda t: int(git("log", "-1", "--format=%ct", t).strip()))
        if stale:
            print("::error::" + stale)
            return 3
        print("The manifest reflects %s" % args.expect_tag)
    return 0


if __name__ == "__main__":
    sys.exit(main())
