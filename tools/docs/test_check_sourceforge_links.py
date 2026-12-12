"""Tests of check_sourceforge_links.py (#1123). Run: python3 -m unittest discover tools/docs"""

import io
import sys
import unittest
from contextlib import redirect_stdout
from pathlib import Path

sys.path.insert(0, str(Path(__file__).parent))
import check_sourceforge_links as cs  # noqa: E402

ROOT = Path(__file__).resolve().parents[2]


def denied(files):
    """The (path, line, url) of every link the real allow-list rejects in ``files``."""
    return [(link.path, link.line, link.url) for link in cs.check(files)[0]]


class FindLinksTest(unittest.TestCase):
    def test_markdown_autolink_and_bare_urls(self):
        text = (
            "See [files](https://sourceforge.net/projects/unbbayes/files/).\n"
            "Or <https://downloads.sourceforge.net/project/unbbayes/x.zip>.\n"
            "Or sourceforge.net/projects/unbbayes, and http://prdownloads.sf.net/unbbayes/y.zip\n"
        )
        urls = [(link.line, link.url) for link in cs.find_links(text, "p.md")]
        self.assertEqual(
            [
                (1, "sourceforge.net/projects/unbbayes/files/"),
                (2, "downloads.sourceforge.net/project/unbbayes/x.zip"),
                (3, "sourceforge.net/projects/unbbayes"),
                (3, "prdownloads.sf.net/unbbayes/y.zip"),
            ],
            urls,
        )

    def test_bare_host_name_in_prose_is_not_a_link(self):
        self.assertEqual([], cs.find_links("It needs access to sourceforge.net. And SF.net too.", "p.md"))

    def test_host_with_scheme_and_no_path_is_a_link(self):
        self.assertEqual(["sourceforge.net"], [l.url for l in cs.find_links("<https://sourceforge.net>", "p.md")])

    def test_other_hosts_are_ignored(self):
        self.assertEqual([], cs.find_links("https://github.com/x and https://notsourceforge.net/x", "p.md"))


class CheckTest(unittest.TestCase):
    def test_new_download_link_fails_with_file_and_line(self):
        page = "# Install\n\nDownload it from [SourceForge](https://sourceforge.net/projects/unbbayes/files/latest/download).\n"
        self.assertEqual(
            [("docs/get-started/install.md", 3, "sourceforge.net/projects/unbbayes/files/latest/download")],
            denied({"docs/get-started/install.md": page}),
        )

    def test_allowed_url_on_another_page_fails(self):
        # The "older versions" folder is allowed on the install page, not on any page.
        page = "Get it from https://sourceforge.net/projects/unbbayes/files/ now.\n"
        self.assertEqual(1, len(denied({"docs/user-guide/new-page.md": page})))

    def test_new_download_link_on_a_wiki_page_fails(self):
        page = "* Download: <https://sourceforge.net/projects/unbbayes/files/UnBBayes%20Plugin%20Framework/Core/x.zip/download>\n"
        self.assertEqual(1, len(denied({"docs/wiki/using-unbbayes-as-api.md": page})))

    def test_allowed_link_passes(self):
        page = "Older versions, up to 4.22.18 (2020), are on [SourceForge](https://sourceforge.net/projects/unbbayes/files/).\n"
        self.assertEqual([], denied({"docs/get-started/install.md": page}))

    def test_third_party_jpf_site_passes(self):
        page = "UnBBayes loads plug-ins with the [Java Plugin Framework (JPF)](http://jpf.sourceforge.net/).\n"
        self.assertEqual([], denied({"docs/developer/plugins.md": page}))

    def test_wiki_source_lines_pass_by_pattern(self):
        page = (
            "<!-- frozen -->\n\n# A new page\n"
            "> **Source:** [A new page](https://sourceforge.net/p/unbbayes/wiki/A%20new%20page/) on the wiki  \n"
        )
        self.assertEqual([], denied({"docs/wiki/a-new-page.md": page}))

    def test_wiki_page_link_outside_a_source_line_fails(self):
        page = "See [the wiki](https://sourceforge.net/p/unbbayes/wiki/A%20new%20page/) for more.\n"
        self.assertEqual(1, len(denied({"docs/wiki/a-new-page.md": page})))

    def test_source_line_outside_the_wiki_fails(self):
        page = "> **Source:** [Page](https://sourceforge.net/p/unbbayes/wiki/Page/) on the wiki\n"
        self.assertEqual(1, len(denied({"docs/user-guide/page.md": page})))

    def test_history_pages_pass(self):
        page = "Download [4.22.18](https://sourceforge.net/projects/unbbayes/files/latest/download).\n"
        self.assertEqual([], denied({"docs/project/sourceforge/files.md": page}))
        self.assertEqual([], denied({"docs/project/sourceforge/old/news.md": page}))

    def test_unused_exact_entry_is_reported(self):
        allow = (cs.Allow(paths=("README.md",), url=r"sourceforge\.net/x", reason="test"),)
        self.assertEqual(([], list(allow)), cs.check({"README.md": "no links"}, allow))

    def test_unused_pattern_entry_is_not_reported(self):
        allow = (cs.Allow(paths=("README.md",), url=r".*", reason="test", exact=False),)
        self.assertEqual(([], []), cs.check({"README.md": "no links"}, allow))

    def test_every_entry_has_a_reason(self):
        for entry in cs.ALLOW:
            self.assertTrue(entry.reason.strip(), entry)


class RepositoryTest(unittest.TestCase):
    def test_current_tree_passes(self):
        out = io.StringIO()
        with redirect_stdout(out):
            status = cs.main(["--root", str(ROOT)])
        self.assertEqual(0, status, out.getvalue())

    def test_scans_readme_mkdocs_and_docs(self):
        files = cs.read_files(ROOT)
        self.assertIn("README.md", files)
        self.assertIn("mkdocs.yml", files)
        self.assertIn("docs/wiki/home.md", files)


if __name__ == "__main__":
    unittest.main()
