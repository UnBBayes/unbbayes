"""Tests for tools/release/notes_check.py (#1101): run with
``python3 -m unittest tools/release/test_notes_check.py`` from the repository root.

The git steps run against a small repository made in a temporary folder; GitHub is replaced by a
fixed lookup table, so the tests need no network and no ``gh``.
"""

import os
import subprocess
import sys
import tempfile
import unittest

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import notes_check  # noqa: E402

HEADER = "UNBBAYES VERSION %s\n-----------------\n\nBUG LIST\nNumber\tRequest ID\tSummary\n"


def issue(number, closed=True, labels=("bug",), title=None):
    """An issue dict as github_lookup returns it."""
    return {"number": number, "title": title or "issue %d" % number, "closed": closed, "labels": sorted(labels)}


class NotesIds(unittest.TestCase):
    def test_reads_request_ids_of_table_rows_only(self):
        text = HEADER % "1.1.0" + "1\t12\t\tA fix.\n2\t444, 918\tTwo issues.\n3\t\t\tNo id.\n"
        text += "Request IDs are GitHub issues; see #77 and VERSION 2 in prose.\n"
        self.assertEqual(notes_check.notes_ids(text), {12, 444, 918})

    def test_empty_or_missing_text_has_no_ids(self):
        self.assertEqual(notes_check.notes_ids(""), set())
        self.assertEqual(notes_check.notes_ids(None), set())


class MissingFixes(unittest.TestCase):
    def test_reports_closed_bug_issues_not_listed(self):
        refs = {10: ["aaa"], 11: ["bbb"], 50: ["ccc"]}
        lookup = {10: [issue(10)], 11: [issue(11)], 50: [issue(60), issue(61, labels=("enhancement",))]}
        missing = notes_check.missing_fixes(refs, lookup, listed={10})
        self.assertEqual([f["number"] for f in missing], [11, 60])
        self.assertEqual(missing[1]["commits"], ["ccc"], "a fix reached through a pull request keeps the PR's commit")

    def test_skips_open_issues_other_labels_and_ignored(self):
        refs = {1: ["a"], 2: ["b"], 3: ["c"]}
        lookup = {1: [issue(1, closed=False)], 2: [issue(2, labels=("docs",))], 3: [issue(3)]}
        self.assertEqual(notes_check.missing_fixes(refs, lookup, set(), ignore={3: "test only"}), [])

    def test_label_is_configurable(self):
        refs = {4: ["d"]}
        lookup = {4: [issue(4, labels=("sf-bug",))]}
        self.assertEqual(notes_check.missing_fixes(refs, lookup, set()), [])
        self.assertEqual([f["number"] for f in notes_check.missing_fixes(refs, lookup, set(), label="sf-bug")], [4])

    def test_commits_of_one_fix_are_merged_without_duplicates(self):
        refs = {7: ["x", "y"], 70: ["y", "z"]}  # the issue and the pull request that closes it
        lookup = {7: [issue(7)], 70: [issue(7)]}
        self.assertEqual(notes_check.missing_fixes(refs, lookup, set())[0]["commits"], ["x", "y", "z"])


class Arguments(unittest.TestCase):
    def test_default_paths(self):
        self.assertEqual(notes_check.default_paths("RELEASE.txt"), ["src"])
        self.assertEqual(notes_check.default_paths("modules/unbbayes.learning/RELEASE.txt"), ["modules/unbbayes.learning"])

    def test_parse_ignore(self):
        self.assertEqual(notes_check.parse_ignore(["1924:flaky test only", "#12: build"]), {1924: "flaky test only", 12: "build"})
        self.assertEqual(notes_check.parse_ignore(None), {})
        for bad in ("1924", "x:reason", "12:"):
            with self.assertRaises(SystemExit):
                notes_check.parse_ignore([bad])


class GitSteps(unittest.TestCase):
    """commit_refs, show and other_notes on a real, temporary repository."""

    def setUp(self):
        self.tmp = tempfile.TemporaryDirectory()
        self.repo = self.tmp.name
        self.git("init", "-q")
        self.git("config", "user.email", "test@example.invalid")
        self.git("config", "user.name", "Test")
        self.write("RELEASE.txt", HEADER % "1.0.0" + "1\t5\t\tOld fix.\n")
        self.write("src/A.java", "class A {}\n")
        self.commit("First release (#5)")
        self.git("tag", "v1.0.0")
        self.write("src/A.java", "class A { int x; }\n")
        self.commit("Fix the reader (#12)\n\nFixes #13, see other/repo#99 and issue#98.")
        self.write("plugin/B.java", "class B {}\n")
        self.write("plugin/RELEASE.txt", HEADER % "0.1.0" + "1\t20\t\tPlug-in fix.\n")
        self.commit("Plug-in only (#20)")
        self.write("RELEASE.txt", HEADER % "1.0.1" + "1\t13\t\tReader fix.\n\n" + HEADER % "1.0.0" + "1\t5\t\tOld fix.\n")
        self.commit("Notes for 1.0.1")

    def tearDown(self):
        self.tmp.cleanup()

    def git(self, *args):
        return subprocess.run(["git"] + list(args), cwd=self.repo, check=True, capture_output=True, text=True).stdout

    def write(self, path, text):
        full = os.path.join(self.repo, path)
        os.makedirs(os.path.dirname(full), exist_ok=True)
        with open(full, "w") as handle:
            handle.write(text)

    def commit(self, message):
        self.git("add", "-A")
        self.git("commit", "-q", "-m", message)

    def test_commit_refs_takes_only_the_components_commits_and_this_repos_numbers(self):
        refs = notes_check.commit_refs("v1.0.0", "HEAD", ["src"], cwd=self.repo)
        self.assertEqual(sorted(refs), [12, 13], "#20 touched plugin/ only; other/repo#99 and issue#98 are not ours")
        self.assertEqual(len(refs[12]), 1)

    def test_show_returns_empty_for_a_file_absent_at_the_ref(self):
        self.assertEqual(notes_check.show("v1.0.0", "plugin/RELEASE.txt", cwd=self.repo), "")
        self.assertIn("Reader fix", notes_check.show("HEAD", "RELEASE.txt", cwd=self.repo))

    def test_other_notes_finds_ids_in_other_components(self):
        self.assertEqual(notes_check.other_notes("HEAD", "RELEASE.txt", cwd=self.repo), {20: ["plugin/RELEASE.txt"]})

    def test_end_to_end_without_github(self):
        refs = notes_check.commit_refs("v1.0.0", "HEAD", ["src"], cwd=self.repo)
        listed = notes_check.notes_ids(notes_check.show("HEAD", "RELEASE.txt", cwd=self.repo))
        lookup = {12: [issue(13)], 13: [issue(13)]}  # #12 is the pull request that closes #13
        self.assertEqual(notes_check.missing_fixes(refs, lookup, listed), [])
        listed.discard(13)  # the 1.0.1 line forgotten: the case of #1000
        self.assertEqual([f["number"] for f in notes_check.missing_fixes(refs, lookup, listed)], [13])


if __name__ == "__main__":
    unittest.main()
