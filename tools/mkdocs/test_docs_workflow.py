"""Guards the "docs only on release" rule in .github/workflows/docs.yml (#1487).

Rommel decided on 2026-12-12 that the docs site goes live only when a release is
published. These tests fail if a later edit lets a push to main, a pull request or
the weekly run deploy again, or lets a deploy build anything but a release tag. Since #3129 a published release only
builds and checks here, and the Docs site workflow deploys (test_compose_site.py); only a manual run with a tag deploys
from this workflow. The decision is tools/mkdocs/docs_deploy.py (tested in test_docs_deploy.py) and these tests check
that the workflow uses it.

Run: python3 -m unittest discover tools/mkdocs   (needs PyYAML, installed with MkDocs)
"""
import unittest
from pathlib import Path

import yaml

import docs_deploy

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

    def test_deploy_job_runs_only_when_the_decision_says_so(self):
        """#1859: the deploy job reads the build job's `deploy` output, which only the Decide step sets."""
        cond = " ".join(self.jobs["deploy"]["if"].split())
        self.assertEqual(cond, "needs.build.outputs.deploy == 'true'")
        self.assertEqual(self.jobs["deploy"]["needs"], "build")
        for word in ("push", "refs/heads/main", "schedule", "pull_request"):
            self.assertNotIn(word, cond)
        self.assertEqual(self.jobs["build"]["outputs"]["deploy"], "${{ steps.decide.outputs.deploy }}")

    def test_pages_upload_only_when_the_decision_says_so(self):
        steps = self.jobs["build"]["steps"]
        upload = [s for s in steps if "upload-pages-artifact" in s.get("uses", "")]
        self.assertEqual(len(upload), 1)
        self.assertEqual(upload[0]["if"], "steps.decide.outputs.deploy == 'true'")

    def test_deploy_tag_comes_only_from_a_release_or_the_manual_input(self):
        tag = " ".join(self.jobs["build"]["env"]["DEPLOY_TAG"].split())
        self.assertEqual(tag, "${{ github.event_name == 'release' && github.event.release.tag_name || "
                              "github.event_name == 'workflow_dispatch' && inputs.tag || '' }}")
        self.assertNotIn("github.ref", tag)

    def test_the_decide_step_runs_the_script_for_a_run_that_has_a_tag(self):
        """#1859: whether a run deploys is decided by docs_deploy.py, from the event and the tag, after the checkout and the docs guard."""
        steps = self.jobs["build"]["steps"]
        decide = [s for s in steps if s.get("id") == "decide"]
        self.assertEqual(len(decide), 1)
        self.assertEqual(decide[0]["if"], "env.DEPLOY_TAG != ''")
        self.assertEqual(decide[0]["env"], {"EVENT": "${{ github.event_name }}"})
        self.assertEqual(decide[0]["run"], 'python3 tools/mkdocs/docs_deploy.py --event "$EVENT" --tag "$DEPLOY_TAG"')
        guard = [s for s in steps if s.get("name") == "A docs release is on main or a release branch"][0]
        self.assertGreater(steps.index(decide[0]), steps.index(guard))
        self.assertLess(steps.index(decide[0]), [i for i, s in enumerate(steps) if "upload-pages-artifact" in s.get("uses", "")][0])

    def test_a_tag_push_run_cannot_cancel_the_release_run(self):
        """#1929: publishing a release pushes its tag too. The push run and the release run share the ref, so the event
        must be part of the concurrency group, or the push run (cancel-in-progress) cancels the release run and its checks."""
        group = self.wf["concurrency"]["group"]
        self.assertIn("github.event_name", group)
        self.assertIn("github.ref", group)
        cancel = self.wf["concurrency"]["cancel-in-progress"]
        self.assertIn("github.event_name != 'release'", cancel)

    def test_a_manual_deploy_must_run_on_the_tag_ref(self):
        """#1929: the github-pages environment refuses a run started on a release/* branch, so a manual deploy checks
        its ref first and names the command to use."""
        steps = self.jobs["build"]["steps"]
        guard = [s for s in steps if s.get("name") == "A manual deploy runs on the tag ref"]
        self.assertEqual(len(guard), 1)
        self.assertEqual(guard[0]["if"], "env.DEPLOY_TAG != '' && github.event_name == 'workflow_dispatch'")
        self.assertIn('"refs/tags/$DEPLOY_TAG"', guard[0]["run"])
        self.assertIn("gh workflow run docs.yml --ref $DEPLOY_TAG -f tag=$DEPLOY_TAG", guard[0]["run"])
        names = [s.get("name") for s in steps]
        self.assertLess(names.index("A manual deploy runs on the tag ref"), names.index("Decide whether this run deploys"))

    def test_no_release_deploys_from_here(self):
        """#3129: a published release of any product only builds and checks; a manual run with a tag still deploys."""
        for tag in ("docs-v4.49.0", "v4.49.0", "mcp-v1.1.0", "web-v1.0.0", "learning-v1.0.0", "plugins-v1.0.0", "assistant-v1.0.0"):
            self.assertFalse(docs_deploy.decide("release", tag)[0], tag)
            self.assertTrue(docs_deploy.decide("workflow_dispatch", tag)[0], tag)

    def test_checkout_builds_the_tag_not_a_branch(self):
        checkout = self.jobs["build"]["steps"][0]
        self.assertTrue(checkout["uses"].startswith("actions/checkout@"))
        self.assertIn("refs/tags/", checkout["with"]["ref"])

    def test_a_pull_request_builds_the_composed_site_with_its_own_pages(self):
        """#4551: for pull requests into main that change the docs, beside the plain build, and a failure fails the step."""
        steps = self.jobs["build"]["steps"]
        build = [s for s in steps if s.get("name") == "Build (strict)"]
        self.assertEqual(len(build), 1)
        self.assertEqual(build[0]["env"]["COMPOSE"],
                         "${{ github.event_name == 'pull_request' && github.base_ref == 'main' }}")
        run = build[0]["run"]
        self.assertIn("git diff --quiet HEAD^1 HEAD -- docs mkdocs.yml tools/mkdocs", run)
        self.assertIn("--site-ref HEAD", run)
        self.assertIn('wait "$pid" || status=$?', run)
        self.assertIn('exit "$status"', run)
        # HEAD^1 is there: a pull request's checkout has two commits.
        self.assertIn("'pull_request' && '2'", steps[0]["with"]["fetch-depth"])

    def test_docs_release_must_be_on_main_or_a_release_branch(self):
        """#1032: a docs-v* release is built only from a commit on main or release/* (the guard runs before the build)."""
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

    def test_the_release_page_check_only_reads_and_holds_nothing_up(self):
        """#2943: it runs for a published release, with the read-only default permissions, and no job waits for it."""
        job = self.jobs["release-page"]
        self.assertEqual(job["if"], "github.event_name == 'release'")
        self.assertNotIn("permissions", job)
        for name, other in self.jobs.items():
            self.assertNotIn("release-page", other.get("needs", []), name)

    # Workflows that run on every tag push (`tags: ['**']`), and so on a docs-v* tag too. They only build and
    # test: none publishes, and none reads `release`. A new one must be added here on purpose.
    EVERY_TAG = {"maven-central-dry-run.yml", "mcp-packages.yml", "mcp-tests.yml", "web.yml", "docs.yml", "python-quick.yml"}

    def test_no_other_workflow_publishes_on_a_docs_tag(self):
        """#1032: the docs-v* tag and its release start Docs. Only Docs has `release: published`;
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
        self.assertEqual(self.EVERY_TAG, every_tag)


if __name__ == "__main__":
    unittest.main()
