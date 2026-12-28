"""Tests for docs_deploy.py (#1859): only a manual run with a tag deploys from docs.yml (#3129).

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
    def d(self, tag, event="release"):
        return docs_deploy.decide(event, tag)[0]

    def test_a_published_release_builds_and_checks_only(self):
        for tag in ("docs-v4.49.0", "v4.49.0", "v5.0.0-rc1", "mcp-v1.1.0", "web-v1.0.0", "learning-v1.15.0", "plugins-v2.0.0",
                    "assistant-v1.0.0", "python-v0.1.0"):
            self.assertFalse(self.d(tag), tag)

    def test_a_manual_run_with_a_tag_always_deploys_a_manual_run_without_one_does_not(self):
        self.assertTrue(self.d("mcp-v1.1.0", event="workflow_dispatch"))
        self.assertTrue(self.d("v4.48.3", event="workflow_dispatch"))
        self.assertFalse(self.d("", event="workflow_dispatch"))

    def test_nothing_else_deploys(self):
        for event in ("push", "pull_request", "schedule"):
            self.assertFalse(self.d("v4.49.0", event=event), event)


class Cli(unittest.TestCase):
    def run_cli(self, *args):
        out = tempfile.NamedTemporaryFile("w+", delete=False)
        out.close()
        env = {**os.environ, "GITHUB_OUTPUT": out.name}
        r = subprocess.run([sys.executable, str(SCRIPT), *args], capture_output=True, text=True, env=env)
        return r, Path(out.name).read_text()

    def test_writes_the_output_the_workflow_reads(self):
        r, out = self.run_cli("--event", "release", "--tag", "docs-v4.49.0")
        self.assertEqual((r.returncode, out), (0, "deploy=false\n"))
        self.assertIn("Docs site deploys", r.stderr)
        r, out = self.run_cli("--event", "workflow_dispatch", "--tag", "docs-v4.49.0")
        self.assertEqual((r.returncode, out), (0, "deploy=true\n"))


if __name__ == "__main__":
    unittest.main()
