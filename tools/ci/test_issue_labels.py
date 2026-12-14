"""Tests for issue_labels.py. Run: python3 -m unittest tools/ci/test_issue_labels.py"""
import pathlib
import sys
import unittest

sys.path.insert(0, str(pathlib.Path(__file__).resolve().parent))
import issue_labels as il

L = lambda *n: [{"name": x} for x in n]


class PlanTest(unittest.TestCase):
    def test_a_closed_issue_loses_status_ready_and_gate_labels_only(self):
        ev = {"action": "closed", "issue": {"number": 188, "labels": L("agent-ready", "status:in-review", "gate:tl", "bug", "project:core")}}
        self.assertEqual(il.plan("issues", ev), [("remove", 188, ["agent-ready", "gate:tl", "status:in-review"])])

    def test_a_closed_issue_without_stale_labels_needs_no_action(self):
        self.assertEqual(il.plan("issues", {"action": "closed", "issue": {"number": 1, "labels": L("bug")}}), [])

    def test_other_issue_events_do_nothing(self):
        self.assertEqual(il.plan("issues", {"action": "labeled", "issue": {"number": 1, "labels": L("status:claimed")}}), [])
        self.assertEqual(il.plan("issues", {"action": "reopened", "issue": {"number": 1, "labels": L("status:claimed")}}), [])

    def test_a_pr_that_is_ready_marks_the_issues_it_closes_as_in_review(self):
        pr = {"draft": False, "title": "Fix the thing (#5)", "body": "Fixes #10 and closes #11.\nResolves other/repo#99? no\nCloses #10"}
        got = il.plan("pull_request_target", {"action": "opened", "pull_request": pr})
        self.assertEqual(got, [("add", 10, ["status:in-review"]), ("add", 11, ["status:in-review"]), ("add", 99, ["status:in-review"])])

    def test_a_draft_pr_sets_nothing_and_ready_for_review_does(self):
        draft = {"draft": True, "title": "wip", "body": "Fixes #10"}
        self.assertEqual(il.plan("pull_request_target", {"action": "opened", "pull_request": draft}), [])
        self.assertEqual(il.plan("pull_request_target", {"action": "ready_for_review", "pull_request": dict(draft, draft=False)}),
                         [("add", 10, ["status:in-review"])])

    def test_converting_to_draft_or_closing_a_pr_changes_nothing(self):
        pr = {"draft": True, "title": "x", "body": "Fixes #10"}
        for action in ("converted_to_draft", "closed", "synchronize", "edited"):
            self.assertEqual(il.plan("pull_request_target", {"action": action, "pull_request": pr}), [])

    def test_closing_keywords(self):
        self.assertEqual(il.closes("closes #1, Fixed: #2, resolved  #3, fixes owner/repo#4, refs #5, see #6, prefix#7"), [1, 2, 3, 4])
        self.assertEqual(il.closes(None), [])


if __name__ == "__main__":
    unittest.main()
