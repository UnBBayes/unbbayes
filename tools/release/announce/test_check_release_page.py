"""Tests of check_release_page.py: a release's page names only ZIPs that people can find (#2943)."""

import contextlib
import hashlib
import io
import sys
import tempfile
import unittest
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
import check_release_page as c  # noqa: E402

MEBN = "unbbayes.prs.mebn-1.9.0-dist.zip"
OOBN = "unbbayes.prs.oobn-1.4.0-dist.zip"


def release(tag, body="", files=(), day=1, draft=False, prerelease=False):
    """A release as GitHub's API gives it; ``files`` are (name, SHA-256) pairs."""
    return {"tag_name": tag, "body": body, "draft": draft, "prerelease": prerelease,
            "published_at": None if draft else f"2026-12-{day:02d}T00:00:00Z",
            "assets": [{"name": name, "digest": sha and "sha256:" + sha} for name, sha in files]}


class NamedZipsTest(unittest.TestCase):

    def wrong(self, *releases):
        return c.check_release(list(releases), "v2")[1]

    def test_every_named_zip_is_attached(self):
        page = f"Download `unbbayes-2.0.zip`.\n| `{MEBN}` (MEBN / PR-OWL) | supported |"
        self.assertEqual([], self.wrong(release("v2", page, [("unbbayes-2.0.zip", "aa"), (MEBN, "bb")])))

    def test_a_missing_zip_is_named_once_with_the_release_that_has_it(self):
        wrong = self.wrong(release("v2", f"`{MEBN}`\n`{MEBN}` again", day=2), release("v1", files=[(MEBN, "aa")]))
        self.assertEqual(1, len(wrong), wrong)
        self.assertIn("isn't attached. It is on v1", wrong[0])
        self.assertIn("no published release has it", self.wrong(release("v2", f"`{MEBN}`"))[0])

    def test_a_line_may_point_to_the_release_that_has_the_zip(self):
        other = release("mebn-v1.9.0", files=[(MEBN, "aa")])
        for line in (f"`{MEBN}`, from mebn-v1.9.0.",
                     f"[1.9.0](https://github.com/UnBBayes/unbbayes/releases/download/mebn-v1.9.0/{MEBN})"):
            self.assertEqual([], self.wrong(release("v2", line, day=2), other), line)

    def test_the_wrong_release_or_a_longer_tag_does_not_count(self):
        other = [release("v1.0", files=[(MEBN, "aa")]), release("v1.0.1"), release("mcp-v1.0")]
        for tag in ("v1.0.1", "mcp-v1.0", "docs-v1.0", "v1.0-rc1"):
            self.assertEqual(1, len(self.wrong(release("v2", f"`{MEBN}` from {tag}", day=2), *other)), tag)

    def test_other_files_are_left_alone(self):
        self.assertEqual([], self.wrong(release("v2", "`unbbayes-mcp-1.3.0.zip`, `plugins.zip`, `unbbayes.jar`")))


class SameNameTest(unittest.TestCase):

    def wrong(self, *releases, tag="v2"):
        return c.check_release(list(releases), tag)[1]

    def test_the_same_file_again_is_right(self):
        self.assertEqual([], self.wrong(release("v2", files=[(MEBN, "aa")], day=2), release("v1", files=[(MEBN, "aa")])))

    def test_other_contents_under_a_published_name(self):
        for draft in (False, True):
            wrong = self.wrong(release("v2", files=[(MEBN, "aa")], day=2, draft=draft), release("v1", files=[(MEBN, "bb")]))
            self.assertEqual(1, len(wrong), wrong)
            self.assertIn("v1 already published this name with other contents", wrong[0])

    def test_only_the_later_release_is_wrong(self):
        self.assertEqual([], self.wrong(release("v2", files=[(MEBN, "aa")], day=2),
                                        release("v3", files=[(MEBN, "bb")], day=3)))

    def test_pre_releases_and_drafts_do_not_count(self):
        self.assertEqual([], self.wrong(release("v2", files=[(MEBN, "aa")], day=2),
                                        release("v2-rc1", files=[(MEBN, "bb")], prerelease=True),
                                        release("v3", files=[(MEBN, "cc")], draft=True)))

    def test_the_two_old_files_are_let_through_on_their_release_only(self):
        name = "unbbayes.prs.sbn.plugin-0.2.0-dist.zip"
        new = release("v2", files=[(name, "aa")], day=20)
        self.assertEqual([], self.wrong(new, release("v4.49.0", files=[(name, "bb")])))
        self.assertEqual(1, len(self.wrong(new, release("v4.50.0", files=[(name, "bb")]))))

    def test_a_file_without_a_checksum_is_reported(self):
        self.assertIn("no SHA-256", self.wrong(release("v2", files=[(MEBN, None)]))[0])


class CommandLineTest(unittest.TestCase):

    def run_main(self, args, *releases):
        out = io.StringIO()
        with contextlib.redirect_stdout(out):
            status = c.main(args, fetch=lambda repo: list(releases))
        return status, out.getvalue()

    def test_a_release_on_github(self):
        good = release("v2", f"`{MEBN}`", [(MEBN, "aa")])
        self.assertEqual((0, "v2: 1 core and plug-in ZIPs attached, 0 problems\n"), self.run_main(["--tag", "v2"], good))
        status, out = self.run_main(["--tag", "v2"], release("v2", f"`{MEBN}` `{OOBN}`", [(MEBN, "aa")]))
        self.assertEqual(1, status)
        self.assertIn("::error::" + OOBN, out)

    def test_an_unknown_tag_fails(self):
        status, out = self.run_main(["--tag", "v9"], release("v2"))
        self.assertEqual(1, status)
        self.assertIn("0 releases have the tag v9", out)

    def test_a_page_and_a_folder_before_the_release_exists(self):
        with tempfile.TemporaryDirectory() as tmp:
            Path(tmp, MEBN).write_bytes(b"new")
            page = Path(tmp, "notes.md")
            page.write_text(f"`{MEBN}`", encoding="utf-8")
            args = ["--page", str(page), "--files", tmp]
            same = release("v1", files=[(MEBN, hashlib.sha256(b"new").hexdigest())])
            self.assertEqual(0, self.run_main(args, same)[0])
            self.assertEqual(1, self.run_main(args, release("v1", files=[(MEBN, "bb")]))[0])
            page.write_text(f"`{MEBN}` `{OOBN}`", encoding="utf-8")
            self.assertEqual(1, self.run_main(args, same)[0])

    def test_one_way_of_asking_at_a_time(self):
        for args in ([], ["--page", "x"], ["--files", "x"], ["--tag", "v2", "--page", "x", "--files", "y"]):
            with self.assertRaises(SystemExit), contextlib.redirect_stderr(io.StringIO()):
                c.main(args, fetch=lambda repo: [])


if __name__ == "__main__":
    unittest.main()
