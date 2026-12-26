"""Pins when MEBN Learning's macOS, Windows and slow tests run, and that a red night is reported (#2680, #4011).

macOS and the tests marked ``slow`` run at night, on release branches and by hand, not on a pull request or a push to
main. A macOS failure can't fail a release run, so the night is where it must count: if `continue-on-error` covered the
night too, `nightly-report` would see a success and nobody would hear of it.
Run: python3 -m unittest tools/ci/test_mebn_learning_nightly.py
"""
import pathlib
import re
import unittest

ROOT = pathlib.Path(__file__).resolve().parents[2]
WORKFLOW = (ROOT / ".github" / "workflows" / "mebn-learning.yml").read_text(encoding="utf-8")
EVERY_CHANGE = ("(github.event_name == 'pull_request' || "
                "(github.event_name == 'push' && github.ref == 'refs/heads/main'))")


def job(name):
    return re.split(r"(?m)^  [A-Za-z0-9_-]+:\s*$", WORKFLOW.split(f"\n  {name}:\n", 1)[1])[0]


class MebnLearningNightlyTest(unittest.TestCase):

    def test_it_runs_every_night_in_a_group_of_its_own(self):
        self.assertRegex(WORKFLOW, r"(?m)^  schedule:\n    - cron: '\d+ \d+ \* \* \*'$")
        self.assertIn("(github.event_name == 'schedule' && 'nightly') || (github.ref == 'refs/heads/main'", WORKFLOW)

    def test_a_change_runs_linux_only_and_the_rest_runs_macos_too(self):
        self.assertIn("os: ${{ fromJSON(" + EVERY_CHANGE + " && '[\"ubuntu-latest\"]' || "
                      "'[\"ubuntu-latest\",\"macos-15-intel\"]') }}", job("test"))

    def test_a_change_leaves_out_the_slow_tests_and_the_rest_runs_all(self):
        self.assertIn("TESTS: ${{ " + EVERY_CHANGE + " && 'not slow' || '' }}", job("test"))
        self.assertIn('-m "$TESTS"', job("test"))
        project = (ROOT / "python" / "mebn-learning" / "pyproject.toml").read_text(encoding="utf-8")
        self.assertRegex(project, r'markers = \["slow: ')

    def test_how_a_run_stops_is_tested_on_windows_at_night_and_by_hand_only(self):
        windows = job("windows")
        self.assertIn("    if: github.event_name == 'schedule' || github.event_name == 'workflow_dispatch'\n", windows)
        self.assertIn("runs-on: windows-latest", windows)
        self.assertNotIn("continue-on-error", windows)
        for name in ("test_end_with_starter.py", "test_progress.py", "test_jobs.py"):
            self.assertIn(f"tests/{name}", windows)
            self.assertTrue((ROOT / "python" / "mebn-learning" / "tests" / name).is_file(), name)

    def test_a_red_night_is_reported(self):
        self.assertIn("continue-on-error: ${{ startsWith(matrix.os, 'macos') && github.event_name != 'schedule' }}",
                      job("test"))
        report = job("nightly-report")
        self.assertIn("needs: [lint, test, windows]", report)
        self.assertIn("github.event_name == 'schedule'", report)
        for result in ("failure", "cancelled"):
            self.assertIn(f"contains(needs.*.result, '{result}')", report)
        self.assertIn("issues: write", report)
        self.assertEqual(1, WORKFLOW.count("issues: write"), "no other job may write")


if __name__ == "__main__":
    unittest.main()
