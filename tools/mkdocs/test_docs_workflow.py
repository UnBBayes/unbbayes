"""Guards the "docs only on release" rule in .github/workflows/docs.yml (#1487).

Rommel decided on 2026-12-12 that the docs site goes live only when a release is
published. These tests fail if a later edit lets a push to main, a pull request or
the weekly run deploy again, or lets a deploy build anything but a release tag.

Run: python3 -m unittest discover tools/mkdocs   (needs PyYAML, installed with MkDocs)
"""
import unittest
from pathlib import Path

import yaml

# Modules a Core release carries: their releases never deploy the docs (#1506, decision 8).
BUNDLED = ("learning-v", "plugins-v", "assistant-v")
WORKFLOW = Path(__file__).resolve().parents[2] / ".github" / "workflows" / "docs.yml"


class DocsOnReleaseTest(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.wf = yaml.safe_load(WORKFLOW.read_text())
        # PyYAML reads the bare key `on` as the boolean True.
        cls.on = cls.wf.get("on", cls.wf.get(True))
        cls.jobs = cls.wf["jobs"]

    def test_published_release_and_manual_tag_trigger(self):
        self.assertEqual(self.on["release"]["types"], ["published"])
        self.assertIn("tag", self.on["workflow_dispatch"]["inputs"])

    def test_deploy_job_runs_only_for_a_release_or_a_named_tag(self):
        cond = " ".join(self.jobs["deploy"]["if"].split())
        self.assertEqual(cond, "(github.event_name == 'release' && "
                               + " && ".join(f"!startsWith(github.event.release.tag_name, '{p}')"
                                             for p in BUNDLED) + ") || "
                               "(github.event_name == 'workflow_dispatch' && inputs.tag != '')")
        for word in ("push", "refs/heads/main", "schedule", "pull_request"):
            self.assertNotIn(word, cond)

    def test_pages_upload_only_with_a_deploy_tag(self):
        steps = self.jobs["build"]["steps"]
        upload = [s for s in steps if "upload-pages-artifact" in s.get("uses", "")]
        self.assertEqual(len(upload), 1)
        self.assertEqual(upload[0]["if"], "env.DEPLOY_TAG != ''")

    def test_deploy_tag_comes_only_from_a_release_or_the_manual_input(self):
        tag = " ".join(self.jobs["build"]["env"]["DEPLOY_TAG"].split())
        self.assertTrue(tag.startswith("${{ github.event_name == 'release' && "))
        self.assertIn("&& github.event.release.tag_name ||", tag)
        self.assertIn("github.event_name == 'workflow_dispatch' && inputs.tag", tag)
        self.assertNotIn("github.ref", tag)

    def test_bundled_module_releases_do_not_deploy(self):
        tag = " ".join(self.jobs["build"]["env"]["DEPLOY_TAG"].split())
        for prefix in BUNDLED:
            guard = f"!startsWith(github.event.release.tag_name, '{prefix}')"
            self.assertIn(guard, tag)
            self.assertIn(guard, self.jobs["deploy"]["if"].replace("\n", " "))
        # The manual input has no prefix guard: a dispatch with such a tag still deploys.
        self.assertTrue(tag.endswith("github.event_name == 'workflow_dispatch' && inputs.tag || '' }}"))

    def test_checkout_builds_the_tag_not_a_branch(self):
        checkout = self.jobs["build"]["steps"][0]
        self.assertTrue(checkout["uses"].startswith("actions/checkout@"))
        self.assertIn("refs/tags/", checkout["with"]["ref"])


if __name__ == "__main__":
    unittest.main()
