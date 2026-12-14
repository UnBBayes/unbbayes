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

    def test_docs_release_must_be_on_main_or_a_release_branch(self):
        """#1032: a docs-v* release deploys, but only from a commit on main or release/* (the guard runs before the build)."""
        steps = self.jobs["build"]["steps"]
        guard = [s for s in steps if s.get("name") == "A docs release is on main or a release branch"]
        self.assertEqual(len(guard), 1)
        self.assertEqual(guard[0]["if"], "startsWith(env.DEPLOY_TAG, 'docs-v')")
        self.assertIn("origin/(main|release/.+)", guard[0]["run"])
        self.assertIn("exit 1", guard[0]["run"])
        # it comes right after the checkout, so nothing is built from an unchecked commit, and the checkout
        # has the full history for a docs release
        self.assertEqual(steps.index(guard[0]), 1)
        depth = steps[0]["with"]["fetch-depth"]
        self.assertIn("docs-v", depth)
        # 0 is falsy in an expression: `x && 0 || 1` is 1 (a shallow checkout that cannot see the branches). Use strings.
        self.assertIn("&& '0' || '1'", depth)
        self.assertNotIn("&& 0 ||", depth)
        # no bundled-module prefix catches docs-v, so its release deploys
        self.assertFalse(any("docs-v".startswith(p) for p in BUNDLED))

    # Workflows that run on every tag push (`tags: ['**']`), and so on a docs-v* tag too. They only build and
    # test: none publishes, and none reads `release`. A new one must be added here on purpose.
    EVERY_TAG = {"maven-central-dry-run.yml", "mcp-packages.yml", "mcp-tests.yml", "web.yml", "docs.yml", "python-quick.yml"}

    def test_no_other_workflow_publishes_on_a_docs_tag(self):
        """#1032: the docs-v* tag and its release start Docs. Only `release: published` deploys, and only Docs has it;
        the workflows that run on every tag push are the known build-and-test ones."""
        every_tag = set()
        for path in sorted(WORKFLOW.parent.glob("*.yml")):
            on = yaml.safe_load(path.read_text())
            on = on.get("on", on.get(True)) or {}
            if not isinstance(on, dict):
                continue
            if path.name != "docs.yml":
                self.assertNotIn("release", on, path.name + " reacts to a published release, so to docs-v* too")
            if any(p in ("**", "*") for p in (on.get("push") or {}).get("tags", [])):
                every_tag.add(path.name)
        # a subset: this file is also used on release branches, whose set of workflows is older (#1032)
        self.assertLessEqual(every_tag, self.EVERY_TAG)


if __name__ == "__main__":
    unittest.main()
