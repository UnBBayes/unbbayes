"""Checks for the roadmap page (tools/mkdocs/roadmap.py, docs/roadmap/roadmap.json).

- roadmap.json holds only the allowed fields, in the right shapes (the repo is public).
- Every release on a roadmap page has an entry in roadmap.json: the pages are rendered from it,
  and no page under docs/project/roadmap/ names a release or issue by hand.
- roadmap.js accepts the same fields and columns as the hook.

Run: python3 -m unittest discover tools/mkdocs
"""
import copy
import tempfile
import re
import unittest
from pathlib import Path

import roadmap

ROOT = Path(__file__).resolve().parents[2]
DOCS = ROOT / "docs"
PAGES = DOCS / "project" / "roadmap"
SCRIPT = DOCS / roadmap.SCRIPT

SAMPLE = {
    "updated": "2026-12-13",
    "generated_from": "portfolio.yaml",
    "source_commit": "abc1234",
    "projects": [{"id": "web", "name": "Web editor"}],
    "releases": [
        {"id": "web-1.0.0", "project": "web", "name": "Web 1.0.0", "column": "Now", "tracking": 974,
         "latest_by": "December 2026"},
        {"id": "web-1.1.0", "project": "web", "name": "Web 1.1.0", "column": "Next", "milestone": "web-1.1"},
        {"id": "web-0.9.0", "project": "web", "name": "Web 0.9.0", "column": "Shipped", "shipped": "November 2026"},
    ],
}


def bad(**change):
    data = copy.deepcopy(SAMPLE)
    rel = data["releases"][0]
    for k, v in change.items():
        if v is None:
            rel.pop(k, None)
        else:
            rel[k] = v
    return data


class SchemaTest(unittest.TestCase):
    def test_committed_file_is_valid(self):
        roadmap.load(DOCS)

    def test_sample_is_valid(self):
        roadmap.validate(SAMPLE)

    def test_rejects_unknown_release_field(self):
        for field in ("captain", "hub", "budget", "target", "notes", "session"):
            with self.subTest(field=field), self.assertRaisesRegex(ValueError, "outside the allowed set"):
                roadmap.validate(bad(**{field: "x"}))

    def test_rejects_unknown_top_field(self):
        data = dict(SAMPLE, budget={"stop_at": 80})
        with self.assertRaisesRegex(ValueError, "unknown top-level"):
            roadmap.validate(data)

    def test_rejects_unknown_project_field(self):
        data = copy.deepcopy(SAMPLE)
        data["projects"][0]["captain"] = "x"
        with self.assertRaises(ValueError):
            roadmap.validate(data)

    def test_rejects_malformed_values(self):
        cases = {
            "column": dict(column="Soon"),
            "tracking": dict(tracking="#974"),
            "latest_by is a day": dict(latest_by="2026-12-14"),
            "no name": dict(name=None),
            "unknown project": dict(project="nope"),
            "shipped on an open release": dict(shipped="December 2026"),
            "bad id": dict(id="Web 1.0"),
        }
        for label, change in cases.items():
            with self.subTest(label), self.assertRaises(ValueError):
                roadmap.validate(bad(**change))

    def test_rejects_shipped_day(self):
        data = copy.deepcopy(SAMPLE)
        data["releases"][2]["shipped"] = "2026-11-30"
        with self.assertRaises(ValueError):
            roadmap.validate(data)

    def test_rejects_bad_updated_and_duplicates(self):
        with self.assertRaises(ValueError):
            roadmap.validate(dict(SAMPLE, updated="Dec 13"))
        data = copy.deepcopy(SAMPLE)
        data["releases"].append(copy.deepcopy(data["releases"][0]))
        with self.assertRaisesRegex(ValueError, "twice"):
            roadmap.validate(data)

    def test_rejects_broken_json(self):
        with tempfile.TemporaryDirectory() as d:
            path = Path(d) / roadmap.DATA
            path.parent.mkdir(parents=True)
            path.write_text('{"updated": "2026-12-13",', encoding="utf-8")
            with self.assertRaises(ValueError):   # json.JSONDecodeError is a ValueError
                roadmap.load(d)


class PageTest(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.data = roadmap.load(DOCS)
        cls.ids = {r["id"] for r in cls.data["releases"]}
        cls.issues = {r["tracking"] for r in cls.data["releases"] if "tracking" in r}

    def test_every_rendered_item_has_an_entry(self):
        for page in sorted(PAGES.glob("*.md")):
            text = page.read_text(encoding="utf-8")
            out = roadmap.fill(text, self.data)
            rows = re.findall(r'<tr data-id="([^"]+)"', out)
            with self.subTest(page=page.name):
                self.assertLessEqual(set(rows), self.ids)
                if roadmap.TABLES_MARK in text:
                    self.assertEqual(sorted(rows), sorted(self.ids), "every release in roadmap.json is shown")

    def test_index_has_the_markers(self):
        text = (PAGES / "index.md").read_text(encoding="utf-8")
        self.assertIn(roadmap.UPDATED_MARK, text)
        self.assertIn(roadmap.TABLES_MARK, text)

    def test_no_release_written_by_hand(self):
        """A release id, issue link or #NNN in a roadmap page would go stale: it must come from roadmap.json."""
        known = {p["id"] for p in self.data["projects"]}
        for page in sorted(PAGES.glob("*.md")):
            text = page.read_text(encoding="utf-8")
            with self.subTest(page=page.name):
                self.assertEqual(re.findall(r"(?<![\w&])#\d+\b", text), [], "issue numbers written by hand")
                self.assertEqual(re.findall(r"/issues/\d+", text), [], "issue links written by hand")
                ids = set(re.findall(r"\b[a-z][a-z-]*-\d+(?:\.\d+)*[a-z0-9.]*\b", text)) - known
                self.assertEqual(sorted(ids - self.ids), [], "release ids not in roadmap.json")
                self.assertEqual(sorted(ids & self.ids), [], "release ids written by hand")

    def test_rendered_html_escapes_names(self):
        data = copy.deepcopy(SAMPLE)
        data["releases"][0]["name"] = "<script>x</script>"
        out = roadmap.render_tables(roadmap.validate(data))
        self.assertNotIn("<script>", out)
        self.assertIn("https://github.com/UnBBayes/unbbayes/issues/974", out)
        self.assertIn("December 2026", out)


class ScriptTest(unittest.TestCase):
    def test_script_matches_the_hook(self):
        js = SCRIPT.read_text(encoding="utf-8")
        fields = re.search(r"RELEASE_FIELDS = \[([^\]]*)\]", js).group(1)
        self.assertEqual(set(re.findall(r'"([^"]+)"', fields)), roadmap.RELEASE_FIELDS)
        columns = re.search(r"COLUMNS = \[([^\]]*)\]", js).group(1)
        self.assertEqual(tuple(re.findall(r'"([^"]+)"', columns)), roadmap.COLUMNS)
        self.assertIn('getAttribute("data-src")', js)


if __name__ == "__main__":
    unittest.main()
