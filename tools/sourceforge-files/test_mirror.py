"""Tests for the SourceForge files mirror (#190, review items on #194). No network.

Run: python3 -m unittest discover tools/sourceforge-files
"""
import importlib.util
import json
import os
import sys
import tempfile
import unittest
from pathlib import Path

HERE = Path(__file__).resolve().parent
PLAN = json.loads((HERE / "plan.json").read_text())


def load_mirror(plan):
    """Import mirror.py against a temporary work folder holding `plan` and an empty verify.json."""
    work = tempfile.mkdtemp()
    Path(work, "plan.json").write_text(json.dumps(plan))
    Path(work, "verify.json").write_text("{}")
    os.environ["SFFILES_DIR"] = work
    os.environ["MIRROR_REPO"] = "example/scratch"
    argv, sys.argv = sys.argv, ["mirror.py", "--dry-run", "no-such-tag"]
    try:
        spec = importlib.util.spec_from_file_location("mirror", HERE / "mirror.py")
        mod = importlib.util.module_from_spec(spec)
        spec.loader.exec_module(mod)  # the loop matches no tag, so it calls nothing
        return mod
    finally:
        sys.argv = argv


class PlanRulesTest(unittest.TestCase):
    def test_no_legacy_release_is_latest(self):
        self.assertTrue(all(r["latest"] is False for r in PLAN))

    def test_titles_start_with_legacy(self):
        for r in PLAN:
            self.assertTrue(r["title"].startswith("(legacy) "), r["title"])

    def test_tags_are_under_legacy_and_unique(self):
        tags = [r["tag"] for r in PLAN]
        self.assertEqual(len(tags), len(set(tags)))
        for tag in tags:
            self.assertTrue(tag.startswith("legacy/"), tag)
            self.assertFalse(tag.startswith("legacy/v"), tag)


class MirrorTest(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.mirror = load_mirror(PLAN)
        cls.release = PLAN[0]

    def test_scratch_repo_from_environment(self):
        self.assertEqual(self.mirror.REPO, "example/scratch")

    def test_sha256sums_lists_every_file_in_shasum_format(self):
        sums = self.mirror.sha256sums(self.release).splitlines()
        self.assertEqual(len(sums), len(self.release["files"]))
        for line in sums:
            digest, name = line.split("  ", 1)
            self.assertEqual(len(digest), 64)
            self.assertIn(name, {x["asset"] for x in self.release["files"]})

    def test_body_lists_sourceforge_md5_and_sha1(self):
        body = self.mirror.body(self.release)
        for x in self.release["files"]:
            self.assertIn(x["md5"], body)
            self.assertIn(x["sha1"], body)
        self.assertIn("SHA256SUMS.txt", body)
        self.assertIn("legacy release", body)
        self.assertNotIn("lightweight", body)

    def test_tag_message_says_it_is_an_approximation(self):
        self.assertIn("Legacy SourceForge file, imported 2026-12, nearest SVN commit", self.mirror.TAG_MESSAGE)


if __name__ == "__main__":
    unittest.main()
