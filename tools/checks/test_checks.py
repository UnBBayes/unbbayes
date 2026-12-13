"""Tests for the fast PR checks (issue #1509): ``python3 -m unittest discover tools/checks``.

Secrets in these tests are built by joining pieces, so this file never holds a whole token shape
and the secret scan, which has no file exceptions, stays clean on it.
"""

from __future__ import annotations

import subprocess
import sys
import tempfile
import unittest
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))

import common  # noqa: E402
import doc_links  # noqa: E402
import private_paths  # noqa: E402
import release_kit  # noqa: E402

#: A made-up private workspace name; the allow-list holds only its hash, as for the real ones.
FAKE_NAME_HASH = "ca0410f3da08a49bd1e7d06b210522b8fdc0fe8a1e4a16f6ae0de902a21847b5"  # sha256("secret-garden")
ALLOW = {"placeholder_users": ["you", "voce"], "allowed_text": ["/private/tmp/x"], "files": ["legacy/*"],
         "private_name_sha256": [FAKE_NAME_HASH]}
HOME = "/" + "Users/"  # kept apart so this file's own text has no home-folder path


class PrivatePathsTest(unittest.TestCase):
    """The private-path and secret patterns, and the allow-list."""

    def names(self, text, allow=ALLOW, paths=True):
        return [name for _, name in private_paths.scan_text(text, allow, paths)]

    def test_maintainer_home_folder_is_reported(self):
        self.assertEqual(len(self.names(f"open {HOME}alice/notes.md")), 1)

    def test_windows_home_folder_is_reported(self):
        self.assertEqual(len(self.names(r"file:/C:\Users\bob\x.owl")), 1)

    def test_placeholder_user_is_allowed(self):
        self.assertEqual(self.names(f'"command": "{HOME}you/Applications/x"'), [])
        self.assertEqual(self.names(f"{HOME}voce/redes"), [])

    def test_temporary_folders_are_reported(self):
        self.assertEqual(len(self.names("/private" + "/tmp/claude-501/s/notes")), 1)
        self.assertEqual(len(self.names("/var" + "/folders/x7/abc/T/")), 1)

    def test_allowed_snippet_is_blanked(self):
        self.assertEqual(self.names("{@code /private" + "/tmp/x} on macOS"), [])

    def test_private_workspace_name_is_found_by_hash_and_not_echoed(self):
        for text in ("see ~/Developer/secret-garden/plan", "the Secret-Garden notes.",
                     r"C:\\work\\secret-garden\\x"):
            with self.subTest(text):
                found = self.names(text)
                self.assertEqual(found, ["private workspace name"])
        self.assertEqual(self.names("a secret garden, secret-gardens"), [])

    def test_name_hash_ignores_case_and_edge_punctuation(self):
        self.assertEqual(private_paths.name_hash("-Secret-Garden."), FAKE_NAME_HASH)

    def test_each_secret_shape_is_reported_without_its_value(self):
        tokens = {
            "GitHub token": "gh" + "p_" + "A1" * 18,
            "GitHub fine-grained token": "github" + "_pat_" + "B2" * 30,
            "AWS access key id": "AK" + "IA" + "ABCDEFGHIJKLMNOP",
            "Anthropic API key": "sk" + "-ant-" + "api03-" + "x" * 30,
            "OpenAI API key": "sk" + "-proj-" + "Z9_-" * 10,
            "Slack token": "xo" + "xb-" + "1234567890-abc",
            "Google API key": "AI" + "za" + "C" * 35,
            "private key": "-----BEGIN " + "RSA PRIVATE" + " KEY-----",
        }
        tokens["OpenAI API key (legacy)"] = "sk" + "-" + "Q8" * 24
        for name, token in tokens.items():
            with self.subTest(name):
                found = self.names(f"key = {token}")
                self.assertEqual(found, [name.split(" (")[0]])
                self.assertNotIn(token, " ".join(found))

    def test_ordinary_text_is_clean(self):
        clean = ("Users of UnBBayes open /usr/share/x and ./tmp/out; the task-runner "
                 "and desk-top words, a risk-assessment, sk-learn")
        self.assertEqual(self.names(clean), [])

    def test_allow_listed_file_skips_paths_but_not_secrets(self):
        lines = {"legacy/a.owl": [(3, f"{HOME}shou/x " + "gh" + "p_" + "A" * 36)]}
        problems = private_paths.check(lines, ALLOW)
        self.assertEqual(problems, [("legacy/a.owl", 3, "GitHub token")])

    def test_line_numbers_are_reported(self):
        found = private_paths.scan_text(f"ok\nok\n{HOME}carol/x\n", ALLOW)
        self.assertEqual(found[0][0], 3)


class DocLinksTest(unittest.TestCase):
    """Relative links and GitHub anchors in Markdown outside docs/."""

    TRACKED = {"README.md", "python/README.md", "testdata/parity/README.md", "docs/index.md"}
    FOLDERS = {"python", "testdata", "testdata/parity", "docs"}
    TEXTS = {"testdata/parity/README.md": "# Parity corpus\n## Adding a case\n## Adding a case\n"}

    def check(self, text, path="python/README.md"):
        return doc_links.check_file(path, text, self.TRACKED, self.FOLDERS, read=self.TEXTS.get)

    def test_good_links_pass(self):
        text = ("See [corpus](../testdata/parity/README.md#adding-a-case-1), [root](/README.md), "
                "[folder](../docs/), [web](https://unbbayes.org), [mail](mailto:a@b.c) and "
                "[here](#usage).\n## Usage\n[ref]: ../README.md\n")
        self.assertEqual(self.check(text), [])

    def test_missing_file_is_reported(self):
        problems = self.check("line\n[x](../testdata/parity/MISSING.md)\n")
        self.assertEqual(len(problems), 1)
        self.assertEqual(problems[0][1], 2)
        self.assertIn("broken link", problems[0][2])

    def test_missing_anchor_is_reported(self):
        problems = self.check("[x](../testdata/parity/README.md#no-such-heading)")
        self.assertIn("broken anchor", problems[0][2])

    def test_link_outside_the_repository_is_reported(self):
        self.assertEqual(len(self.check("[x](../../../etc/passwd)")), 1)

    def test_code_is_skipped(self):
        text = "`[x](missing.md)`\n```\n[y](missing.md)\n```\n"
        self.assertEqual(self.check(text), [])

    def test_html_and_reference_links_are_checked(self):
        text = '<a href="nope.md">x</a>\n[id]: also-nope.md\n'
        self.assertEqual(len(self.check(text)), 2)

    def test_github_slug(self):
        self.assertEqual(doc_links.github_slug("3. Try it"), "3-try-it")
        self.assertEqual(doc_links.github_slug("What's `new` in [1.0](x.md)?"), "whats-new-in-10")


class ReleaseKitTest(unittest.TestCase):
    """The Release kit section of REVIEW files."""

    GOOD = """# x review
## Release kit

| Item | Status |
|---|---|
| What's new and changelog | CHANGELOG.md |
| Tutorial | Not applicable: there is no client code yet to teach. |
| User guide or reference docs | the README |
| News post with pictures | N/A — nothing is published, so nothing to announce. |
| Screenshots and worked examples | the seven parity cases |
| Try-it build | the sdist |
| Test list | section 3 |

The review hub is index.html.

## 1. What is in it
tutorial news hub (outside the section, so it does not count)
"""

    def test_complete_kit_passes(self):
        self.assertEqual(release_kit.check_text("REVIEW.md", self.GOOD), [])

    def test_missing_section_is_reported(self):
        problems = release_kit.check_text("REVIEW.md", "# x\n## Try it\n")
        self.assertIn("no 'Release kit' section", problems[0][2])

    def test_missing_item_is_reported(self):
        text = self.GOOD.replace("| Test list | section 3 |\n", "")
        problems = release_kit.check_text("REVIEW.md", text)
        self.assertEqual([p[2] for p in problems],
                         ["release kit: no line for 'test list' (say where it is, or why it does not apply)"])

    def test_items_after_the_section_do_not_count(self):
        text = self.GOOD.replace("The review hub is index.html.\n", "")
        problems = release_kit.check_text("REVIEW.md", text)
        self.assertEqual(len(problems), 1)
        self.assertIn("review hub", problems[0][2])

    def test_not_applicable_without_reason_is_reported(self):
        text = self.GOOD.replace("Not applicable: there is no client code yet to teach.", "N/A")
        problems = release_kit.check_text("REVIEW.md", text)
        self.assertEqual(len(problems), 1)
        self.assertEqual(problems[0][1], 7)

    def test_review_globs(self):
        for path in ("REVIEW.md", "mcp/REVIEW-1.0.0.md", "reports/x/REVIEW.md"):
            self.assertTrue(common.matches(path, release_kit.REVIEW_GLOBS), path)
        self.assertFalse(common.matches(".claude/agents/reviewer.md", release_kit.REVIEW_GLOBS))


class GitDiffTest(unittest.TestCase):
    """``added_lines`` and ``changed_files`` on a throwaway repository."""

    def setUp(self):
        self.tmp = tempfile.TemporaryDirectory()
        self.addCleanup(self.tmp.cleanup)
        self.old_root = common.ROOT
        common.ROOT = Path(self.tmp.name)
        self.addCleanup(setattr, common, "ROOT", self.old_root)
        self.git("init", "-q")
        self.git("config", "user.email", "t@example.org")
        self.git("config", "user.name", "t")
        self.write("a.md", "one\ntwo\nthree\n")
        self.git("add", ".")
        self.git("commit", "-q", "-m", "base")

    def git(self, *args):
        subprocess.run(["git", *args], cwd=self.tmp.name, check=True, capture_output=True)

    def write(self, name, text):
        (Path(self.tmp.name) / name).write_text(text)

    def test_only_added_lines_with_their_numbers(self):
        self.write("a.md", "one\nTWO\nthree\nfour\n")
        self.write("b.md", "new\n")
        self.git("add", ".")
        self.git("commit", "-q", "-m", "change")
        self.assertEqual(common.added_lines("HEAD~1"),
                         {"a.md": [(2, "TWO"), (4, "four")], "b.md": [(1, "new")]})
        self.assertEqual(sorted(common.changed_files("HEAD~1")), ["a.md", "b.md"])

    def test_deleted_file_is_not_a_change_to_check(self):
        self.git("rm", "-q", "a.md")
        self.git("commit", "-q", "-m", "delete")
        self.assertEqual(common.changed_files("HEAD~1"), [])
        self.assertEqual(common.added_lines("HEAD~1"), {})


if __name__ == "__main__":
    unittest.main()
