"""Tests of check_published.py and of the table that links to the published ZIPs (#3344)."""

import sys
import tempfile
import unittest
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
import check_published  # noqa: E402
import render  # noqa: E402


def release(tag, *assets, draft=False, prerelease=False):
    return {"tag_name": tag, "draft": draft, "prerelease": prerelease,
            "assets": [{"name": name, "digest": "sha256:" + sha} for name, sha in assets]}


class ProblemsTest(unittest.TestCase):

    PUBLISHED = {"unbbayes.prs.mebn": ("1.9.0", "mebn-v1.9.0", "aa")}

    def problems(self, *releases, plugins=("unbbayes.prs.mebn",)):
        return check_published.problems(plugins, self.PUBLISHED, check_published.zips(releases))

    def test_right(self):
        self.assertEqual([], self.problems(release("mebn-v1.9.0", ("unbbayes.prs.mebn-1.9.0-dist.zip", "aa")),
                                           release("v1", ("unbbayes.prs.mebn-1.8.0-dist.zip", "bb"), ("unbbayes-1.zip", "cc"))))

    def test_a_newer_version_by_number_not_by_text(self):
        wrong = self.problems(release("mebn-v1.9.0", ("unbbayes.prs.mebn-1.9.0-dist.zip", "aa")),
                              release("mebn-v1.10.0", ("unbbayes.prs.mebn-1.10.0-dist.zip", "bb")))
        self.assertEqual(1, len(wrong), wrong)
        self.assertIn("1.10.0 is published (mebn-v1.10.0)", wrong[0])

    def test_drafts_and_pre_releases_do_not_count(self):
        self.assertEqual([], self.problems(
            release("mebn-v1.9.0", ("unbbayes.prs.mebn-1.9.0-dist.zip", "aa")),
            release("mebn-v2.0.0", ("unbbayes.prs.mebn-2.0.0-dist.zip", "bb"), draft=True),
            release("mebn-v2.1.0", ("unbbayes.prs.mebn-2.1.0-dist.zip", "bb"), prerelease=True)))

    def test_wrong_release_checksum_or_missing_line(self):
        self.assertIn("not on the release mebn-v1.9.0", self.problems(release("v1", ("unbbayes.prs.mebn-1.9.0-dist.zip", "aa")))[0])
        self.assertIn("SHA-256 bb", self.problems(release("mebn-v1.9.0", ("unbbayes.prs.mebn-1.9.0-dist.zip", "bb")))[0])
        self.assertIn("no release has its ZIP", self.problems()[0])
        self.assertIn("has no line", self.problems(release("mebn-v1.9.0", ("unbbayes.prs.mebn-1.9.0-dist.zip", "aa")),
                                                   plugins=("unbbayes.prs.mebn", "unbbayes.learning"))[0])

    def test_one_name_with_two_contents(self):
        wrong = self.problems(release("mebn-v1.9.0", ("unbbayes.prs.mebn-1.9.0-dist.zip", "aa")),
                              release("v1", ("unbbayes.prs.mebn-1.9.0-dist.zip", "bb")))
        self.assertEqual(1, len(wrong), wrong)
        self.assertIn("different contents", wrong[0])

    def test_the_known_old_file_is_let_through_but_not_a_new_one(self):
        published = {"unbbayes.prs.mln": ("1.0.7", "p2", "aa")}
        name = "unbbayes.prs.mln-1.0.7-dist.zip"
        old = [release("p2", (name, "aa")), release("v4.49.0", (name, "bb"))]
        self.assertEqual([], check_published.problems([], published, check_published.zips(old)))
        new = old + [release("v9", (name, "cc"))]
        self.assertEqual(1, len(check_published.problems([], published, check_published.zips(new))))


class PluginLinksTest(unittest.TestCase):

    def test_each_row_links_to_the_published_zip(self):
        published = {"a": ("1.0.1", "a-v1.0.1", "00"), "b": ("2.0", "v4.51.0", "00")}
        self.assertEqual(
            "| Plug-in | Newest version | Tier | Also install |\n|---|---|---|---|\n"
            "| `a` (A) | [1.0.1](https://github.com/UnBBayes/unbbayes/releases/download/a-v1.0.1/a-1.0.1-dist.zip) | supported | — |\n"
            "| `b` | [2.0](https://github.com/UnBBayes/unbbayes/releases/download/v4.51.0/b-2.0-dist.zip) | experimental | `a` |",
            render.render("{{plugin_links}}", {"unbbayes": "4.51.1"},
                          [("a", "supported", [], "A"), ("b", "experimental", ["a"], None)], None, published))

    def test_the_version_alone(self):
        published = {"a": ("1.0.1", "a-v1.0.1", "00")}
        self.assertEqual("A 1.0.1", render.render("A {{published_plugin:a}}", {"unbbayes": "4.51.1"}, [], None, published))
        with self.assertRaises(KeyError):
            render.render("{{published_plugin:b}}", {"unbbayes": "4.51.1"}, [], None, published)

    def test_a_plugin_without_a_published_zip_fails(self):
        with self.assertRaises(KeyError):
            render.plugin_links([("a", "supported", ["b"], None)], {"a": ("1.0", "v1", "00")})

    def test_the_list_is_read_and_a_bad_line_is_refused(self):
        with tempfile.TemporaryDirectory() as tmp:
            path = Path(tmp, "published.tsv")
            path.write_text("# comment\na\t1.0\tv1\t00\n", encoding="utf-8")
            self.assertEqual({"a": ("1.0", "v1", "00")}, render.read_published(path))
            for bad in ("a\t1.0\tv1\n", "a\t1.0\tv1\t00\na\t1.1\tv2\t00\n"):
                path.write_text(bad, encoding="utf-8")
                with self.assertRaises(ValueError):
                    render.read_published(path)


if __name__ == "__main__":
    unittest.main()
