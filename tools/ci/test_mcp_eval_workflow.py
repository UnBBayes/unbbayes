"""Pins the job that runs the MCP evaluation's Python tests (#3697).

It must start on every change under mcp/eval/ and on nothing else but its own file, install numpy and scipy in fixed versions
(without them the tests of the analyses are skipped), and go through run_tests.py, which fails on such a skip.
Run: python3 -m unittest tools/ci/test_mcp_eval_workflow.py
"""
import re
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
WORKFLOW = (ROOT / ".github" / "workflows" / "mcp-eval-tests.yml").read_text(encoding="utf-8")


class McpEvalWorkflowTest(unittest.TestCase):
    def test_it_runs_for_the_evaluation_and_itself_only(self):
        blocks = re.findall(r"(?m)^    paths:\n((?:      - .*\n)+)", WORKFLOW)
        self.assertEqual(2, len(blocks), "one list for pushes, one for pull requests")
        for block in blocks:
            self.assertEqual(["mcp/eval/**", ".github/workflows/mcp-eval-tests.yml"], re.findall(r"- '(.*)'", block))

    def test_it_runs_every_test_file_through_the_script_that_refuses_skips(self):
        self.assertIn("\n        run: python mcp/eval/run_tests.py\n", WORKFLOW)
        self.assertNotIn("continue-on-error", WORKFLOW)

    def test_numpy_and_scipy_are_pinned(self):
        self.assertIn("-r mcp/eval/requirements-tests.txt", WORKFLOW)
        needs = (ROOT / "mcp" / "eval" / "requirements-tests.txt").read_text(encoding="utf-8")
        for package in ("numpy", "scipy"):
            self.assertRegex(needs, r"(?m)^%s==\d+\.\d+\.\d+$" % package)


if __name__ == "__main__":
    unittest.main()
