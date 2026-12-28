"""Pins what makes ci-time-guard.yml safe and free of waiting (#2686). Run: python3 -m unittest tools/ci/test_time_guard_workflow.py"""
import re
import unittest
from pathlib import Path

WF = Path(__file__).resolve().parents[2] / ".github" / "workflows"
TEXT = (WF / "ci-time-guard.yml").read_text(encoding="utf-8")


class TimeGuardWorkflow(unittest.TestCase):
    def test_it_starts_after_the_workflow_that_is_named_build(self):
        name = re.search(r"^name: (.+)$", (WF / "build.yml").read_text(encoding="utf-8"), re.M).group(1)
        self.assertIn(f"workflows: [{name}]", TEXT)

    def test_the_token_only_reads(self):
        block = re.search(r"^permissions:\n((?:  .+\n)+)", TEXT, re.M).group(1)
        self.assertEqual({"actions: read", "contents: read"}, {x.strip() for x in block.splitlines()})
        self.assertEqual(1, TEXT.count("permissions:"))

    def test_it_never_runs_the_pull_request_s_files(self):
        self.assertNotRegex(TEXT, r"(?m)^\s+(ref|repository):")

    def test_no_text_from_the_pull_request_gets_into_a_script(self):
        for block in re.findall(r"run: \|\n((?: {10}.*\n|\n)+)", TEXT):
            self.assertNotIn("${{", block)

    def test_it_takes_the_newest_baseline(self):
        self.assertIn("max_by(.created_at)", TEXT)            # GitHub's list is not in order of creation

    def test_it_looks_at_main_s_newest_builds_too(self):
        self.assertIn("--newest newest", TEXT)

    def test_it_only_reports(self):
        self.assertNotIn("--enforce", TEXT)


if __name__ == "__main__":
    unittest.main()
