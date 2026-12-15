"""Pins the step timeouts that stop a hung network step from holding a runner (#1814).

The Maven Central dry run's "Dependency check" step resolves poms from Central. It normally takes
14-24 s, but it has hung until the job's 30-minute limit; its own ``timeout-minutes`` makes a hang
fail that step (and so the job) within minutes, so a re-run can start.
Run: python3 -m unittest tools/ci/test_workflow_timeouts.py
"""
import pathlib
import re
import unittest

WF = pathlib.Path(__file__).resolve().parents[2] / ".github" / "workflows"


def step_block(workflow, step_name):
    """Return the text of the step named ``step_name`` in ``workflow``: from its ``- name:`` line to the next step."""
    text = (WF / workflow).read_text()
    m = re.search(r"^(\s*)- name: " + re.escape(step_name) + r"\n(.*?)(?=^\1- |\Z)", text, re.M | re.S)
    assert m, f"{workflow} has no step named {step_name!r}"
    return m.group(0)


def step_timeout(block):
    """Return the step's ``timeout-minutes`` as an int, or None when the step has none."""
    m = re.search(r"^\s+timeout-minutes: (\d+)\s*$", block, re.M)
    return int(m.group(1)) if m else None


class StepTimeoutTest(unittest.TestCase):
    def test_dependency_check_has_a_short_timeout(self):
        block = step_block("maven-central-dry-run.yml", "Dependency check refuses an unpublished dependency")
        minutes = step_timeout(block)
        self.assertIsNotNone(minutes, "the Dependency check step needs its own timeout-minutes")
        # at least the slowest green run (24 s) plus room; well under the job's 30-minute limit
        self.assertTrue(1 <= minutes <= 5, minutes)

    def test_the_timeout_fails_the_step(self):
        # continue-on-error would turn a timeout into a green step and hide the hang
        block = step_block("maven-central-dry-run.yml", "Dependency check refuses an unpublished dependency")
        self.assertNotIn("continue-on-error", block)

    def test_step_block_stops_at_the_next_step(self):
        # the helper must not read the next step's keys as this step's
        block = step_block("maven-central-dry-run.yml", "Version reader")
        self.assertIsNone(step_timeout(block))
        self.assertNotIn("Published-POM", block)


if __name__ == "__main__":
    unittest.main()
