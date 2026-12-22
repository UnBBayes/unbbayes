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
        pr = {"draft": False, "head": {"repo": {"full_name": "UnBBayes/unbbayes"}}, "title": "Fix the thing (#5)", "body": "Fixes #10 and closes #11.\nResolves UnBBayes/unbbayes#99? no\nCloses #10"}
        got = il.plan("pull_request_target", {"action": "opened", "pull_request": pr}, "UnBBayes/unbbayes")
        self.assertEqual(got, [("add", 10, ["status:in-review"]), ("add", 11, ["status:in-review"]), ("add", 99, ["status:in-review"])])

    def test_a_draft_pr_sets_nothing_and_ready_for_review_does(self):
        draft = {"draft": True, "head": {"repo": {"full_name": "UnBBayes/unbbayes"}}, "title": "wip", "body": "Fixes #10"}
        self.assertEqual(il.plan("pull_request_target", {"action": "opened", "pull_request": draft}, "UnBBayes/unbbayes"), [])
        self.assertEqual(il.plan("pull_request_target", {"action": "ready_for_review", "pull_request": dict(draft, draft=False)}, "UnBBayes/unbbayes"),
                         [("add", 10, ["status:in-review"])])

    def test_converting_to_draft_or_closing_a_pr_changes_nothing(self):
        pr = {"draft": True, "head": {"repo": {"full_name": "UnBBayes/unbbayes"}}, "title": "x", "body": "Fixes #10"}
        for action in ("converted_to_draft", "closed", "synchronize", "edited"):
            self.assertEqual(il.plan("pull_request_target", {"action": action, "pull_request": pr}, "UnBBayes/unbbayes"), [])

    def test_marking_in_review_also_takes_the_claimed_label_off(self):
        calls = []
        real = il.subprocess.run
        class R:                                   # `gh issue view` answers: open, no labels
            stdout = '{"state": "OPEN", "labels": []}'
        il.subprocess.run = lambda cmd, **k: (calls.append(cmd), R())[1]
        try:
            il.run([("add", 10, ["status:in-review"])], "UnBBayes/unbbayes")
        finally:
            il.subprocess.run = real
        edit = next(c for c in calls if c[:3] == ["gh", "issue", "edit"])
        self.assertIn("--add-label", edit)
        self.assertEqual("status:claimed", edit[edit.index("--remove-label") + 1])

    REPO = "UnBBayes/unbbayes"

    def ready(self, body, head=REPO):
        pr = {"draft": False, "title": "t", "body": body, "head": {"repo": {"full_name": head}}}
        return il.plan("pull_request_target", {"action": "opened", "pull_request": pr}, self.REPO)

    def test_gate_rommel_is_never_stripped(self):
        ev = {"action": "closed", "issue": {"number": 730, "labels": L("gate:rommel", "gate:tl", "status:claimed")}}
        self.assertEqual(il.plan("issues", ev), [("remove", 730, ["gate:tl", "status:claimed"])])
        ev["issue"]["labels"] = L("gate:rommel")
        self.assertEqual(il.plan("issues", ev), [])

    def test_only_a_bare_number_or_our_own_repo_counts(self):
        got = self.ready("Fixes #1, closes UnBBayes/unbbayes#2, fixes other/repo#3, resolves unbbayes/UnBBayes#4")
        self.assertEqual([n for _, n, _ in got], [1, 2, 4])
        self.assertEqual(il.closes("fixes other/repo#3", "UnBBayes/unbbayes"), [])

    def test_a_pr_from_a_fork_is_ignored(self):
        self.assertEqual(self.ready("Fixes #1", head="someone/unbbayes"), [])
        self.assertEqual([n for _, n, _ in self.ready("Fixes #1")], [1])
        pr = {"draft": False, "title": "t", "body": "Fixes #1", "head": {"repo": None}}      # a deleted fork has no repo
        self.assertEqual(il.plan("pull_request_target", {"action": "opened", "pull_request": pr}, self.REPO), [])

    def test_the_workflow_checks_out_the_script_without_cone_mode(self):
        wf = (pathlib.Path(__file__).resolve().parents[2] / ".github/workflows/issue-labels.yml").read_text()
        self.assertIn("sparse-checkout: tools/ci/issue_labels.py", wf)
        self.assertIn("sparse-checkout-cone-mode: false", wf)      # in cone mode a single-file path is not checked out

    def test_closing_keywords(self):
        self.assertEqual(il.closes("closes #1, Fixed: #2, resolved  #3, fixes owner/repo#4, refs #5, see #6, prefix#7"), [1, 2, 3])      # owner/repo#4 is another repo unless it is ours
        self.assertEqual(il.closes(None), [])


if __name__ == "__main__":
    unittest.main()
