"""MkDocs hook: render the roadmap page from docs/roadmap/roadmap.json.

The roadmap changes often, so no release is written by hand in the pages.
docs/project/roadmap/index.md holds the policy text and two markers:

- ``<!-- roadmap:updated -->`` becomes "Updated <date>", the file's ``updated`` field;
- ``<!-- roadmap:tables -->`` becomes one Now / Next / Later table per project,
  then a short "Recently shipped" table.

The build fails if roadmap.json is missing or malformed (see ``validate``).
docs/assets/javascripts/roadmap.js draws the same tables again in the browser
from the copy of roadmap.json on the main branch, so the live page stays
current between releases; if that fetch fails, the page keeps what this hook
rendered. Keep the two renderers in step. Tests: tools/mkdocs/test_roadmap.py.

roadmap.json is exported by the maintainers' planning tool; edit the plan, then
export again, rather than editing the file by hand.
"""

import html
import json
import os
import re
from urllib.parse import quote

try:
    from mkdocs.exceptions import PluginError
except ImportError:  # the tests can run without MkDocs
    PluginError = ValueError

REPO = "https://github.com/UnBBayes/unbbayes"
DATA = "roadmap/roadmap.json"   # under docs_dir
SCRIPT = "assets/javascripts/roadmap.js"   # under docs_dir; loaded only on pages with the tables
UPDATED_MARK = "<!-- roadmap:updated -->"
TABLES_MARK = "<!-- roadmap:tables -->"

# The only fields roadmap.json may hold. Anything else fails the build: the repo is public.
TOP_FIELDS = {"updated", "generated_from", "projects", "releases"}
PROJECT_FIELDS = {"id", "name"}
RELEASE_FIELDS = {"id", "project", "name", "column", "tracking", "milestone", "latest_by", "shipped"}
COLUMNS = ("Now", "Next", "Later", "Shipped")
_MONTH = re.compile(r"^(January|February|March|April|May|June|July|August|September|October|"
                    r"November|December) \d{4}$")
_DATE = re.compile(r"^\d{4}-\d{2}-\d{2}$")
_ID = re.compile(r"^[a-z0-9][a-z0-9.\-]*$")


def validate(data):
    """Raise ValueError naming the first problem in a parsed roadmap.json."""
    def need(ok, msg):
        if not ok:
            raise ValueError("roadmap.json: " + msg)

    need(isinstance(data, dict), "the top level must be an object")
    need(not set(data) - TOP_FIELDS, "unknown top-level fields %s" % sorted(set(data) - TOP_FIELDS))
    need(isinstance(data.get("updated"), str) and _DATE.match(data["updated"]),
         "'updated' must be a date, YYYY-MM-DD")
    projects = data.get("projects")
    need(isinstance(projects, list), "'projects' must be a list")
    names = {}
    for p in projects:
        need(isinstance(p, dict) and set(p) == PROJECT_FIELDS, "each project needs exactly id and name: %r" % (p,))
        need(isinstance(p["id"], str) and _ID.match(p["id"]), "bad project id %r" % (p["id"],))
        need(isinstance(p["name"], str) and p["name"].strip(), "project %s has no name" % p["id"])
        need(p["id"] not in names, "project %s is listed twice" % p["id"])
        names[p["id"]] = p["name"]
    releases = data.get("releases")
    need(isinstance(releases, list), "'releases' must be a list")
    seen = set()
    for r in releases:
        need(isinstance(r, dict), "each release must be an object")
        rid = r.get("id")
        need(isinstance(rid, str) and _ID.match(rid), "bad release id %r" % (rid,))
        extra = set(r) - RELEASE_FIELDS
        need(not extra, "release %s has fields outside the allowed set: %s" % (rid, sorted(extra)))
        need(rid not in seen, "release %s is listed twice" % rid)
        seen.add(rid)
        need(r.get("project") in names, "release %s names project %r, which is not in 'projects'"
             % (rid, r.get("project")))
        need(isinstance(r.get("name"), str) and r["name"].strip(), "release %s has no name" % rid)
        need(r.get("column") in COLUMNS, "release %s: column must be one of %s" % (rid, ", ".join(COLUMNS)))
        if "tracking" in r:
            t = r["tracking"]
            need(isinstance(t, int) and not isinstance(t, bool) and t > 0,
                 "release %s: tracking must be an issue number" % rid)
        if "milestone" in r:
            need(isinstance(r["milestone"], str) and r["milestone"].strip(), "release %s: empty milestone" % rid)
        if "latest_by" in r:
            need(r["column"] != "Shipped", "release %s is shipped, so it has no latest_by" % rid)
            need(isinstance(r["latest_by"], str) and _MONTH.match(r["latest_by"]),
                 "release %s: latest_by must be 'Month YYYY'" % rid)
        if r["column"] == "Shipped":
            need(isinstance(r.get("shipped"), str) and _MONTH.match(r["shipped"]),
                 "release %s: shipped must be 'Month YYYY'" % rid)
        else:
            need("shipped" not in r, "release %s is not shipped but has a shipped month" % rid)
    return data


def load(docs_dir):
    with open(os.path.join(docs_dir, DATA), encoding="utf-8") as f:
        return validate(json.load(f))


def _e(text):
    return html.escape(str(text), quote=True)


def _link(r):
    if "tracking" in r:
        n = r["tracking"]
        return '<a href="%s/issues/%d">#%d</a>' % (REPO, n, n)
    if "milestone" in r:
        q = quote('milestone:"%s"' % r["milestone"], safe="!*'()")
        return '<a href="%s/issues?q=%s">milestone %s</a>' % (REPO, _e(q), _e(r["milestone"]))
    return ""


def render_updated(data):
    return '<p id="roadmap-updated">Updated %s</p>' % _e(data["updated"])


def render_summary(data):
    """One sentence made from the data: how many releases are being built, and which projects build more than one."""
    now = [r for r in data["releases"] if r["column"] == "Now"]
    projects = [p for p in data["projects"] if any(r["project"] == p["id"] for r in now)]
    text = "Being built now: %d releases in %d projects." % (len(now), len(projects))
    several = ["%s (%d)" % (p["name"], sum(1 for r in now if r["project"] == p["id"])) for p in projects
               if sum(1 for r in now if r["project"] == p["id"]) > 1]
    if several:
        text += " Building more than one release at once: %s." % ", ".join(several)
    return '<p id="roadmap-summary">%s</p>' % _e(text)


def render_tables(data, src=""):
    """HTML for every project's table and the shipped list. roadmap.js builds the same string."""
    out = ['<div id="roadmap-tables" data-src="%s">' % _e(src), render_summary(data)]
    order = {c: i for i, c in enumerate(COLUMNS)}
    for p in data["projects"]:
        rows = [r for r in data["releases"] if r["project"] == p["id"] and r["column"] != "Shipped"]
        if not rows:
            continue
        rows.sort(key=lambda r: order[r["column"]])   # stable: keeps the file's order inside a column
        out.append('<h2 id="roadmap-%s">%s</h2>' % (_e(p["id"]), _e(p["name"])))
        out.append("<table><thead><tr><th>When</th><th>Release</th><th>Issue</th><th>Latest by</th>"
                   "</tr></thead><tbody>")
        for r in rows:
            out.append('<tr data-id="%s"><td>%s</td><td>%s</td><td>%s</td><td>%s</td></tr>'
                       % (_e(r["id"]), r["column"], _e(r["name"]), _link(r), _e(r.get("latest_by", ""))))
        out.append("</tbody></table>")
    shipped = [r for r in data["releases"] if r["column"] == "Shipped"]
    if shipped:
        names = {p["id"]: p["name"] for p in data["projects"]}
        out.append('<h2 id="roadmap-shipped">Recently shipped</h2>')
        out.append("<table><thead><tr><th>Release</th><th>Project</th><th>Issue</th><th>Shipped</th>"
                   "</tr></thead><tbody>")
        for r in shipped:
            out.append('<tr data-id="%s"><td>%s</td><td>%s</td><td>%s</td><td>%s</td></tr>'
                       % (_e(r["id"]), _e(r["name"]), _e(names[r["project"]]), _link(r), _e(r["shipped"])))
        out.append("</tbody></table>")
    out.append("</div>")
    return "\n".join(out)


def raw_url(config):
    branch = (config.get("extra") or {}).get("source_branch", "main")
    return "https://raw.githubusercontent.com/UnBBayes/unbbayes/%s/docs/%s" % (branch, DATA)


def fill(markdown, data, src=""):
    """The page's Markdown with both markers replaced."""
    return (markdown.replace(UPDATED_MARK, render_updated(data))
                    .replace(TABLES_MARK, render_tables(data, src)))


def on_page_markdown(markdown, page, config, files, **kwargs):
    if UPDATED_MARK not in markdown and TABLES_MARK not in markdown:
        return markdown
    try:
        data = load(config["docs_dir"])
    except (OSError, ValueError) as e:
        raise PluginError("%s: %s" % (page.file.src_uri, e))
    out = fill(markdown, data, raw_url(config))
    if TABLES_MARK in markdown:
        from mkdocs.utils import get_relative_url
        out += '\n\n<script src="%s" defer></script>\n' % get_relative_url(SCRIPT, page.url)
    return out
