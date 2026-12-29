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
        for check in ("private-paths", "doc-links", "release-kit", "release-checks"):
            self.assertIn(check, names)

    def test_every_step_after_the_checkout_runs_even_if_an_earlier_one_failed(self):
        for name, block in self.steps:
            if "uses: actions/checkout" in block or block.startswith("&clear-the-folder"):
                continue  # the two tries of the checkout and the step between them (#4098)
            self.assertRegex(block, r"if: \$\{\{ !cancelled\(\)", "step %r would be skipped after a failure" % name)

    def test_the_checks_still_run_the_same_scripts(self):
        for script in ("tools/checks/private_paths.py", "tools/checks/doc_links.py", "tools/checks/release_kit.py",
                       "tools/release/release_checks.py pull-request", "tools/release/check_latest.py --flags",
                       "unittest discover tools/checks", "unittest discover -s tools/ci -p 'test_*.py'", "mkdocs build --strict"):
            self.assertIn(script, self.text)

    def test_a_wrong_version_on_main_stops_only_main_itself(self):
        block = dict(self.steps)["release-checks"]
        self.assertIn("github.event_name == 'merge_group') && '--steps-base HEAD^1' || ''", block)
        self.assertIn("$PR_BASE $STEPS_BASE || status=1", block)

    def test_the_private_paths_step_runs_all_ten_commands_and_fails_if_any_does(self):
        block = dict(self.steps)["private-paths"]
        self.assertEqual(10, block.count("|| status=1"))
        # changes.xml must parse (#2351)
        self.assertIn("python3 tools/checks/xml_wellformed.py || status=1", block)
        # no SecurityManager (#1437)
        self.assertIn("python3 tools/checks/security_manager.py || status=1", block)
        # every plug-in that ships says which core it needs (#3167)
        self.assertIn("python3 tools/checks/plugin_imports.py || status=1", block)
        # no module gets log4j 1.x (#1382)
        self.assertIn("python3 tools/checks/log4j1.py || status=1", block)
        # the packages of the plug-in API are those that our plug-ins use (#1048)
        self.assertIn("python3 tools/checks/plugin_api.py packages || status=1", block)
        # the plug-ins' pages have their texts (#4065)
        self.assertIn("python3 tools/checks/plugin_pages.py $CHECK_MODE || status=1", block)
        # the gallery's unit tests (download records, #1798) run here too
        self.assertIn("python3 -I -m unittest discover -s tools/gallery/tests || status=1", block)
        # every tools/ci test runs by discovery, so a new one is never forgotten (#1704)
        self.assertIn("python3 -m unittest discover -s tools/ci -p 'test_*.py' || status=1", block)
        self.assertIn('exit "$status"', block)


class PythonLintStepTest(unittest.TestCase):
    """The Python lint runs inside the required `checks` job (#2839): #2821 merged with python.yml's `lint` failed,
    because python.yml does not start in the merge queue and none of its jobs is required."""

    PYTHON = WORKFLOW.parent / "python.yml"

    def setUp(self):
        self.text = WORKFLOW.read_text()
        self.block = dict(jobs_and_steps(self.text)[1])["python-lint"]
        self.python = self.PYTHON.read_text()

    def test_it_runs_the_same_two_ruff_commands_as_the_python_workflow(self):
        for command in ("uv run ruff check --output-format=github .", "uv run ruff format --check ."):
            self.assertIn(command, self.python, "python.yml's lint changed: change the python-lint step with it")
            self.assertIn(command + " || status=1", self.block)
        self.assertIn("cd python\n", self.block)
        self.assertIn('exit "$status"', self.block)

    def test_it_uses_the_same_uv_as_the_python_workflow(self):
        pin = re.compile(r"^  UV_VERSION: '([0-9.]+)'", re.M)
        self.assertEqual(pin.search(self.python).group(1), pin.search(self.text).group(1))
        self.assertRegex(self.text, r"(?m)^  UV_LOCKED: '1'")
        self.assertIn('pip install --quiet "uv==$UV_VERSION"', self.block)

    def test_it_runs_on_pull_requests_and_in_the_merge_queue(self):
        condition = re.search(r"if: (.+)", self.block).group(1)
        for event in ("pull_request", "merge_group"):
            self.assertIn("github.event_name == '%s'" % event, condition)
        self.assertNotIn("'push'", condition)                    # python.yml lints main

    def test_it_lints_only_when_python_is_touched_and_lints_when_the_diff_cannot_be_read(self):
        # `git diff --quiet` exits 0 only when it could read the diff and found nothing: an error (no parent) falls through to the lint
        self.assertIn("git diff --quiet HEAD^1 HEAD -- python/; then", self.block)
        self.assertLess(self.block.index("git diff --quiet"), self.block.index("uv run ruff"))
        self.assertIn("fetch-depth: 2", self.text)                # HEAD^1 exists

    def test_the_summary_shows_it(self):
        self.assertIn("PYTHON_LINT: ${{ steps.python-lint.outcome }}", self.text)


if __name__ == "__main__":
    unittest.main()
