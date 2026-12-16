#!/usr/bin/env python3
"""Compose the docs site from each product's own release (#2158).

The docs site used to show the tree of whichever tag deployed last, so a deploy for one product rolled the others back
(2026-12-16: docs-v4.49.0.x from release/4.49.0 put back pre-1.15.0 Learning pages and an SBN API tutorial older than
plugins-v4.49.0-p1, #2163). This script builds the source tree for the site from ``tools/mkdocs/site-manifest.json``
instead:

1. the ``site`` tag's whole tree (``git archive``): mkdocs.yml with the nav, the core docs, every page no product claims;
2. for each product, every file under ``docs/`` that matches its ``pages`` globs, as of the product's ``tag``, plus the
   files under ``docs/`` those pages link to (pictures, downloads), from the same tag;
3. ``tools/mkdocs/repo_links.py`` from this checkout (main), which stamps every page with the tag it came from and points
   an overlaid page's links to source files at that page's tag;
4. ``compose-sources.json`` at the root of the tree: the stamp map the hook reads, and what ``check_live.py`` checks.

Then ``mkdocs build --strict`` in the output folder builds the site. Usage (in a full clone, so the tags are there)::

    python3 tools/mkdocs/compose_site.py --out /tmp/composed
    (cd /tmp/composed && mkdocs build --strict --site-dir site)

``--expect-tag <tag>`` fails (exit 3) when a published final release of a product is newer than the tag the manifest
names for it: the release forgot its manifest line. Without ``--out`` it only does that check. Pure logic (``product_of``,
``linked_docs_files``, ``stale_product``) is tested in test_compose_site.py.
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
    or later (a docs release that carries the product's pages written after its tag). ``commit_time(tag)`` gives a
    tag's commit time in seconds. Pre-releases and tags of no known product never fail.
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
    return ("%s was published, but tools/mkdocs/site-manifest.json still names %s for %s: the live %s docs stay on "
            "the older release. Update that line in a pull request to main, then run Actions -> Docs site." %
            (tag, named, name, name))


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
    site = manifest["site"]["tag"]
    if out.exists():
        shutil.rmtree(out)
    out.mkdir(parents=True)
    extract_tree(site, out)
    pages, files = {}, {}
    for product in manifest["products"]:
        tag = product["tag"]
        at_tag = set(tag_files(tag))
        chosen = sorted(p for p in at_tag if p.endswith(".md") and matches(p, product["pages"]))
        if not chosen:
            raise SystemExit("%s: no page at %s matches its globs; check site-manifest.json" % (product["name"], tag))
        for page in chosen:
            text = git("show", "%s:%s" % (tag, page), binary=True)
            (out / page).parent.mkdir(parents=True, exist_ok=True)
            (out / page).write_bytes(text)
            pages[page] = {"product": product["name"], "tag": tag}
            for linked in linked_docs_files(page, text.decode("utf-8", "replace")):
                if linked in at_tag:
                    (out / linked).parent.mkdir(parents=True, exist_ok=True)
                    (out / linked).write_bytes(git("show", "%s:%s" % (tag, linked), binary=True))
                    files[linked] = tag
    # The hook from main: per-page stamps and per-page source links.
    shutil.copy2(HERE / "repo_links.py", out / "tools" / "mkdocs" / "repo_links.py")
    sources = {"site": site, "git_dir": str(git_dir), "pages": pages, "files": files,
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
