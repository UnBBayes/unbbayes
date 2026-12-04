#!/usr/bin/env python3
# Copyright (C) 2026 UnBBayes contributors. Licensed under the GNU LGPL v3 (see LICENSE.txt).
"""Import the UnBBayes SourceForge wiki into docs/wiki/ as GitHub Markdown (issue #145).

Usage (from the repository root; Python 3.8+, standard library only):

    python3 tools/wiki-import/import_wiki.py            # fetch every page and write docs/wiki/
    python3 tools/wiki-import/import_wiki.py --dry-run  # convert and report, write nothing

What it does:

* lists the pages with the Allura REST API (https://sourceforge.net/rest/p/unbbayes/wiki) and
  fetches each one (Markdown text, attachments, labels, last modification date);
* converts Allura-specific syntax to GitHub Markdown: [TOC], [[img src=...]] and other [[macros]],
  [Page Name] wiki links, "#Heading" without a space, "::lang" code blocks, <code> blocks,
  links to other wiki pages (rewritten to the local .md files, anchors included), links to
  attachments, and links into SVN trunk (rewritten to files of this repository when the file
  exists here: trunk/UnBBayes/<path> -> <path>, trunk/<module>/<path> -> modules/<module>/<path>);
* downloads attachments, and images attached to SourceForge discussions that a page shows, into
  docs/wiki/<page-slug>/;
* writes docs/wiki/<page-slug>.md with a header (source URL, last SourceForge edit, date copied)
  and refreshes the generated index between the markers in docs/wiki/README.md (the rest of that
  file, e.g. the review notes, is kept);
* applies the reviewed one-line fixes listed in tools/wiki-import/fixes.json and reports the
  ones that no longer apply (for example because the page was fixed on SourceForge).

Re-running it is safe: a page whose text and SourceForge date did not change keeps its
"Copied" date, so only real changes show up in `git diff`. Hand edits to the generated pages are
overwritten; record lasting corrections in fixes.json instead.

Frozen pages (issue #150): a page whose file contains FROZEN_MARK was updated by hand for `main`
and is the source of truth. The importer never rewrites it (nor its attachments). It only reports
when the SourceForge page was edited after the date recorded in the file, so the change can be
merged by hand. All 16 pages were frozen in #150.
"""

import argparse
import datetime
import json
import re
import sys
import time
import unicodedata
import urllib.error
import urllib.parse
import urllib.request
from pathlib import Path

SF = "https://sourceforge.net"
USER_AGENT = "unbbayes-wiki-import/1.0 (+https://github.com/UnBBayes/unbbayes)"
HEADER_END = "<!-- end of import header -->"
INDEX_BEGIN = "<!-- BEGIN GENERATED INDEX (tools/wiki-import/import_wiki.py) -->"
INDEX_END = "<!-- END GENERATED INDEX -->"
# A page whose file contains this marker is edited by hand and never overwritten (issue #150).
FROZEN_MARK = "<!-- frozen: edited by hand"

# Allura macros that only make sense on SourceForge: replaced by a pointer to the project page.
SF_MACROS = {
    "project_screenshots": "*Screenshots: see the [SourceForge project page](https://sourceforge.net/projects/{p}/).*",
    "project_admins": "",  # covered by [[members]]
    "members": "*Project members: see the [SourceForge members list](https://sourceforge.net/p/{p}/_members/).*",
    "download_button": "*Downloads: [SourceForge files](https://sourceforge.net/projects/{p}/files/).*",
}


class Report:
    def __init__(self):
        self.warnings = []
        self.sf_links = {}  # page title -> set of links left pointing to SourceForge code/files

    def warn(self, page, msg):
        self.warnings.append(f"{page}: {msg}")


# --------------------------------------------------------------------------- network

def fetch(url, binary=False, retries=4):
    req = urllib.request.Request(url, headers={"User-Agent": USER_AGENT})
    delay = 2
    for attempt in range(retries + 1):
        try:
            with urllib.request.urlopen(req, timeout=60) as resp:
                data = resp.read()
            return data if binary else json.loads(data.decode("utf-8"))
        except (urllib.error.URLError, TimeoutError, ConnectionError) as exc:
            if isinstance(exc, urllib.error.HTTPError) and exc.code == 404:
                raise
            if attempt == retries:
                raise
            print(f"  retrying {url} after {exc}", file=sys.stderr)
            time.sleep(delay)
            delay *= 2


def page_url(project, title):
    return f"{SF}/p/{project}/wiki/{urllib.parse.quote(title, safe='')}/"


# --------------------------------------------------------------------------- slugs

def page_slug(title):
    s = unicodedata.normalize("NFKD", title).encode("ascii", "ignore").decode().lower()
    return re.sub(r"[^a-z0-9]+", "-", s).strip("-") or "page"


def heading_text(md):
    """Plain text of a Markdown heading, roughly as it is rendered."""
    s = re.sub(r"!\[([^\]]*)\]\([^)]*\)", r"\1", md)
    s = re.sub(r"\[((?:\\.|[^\]\\])*)\]\([^)]*\)", r"\1", s)
    s = re.sub(r"<[^>]+>", "", s)
    s = re.sub(r"\\(.)", r"\1", s)
    s = s.replace("*", "").replace("`", "")
    s = re.sub(r"(?<!\w)_+|_+(?!\w)", "", s)
    return s.strip()


def github_anchor(text):
    s = heading_text(text).lower()
    s = re.sub(r"[^\w\- ]", "", s)
    return s.replace(" ", "-")


def allura_anchor(text):
    """Anchor generated by Python-Markdown's toc extension (used by Allura)."""
    s = unicodedata.normalize("NFKD", heading_text(text)).encode("ascii", "ignore").decode()
    s = re.sub(r"[^\w\s-]", "", s).strip().lower()
    return re.sub(r"[-\s]+", "-", s)


# --------------------------------------------------------------------------- block structure

FENCE_RE = re.compile(r"^ {0,3}(`{3,}|~{3,})")
MARKER_RE = re.compile(r"^((?: {4})+|\t+)(?::{2,3}|#!)([\w+#.-]+)\s*$")
HEADING_NOSPACE_RE = re.compile(r"^(#{1,6})(?=[^#\s])")
HEADING_RE = re.compile(r"^(#{1,6})\s+(.*?)\s*$")


def indent_width(line):
    return len(line) - len(line.lstrip(" "))


def split_blocks(text):
    """Split normalized text into [(is_code, [lines])], converting Allura-only code blocks
    (indented blocks starting with ::lang / :::lang, and <code>...</code> blocks) to fences."""
    lines = text.split("\n")
    out = []
    buf = []

    def flush():
        if buf:
            out.append((False, buf[:]))
            buf.clear()

    i = 0
    while i < len(lines):
        line = lines[i]
        m = FENCE_RE.match(line)
        if m:
            fence = m.group(1)
            j = i + 1
            while j < len(lines) and not re.match(r"^ {0,3}" + re.escape(fence[0]) + "{%d,}\\s*$" % len(fence), lines[j]):
                j += 1
            flush()
            out.append((True, lines[i:j + 1]))
            i = j + 1
            continue
        m = MARKER_RE.match(line.expandtabs(4)) if (i == 0 or not lines[i - 1].strip()) else None
        if m:
            lang = m.group(2).lower()
            base = len(m.group(1).expandtabs(4))
            j = i + 1
            body = []
            while j < len(lines):
                ln = lines[j].expandtabs(4)
                if ln.strip() and indent_width(ln) < 4:
                    break
                body.append(ln)
                j += 1
            while body and not body[-1].strip():
                body.pop()
                j -= 1
            cut = min([indent_width(ln) for ln in body if ln.strip()] or [base])
            body = [ln[cut:] if ln.strip() else "" for ln in body]
            flush()
            out.append((True, ["```" + lang] + body + ["```"]))
            i = j
            continue
        if re.match(r"^<code>\s*$", line):
            j = i + 1
            while j < len(lines) and not re.match(r"^\s*</code>\s*$", lines[j]):
                j += 1
            body = lines[i + 1:j]
            while body and not body[-1].strip():
                body.pop()
            while body and not body[0].strip():
                body.pop(0)
            joined = "\n".join(body)
            lang = "java" if re.search(r"\b(public|class|import java)\b", joined) else ""
            flush()
            out.append((True, ["```" + lang] + body + ["```"]))
            i = j + 1
            continue
        buf.append(line)
        i += 1
    flush()
    return out


def fix_headings(lines):
    fixed = []
    for line in lines:
        if HEADING_NOSPACE_RE.match(line):
            line = HEADING_NOSPACE_RE.sub(r"\1 ", line)
        if HEADING_RE.match(line):
            line = re.sub(r"(?<=[^#\s])\s*#+\s*$", "", line)
        fixed.append(line)
    return fixed


def collect_headings(blocks):
    heads = []
    for is_code, lines in blocks:
        if is_code:
            continue
        for line in lines:
            m = HEADING_RE.match(line)
            if m:
                heads.append((len(m.group(1)), m.group(2)))
    return heads


def normalize(text):
    text = text.replace("\r\n", "\n").replace("\r", "\n")
    blocks = split_blocks(text)
    return [(c, l if c else fix_headings(l)) for c, l in blocks]


# --------------------------------------------------------------------------- conversion

class Converter:
    def __init__(self, project, pages, repo_root, report):
        self.project = project
        self.pages = pages  # title -> json
        self.repo_root = repo_root
        self.report = report
        self.slugs = {t: page_slug(t) for t in pages}
        self.blocks = {t: normalize(d["text"]) for t, d in pages.items()}
        self.anchors = {}  # title -> (set of github anchors, {allura anchor: github anchor})
        for t, blocks in self.blocks.items():
            seen, gh, amap = {}, set(), {}
            for _, text in collect_headings(blocks):
                a = github_anchor(text)
                n = seen.get(a, 0)
                seen[a] = n + 1
                a2 = a if n == 0 else f"{a}-{n}"
                gh.add(a2)
                amap.setdefault(allura_anchor(text), a2)
            self.anchors[t] = (gh, amap)

    # -- links

    def map_anchor(self, title, anchor, current):
        anchor = urllib.parse.unquote(anchor)
        gh, amap = self.anchors[title]
        if anchor in gh:
            return anchor
        if anchor in amap:
            return amap[anchor]
        if anchor.lower() in gh:
            return anchor.lower()
        if anchor.startswith("footnote"):
            return anchor
        self.report.warn(current, f"anchor #{anchor} not found in page '{title}'")
        return anchor

    def rewrite_url(self, url, current, downloads):
        """Return (new_url, new_text_if_text_was_the_url) or None to keep the link as is."""
        p = self.project
        url = re.sub(r"^https?://(?=https?://)", "", url)
        m = re.match(r"^\.?/?#(.+)$", url)
        if m:
            return "#" + self.map_anchor(current, m.group(1), current), None
        m = re.match(r"^(?:https?://sourceforge\.net)?/p/%s/wiki/([^/#?]+)/attachment/([^/#?]+)$" % p, url)
        if m:
            title = urllib.parse.unquote(m.group(1))
            if title in self.pages:
                return self.slugs[title] + "/" + m.group(2), urllib.parse.unquote(m.group(2))
        m = re.match(r"^(?:https?://sourceforge\.net)?/p/%s/wiki/([^/#?]+)/?(?:#(.*))?$" % p, url)
        if m:
            title = urllib.parse.unquote(m.group(1))
            anchor = m.group(2)
            if title == "browse_pages":
                return "README.md", "the page index"
            if title in self.pages:
                target = "" if title == current else self.slugs[title] + ".md"
                if anchor:
                    target += "#" + self.map_anchor(title, anchor, current)
                return target or "#", title
            self.report.warn(current, f"link to unknown wiki page '{title}'")
            return None
        m = re.match(r"^https?://sourceforge\.net/p/%s/code/HEAD/tree/trunk/([^#?]*)(?:#l(\d+))?$" % p, url)
        if m:
            svn_path = urllib.parse.unquote(m.group(1))
            if svn_path.startswith("UnBBayes/") or svn_path == "UnBBayes":
                local = svn_path[len("UnBBayes/"):]
            else:
                local = "modules/" + svn_path
            if local and (self.repo_root / local.rstrip("/")).exists():
                rel = "../../" + urllib.parse.quote(local, safe="/")
                if m.group(2):
                    rel += "#L" + m.group(2)
                return rel, local
            self.report.sf_links.setdefault(current, set()).add(url)
            return None
        m = re.match(r"^https?://sourceforge\.net/p/%s/discussion/.*/attachment/([^/#?]+)$" % p, url)
        if m:
            name = urllib.parse.unquote(m.group(1))
            downloads.append((url, name))
            return self.slugs[current] + "/" + urllib.parse.quote(name), name
        return None

    def convert_links(self, s, current, downloads):
        def same(text, url):
            t = text.strip()
            return t == url or urllib.parse.unquote(t) == urllib.parse.unquote(url) or \
                re.sub(r"^https?://(?=https?://)", "", t) == re.sub(r"^https?://(?=https?://)", "", url)

        def md_link(m):
            bang, text, url, title = m.group(1), m.group(2), m.group(3), m.group(4) or ""
            fixed = re.sub(r"^https?://(?=https?://)", "", url)
            res = self.rewrite_url(url, current, downloads)
            if res is None:
                return f"{bang}[{text}]({fixed}{title})"
            new, newtext = res
            if newtext is not None and same(text, url):
                text = newtext
            return f"{bang}[{text}]({new}{title})"

        s = re.sub(r"(!?)\[((?:\\.|[^\]\\])*)\]\(\s*<?([^)\s>]+)>?(\s+\"[^\"]*\")?\s*\)", md_link, s)

        # "< https://... >" is not an autolink; drop the spaces.
        s = re.sub(r"(\w)<\s+(https?://[^\s<>]+)\s*>", r"\1 <\2>", s)
        s = re.sub(r"<\s+(https?://[^\s<>]+)\s*>", r"<\1>", s)
        s = re.sub(r"<(https?://[^\s<>]+)\s+>", r"<\1>", s)

        def autolink(m):
            url = m.group(1)
            res = self.rewrite_url(url, current, downloads)
            if res is None:
                return m.group(0)
            new, newtext = res
            return f"[{newtext or url}]({new})"

        s = re.sub(r"<(https?://[^\s<>]+)>", autolink, s)

        def refdef(m):
            res = self.rewrite_url(m.group(3), current, downloads)
            return m.group(1) + m.group(2) + (res[0] if res else m.group(3))

        s = re.sub(r"^( {0,3}\[[^\]]+\]:)(\s*)(\S+)", refdef, s, flags=re.M)
        # "<[text](url)>" is an Allura habit; GitHub shows the angle brackets.
        s = re.sub(r"<(\[(?:\\.|[^\]\\])*\]\([^)\s]+\))>", r"\1", s)
        return s

    # -- macros and wiki links

    def convert_macros(self, s, current):
        slug = self.slugs[current]
        attachments = {urllib.parse.unquote(a["url"].rsplit("/", 1)[1]) for a in self.pages[current]["attachments"]}

        def macro(m):
            name, args = m.group(1), (m.group(2) or "").strip()
            if name == "img":
                attrs = dict((k, v.strip('"')) for k, v in re.findall(r"(\w+)=(\"[^\"]*\"|\S+)", args))
                src = attrs.get("src", "")
                alt = attrs.get("alt", src)
                if re.match(r"^https?://", src):
                    return f"![{alt}]({src})"
                if src not in attachments:
                    self.report.warn(current, f"image {src} is not an attachment of the page")
                return f"![{alt}]({slug}/{urllib.parse.quote(src)})"
            if name in SF_MACROS:
                return SF_MACROS[name].format(p=self.project)
            self.report.warn(current, f"macro [[{name}]] not converted")
            return f"<!-- SourceForge macro not converted: {m.group(0)} -->"

        s = re.sub(r"\[\[\[?([a-z_]+)(\s[^\[\]]*)?\]\]", macro, s)

        def wikilink(m):
            title = m.group(1)
            if title in self.pages:
                return f"[{title}]({self.slugs[title]}.md)"
            return m.group(0)

        s = re.sub(r"(?<![\]!\\\[])\[([^\[\]\\]+)\](?![\(\[:])", wikilink, s)
        return s

    def toc(self, current):
        heads = collect_headings(self.blocks[current])
        if not heads:
            return ""
        top = min(level for level, _ in heads)
        seen, items = {}, []
        for level, text in heads:
            a = github_anchor(text)
            n = seen.get(a, 0)
            seen[a] = n + 1
            a = a if n == 0 else f"{a}-{n}"
            items.append("  " * (level - top) + f"- [{heading_text(text)}](#{a})")
        return "**Contents**\n\n" + "\n".join(items) + "\n"

    def convert(self, title):
        downloads = []
        out = []
        for is_code, lines in self.blocks[title]:
            if is_code:
                out.append("\n".join(lines))
                continue
            s = "\n".join(lines)
            s = re.sub(r"^[ \t]*\[TOC\][ \t]*$", lambda m: self.toc(title), s, flags=re.M)
            s = self.convert_macros(s, title)
            s = self.convert_links(s, title, downloads)
            # A link reference definition cannot interrupt a paragraph in GitHub Markdown.
            s = re.sub(r"(?<=\S)\n( {0,3}\[[^\]]+\]:\s*\S+)", r"\n\n\1", s)
            out.append(s)
        body = "\n".join(out)
        body = re.sub(r"\n{4,}", "\n\n\n", body).strip("\n") + "\n"
        return body, downloads


# --------------------------------------------------------------------------- output

def apply_fixes(body, title, fixes, report, applied):
    for fx in fixes:
        if fx["page"] != title:
            continue
        if fx["find"] in body:
            body = body.replace(fx["find"], fx["replace"])
            applied.append(fx)
        else:
            report.warn(title, "fix no longer applies (page changed?): " + fx["reason"])
    return body


def header(project, title, data, copied, nfixes):
    mod = data["mod_date"][:10]
    changed = (f"> **Changed here:** {nfixes} correction(s) from tools/wiki-import/fixes.json, listed in "
               "[the review notes](README.md#review-notes).  \n") if nfixes else ""
    return (
        "<!-- Imported from the UnBBayes SourceForge wiki by tools/wiki-import/import_wiki.py (issue #145).\n"
        "     Re-running the importer overwrites this file: record lasting corrections in\n"
        "     tools/wiki-import/fixes.json. -->\n"
        f"> **Source:** [{title}]({page_url(project, title)}) on the UnBBayes SourceForge wiki  \n"
        f"> **Last edited on SourceForge:** {mod}  \n"
        f"> **Copied:** {copied}  \n"
        f"{changed}"
        "> **Licence:** see [the wiki index](README.md#licence).\n"
        f"{HEADER_END}\n\n"
    )


def existing_state(path):
    if not path.exists():
        return (None, None), None
    text = path.read_text(encoding="utf-8")
    m = re.search(r"\*\*Copied:\*\* (\d{4}-\d{2}-\d{2})", text)
    mm = re.search(r"\*\*Last edited on SourceForge:\*\* (\d{4}-\d{2}-\d{2})", text)
    body = text.split(HEADER_END + "\n\n", 1)[-1]
    return (m.group(1) if m else None, mm.group(1) if mm else None), body


def footer(project, title, data, referenced):
    parts = []
    extra = [a for a in data["attachments"] if urllib.parse.unquote(a["url"].rsplit("/", 1)[1]) not in referenced]
    if extra:
        slug = page_slug(title)
        parts.append("\n---\n\n**Attachments of the SourceForge page:**\n")
        for a in extra:
            name = urllib.parse.unquote(a["url"].rsplit("/", 1)[1])
            parts.append(f"- [{name}]({slug}/{urllib.parse.quote(name)}) ({a.get('bytes', '?')} bytes)")
    posts = (data.get("discussion_thread") or {}).get("posts") or []
    if posts:
        parts.append(
            f"\n---\n\n*This page has {len(posts)} comment(s) on SourceForge; they were not copied. "
            f"See [the original page]({page_url(project, title)}).*")
    return ("\n".join(parts) + "\n") if parts else ""


def write_index(out_dir, project, pages, copied_dates, dry_run):
    rows = ["| Page | Last edited on SourceForge | Copied | Attachments |", "|---|---|---|---|"]
    for title in sorted(pages, key=lambda t: (t != "Home", t.lower())):
        d = pages[title]
        slug = page_slug(title)
        rows.append(f"| [{title}]({slug}.md) | {d['mod_date'][:10]} | {copied_dates[title]} | "
                    f"{len(d['attachments']) or ''} |")
    generated = (
        f"{INDEX_BEGIN}\n"
        f"{len(pages)} pages, imported from <https://sourceforge.net/p/{project}/wiki/browse_pages/>.\n\n"
        + "\n".join(rows) + f"\n{INDEX_END}"
    )
    path = out_dir / "README.md"
    if path.exists():
        text = path.read_text(encoding="utf-8")
        if INDEX_BEGIN in text and INDEX_END in text:
            pre, rest = text.split(INDEX_BEGIN, 1)
            post = rest.split(INDEX_END, 1)[1]
            text = pre + generated + post
        else:
            text = text.rstrip("\n") + "\n\n" + generated + "\n"
    else:
        text = f"# UnBBayes wiki\n\n{generated}\n"
    if not dry_run:
        path.write_text(text, encoding="utf-8")


def main(argv=None):
    here = Path(__file__).resolve()
    ap = argparse.ArgumentParser(description=__doc__.split("\n\n")[0])
    ap.add_argument("--project", default="unbbayes", help="SourceForge project (default: unbbayes)")
    ap.add_argument("--repo-root", type=Path, default=here.parents[2],
                    help="repository root, used to decide which SVN links can point to local files")
    ap.add_argument("--out", type=Path, default=None, help="output directory (default: <repo-root>/docs/wiki)")
    ap.add_argument("--fixes", type=Path, default=here.parent / "fixes.json")
    ap.add_argument("--date", default=datetime.date.today().isoformat(), help="'Copied' date for changed pages")
    ap.add_argument("--no-download", action="store_true", help="do not download attachments")
    ap.add_argument("--dry-run", action="store_true", help="convert and report without writing files")
    args = ap.parse_args(argv)
    out_dir = args.out or args.repo_root / "docs" / "wiki"
    report = Report()
    fixes = json.loads(args.fixes.read_text(encoding="utf-8")) if args.fixes.exists() else []

    api = f"{SF}/rest/p/{args.project}/wiki"
    titles = fetch(api)["pages"]
    pages = {}
    for t in titles:
        print(f"fetching {t}")
        pages[t] = fetch(f"{api}/{urllib.parse.quote(t, safe='')}")

    conv = Converter(args.project, pages, args.repo_root.resolve(), report)
    if not args.dry_run:
        out_dir.mkdir(parents=True, exist_ok=True)
    copied_dates, applied = {}, []
    frozen = []
    for t, d in pages.items():
        slug = page_slug(t)
        path = out_dir / f"{slug}.md"
        if path.exists() and FROZEN_MARK in path.read_text(encoding="utf-8"):
            (old_copied, old_mod), _ = existing_state(path)
            copied_dates[t] = old_copied or args.date
            if old_mod != d["mod_date"][:10]:
                report.warn(t, f"frozen page was edited on SourceForge on {d['mod_date'][:10]} "
                               f"(recorded: {old_mod}); merge the change into {path.name} by hand")
            frozen.append(t)
            continue
        body, downloads = conv.convert(t)
        before = len(applied)
        body = apply_fixes(body, t, fixes, report, applied)
        nfixes = len(applied) - before
        referenced = {urllib.parse.unquote(x) for x in re.findall(r"\]\(%s/([^)\s#]+)" % re.escape(slug), body)}
        body += footer(args.project, t, d, referenced)
        (old_copied, old_mod), old_body = existing_state(path)
        copied = args.date
        if old_body == body and old_mod == d["mod_date"][:10] and old_copied:
            copied = old_copied
        copied_dates[t] = copied
        if args.dry_run:
            continue
        path.write_text(header(args.project, t, d, copied, nfixes) + body, encoding="utf-8")
        if args.no_download:
            continue
        files = [(a["url"], urllib.parse.unquote(a["url"].rsplit("/", 1)[1]), a.get("bytes")) for a in d["attachments"]]
        files += [(u, n, None) for u, n in downloads]
        for url, name, size in files:
            target = out_dir / slug / name
            if target.exists() and (size is None or target.stat().st_size == size):
                continue
            target.parent.mkdir(parents=True, exist_ok=True)
            print(f"  downloading {name}")
            target.write_bytes(fetch(url, binary=True))

    write_index(out_dir, args.project, pages, copied_dates, args.dry_run)

    print(f"\n{len(pages) - len(frozen)} pages converted; {len(applied)} fixes from {args.fixes.name} applied; "
          f"{len(frozen)} frozen pages left as they are.")
    if report.sf_links:
        print("\nLinks left pointing to SourceForge SVN (no matching file in this repository):")
        for t in sorted(report.sf_links):
            for u in sorted(report.sf_links[t]):
                print(f"  {t}: {u}")
    if report.warnings:
        print("\nWarnings:")
        for w in report.warnings:
            print("  " + w)
    return 0


if __name__ == "__main__":
    sys.exit(main())
