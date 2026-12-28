"""Pins which jobs a draft pull request runs in Web, Python, Checks, Docs, MCP tests and Python (one version) (#1625).

Checks is one job (#1622); on a draft only its docs-site build steps wait.

Run: python3 tools/ci/test_draft_gating.py

A draft PR used to start every job of these workflows on every push; only Build was draft-aware (#1534).
Now each workflow keeps its light job(s) on a draft, skips the heavy ones, and runs everything again when
the PR is marked ready for review (the ``ready_for_review`` activity type). Docs, MCP tests and Python (one
version) are one light job each, so they run unchanged. Pushes to main, release/* and tags never see the
draft condition (``github.event_name != 'pull_request'`` keeps them).
"""
import re
import unittest
from pathlib import Path

WORKFLOWS = Path(__file__).resolve().parents[2] / ".github" / "workflows"
DRAFT_GATE = "if: github.event_name != 'pull_request' || github.event.pull_request.draft == false"
TYPES = "types: [opened, reopened, synchronize, ready_for_review, converted_to_draft]"

# Web's heavy jobs also wait for its `changes` job (#1733): they run only when the change can affect the
# web server, and then only when the PR is not a draft.
WEB_GATE = ("if: needs.changes.outputs.web == 'true' && "
            "(github.event_name != 'pull_request' || github.event.pull_request.draft == false)")
# workflow -> (jobs a draft skips, jobs a draft still runs)
GATED = {
    "web.yml": ({"server", "e2e", "image"}, {"client", "openapi", "changes", "image-gate"}),
    "python.yml": ({"test", "sdist", "live"}, {"lint"}),
    "mebn-learning.yml": ({"test"}, {"lint", "windows", "nightly-report"}),
}
GATE_OF = {"web.yml": WEB_GATE}
# one light job each, the same on a draft
UNGATED = {"docs.yml", "mcp-tests.yml", "mcp-eval-tests.yml", "python-quick.yml", "checks.yml"}


def text(name):
    return (WORKFLOWS / name).read_text(encoding="utf-8")


def jobs(name):
    """job id -> the job's lines up to the next job, from the workflow's ``jobs:`` block."""
    body = text(name).split("\njobs:\n", 1)[1]
    parts = re.split(r"(?m)^  ([A-Za-z0-9_-]+):\s*$", body)
    return {parts[i]: parts[i + 1] for i in range(1, len(parts), 2)}


def job_if(block):
    """The job-level ``if:`` (four-space indent), or None."""
    m = re.search(r"(?m)^    (if: .*)$", block)
    return m.group(1).strip() if m else None


def pull_request_block(name):
    m = re.search(r"(?ms)^  pull_request:\n(.*?)(?=^  [a-z_]+:|^\S)", text(name))
    return m.group(1) if m else ""


class DraftGatingTest(unittest.TestCase):
    def test_heavy_jobs_skip_a_draft_and_light_jobs_run(self):
        for name, (heavy, light) in GATED.items():
            found = jobs(name)
            self.assertEqual(heavy | light, set(found), name + ": a new job must be classified here")
            for job in heavy:
                with self.subTest(workflow=name, job=job):
                    self.assertEqual(GATE_OF.get(name, DRAFT_GATE), job_if(found[job]))
            for job in light:
                with self.subTest(workflow=name, job=job):
                    self.assertNotIn("draft", job_if(found[job]) or "")

    def test_a_gated_workflow_hears_ready_for_review(self):
        for name in list(GATED) + ["checks.yml"]:
            with self.subTest(name):
                self.assertIn(TYPES, pull_request_block(name))

    def test_every_workflow_with_a_draft_condition_hears_ready_for_review(self):
        """Whatever a later workflow is called: a job that skips a draft is only useful if marking the PR ready
        starts a run. mebn-learning.yml had the condition without the activity type, so the suite never ran on
        a PR opened as a draft until its next push."""
        seen = []
        for path in sorted(WORKFLOWS.glob("*.yml")):
            if "github.event.pull_request.draft" in path.read_text(encoding="utf-8"):
                seen.append(path.name)
                with self.subTest(path.name):
                    self.assertIn(TYPES, pull_request_block(path.name))
        self.assertIn("mebn-learning.yml", seen)

    def test_one_job_workflows_run_the_same_on_a_draft(self):
        for name in UNGATED:
            for job, block in jobs(name).items():
                with self.subTest(workflow=name, job=job):
                    self.assertNotIn("pull_request.draft", job_if(block) or "")

    def test_checks_skips_only_the_site_build_on_a_draft(self):
        checks = text("checks.yml")
        step = re.search(r"- name: doc-links - does the PR touch the docs site\?\n(?:.*\n){1,3}", checks).group(0)
        self.assertIn("github.event.pull_request.draft == false", step)
        # the job and its three checks are not draft-gated: only the step that starts the site build is
        self.assertEqual(1, checks.count("pull_request.draft"))
        self.assertIn("unittest discover -s tools/ci -p 'test_*.py'", checks)

    def test_pushes_and_tags_never_see_the_draft_condition(self):
        # every draft condition is behind event_name != 'pull_request' or inside a pull_request-only step
        for name in list(GATED):
            for line in text(name).splitlines():
                if "pull_request.draft" in line:
                    self.assertIn("github.event_name != 'pull_request' ||", line, name)


if __name__ == "__main__":
    unittest.main()
