#!/usr/bin/env python3
"""After a deploy, check that the live docs site is the composed site that was built (#2158).

For every page a manifest product ships (``compose-sources.json``, written by compose_site.py) and every other page of
the site outside the frozen archives (``project/sourceforge/``, ``wiki/``), the live page must answer 200 and its main
text (the ``<article>`` of the Material theme) must equal the text of the page just built. When the live page carries the
``unbbayes-docs-source`` stamp (repo_links.py), it must name the same product and tag as the built one. A product that
regressed, a deploy that was cancelled or never ran, or a page that is missing all fail the run, so nothing goes
unnoticed (2026-12-16: the release run of docs-v4.49.0.3 was cancelled and the site silently kept the old pages).

The published list of plug-ins, ``plugins.json`` (#4065), must be the built one, character by character: UnBBayes reads it.
When the built site has none, it isn't checked.

GitHub Pages caches pages for up to 10 minutes, so pages that do not match yet are fetched again, with a query string
that skips the cache, until ``--wait`` seconds have passed. ``--wait 0`` checks once: on a site that was not rebuilt
from the manifest it lists every page that is not the release the manifest names.

Usage, in the composed tree after ``mkdocs build --site-dir site``::

    python3 tools/mkdocs/check_live.py --tree /tmp/composed --base https://unbbayes.org/unbbayes/ --wait 900

Exit 0 when every page matches, 1 otherwise. Pure logic (``page_url``, ``main_text``, ``stamp``, ``pages_to_check``) is
tested in test_check_live.py.
"""
import argparse
import fnmatch
import html
import json
import re
import sys
import time
import urllib.error
import urllib.request
from concurrent.futures import ThreadPoolExecutor
from pathlib import Path

PLUGIN_LIST = "plugins.json"
SKIP = ("docs/project/sourceforge/*", "docs/wiki/*")
_ARTICLE = re.compile(r'<article class="md-content__inner[^"]*">(.*?)</article>', re.S)
_STAMP = re.compile(r'<meta name="unbbayes-docs-source" content="([^"]*)">')
_TAG = re.compile(r"<[^>]+>")
_SPACE = re.compile(r"\s+")


def page_url(base, page):
    """The live URL of a repository page path (``docs/tutorials/sbn.md`` -> ``<base>tutorials/sbn/``)."""
    rel = page[len("docs/"):-len(".md")]
    if rel == "index" or rel.endswith("/index") or rel.endswith("/README"):
        rel = rel.rsplit("/", 1)[0] if "/" in rel else ""
    return base.rstrip("/") + "/" + (rel + "/" if rel else "")


def built_file(site_dir, page):
    """The built HTML file of a repository page path, in ``site_dir``."""
    url = page_url("", page).lstrip("/")
    return Path(site_dir) / url / "index.html"


def main_text(page_html):
    """The page's main text: the article's text without tags, whitespace collapsed; '' when there is no article."""
    m = _ARTICLE.search(page_html)
    if not m:
        return ""
    return _SPACE.sub(" ", html.unescape(_TAG.sub(" ", m.group(1)))).strip()


def stamp(page_html):
    """The page's ``unbbayes-docs-source`` stamp (``"plugins plugins-v4.49.0-p1"``), or None."""
    m = _STAMP.search(page_html)
    return m.group(1) if m else None


def pages_to_check(tree):
    """Every Markdown page of the composed tree, without the frozen archives, sorted."""
    pages = [p.relative_to(tree).as_posix() for p in Path(tree, "docs").rglob("*.md")]
    return sorted(p for p in pages if not any(fnmatch.fnmatchcase(p, s) for s in SKIP))


def fetch(url):
    """(status, body) of a GET, never raising on an HTTP error."""
    req = urllib.request.Request(url, headers={"User-Agent": "unbbayes-docs-check"})
    try:
        with urllib.request.urlopen(req, timeout=30) as r:
            return r.status, r.read().decode("utf-8", "replace")
    except urllib.error.HTTPError as e:
        return e.code, ""
    except Exception as e:  # network trouble counts as a failed page, with the reason
        return 0, str(e)


def compare(page, url, built_html, bust):
    """(ok, detail) for one page: live status, stamp and main text against the built page."""
    status, body = fetch(url + ("?check=%d" % bust if bust else ""))
    if status != 200:
        return False, "HTTP %s" % status
    want, got = stamp(built_html), stamp(body)
    if got is not None and got != want:
        return False, "live is %s, built is %s" % (got, want)
    if main_text(body) != main_text(built_html):
        return False, "live text differs from the built page (live stamp: %s, built: %s)" % (got or "none", want)
    return True, want or "matches"


def compare_list(url, built, bust):
    """(ok, detail) for the published list of plug-ins: the live file against the built one."""
    status, body = fetch(url + ("?check=%d" % bust if bust else ""))
    if status != 200:
        return False, "HTTP %s" % status
    return (True, "matches") if body == built else (False, "the live list differs from the built one")


def check(tree, base, wait, workers=8):
    """Check every page; return {page: (ok, detail, url)}. Pages that fail are retried until ``wait`` seconds pass."""
    tree = Path(tree)
    site_dir = tree / "site"
    todo = {}
    for page in pages_to_check(tree):
        f = built_file(site_dir, page)
        if f.exists():  # a page MkDocs did not render (excluded, not a page) is not checked
            todo[page] = f.read_text()
    plugin_list = site_dir / PLUGIN_LIST
    if plugin_list.exists():
        todo[PLUGIN_LIST] = plugin_list.read_text(encoding="utf-8")
    results, deadline, bust = {}, time.time() + wait, 0
    urls = {p: base.rstrip("/") + "/" + p if p == PLUGIN_LIST else page_url(base, p) for p in todo}
    while True:
        with ThreadPoolExecutor(workers) as pool:
            futures = {p: pool.submit(compare_list, urls[p], todo[p], bust) if p == PLUGIN_LIST
                       else pool.submit(compare, p, urls[p], todo[p], bust) for p in todo}
        for p, fut in futures.items():
            ok, detail = fut.result()
            results[p] = (ok, detail, urls[p])
        todo = {p: todo[p] for p in todo if not results[p][0]}
        if not todo or time.time() >= deadline:
            return results
        time.sleep(60)
        bust = int(time.time())


def main(argv=None):
    ap = argparse.ArgumentParser(description=__doc__.split("\n\n")[0])
    ap.add_argument("--tree", required=True, help="the composed tree, built into <tree>/site")
    ap.add_argument("--base", default="https://unbbayes.org/unbbayes/")
    ap.add_argument("--wait", type=int, default=0, help="seconds to keep retrying pages that do not match yet")
    args = ap.parse_args(argv)
    sources = json.loads(Path(args.tree, "compose-sources.json").read_text())
    results = check(args.tree, args.base, args.wait)
    owner = {p: v["product"] for p, v in sources["pages"].items()}
    by_product = {}
    for p, (ok, _, _) in results.items():
        name = owner.get(p, "site")
        tag = sources["products"].get(name, sources["site"])
        n_ok, n = by_product.get((name, tag), (0, 0))
        by_product[(name, tag)] = (n_ok + ok, n + 1)
    for (name, tag), (n_ok, n) in sorted(by_product.items()):
        print("%-4s %-9s %-20s %d of %d page(s) live and matching" % (
            "PASS" if n_ok == n else "FAIL", name, tag, n_ok, n))
    bad = sorted(p for p, r in results.items() if not r[0])
    for p in bad:
        print("::error::%s (%s): %s" % (p, results[p][2], results[p][1]))
    return 1 if bad else 0


if __name__ == "__main__":
    sys.exit(main())
