"""Pins the shape of .github/workflows/checks.yml (#1615).

Run: python3 tools/ci/test_checks_workflow.py

The three fast checks (private-paths, doc-links, release-kit) are steps of ONE job, `checks`, which is the
check a maintainer requires on main. Each step must run even when an earlier one failed, so one run reports
every failure: a step without `!cancelled()` in its `if` would be skipped after a failure and hide the next.
"""
import re
import unittest
from pathlib import Path

WORKFLOW = Path(__file__).resolve().parents[2] / ".github" / "workflows" / "checks.yml"


def jobs_and_steps(text):
    """(job ids, [(step name, step block)]) of a workflow, read line by line (no YAML library in CI's python)."""
    body = text[text.index("\njobs:\n"):]
    job_ids = re.findall(r"^  ([A-Za-z0-9_-]+):\s*$", body, re.M)
    steps = []
    for block in re.split(r"^      - ", body, flags=re.M)[1:]:
        name = re.match(r"name:\s*(.+)", block)
        steps.append((name.group(1).strip() if name else None, block))
    return job_ids, steps


class ChecksWorkflowTest(unittest.TestCase):
    def setUp(self):
        self.text = WORKFLOW.read_text()
        self.jobs, self.steps = jobs_and_steps(self.text)

    def test_one_job_called_checks(self):
        self.assertEqual(["checks"], self.jobs)
        self.assertIn("name: checks", self.text)

    def test_the_three_checks_are_named_steps(self):
        names = [name for name, _ in self.steps]
        for check in ("private-paths", "doc-links", "release-kit", "version-steps"):
            self.assertIn(check, names)

    def test_every_step_after_the_checkout_runs_even_if_an_earlier_one_failed(self):
        for name, block in self.steps:
            if block.startswith("uses: actions/checkout"):
                continue
            self.assertRegex(block, r"if: \$\{\{ !cancelled\(\)", "step %r would be skipped after a failure" % name)

    def test_the_checks_still_run_the_same_scripts(self):
        for script in ("tools/checks/private_paths.py", "tools/checks/doc_links.py", "tools/checks/release_kit.py",
                       "tools/release/check_version_steps.py",
                       "unittest discover tools/checks", "unittest discover -s tools/ci -p 'test_*.py'", "mkdocs build --strict"):
            self.assertIn(script, self.text)

    def test_the_private_paths_step_runs_all_five_commands_and_fails_if_any_does(self):
        block = dict(self.steps)["private-paths"]
        self.assertEqual(5, block.count("|| status=1"))
        # changes.xml must parse (#2351)
        self.assertIn("python3 tools/checks/xml_wellformed.py || status=1", block)
        # the gallery's unit tests (download records, #1798) run here too
        self.assertIn("python3 -I -m unittest discover -s tools/gallery/tests || status=1", block)
        # every tools/ci test runs by discovery, so a new one is never forgotten (#1704)
        self.assertIn("python3 -m unittest discover -s tools/ci -p 'test_*.py' || status=1", block)
        self.assertIn('exit "$status"', block)


if __name__ == "__main__":
    unittest.main()
