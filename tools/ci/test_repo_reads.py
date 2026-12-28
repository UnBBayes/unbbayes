"""Run: python3 tools/ci/test_repo_reads.py"""
import re
import subprocess
import sys
import unittest
from pathlib import Path

from test_workflow_paths import WORKFLOWS, runs

HERE = Path(__file__).resolve().parent
BUILD, CHECK = "mebn-learning-bridge-build.yml", "mebn-learning-bridge-check.yml"


class RepoReadsTest(unittest.TestCase):
    def unnamed_after_opening(self, *files):
        code = "import sys, repo_reads\nfor f in sys.argv[1:]: open(f, 'rb').close()\nprint(*repo_reads.unnamed())"
        done = subprocess.run([sys.executable, "-c", code, *files], cwd=str(HERE), stdout=subprocess.PIPE, check=True)
        return done.stdout.decode().split()

    def test_a_file_that_paths_does_not_name_is_found(self):
        self.assertEqual(["docs/tutorials/mcp.md"], self.unnamed_after_opening(
            "../../docs/tutorials/mcp.md", str(HERE.parents[1] / "docs/tutorials/mebn-learning-own-data.md"), "/dev/null"))

    def test_a_file_that_only_a_program_gets_is_found(self):
        code = ("import subprocess, sys, repo_reads\n"
                "subprocess.run([sys.executable, '-c', '', '../docs/tutorials/mcp.md'], cwd='..', check=True)\nprint(*repo_reads.unnamed())")
        done = subprocess.run([sys.executable, "-c", code], cwd=str(HERE), stdout=subprocess.PIPE, check=True)
        self.assertEqual("docs/tutorials/mcp.md", done.stdout.decode().strip())

    def test_the_build_watches_every_step_with_tests(self):
        steps = re.findall(r"^.*uv run pytest .*$", (WORKFLOWS / BUILD).read_text(encoding="utf-8"), re.M)
        self.assertEqual(2, len(steps))
        for step in steps:
            self.assertIn("PYTHONPATH=../../tools/ci uv run pytest -p repo_reads ", step)

    def test_every_test_file_of_the_build_starts_it(self):
        tests = set(re.findall(r"tests/test_\w+\.py", (WORKFLOWS / BUILD).read_text(encoding="utf-8")))
        self.assertGreater(len(tests), 5)
        for t in sorted(tests):
            self.assertTrue(runs(CHECK, ["python/mebn-learning/" + t]), t)

    def test_the_pages_about_your_own_data_start_the_build_and_others_do_not(self):
        for page in ("docs/tutorials/mebn-learning-own-data.md", "docs/pt/mebn-learning-seus-dados.md"):
            self.assertTrue(runs(CHECK, [page]), page)
        self.assertFalse(runs(CHECK, ["docs/tutorials/mebn-learning-gui.md", "docs/pt/mebn-learning-sem-janela.md"]))


if __name__ == "__main__":
    unittest.main()
