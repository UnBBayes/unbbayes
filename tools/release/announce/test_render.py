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

    def test_counts_since_an_earlier_release(self):
        # the count scheme (major.features.bugs) ended with 4.48.85; the counts of that last step are still right
        since = render.counts("4.48.85", "4.38.64")
        self.assertEqual(("21", "65", "85"), (since["bugs"], since["bug_first"], since["bug_last"]))

    def test_semver_core_has_no_counts(self):
        """From 4.49.0 the core is plain semver (#1032): {{core}} renders, a count placeholder is an error, not a wrong number."""
        versions = {"unbbayes": "4.49.0", "unbbayes.modules": "4.49.0"}
        self.assertEqual("4.49.0 after 4.48.85", render.render("{{core}} after {{published}}", versions, []))
        with self.assertRaises(KeyError):
            render.render("{{features}} features", versions, [])
        with self.assertRaises(KeyError):
            render.render("{{since_bugs}} fixes", versions, [])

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


class VersionedPagesTest(unittest.TestCase):
    """One frozen what's-new page per release, and an index that lists them (newest first)."""

    RELEASES = ("# comment\n"
                "4.36.50\tNovember 2026\tnovembro de 2026\tOld summary.\tResumo antigo.\n"
                "4.37.57\tDecember 2026\tdezembro de 2026\tNew summary.\tResumo novo.\n")

    def setUp(self):
        self.tmp = tempfile.TemporaryDirectory()
        self.root = Path(self.tmp.name)
        announce = self.root / "tools/release/announce"
        (announce / "templates").mkdir(parents=True)
        (self.root / "tools/release/versions.txt").write_text(VERSIONS, encoding="utf-8")
        (announce / "plugins.tsv").write_text(PLUGINS, encoding="utf-8")
        (announce / "releases.tsv").write_text(self.RELEASES, encoding="utf-8")
        (announce / "templates/page.md").write_text("# What is new in {{core}}\n", encoding="utf-8")
        (announce / "templates/whats-new-index-en.md").write_text(
            "Latest {{core}}: {{latest_summary}}\n\n{{previous_releases}}\n", encoding="utf-8")
        (announce / "templates/whats-new-index-pt.md").write_text("{{core}}: {{latest_summary}}\n{{previous_releases}}\n",
                                                          encoding="utf-8")
        self.outputs = render.OUTPUTS
        render.OUTPUTS = {"page.md": "docs/whats-new/{core}.md", "whats-new-index-en.md": "docs/whats-new/index.md",
                          "whats-new-index-pt.md": "docs/pt/novidades/index.md"}
        self.pages = self.root / "docs/whats-new"
        self.pages.mkdir(parents=True)
        self.frozen = self.pages / "4.36.50.md"
        self.frozen.write_text("frozen, hand edited\n", encoding="utf-8")

    def tearDown(self):
        render.OUTPUTS = self.outputs
        self.tmp.cleanup()

    def run_main(self):
        with redirect_stdout(io.StringIO()):
            return render.main(["--root", str(self.root)])

    def text(self, relative):
        return (self.root / relative).read_text(encoding="utf-8")

    def test_rendering_a_release_leaves_the_earlier_page_untouched(self):
        self.run_main()
        self.assertEqual("frozen, hand edited\n", self.frozen.read_text(encoding="utf-8"))
        self.assertTrue(self.text("docs/whats-new/4.37.57.md").endswith("# What is new in 4.37.57\n"))

    def test_the_index_lists_the_latest_first_and_the_earlier_ones_newest_first(self):
        (self.root / "tools/release/announce/releases.tsv").write_text(
            self.RELEASES + "4.30.40\tMay 2026\tmaio de 2026\tOlder.\tMais antigo.\n", encoding="utf-8")
        self.run_main()
        index = self.text("docs/whats-new/index.md")
        self.assertIn("Latest 4.37.57: New summary.", index)
        self.assertLess(index.index("[4.36.50](4.36.50.md), November 2026: Old summary."),
                        index.index("[4.30.40](4.30.40.md), May 2026: Older."))
        self.assertNotIn("[4.37.57](", index, "the latest is the lead, not a previous release")
        self.assertIn("[4.36.50](4.36.50.md), novembro de 2026: Resumo antigo.", self.text("docs/pt/novidades/index.md"))

    def test_a_future_version_adds_a_page_and_an_index_entry(self):
        self.run_main()
        page = (self.pages / "4.37.57.md").read_text(encoding="utf-8")
        (self.root / "tools/release/versions.txt").write_text(VERSIONS.replace("4.37.57", "4.38.60"), encoding="utf-8")
        (self.root / "tools/release/announce/releases.tsv").write_text(
            self.RELEASES + "4.38.60\tJanuary 2027\tjaneiro de 2027\tNext.\tPróxima.\n", encoding="utf-8")
        self.run_main()
        self.assertEqual(page, (self.pages / "4.37.57.md").read_text(encoding="utf-8"), "earlier page untouched")
        self.assertEqual("frozen, hand edited\n", self.frozen.read_text(encoding="utf-8"))
        self.assertTrue((self.pages / "4.38.60.md").exists())
        index = self.text("docs/whats-new/index.md")
        self.assertIn("Latest 4.38.60: Next.", index)
        self.assertLess(index.index("[4.37.57](4.37.57.md)"), index.index("[4.36.50](4.36.50.md)"))

    def test_a_release_missing_from_releases_tsv_fails(self):
        (self.root / "tools/release/versions.txt").write_text(VERSIONS.replace("4.37.57", "4.38.60"), encoding="utf-8")
        with self.assertRaises(ValueError):
            self.run_main()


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


class ReleasesSummaryTest(unittest.TestCase):
    """The one-line summary of the current release in releases.tsv names the plug-in versions that were
    released with it: a plug-in re-released later (Learning 1.14.11 became 1.14.12, #1834) must not leave
    the old number in the index pages (the Uber TL's review of #1793)."""

    HERE = Path(__file__).parent

    def test_summaries_name_the_released_plugin_versions(self):
        import re
        import set_versions
        versions = set_versions.resolve(set_versions.read_versions(self.HERE / render.RELEASED_VERSIONS))
        core = versions[set_versions.CORE]
        row = [r for r in render.read_releases(self.HERE / render.RELEASES) if r[0] == core][0]
        names = {"Learning": "unbbayes.learning"}
        for summary in (row[3], row[4]):
            for label, artifact in names.items():
                for number in re.findall(label + r" (\d+\.\d+\.\d+)", summary):
                    self.assertEqual(versions[artifact], number, f"{label} in: {summary}")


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
        ("announcement-en.md", "Where to go next:", "Known limits", ["/tutorials/", "/user-guide/", "/project/whats-new/{{core}}/"]),
        ("announcement-pt.md", "Para onde ir agora:", "Limites conhecidos", ["/tutorials/", "/user-guide/", "/pt/novidades/{{core}}/"]),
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
