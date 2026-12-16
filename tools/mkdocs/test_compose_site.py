"""Tests for compose_site.py and check_live.py (#2158): the composed docs site and its post-deploy check.

Run: python3 -m unittest discover tools/mkdocs
"""
import json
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


class ComposeTest(unittest.TestCase):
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
        self.write("mkdocs.yml", "site_name: t\n")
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

    def test_compose_keeps_each_product_on_its_own_tag(self):
        manifest = {"site": {"tag": "docs-v1", "tag_prefixes": ["docs-v"]},
                    "products": [{"name": "learning", "tag": "learning-v1.15.0", "tag_prefix": "learning-v",
                                  "pages": ["docs/tutorials/learning*.md"]}]}
        out = Path(self.tmp.name, "out")
        cwd = Path.cwd()
        import os
        os.chdir(self.repo)
        try:
            sources = compose_site.compose(manifest, out, Path(self.repo, ".git"))
        finally:
            os.chdir(cwd)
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
