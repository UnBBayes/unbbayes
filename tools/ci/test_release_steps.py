"""Tests of release-check steps in .github/workflows/build.yml. Run: python3 -m unittest discover -s tools/ci -p 'test_*.py'"""
import re
import unittest
from pathlib import Path

BUILD = Path(__file__).resolve().parents[2] / ".github" / "workflows" / "build.yml"


def step_if(name):
    """The ``if:`` line of the Build step named ``name`` (read as text, like test_ci_tools.py)."""
    text = BUILD.read_text(encoding="utf-8")
    match = re.search(r"- name: %s\n(?:\s+(?!- name:).*\n)*?\s+if: (.+)\n" % re.escape(name), text)
    return match and match.group(1)


class ShippedNotesStepTest(unittest.TestCase):
    """The shipped-notes check (#2319) runs where a release is made, and in pull requests into one (#2360)."""

    CONDITION = step_if("Every shipped version has a RELEASE.txt section")

    def test_step_exists_with_a_condition(self):
        self.assertIsNotNone(self.CONDITION)

    def test_release_branches_tags_and_pull_requests_into_them(self):
        for part in ("startsWith(github.ref, 'refs/heads/release/')", "startsWith(github.ref, 'refs/tags/')",
                     "startsWith(github.base_ref, 'release/')"):
            self.assertIn(part, self.CONDITION)

    def test_not_main_or_other_pull_requests(self):
        # versions.txt on main may name the next patch, which has no section until its release
        self.assertNotIn("refs/heads/main", self.CONDITION)
        self.assertNotIn("pull_request", self.CONDITION)


if __name__ == "__main__":
    unittest.main()
