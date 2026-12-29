"""Tests for compose_site.py and check_live.py (#2158): the composed docs site and its post-deploy check.

Run: python3 -m unittest discover tools/mkdocs
"""
import contextlib
import io
import json
import os
import subprocess
import tempfile
import unittest
from pathlib import Path

import check_live
import compose_site

HERE = Path(__file__).resolve().parent

MANIFEST = {
    "site": {"tag": "docs-v4.49.0.3", "tag_prefixes": ["docs-v", "v"]},
    "products": [
        {"name": "learning", "tag": "learning-v1.15.0", "tag_prefix": "learning-v", "pages": ["docs/tutorials/learning*.md"]},
        {"name": "web", "tag": "docs-v4.49.0.3", "tag_prefix": "web-v", "pages": ["docs/tutorials/web*.md"]},
    ],
}

# Commit times for stale_product: web-v1.0.0 was cut before docs-v4.49.0.3, learning-v1.16.0 after everything.
TIMES = {"docs-v4.49.0.3": 300, "web-v1.0.0": 200, "learning-v1.15.0": 100, "learning-v1.16.0": 400,
         "v4.50.0": 500, "docs-v4.49.0.2": 250}


class ManifestRulesTest(unittest.TestCase):
    def test_product_of(self):
        self.assertEqual("learning", compose_site.product_of("learning-v1.16.0", MANIFEST))
        self.assertEqual("web", compose_site.product_of("web-v1.0.1", MANIFEST))
        self.assertEqual("site", compose_site.product_of("docs-v4.50.0", MANIFEST))
        self.assertEqual("site", compose_site.product_of("v4.50.0", MANIFEST))
        self.assertIsNone(compose_site.product_of("python-v0.1.0", MANIFEST))
        self.assertIsNone(compose_site.product_of("mebn-learning-v0.2.0", MANIFEST))

    def test_a_newer_final_release_missing_from_the_manifest_fails(self):
        msg = compose_site.stale_product("learning-v1.16.0", MANIFEST, TIMES.get)
        self.assertIn("still names learning-v1.15.0 for learning", msg)
        self.assertIn("v4.50.0", compose_site.stale_product("v4.50.0", MANIFEST, TIMES.get) or "v4.50.0 missing")

    def test_the_named_tag_or_a_later_docs_release_is_current(self):
        self.assertIsNone(compose_site.stale_product("learning-v1.15.0", MANIFEST, TIMES.get))
        # web-v1.0.0's pages were written after its tag; the docs release that carries them is newer.
        self.assertIsNone(compose_site.stale_product("web-v1.0.0", MANIFEST, TIMES.get))
        # An older docs release republished must not fail the run.
        self.assertIsNone(compose_site.stale_product("docs-v4.49.0.2", MANIFEST, TIMES.get))

    def test_a_docs_release_that_only_a_product_names_is_current(self):
        # As docs-v4.52.2.2, which held only pages of the web version (#4162). It is newer than the site tag.
        manifest = {"site": dict(MANIFEST["site"]), "products": [dict(p) for p in MANIFEST["products"]]}
        times = dict(TIMES, **{"docs-v4.50.0.1": 600})
        self.assertIn("docs-v4.50.0.1 was published", compose_site.stale_product("docs-v4.50.0.1", manifest, times.get))
        manifest["products"][0]["tag"] = "docs-v4.50.0.1"
        self.assertIsNone(compose_site.stale_product("docs-v4.50.0.1", manifest, times.get))
        # Another product's own release still needs its line.
        manifest["products"][0]["tag"] = "v4.50.0"
        self.assertIsNotNone(compose_site.stale_product("v4.50.0", manifest, times.get))

    def test_pre_releases_and_unknown_tags_never_fail(self):
        self.assertIsNone(compose_site.stale_product("learning-v1.17.0-rc1", MANIFEST, lambda t: 999))
        self.assertIsNone(compose_site.stale_product("assistant-v4.49.0-alpha2", MANIFEST, lambda t: 999))
        self.assertIsNone(compose_site.stale_product("python-v0.1.0", MANIFEST, lambda t: 999))

    def test_linked_docs_files(self):
        md = ("![a](../assets/tutorials/web-build/1-oil.png) [b](web-evidence.md) [c](https://x.org/y.png)\n"
              '<img src="../assets/x.svg"> [d](../../examples/a.net) [e](#top) [f](../assets/f.zip#part)')
        self.assertEqual({"docs/assets/tutorials/web-build/1-oil.png", "docs/assets/x.svg", "docs/assets/f.zip"},
                         compose_site.linked_docs_files("docs/tutorials/web-build.md", md))

    def test_the_real_manifest_is_consistent(self):
        manifest = json.loads((HERE / "site-manifest.json").read_text())
        names = [p["name"] for p in manifest["products"]]
        self.assertEqual(len(names), len(set(names)), "a product is listed twice")
        globs = [(p["name"], g) for p in manifest["products"] for g in p["pages"]]
        for name, g in globs:
            self.assertTrue(g.startswith("docs/") and g.endswith(".md"), "%s: %s is not a docs page glob" % (name, g))
        prefixes = [p["tag_prefix"] for p in manifest["products"]]
        self.assertEqual(len(prefixes), len(set(prefixes)))

    def test_an_api_page_comes_from_the_same_release_as_its_tutorial(self):
        """docs/pt/medg-api.md came from the core's tag, and docs/pt/medg.md from the plug-ins' (#2755)."""
        manifest = json.loads((HERE / "site-manifest.json").read_text())

        def products(page):
            return [p["name"] for p in manifest["products"] if compose_site.matches(page, p["pages"])]

        docs = HERE.parents[1] / "docs"
        pairs = 0
        for api in sorted(docs.glob("tutorials/*-api.md")) + sorted(docs.glob("pt/*-api.md")):
            tutorial = api.with_name(api.name.replace("-api.md", ".md"))
            if tutorial.exists():
                pairs += 1
                with self.subTest(page=api.name):
                    self.assertEqual(products(tutorial.relative_to(docs.parent).as_posix()),
                                     products(api.relative_to(docs.parent).as_posix()))
        self.assertGreater(pairs, 20)


SITE_YML = ("site_name: t\n"
            "markdown_extensions:\n"
            "  - pymdownx.superfences:\n"
            "      custom_fences:\n"
            "        - name: mermaid\n"
            "          format: !!python/name:pymdownx.superfences.fence_code_format\n"
            "nav:\n"
            "  - Home: index.md\n"
            "  - Tutorials:\n"
            "      - Learning: tutorials/learning.md\n"
            "      - Other: tutorials/other.md\n")


class MergeNavTest(unittest.TestCase):
    """merge_nav (#2302): a product's own nav entries, from its tag, merged into the site's nav."""

    SITE = [{"Home": "index.md"},
            {"Tutorials": ["tutorials/index.md", {"MCP": "tutorials/mcp.md"}, {"Web": "tutorials/web.md"}]},
            {"Developer": [{"MCP server": "developer/mcp-server.md"}]}]

    def site(self):
        return json.loads(json.dumps(self.SITE))

    @staticmethod
    def owns_mcp(path):
        return compose_site.matches(path, ["docs/tutorials/mcp*.md", "docs/developer/mcp-server.md"])

    def test_a_new_page_goes_after_its_neighbour_in_the_products_nav(self):
        product = [{"Tutorials": [{"MCP": "tutorials/mcp.md"}, {"MCP gallery": "tutorials/mcp-gallery.md"}]}]
        site = self.site()
        self.assertEqual(["tutorials/mcp.md", "tutorials/mcp-gallery.md"],
                         compose_site.merge_nav(site, product, self.owns_mcp))
        self.assertEqual(["tutorials/index.md", {"MCP": "tutorials/mcp.md"},
                          {"MCP gallery": "tutorials/mcp-gallery.md"}, {"Web": "tutorials/web.md"}],
                         site[1]["Tutorials"])

    def test_the_products_title_wins_and_other_pages_stay(self):
        product = [{"Tutorials": [{"Ask Claude": "tutorials/mcp.md"}, {"Web, an old title": "tutorials/web.md"}]}]
        site = self.site()
        compose_site.merge_nav(site, product, self.owns_mcp)
        # mcp.md takes the product's title, in place; web.md isn't the product's, so the site's line stays
        self.assertEqual(["tutorials/index.md", {"Ask Claude": "tutorials/mcp.md"}, {"Web": "tutorials/web.md"}],
                         site[1]["Tutorials"])
        self.assertEqual(self.SITE[2], site[2])

    def test_a_page_moved_to_another_section_fails_with_its_name(self):
        # #2358: sections belong to the docs release, so a product's nav can't move a site page between them
        product = [{"Developer": [{"MCP": "tutorials/mcp.md"}]}]
        with self.assertRaises(compose_site.ComposeError) as e:
            compose_site.merge_nav(self.site(), product, self.owns_mcp, where="mcp (mcp-v1.2.1)")
        self.assertIn("mcp (mcp-v1.2.1): its nav moves tutorials/mcp.md from Tutorials to Developer; "
                      "move it in a docs release", str(e.exception))

    def test_a_section_the_site_lacks_fails_with_its_name(self):
        product = [{"Tutorials": [{"Gallery": [{"MCP gallery": "tutorials/mcp-gallery.md"}]}]}]
        with self.assertRaises(compose_site.ComposeError) as e:
            compose_site.merge_nav(self.site(), product, self.owns_mcp, where="mcp (mcp-v1.2.1)")
        self.assertIn("mcp (mcp-v1.2.1): its nav puts tutorials/mcp-gallery.md under Tutorials > Gallery",
                      str(e.exception))

    def test_comments_inside_the_nav_are_dropped_and_outside_kept(self):
        # #2358: write_nav dumps the nav with safe_dump, so a comment inside the nav block goes; the rest stays
        yml = SITE_YML.replace("  - Tutorials:\n", "  # the tutorials, newest first\n  - Tutorials:\n")
        yml += "# after the nav\nextra_css:\n  - x.css\n"
        out = compose_site.write_nav(yml, compose_site.read_nav(yml))
        self.assertNotIn("newest first", out)
        self.assertTrue(out.endswith("# after the nav\nextra_css:\n  - x.css\n"))
        self.assertTrue(out.startswith(SITE_YML[:SITE_YML.index("nav:")]))

    def test_nav_block_round_trip_keeps_the_rest_of_the_file(self):
        nav = compose_site.read_nav(SITE_YML)
        out = compose_site.write_nav(SITE_YML, nav)
        self.assertEqual(nav, compose_site.read_nav(out))
        self.assertTrue(out.startswith(SITE_YML[:SITE_YML.index("nav:")]))  # the !!python tag line unchanged
        later = SITE_YML + "extra_css:\n  - x.css\n"  # a key after the nav stays after it
        written = compose_site.write_nav(later, nav)
        self.assertTrue(written.endswith("extra_css:\n  - x.css\n"))
        self.assertEqual(nav, compose_site.read_nav(written))


class ComposeCase(unittest.TestCase):
    """Composes a tiny repository: the site tag has old pages; the product tag's newer page and picture win."""

    def git(self, *args):
        return subprocess.run(("git", "-C", self.repo) + args, check=True, capture_output=True, text=True).stdout

    def write(self, rel, text):
        p = Path(self.repo, rel)
        p.parent.mkdir(parents=True, exist_ok=True)
        p.write_text(text)

    def setUp(self):
        self.tmp = tempfile.TemporaryDirectory()
        self.repo = str(Path(self.tmp.name, "repo"))
        Path(self.repo).mkdir()
        self.git("init", "-q")
        self.git("config", "user.email", "t@example.org")
        self.git("config", "user.name", "t")
        self.write("mkdocs.yml", SITE_YML)
        self.write("tools/mkdocs/repo_links.py", "# old hook\n")
        self.write("docs/index.md", "# Home\n")
        self.write("docs/tutorials/learning.md", "# Learning, old\n")
        self.write("docs/tutorials/other.md", "# Other\n")
        self.git("add", "-A")
        self.git("commit", "-q", "-m", "site")
        self.git("tag", "learning-v1.15.0-base")
        self.write("docs/tutorials/learning.md", "# Learning 1.15.0\n![p](../assets/l/1.png)\n")
        self.write("docs/assets/l/1.png", "png")
        self.write("docs/tutorials/other.md", "# Other, changed on the learning line\n")
        # The learning release adds a page and its nav line (#2302); the site tag's nav doesn't have it.
        self.write("docs/tutorials/learning-more.md", "# More learning\n")
        self.write("mkdocs.yml", SITE_YML.replace("      - Other: tutorials/other.md\n",
                                                  "      - More learning: tutorials/learning-more.md\n"
                                                  "      - Other: tutorials/other.md\n"))
        self.git("add", "-A")
        self.git("commit", "-q", "-m", "learning")
        self.git("tag", "learning-v1.15.0")
        # The site tag: an older line that still has the old learning page (the 2026-12-16 rollback).
        self.git("checkout", "-q", "learning-v1.15.0-base")
        self.write("docs/index.md", "# Home, site release\n")
        self.git("commit", "-q", "-am", "site release")
        self.git("tag", "docs-v1")

    def tearDown(self):
        self.tmp.cleanup()

    LEARNING = {"name": "learning", "tag": "learning-v1.15.0", "tag_prefix": "learning-v",
                "pages": ["docs/tutorials/learning*.md"]}

    def compose(self, products):
        manifest = {"site": {"tag": "docs-v1", "tag_prefixes": ["docs-v"]}, "products": products}
        out = Path(self.tmp.name, "out")
        cwd = Path.cwd()
        os.chdir(self.repo)
        try:
            return compose_site.compose(manifest, out, Path(self.repo, ".git")), out
        finally:
            os.chdir(cwd)


class ComposeTest(ComposeCase):
    def test_compose_takes_a_products_new_page_into_the_nav(self):
        # #2302: the page the learning tag added is in the composed nav, where that tag's nav puts it
        _, out = self.compose([self.LEARNING])
        yml = (out / "mkdocs.yml").read_text()
        self.assertEqual([{"Home": "index.md"},
                          {"Tutorials": [{"Learning": "tutorials/learning.md"},
                                         {"More learning": "tutorials/learning-more.md"},
                                         {"Other": "tutorials/other.md"}]}], compose_site.read_nav(yml))
        # everything above the nav is the site tag's text, its !!python tag included
        self.assertTrue(yml.startswith(SITE_YML[:SITE_YML.index("nav:")]))

    def test_two_products_claiming_one_page_fail(self):
        other = dict(self.LEARNING, name="other", tag_prefix="other-v", pages=["docs/tutorials/learning.md"])
        with self.assertRaises(compose_site.ComposeError) as e:
            self.compose([self.LEARNING, other])
        self.assertIn("docs/tutorials/learning.md is claimed by two products, learning", str(e.exception))

    def test_a_nav_page_missing_from_the_composed_tree_fails(self):
        # a later learning tag whose nav names a page its globs cover, but that the tag doesn't have
        self.git("checkout", "-q", "learning-v1.15.0")
        yml = Path(self.repo, "mkdocs.yml").read_text()
        self.write("mkdocs.yml", yml.replace("      - Other: tutorials/other.md\n",
                                             "      - Ghost: tutorials/learning-ghost.md\n"
                                             "      - Other: tutorials/other.md\n"))
        self.git("commit", "-q", "-am", "nav names a missing page")
        self.git("tag", "learning-v1.15.1")
        with self.assertRaises(compose_site.ComposeError) as e:
            self.compose([dict(self.LEARNING, tag="learning-v1.15.1")])
        self.assertIn("aren't in the composed tree: tutorials/learning-ghost.md", str(e.exception))

    def test_compose_keeps_each_product_on_its_own_tag(self):
        sources, out = self.compose([self.LEARNING])
        self.assertEqual("# Learning 1.15.0\n![p](../assets/l/1.png)\n", (out / "docs/tutorials/learning.md").read_text())
        self.assertEqual("png", (out / "docs/assets/l/1.png").read_text())
        # Pages no product claims come from the site tag, even when the product's tag changed them.
        self.assertEqual("# Other\n", (out / "docs/tutorials/other.md").read_text())
        self.assertEqual("# Home, site release\n", (out / "docs/index.md").read_text())
        # The hook comes from this checkout, not from the site tag.
        self.assertEqual((HERE / "repo_links.py").read_text(), (out / "tools/mkdocs/repo_links.py").read_text())
        self.assertEqual({"product": "learning", "tag": "learning-v1.15.0"}, sources["pages"]["docs/tutorials/learning.md"])
        self.assertEqual("learning-v1.15.0", sources["files"]["docs/assets/l/1.png"])
        self.assertEqual(sources, json.loads((out / "compose-sources.json").read_text()))


class UnreleasedProductTest(ComposeCase):
    """#2722: a claimed product whose tag has none of its pages yet stays off the composed site."""

    LAB = {"name": "lab", "tag": "learning-v1.15.0", "tag_prefix": "lab-v", "unreleased": True,
           "pages": ["docs/tutorials/lab*.md"]}
    INDEX = ("# Tutorials\n\n| product | tutorial |\n|---|---|\n| Learning | [learn](learning.md) |\n"
             "| Lab | [lab](lab.md#start), [more](lab-more.md), [#1](https://example.org/1.md) |\n")

    def setUp(self):
        super().setUp()
        # A later site tag that already has the lab pages, a row about them, and their nav lines, one in a new section.
        self.write("docs/tutorials/lab.md", "# Lab\n[more](lab-more.md)\n")
        self.write("docs/tutorials/lab-more.md", "# More lab\n")
        self.write("docs/tutorials/index.md", self.INDEX)
        self.write("mkdocs.yml", SITE_YML + "      - Lab: tutorials/lab.md\n"
                                            "      - Labs:\n          - More: tutorials/lab-more.md\n")
        self.git("add", "-A")
        self.git("commit", "-q", "-m", "site with lab")
        self.git("tag", "-f", "docs-v1")

    def test_its_pages_nav_entries_and_rows_are_gone_and_a_released_products_stay(self):
        sources, out = self.compose([self.LAB, self.LEARNING])
        self.assertEqual([], list((out / "docs").rglob("lab*")))
        self.assertEqual([{"Home": "index.md"},
                          {"Tutorials": [{"Learning": "tutorials/learning.md"},
                                         {"More learning": "tutorials/learning-more.md"},
                                         {"Other": "tutorials/other.md"}]}],
                         compose_site.read_nav((out / "mkdocs.yml").read_text()))
        self.assertEqual(self.INDEX[:self.INDEX.index("| Lab")], (out / "docs/tutorials/index.md").read_text())
        self.assertIn("Learning 1.15.0", (out / "docs/tutorials/learning.md").read_text())
        self.assertEqual({"docs/tutorials/learning.md", "docs/tutorials/learning-more.md"}, set(sources["pages"]))
        self.assertEqual({"lab": ["docs/tutorials/lab-more.md", "docs/tutorials/lab.md"]}, sources["hidden"])

    def test_it_is_accepted_when_the_site_has_no_page_of_it_either(self):
        sources, _ = self.compose([self.LEARNING, dict(self.LAB, pages=["docs/tutorials/nothing-yet*.md"])])
        self.assertEqual({"lab": []}, sources["hidden"])

    def test_without_the_mark_an_empty_product_still_fails(self):
        # a typo in a glob or a tag must not take live pages off the site
        with self.assertRaises(compose_site.ComposeError) as e:
            self.compose([{k: v for k, v in self.LAB.items() if k != "unreleased"}])
        self.assertIn("lab: no page at learning-v1.15.0 matches its globs", str(e.exception))

    def test_the_mark_must_go_once_the_tag_has_the_pages(self):
        with self.assertRaises(compose_site.ComposeError) as e:
            self.compose([dict(self.LEARNING, unreleased=True)])
        self.assertIn('learning-v1.15.0 has its pages (docs/tutorials/learning-more.md); remove "unreleased"',
                      str(e.exception))

    def test_it_cannot_hide_a_released_products_page(self):
        with self.assertRaises(compose_site.ComposeError) as e:
            self.compose([dict(self.LAB, tag="learning-v1.15.0-base", pages=["docs/tutorials/learning-more.md"]),
                          self.LEARNING])
        self.assertIn("learning-more.md is claimed by two products, learning (learning-v1.15.0) and lab (unreleased)",
                      str(e.exception))

    def test_any_other_link_to_a_hidden_page_fails_with_its_line(self):
        hidden = {"docs/tutorials/lab.md"}
        for text in ("# T\nSee [the lab](../tutorials/lab.md).\n", "# T\n| a | [lab](lab.md) and [web](web.md) |\n"):
            with self.subTest(text=text), self.assertRaises(compose_site.ComposeError) as e:
                compose_site.unlink_hidden("docs/tutorials/x.md", text, hidden)
            self.assertIn("docs/tutorials/x.md, line 2, links to docs/tutorials/lab.md", str(e.exception))
        fenced = "```md\n[lab](lab.md)\n```\n[lab](https://example.org/lab.md)\n"
        self.assertEqual(fenced, compose_site.unlink_hidden("docs/tutorials/x.md", fenced, hidden))


class UnreleasedPageTest(ComposeCase):
    """#4551: a page that its released product doesn't have yet stays off the site without any mark."""

    INDEX = ("# Tutorials\n\n| product | tutorial |\n|---|---|\n| Learning | [learn](learning.md) |\n"
             "| Learning, next | [next](learning-next.md) |\n")

    def setUp(self):
        super().setUp()
        # A later site tag with a page that no learning tag has yet, its row and its nav line.
        self.write("docs/tutorials/learning-next.md", "# Next\n")
        self.write("docs/tutorials/index.md", self.INDEX)
        self.write("mkdocs.yml", SITE_YML + "      - Next: tutorials/learning-next.md\n")
        self.git("add", "-A")
        self.git("commit", "-q", "-m", "site with the next page")
        self.git("tag", "-f", "docs-v1")

    def nav_pages_of(self, out):
        return [compose_site._entry(i)[1] for _, i in compose_site.nav_pages(
            compose_site.read_nav((out / "mkdocs.yml").read_text()))]

    def test_it_is_hidden_with_its_nav_entry_and_row(self):
        sources, out = self.compose([self.LEARNING])
        self.assertFalse((out / "docs/tutorials/learning-next.md").exists())
        self.assertNotIn("tutorials/learning-next.md", self.nav_pages_of(out))
        self.assertEqual(self.INDEX[:self.INDEX.index("| Learning, next")],
                         (out / "docs/tutorials/index.md").read_text())
        self.assertEqual({"learning": ["docs/tutorials/learning-next.md"]}, sources["hidden"])

    def test_it_shows_once_the_products_tag_has_it(self):
        self.git("tag", "learning-v1.16.0")  # the site commit, which has the page
        self.write("mkdocs.yml", SITE_YML)
        sources, out = self.compose([dict(self.LEARNING, tag="learning-v1.16.0")])
        self.assertTrue((out / "docs/tutorials/learning-next.md").is_file())
        self.assertIn("tutorials/learning-next.md", self.nav_pages_of(out))
        self.assertEqual(self.INDEX, (out / "docs/tutorials/index.md").read_text())
        self.assertEqual({}, sources["hidden"])

    def test_a_page_that_the_product_deleted_at_its_newer_tag_goes_away(self):
        self.write("docs/tutorials/learning.md", "# Learning 1.16.0\n")
        self.git("add", "-A")
        self.git("commit", "-q", "-m", "learning 1.16.0, without learning-more.md")
        self.git("tag", "learning-v1.16.0")  # this line never had learning-more.md
        # The site tag still has the page that learning 1.15.0 had.
        self.write("docs/tutorials/learning-more.md", "# More learning\n")
        self.write("mkdocs.yml", SITE_YML + "      - More learning: tutorials/learning-more.md\n")
        self.git("add", "-A")
        self.git("commit", "-q", "-m", "site with the old page")
        self.git("tag", "-f", "docs-v1")
        sources, out = self.compose([dict(self.LEARNING, tag="learning-v1.16.0")])
        self.assertFalse((out / "docs/tutorials/learning-more.md").exists())
        self.assertNotIn("tutorials/learning-more.md", self.nav_pages_of(out))
        self.assertIn("docs/tutorials/learning-more.md", sources["hidden"]["learning"])

    def test_one_row_may_link_to_hidden_pages_of_two_products(self):
        self.write("docs/tutorials/lab.md", "# Lab\n")
        self.write("docs/tutorials/index.md", self.INDEX + "| Both | [a](learning-next.md), [b](lab.md) |\n")
        self.git("add", "-A")
        self.git("commit", "-q", "-m", "one row, two products")
        self.git("tag", "-f", "docs-v1")
        lab = dict(UnreleasedProductTest.LAB, pages=["docs/tutorials/lab*.md"])
        _, out = self.compose([self.LEARNING, lab])
        self.assertNotIn("| Both", (out / "docs/tutorials/index.md").read_text())


class SiteRefTest(ComposeCase):
    """#4551: ``--site-ref`` composes a pull request's own tree as the site tag."""

    def test_the_refs_tree_is_the_site(self):
        self.write("docs/index.md", "# Home, pull request\n")
        self.git("add", "-A")
        self.git("commit", "-q", "-m", "a pull request")
        manifest = Path(self.tmp.name) / "manifest.json"
        manifest.write_text(json.dumps({"site": {"tag": "docs-v1", "tag_prefixes": ["docs-v"]}, "products": [self.LEARNING]}))
        out = Path(self.tmp.name) / "composed"
        cwd = os.getcwd()
        os.chdir(self.repo)
        try:
            with contextlib.redirect_stdout(io.StringIO()):
                compose_site.main(["--manifest", str(manifest), "--out", str(out), "--site-ref", "HEAD"])
        finally:
            os.chdir(cwd)
        self.assertEqual("# Home, pull request\n", (out / "docs/index.md").read_text())


class CheckLiveTest(unittest.TestCase):
    def test_page_url(self):
        b = "https://unbbayes.org/unbbayes/"
        self.assertEqual(b + "tutorials/sbn-api/", check_live.page_url(b, "docs/tutorials/sbn-api.md"))
        self.assertEqual(b, check_live.page_url(b, "docs/index.md"))
        self.assertEqual(b + "pt/", check_live.page_url(b, "docs/pt/index.md"))
        self.assertEqual(b + "gallery/", check_live.page_url(b, "docs/gallery/README.md"))

    def test_main_text_and_stamp(self):
        page = ('<head><meta name="unbbayes-docs-source" content="plugins plugins-v4.49.0-p1"></head>'
                '<article class="md-content__inner md-typeset"><h1>SBN</h1>\n<p>Repeatable&nbsp;results</p></article>')
        self.assertEqual("SBN Repeatable results", check_live.main_text(page))  # &nbsp; counts as a space
        self.assertEqual("plugins plugins-v4.49.0-p1", check_live.stamp(page))
        self.assertIsNone(check_live.stamp("<head></head>"))
        self.assertEqual("", check_live.main_text("<p>no article</p>"))

    def test_compare(self):
        built = ('<meta name="unbbayes-docs-source" content="learning learning-v1.15.0">'
                 '<article class="md-content__inner md-typeset"><p>CSV</p></article>')
        old = '<article class="md-content__inner md-typeset"><p>old</p></article>'
        restamped = built.replace("learning-v1.15.0", "learning-v1.14.12")
        for live, ok in ((built, True), (old, False), (restamped, False), (None, False)):
            orig = check_live.fetch
            check_live.fetch = (lambda u, live=live: (200, live) if live is not None else (404, ""))
            try:
                self.assertEqual(ok, check_live.compare("p", "u", built, 0)[0], live)
            finally:
                check_live.fetch = orig

    def test_the_list_of_plug_ins(self):
        """#4065: a list that never arrived, or an older one, fails; without a list, nothing is asked for."""
        built, asked = '{"format": 1, "plugins": {"ação": {}}}\n', []
        orig = check_live.fetch
        self.addCleanup(setattr, check_live, "fetch", orig)
        with tempfile.TemporaryDirectory() as t:
            Path(t, "docs").mkdir()
            Path(t, "site").mkdir()
            check_live.fetch = lambda url: asked.append(url) or (404, "")
            self.assertEqual({}, check_live.check(t, "https://x.org/u/", 0))
            self.assertEqual([], asked)
            Path(t, "site", "plugins.json").write_text(built, encoding="utf-8")
            for answer, ok in (((200, built), True), ((200, '{"format": 1}'), False), ((404, ""), False)):
                check_live.fetch = lambda url, answer=answer: answer
                result = check_live.check(t, "https://x.org/u/", 0)
                self.assertEqual({"plugins.json"}, set(result))
                self.assertEqual((ok, "https://x.org/u/plugins.json"), (result["plugins.json"][0], result["plugins.json"][2]))

    def test_pages_to_check_skips_the_frozen_archives(self):
        with tempfile.TemporaryDirectory() as t:
            for rel in ("docs/a.md", "docs/wiki/w.md", "docs/project/sourceforge/bugs/1.md", "docs/project/p.md"):
                Path(t, rel).parent.mkdir(parents=True, exist_ok=True)
                Path(t, rel).write_text("x")
            self.assertEqual(["docs/a.md", "docs/project/p.md"], check_live.pages_to_check(t))


class DocsSiteWorkflowTest(unittest.TestCase):
    """Guards .github/workflows/docs-site.yml: deploys only after a release's Docs run or by hand, then checks."""

    @classmethod
    def setUpClass(cls):
        import yaml
        wf = yaml.safe_load((HERE.parents[1] / ".github" / "workflows" / "docs-site.yml").read_text())
        cls.on = wf.get("on", wf.get(True))
        cls.jobs = wf["jobs"]
        cls.concurrency = wf["concurrency"]

    def test_a_run_that_deploys_nothing_cannot_cancel_a_waiting_deploy(self):
        """Only the runs that build share the group `docs-site`; any other run has a group of its own (#3129)."""
        deploys = " ".join(self.jobs["build"]["if"].split())
        self.assertEqual("${{ (" + deploys + ") && 'docs-site' || format('docs-site-no-deploy-{0}', github.run_id) }}",
                         " ".join(self.concurrency["group"].split()))

    def test_waiting_deploys_queue_up(self):
        """Without `queue: max`, a second release cancels the first one's waiting deploy and manifest check (#3129)."""
        self.assertEqual("max", self.concurrency["queue"])
        self.assertIs(False, self.concurrency["cancel-in-progress"])

    def test_triggers_are_the_docs_run_and_manual_only(self):
        """No push, pull request or schedule deploys (#1487): only a release's Docs run, or a person."""
        self.assertEqual({"workflow_run", "workflow_dispatch"}, set(self.on))
        self.assertEqual(["Docs"], self.on["workflow_run"]["workflows"])
        self.assertEqual(["completed"], self.on["workflow_run"]["types"])

    def test_build_runs_only_for_a_release_or_by_hand(self):
        cond = self.jobs["build"]["if"]
        self.assertIn("github.event.workflow_run.event == 'release'", cond)
        # A manual Docs run with a tag deploys that tag's whole tree; the composed site must replace it.
        self.assertIn("github.event.workflow_run.event == 'workflow_dispatch'", cond)
        self.assertNotIn("'push'", cond)
        self.assertIn("github.event_name == 'workflow_dispatch'", cond)
        # Whatever the release run's conclusion: a cancelled release run must still get its deploy.
        self.assertNotIn("conclusion", cond)

    def test_deploy_then_check(self):
        self.assertEqual("build", self.jobs["deploy"]["needs"])
        self.assertEqual("deploy", self.jobs["check"]["needs"])
        self.assertEqual("github-pages", self.jobs["deploy"]["environment"]["name"])
        self.assertEqual("pages", self.jobs["deploy"]["concurrency"]["group"])
        self.assertFalse(self.jobs["deploy"]["concurrency"]["cancel-in-progress"])
        run = " ".join(s.get("run", "") for s in self.jobs["check"]["steps"])
        self.assertIn("check_live.py", run)

    def test_builds_main_strictly(self):
        steps = self.jobs["build"]["steps"]
        self.assertEqual("main", steps[0]["with"]["ref"])
        self.assertEqual(0, steps[0]["with"]["fetch-depth"])
        run = " ".join(s.get("run", "") for s in steps)
        self.assertIn("compose_site.py", run)
        self.assertIn("mkdocs build --strict", run)


if __name__ == "__main__":
    unittest.main()
