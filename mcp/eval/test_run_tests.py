"""Tests of run_tests.py (#3697): a forbidden skip, a failure, a crash and an empty file each fail the run."""
import contextlib
import io
import tempfile
import unittest
from pathlib import Path

import run_tests

HEAD = "import os, unittest\nclass T(unittest.TestCase):\n"


class RunTests(unittest.TestCase):
    def run_with(self, body):
        """Runs a folder with one test file: (exit code, what was printed)."""
        with tempfile.TemporaryDirectory() as folder:
            Path(folder, "test_one.py").write_text(HEAD + body, encoding="utf-8")
            printed = io.StringIO()
            with contextlib.redirect_stdout(printed):
                code = run_tests.main(["--jobs", "1"], folders=[folder])
            return code, printed.getvalue()

    def test_passing_tests_pass(self):
        self.assertEqual(0, self.run_with("    def test_a(self): pass\n")[0])

    def test_a_skip_for_a_tool_ci_lacks_passes(self):
        code, printed = self.run_with("    def test_a(self): pass\n"
                                      "    @unittest.skip('needs java with the UnBBayes libraries')\n    def test_b(self): pass\n")
        self.assertEqual(0, code)
        self.assertIn("1 skipped", printed)

    def test_the_analyses_must_not_be_skipped(self):
        # the reason of test_analysis_h1, test_analysis_h2 and test_power without numpy and scipy
        code, printed = self.run_with("    @unittest.skip('needs numpy and scipy')\n    def test_a(self): pass\n")
        self.assertEqual(1, code)
        self.assertIn("CI must run it", printed)
        self.assertIn("needs numpy and scipy", printed)

    def test_a_failure_a_crash_and_an_empty_file_fail(self):
        for body in ("    def test_a(self): self.fail('broken')\n", "    def test_a(self): os._exit(0)\n", "    pass\n"):
            with self.subTest(body):
                self.assertEqual(1, self.run_with(body)[0])

    def test_a_file_that_takes_too_long_is_stopped_and_shows_where_it_was(self):
        with tempfile.TemporaryDirectory() as folder:
            path = Path(folder, "test_one.py")
            path.write_text(HEAD + "    def test_slow(self):\n        import time; time.sleep(60)\n", encoding="utf-8")
            _, outcome, output, seconds = run_tests.run_file(path, limit=2)
        self.assertIsNone(outcome)
        self.assertIn("test_slow", output)
        self.assertIn("stopped after 2 seconds", output)
        self.assertLess(seconds, 30)

    def test_both_folders_are_covered_and_the_slow_files_exist(self):
        names = [path.stem for path in run_tests.test_files()]
        for name in ("test_run_eval", "test_runner", "test_results", *run_tests.SLOW):
            self.assertIn(name, names)
        self.assertEqual(set(run_tests.SLOW), set(names[:len(run_tests.SLOW)]))


if __name__ == "__main__":
    unittest.main()
