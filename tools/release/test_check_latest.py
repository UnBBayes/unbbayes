"""Tests for check_latest.py (#2439): a non-desktop latest fails; every workflow publish carries --latest=false."""
import unittest

import check_latest as c

TAGS = ["v4.48.0", "v4.49.0", "v4.50.0-rc1", "web-v1.0.0", "plugins-v4.49.0-p1", "docs-v4.49.0.1", "learning-v1.15.0"]


class LatestTest(unittest.TestCase):
    def test_newest_desktop_ignores_other_products_and_rcs(self):
        self.assertEqual(c.newest_desktop(TAGS), "v4.49.0")
        self.assertEqual(c.newest_desktop(["v4.9.0", "v4.10.0"]), "v4.10.0")  # numeric, not text, order
        self.assertIsNone(c.newest_desktop(["web-v1.0.0"]))

    def test_desktop_latest_passes(self):
        self.assertIsNone(c.check_latest("v4.49.0", TAGS))

    def test_non_desktop_latest_fails(self):
        for bad in ("web-v1.0.0", "docs-v4.49.0.1", "v4.48.0", "v4.50.0-rc1"):
            msg = c.check_latest(bad, TAGS)
            self.assertIsNotNone(msg, bad)
            self.assertIn("v4.49.0", msg)

    def test_no_desktop_tag_fails(self):
        self.assertIsNotNone(c.check_latest("web-v1.0.0", ["web-v1.0.0"]))

    def test_flag_missing_fails_including_continuation_lines(self):
        yml = 'run: |\n  gh release create "$T" --draft \\\n    --title x\n'
        self.assertEqual(len(c.check_flags(yml, "w.yml")), 1)

    def test_flag_present_on_continuation_line_passes(self):
        yml = 'run: |\n  gh release create "$T" --draft \\\n    --latest=false --title x\n'
        self.assertEqual(c.check_flags(yml, "w.yml"), [])

    def test_comments_are_not_commands(self):
        self.assertEqual(c.check_flags("# gh release create x\n", "w.yml"), [])

    def test_workflows_in_this_repository_all_set_the_flag(self):
        self.assertEqual(c.flag_problems(), [])


if __name__ == "__main__":
    unittest.main()
