"""Tests of render.py (#406). Run: python3 -m unittest discover tools/release/announce"""

import io
import sys
import tempfile
import unittest
from contextlib import redirect_stdout
from pathlib import Path

sys.path.insert(0, str(Path(__file__).parent))
import render  # noqa: E402

VERSIONS = """# core
unbbayes                     4.37.57
unbbayes.modules             @core
unbbayes.prs.mebn            1.20.18   # comment
unbbayes.learning            1.3.9
"""

PLUGINS = """# comment
unbbayes.prs.mebn\tsupported\t-\tMEBN / PR-OWL
unbbayes.learning\texperimental\tunbbayes.prs.mebn
"""


class CountsTest(unittest.TestCase):

    def test_counts_since_the_previous_release(self):
        self.assertEqual({"features": "15", "feature_first": "23", "feature_last": "37",
                          "bugs": "39", "bug_first": "19", "bug_last": "57"},
                         render.counts("4.37.57", "4.22.18"))

    def test_no_new_features(self):
        c = render.counts("4.22.19", "4.22.18")
        self.assertEqual(("0", "1", "19", "19"), (c["features"], c["bugs"], c["bug_first"], c["bug_last"]))

    def test_rejects_an_older_or_malformed_core(self):
        with self.assertRaises(ValueError):
            render.counts("4.21.20", "4.22.18")
        with self.assertRaises(ValueError):
            render.counts("4.37.57-SNAPSHOT", "4.22.18")


class RenderTest(unittest.TestCase):

    versions = {"unbbayes": "4.37.57", "unbbayes.modules": "4.37.57",
                "unbbayes.prs.mebn": "1.20.18", "unbbayes.learning": "1.3.9"}
    plugins = [("unbbayes.prs.mebn", "supported", [], "MEBN / PR-OWL"),
               ("unbbayes.learning", "experimental", ["unbbayes.prs.mebn"], None)]

    def test_placeholders(self):
        text = ("UnBBayes {{core}} (since {{previous}}): {{features}} features ({{feature_first}}–"
                "{{feature_last}}), {{ bugs }} bugs; MEBN {{plugin:unbbayes.prs.mebn}}.")
        self.assertEqual("UnBBayes 4.37.57 (since 4.22.18): 15 features (23–37), 39 bugs; MEBN 1.20.18.",
                         render.render(text, self.versions, self.plugins))

    def test_counts_since_the_published_release(self):
        versions = {"unbbayes": "4.48.85", "unbbayes.modules": "4.48.85"}
        self.assertEqual("4.38.64: 21 fixes, 65 to 85",
                         render.render("{{published}}: {{since_bugs}} fixes, {{since_bug_first}} to {{since_bug_last}}",
                                       versions, []))

    def test_plugin_table(self):
        self.assertEqual(
            "| Plug-in ZIP | Tier | Also install |\n|---|---|---|\n"
            "| `unbbayes.prs.mebn-1.20.18-dist.zip` (MEBN / PR-OWL) | supported | — |\n"
            "| `unbbayes.learning-1.3.9-dist.zip` | experimental | `unbbayes.prs.mebn` |",
            render.render("{{plugin_table}}", self.versions, self.plugins))

    def test_unknown_placeholder_or_plugin_fails(self):
        for text in ("{{version}}", "{{plugin:unbbayes.nope}}", "{{core:x}}", "{{plugin}}"):
            with self.subTest(text=text), self.assertRaises(KeyError):
                render.render(text, self.versions, self.plugins)

    def test_a_needed_plugin_must_have_a_version(self):
        with self.assertRaises(KeyError):
            render.plugin_table([("unbbayes.learning", "supported", ["unbbayes.nope"], None)], self.versions)

    def test_text_without_placeholders_is_unchanged(self):
        text = "Braces { like } these and {{ unclosed stay."
        self.assertEqual(text, render.render(text, self.versions, self.plugins))


class ReadPluginsTest(unittest.TestCase):

    def test_reads_rows_and_rejects_bad_ones(self):
        with tempfile.TemporaryDirectory() as tmp:
            path = Path(tmp, "plugins.tsv")
            path.write_text(PLUGINS, encoding="utf-8")
            self.assertEqual([("unbbayes.prs.mebn", "supported", [], "MEBN / PR-OWL"),
                              ("unbbayes.learning", "experimental", ["unbbayes.prs.mebn"], None)],
                             render.read_plugins(path))
            path.write_text("unbbayes.prs.mebn\tmaybe\t-\n", encoding="utf-8")
            with self.assertRaises(ValueError):
                render.read_plugins(path)


class MainTest(unittest.TestCase):
    """Writes into a temporary repository with one template, then checks it."""

    def setUp(self):
        self.tmp = tempfile.TemporaryDirectory()
        self.root = Path(self.tmp.name)
        announce = self.root / "tools/release/announce"
        (announce / "templates").mkdir(parents=True)
        (self.root / "tools/release/versions.txt").write_text(VERSIONS, encoding="utf-8")
        (announce / "plugins.tsv").write_text(PLUGINS, encoding="utf-8")
        (announce / "templates/notes.md").write_text("# UnBBayes {{core}}\n", encoding="utf-8")
        (announce / "templates/post.md").write_text("---\ntitle: \"UnBBayes {{core}}\"\n---\n\nText\n",
                                                    encoding="utf-8")
        self.outputs, self.site_outputs = render.OUTPUTS, render.SITE_OUTPUTS
        render.OUTPUTS = {"notes.md": "docs/notes.md"}
        render.SITE_OUTPUTS = {"post.md": "src/content/news/post.md"}
        self.out = self.root / "docs/notes.md"
        self.site = self.root / "site"
        self.post = self.site / "src/content/news/post.md"

    def tearDown(self):
        render.OUTPUTS, render.SITE_OUTPUTS = self.outputs, self.site_outputs
        self.tmp.cleanup()

    def run_main(self, *args):
        stdout = io.StringIO()
        with redirect_stdout(stdout):
            code = render.main(["--root", str(self.root), *args])
        return code, stdout.getvalue()

    def test_check_fails_before_rendering_and_passes_after(self):
        self.assertEqual(1, self.run_main("--check")[0])
        self.assertFalse(self.out.exists(), "--check writes nothing")
        code, printed = self.run_main()
        self.assertEqual(0, code)
        self.assertIn("wrote docs/notes.md", printed)
        text = self.out.read_text(encoding="utf-8")
        self.assertTrue(text.startswith("<!-- Generated by tools/release/announce/render.py from templates/notes.md"))
        self.assertTrue(text.endswith("# UnBBayes 4.37.57\n"))
        self.assertEqual((0, ""), self.run_main("--check"))

    def test_a_new_version_makes_the_rendered_file_stale(self):
        self.run_main()
        (self.root / "tools/release/versions.txt").write_text(VERSIONS.replace("4.37.57", "4.37.58"),
                                                              encoding="utf-8")
        code, printed = self.run_main("--check")
        self.assertEqual(1, code)
        self.assertIn("out of date: docs/notes.md", printed)
        self.run_main()
        self.assertIn("# UnBBayes 4.37.58", self.out.read_text(encoding="utf-8"))

    def test_released_versions_pin_the_pages_while_versions_txt_moves_on(self):
        """#781: after a release, versions.txt holds the next release's numbers; the pages keep the
        published ones, from released-versions.txt, until the next release copies it over."""
        released = self.root / "tools/release/announce" / render.RELEASED_VERSIONS
        released.write_text(VERSIONS, encoding="utf-8")
        self.run_main()
        (self.root / "tools/release/versions.txt").write_text(VERSIONS.replace("4.37.57", "4.37.59"),
                                                              encoding="utf-8")
        self.assertEqual((0, ""), self.run_main("--check"), "a bump in versions.txt alone changes no page")
        self.assertIn("# UnBBayes 4.37.57", self.out.read_text(encoding="utf-8"))
        # publishing the next release copies versions.txt over released-versions.txt
        released.write_text(VERSIONS.replace("4.37.57", "4.37.59"), encoding="utf-8")
        self.assertEqual(1, self.run_main("--check")[0])
        self.run_main()
        self.assertIn("# UnBBayes 4.37.59", self.out.read_text(encoding="utf-8"))

    def test_versions_option_overrides_the_released_file(self):
        (self.root / "tools/release/announce" / render.RELEASED_VERSIONS).write_text(VERSIONS, encoding="utf-8")
        other = self.root / "other-versions.txt"
        other.write_text(VERSIONS.replace("4.37.57", "4.37.60"), encoding="utf-8")
        self.run_main("--versions", str(other))
        self.assertIn("# UnBBayes 4.37.60", self.out.read_text(encoding="utf-8"))

    def test_a_hand_edit_of_the_rendered_file_is_reported(self):
        self.run_main()
        self.out.write_text(self.out.read_text(encoding="utf-8") + "edited\n", encoding="utf-8")
        self.assertEqual(1, self.run_main("--check")[0])

    def test_the_home_site_post_is_rendered_only_with_site(self):
        self.run_main()
        self.assertFalse(self.post.exists(), "no --site, no home-site file")
        self.assertEqual(1, self.run_main("--site", str(self.site), "--check")[0])
        self.run_main("--site", str(self.site))
        text = self.post.read_text(encoding="utf-8")
        # the front matter stays first (Astro reads it only there); the header comes right after it
        self.assertTrue(text.startswith('---\ntitle: "UnBBayes 4.37.57"\n---\n\n<!-- Generated by'), text)
        self.assertTrue(text.endswith("\nText\n"))
        self.assertEqual((0, ""), self.run_main("--site", str(self.site), "--check"))

    def test_links_lists_each_link_once_numbered_and_writes_nothing(self):
        (self.root / "tools/release/announce/templates/notes.md").write_text(
            "<!-- https://ignored.example/in-a-comment -->\n# UnBBayes {{core}}\n"
            "Download: https://github.com/UnBBayes/unbbayes/releases/tag/v{{core}}\n"
            "See [the guide](https://unbbayes.org/unbbayes/user-guide/#known-limits).\n"
            "Again https://github.com/UnBBayes/unbbayes/releases/tag/v{{core}}.\n", encoding="utf-8")
        code, printed = self.run_main("--links")
        self.assertEqual(0, code)
        self.assertFalse(self.out.exists(), "--links writes nothing")
        self.assertEqual(["  1. https://github.com/UnBBayes/unbbayes/releases/tag/v4.37.57",
                          "  2. https://unbbayes.org/unbbayes/user-guide/#known-limits",
                          "2 links"], printed.splitlines())


class LinksTest(unittest.TestCase):

    def test_trailing_punctuation_and_brackets_are_not_part_of_a_link(self):
        self.assertEqual(["https://a.org/x", "https://b.org/y?q=1"],
                         render.links("Go to https://a.org/x. Or (https://b.org/y?q=1), or <https://a.org/x>"))

    def test_html_comments_are_skipped(self):
        self.assertEqual([], render.links("<!-- Draft. See https://a.org/\n over two lines -->"))


class AnnouncementTemplatesTest(unittest.TestCase):
    """Every release announcement ends with "Where to go next" and a known-limits line (#1025, Rommel's rule)."""

    TEMPLATES = Path(__file__).parent / "templates"
    #: (template, heading, known-limits words, links that must be there)
    EXPECTED = [
        ("announcement-en.md", "Where to go next:", "Known limits", ["/tutorials/", "/user-guide/", "/project/whats-new/"]),
        ("announcement-pt.md", "Para onde ir agora:", "Limites conhecidos", ["/tutorials/", "/user-guide/", "/pt/novidades/"]),
    ]
    COMMON = ["https://unbbayes.org/unbbayes/user-guide/#known-limits",
              "https://github.com/UnBBayes/unbbayes/releases/tag/v{{core}}",
              "https://github.com/UnBBayes/unbbayes/issues"]

    def test_each_announcement_has_where_to_go_next_and_known_limits(self):
        for name, heading, limits, docs in self.EXPECTED:
            with self.subTest(name):
                text = (self.TEMPLATES / name).read_text(encoding="utf-8")
                self.assertIn(heading, text)
                self.assertIn(limits, text)
                found = render.links(text)
                for link in self.COMMON + ["https://unbbayes.org/unbbayes" + d for d in docs]:
                    self.assertIn(link, found)


if __name__ == "__main__":
    unittest.main()
