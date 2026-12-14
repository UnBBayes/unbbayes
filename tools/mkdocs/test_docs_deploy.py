"""Tests for docs_deploy.py (#1859): which published releases deploy the docs site, and which only build and check.

Run: python3 -m unittest discover tools/mkdocs
"""
import os
import subprocess
import sys
import tempfile
import unittest
from pathlib import Path

import docs_deploy

SCRIPT = Path(__file__).resolve().parent / "docs_deploy.py"


class Decide(unittest.TestCase):
    def d(self, tag, docs=(), event="release"):
        return docs_deploy.decide(event, tag, list(docs))[0]

    def test_a_docs_release_deploys(self):
        self.assertTrue(self.d("docs-v4.49.0"))
        self.assertTrue(self.d("docs-v4.49.0", docs=["docs-v4.49.0", "docs-v4.50.0"]))

    def test_other_components_build_and_check_only(self):
        for tag in ("mcp-v1.1.0", "web-v1.0.0", "web-v1.0.0-rc3", "learning-v1.15.0", "plugins-v2.0.0", "assistant-v1.0.0", "python-v0.1.0"):
            self.assertFalse(self.d(tag), tag)

    def test_a_core_release_deploys_when_no_docs_release_of_its_version_or_newer_exists(self):
        self.assertTrue(self.d("v4.49.0"))                                           # the usual order: v4.49.0, then docs-v4.49.0
        self.assertTrue(self.d("v4.49.1", docs=["docs-v4.49.0"]))                    # a newer core than the last docs release
        self.assertTrue(self.d("v5.0.0-rc1", docs=["docs-v4.49.0"]))

    def test_a_core_release_older_or_equal_to_a_docs_release_does_not_roll_the_site_back(self):
        self.assertFalse(self.d("v4.48.3", docs=["docs-v4.49.0"]))                   # a patch of an old line
        self.assertFalse(self.d("v4.49.0", docs=["docs-v4.49.0"]))                   # its own docs release already exists
        self.assertFalse(self.d("v4.9.0", docs=["docs-v4.10.0"]))                    # numeric, not alphabetic, order

    def test_a_manual_run_with_a_tag_always_deploys_a_manual_run_without_one_does_not(self):
        self.assertTrue(self.d("mcp-v1.1.0", event="workflow_dispatch"))             # rollback / redeploy
        self.assertTrue(self.d("v4.48.3", docs=["docs-v4.49.0"], event="workflow_dispatch"))
        self.assertFalse(self.d("", event="workflow_dispatch"))

    def test_nothing_else_deploys(self):
        for event in ("push", "pull_request", "schedule"):
            self.assertFalse(self.d("v4.49.0", event=event), event)

    def test_versions(self):
        self.assertEqual(docs_deploy.version("docs-v4.49.0"), (4, 49, 0))
        self.assertEqual(docs_deploy.version("v5.0.0-rc1"), (5, 0, 0))
        self.assertIsNone(docs_deploy.version("nightly"))


class Cli(unittest.TestCase):
    def run_cli(self, *args, cwd=None):
        out = tempfile.NamedTemporaryFile("w+", delete=False)
        out.close()
        env = {**os.environ, "GITHUB_OUTPUT": out.name}
        r = subprocess.run([sys.executable, str(SCRIPT), *args], capture_output=True, text=True, env=env, cwd=cwd)
        return r, Path(out.name).read_text()

    def test_writes_the_output_the_workflow_reads(self):
        r, out = self.run_cli("--event", "release", "--tag", "mcp-v1.1.0", "--docs-tags", "")
        self.assertEqual((r.returncode, out), (0, "deploy=false\n"))
        self.assertIn("builds and checks only", r.stderr)
        r, out = self.run_cli("--event", "release", "--tag", "docs-v4.49.0", "--docs-tags", "")
        self.assertEqual(out, "deploy=true\n")

    def test_reads_the_docs_tags_from_git(self):
        with tempfile.TemporaryDirectory() as d:
            git = lambda *a: subprocess.run(["git", *a], cwd=d, check=True, capture_output=True)
            git("init", "-q"); git("config", "user.email", "t@t"); git("config", "user.name", "t")
            git("commit", "-q", "--allow-empty", "-m", "x")
            git("tag", "docs-v4.49.0"); git("tag", "v4.49.0")
            r, out = self.run_cli("--event", "release", "--tag", "v4.49.0", cwd=d)
            self.assertEqual(out, "deploy=false\n")                                  # a docs release of its version exists
            r, out = self.run_cli("--event", "release", "--tag", "v4.50.0", cwd=d)
            self.assertEqual(out, "deploy=true\n")


if __name__ == "__main__":
    unittest.main()
