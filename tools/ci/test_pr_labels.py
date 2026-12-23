"""Tests for pr_labels.py: a PR needs a gate:* and a project:* label, and the message says which is missing."""
import json
import os
import tempfile
import unittest
from unittest import mock

import pr_labels


class Problems(unittest.TestCase):
    def test_both_labels_present(self):
        for g in ("gate:auto", "gate:tl", "gate:rommel"):
            self.assertEqual(pr_labels.problems([g, "project:web", "claude-mac"]), [])

    def test_says_which_is_missing(self):
        self.assertEqual(pr_labels.problems(["project:web"]), ["gate"])
        self.assertEqual(pr_labels.problems(["gate:auto"]), ["project"])
        self.assertEqual(pr_labels.problems([]), ["gate", "project"])

    def test_lookalike_labels_do_not_count(self):
        self.assertEqual(pr_labels.problems(["gate:other", "project:"]), ["gate", "project"])
        self.assertEqual(pr_labels.problems(["gates:auto", "projects:web"]), ["gate", "project"])

    def test_bots_are_exempt(self):
        self.assertEqual(pr_labels.problems([], "dependabot[bot]", "Bot"), [])
        self.assertEqual(pr_labels.problems([], "someone", "User"), ["gate", "project"])


class Main(unittest.TestCase):
    def run_event(self, labels, login="rommelnc", typ="User", **main_args):
        ev = {"pull_request": {"number": 9, "labels": [{"name": n} for n in labels], "user": {"login": login, "type": typ}}}
        with tempfile.NamedTemporaryFile("w", suffix=".json", delete=False) as f:
            json.dump(ev, f)
        try:
            # no token in these tests' environment: nothing here may reach GitHub
            with mock.patch.dict(os.environ, {"GITHUB_EVENT_PATH": f.name, "GH_TOKEN": "", "GITHUB_TOKEN": ""}), \
                    mock.patch("builtins.print") as pr:
                code = pr_labels.main(**main_args)
                return code, " ".join(str(c.args[0]) for c in pr.call_args_list)
        finally:
            os.unlink(f.name)

    def test_exit_codes_and_messages(self):
        code, out = self.run_event(["gate:auto", "project:core"])
        self.assertEqual(code, 0)
        code, out = self.run_event(["project:core"])
        self.assertEqual(code, 1)
        self.assertIn("gate:auto", out)
        self.assertNotIn("project:web", out)
        code, out = self.run_event([])
        self.assertEqual(code, 1)
        self.assertIn("`gate:*`", out)
        self.assertIn("`project:*`", out)

    def test_without_a_token_the_events_labels_decide_and_nothing_waits(self):
        sleeps = []
        code, out = self.run_event(["project:core"], sleep=sleeps.append)
        self.assertEqual((1, []), (code, sleeps))

    def test_the_live_labels_decide_not_the_events(self):
        """#2699: the `unlabeled` half of a relabel has no gate label in its payload, yet the pull request has one by now."""
        sleeps = []
        code, out = self.run_event(["project:core"], read=lambda number: ["gate:auto", "project:core"], sleep=sleeps.append)
        self.assertEqual((0, []), (code, sleeps))
        self.assertIn("gate:auto", out)
        # and the other way round: the event still shows a label that has been taken off since
        code, out = self.run_event(["gate:tl", "project:core"], read=lambda number: ["project:core"], sleep=sleeps.append)
        self.assertEqual(1, code)

    def test_a_missing_kind_is_read_once_more_after_a_wait(self):
        answers = [["project:core"], ["gate:auto", "project:core"]]      # the second half of the relabel arrives in between
        asked, sleeps = [], []

        def read(number):
            asked.append(number)
            return answers[len(asked) - 1]

        code, out = self.run_event([], read=read, sleep=sleeps.append)
        self.assertEqual((0, [9, 9], [pr_labels.RETRY_SECONDS]), (code, asked, sleeps))
        self.assertEqual(10, pr_labels.RETRY_SECONDS)

    def test_still_missing_after_the_second_read_fails_with_one_wait_only(self):
        asked, sleeps = [], []
        code, out = self.run_event(["gate:auto", "project:core"], read=lambda number: asked.append(number) or ["project:core"],
                                   sleep=sleeps.append)
        self.assertEqual((1, 2, 1), (code, len(asked), len(sleeps)))
        self.assertIn("`gate:*`", out)

    def test_a_second_read_that_fails_keeps_the_first_answer(self):
        answers = [["project:core"], None]
        code, out = self.run_event([], read=lambda number: answers.pop(0), sleep=lambda s: None)
        self.assertEqual(1, code)
        self.assertNotIn("`project:*`", out)


class LiveLabels(unittest.TestCase):
    ENV = {"GH_TOKEN": "t0ken", "GITHUB_REPOSITORY": "UnBBayes/unbbayes"}

    def test_it_asks_the_issues_labels_api_for_this_pull_request(self):
        seen = {}

        class Response:
            def __enter__(self):
                return self

            def __exit__(self, *a):
                return False

            def read(self, *a):
                return json.dumps([{"name": "gate:auto"}, {"name": "project:core"}]).encode()

        def opener(request, timeout):
            seen["url"], seen["auth"] = request.full_url, request.get_header("Authorization")
            return Response()

        with mock.patch("builtins.print"):
            labels = pr_labels.live_labels(9, env=self.ENV, opener=opener)
        self.assertEqual(["gate:auto", "project:core"], labels)
        self.assertEqual("https://api.github.com/repos/UnBBayes/unbbayes/issues/9/labels?per_page=100", seen["url"])
        self.assertEqual("Bearer t0ken", seen["auth"])

    def test_no_token_no_repository_or_an_error_gives_none(self):
        def broken(request, timeout):
            raise OSError("no network")

        with mock.patch("builtins.print"):
            self.assertIsNone(pr_labels.live_labels(9, env={"GITHUB_REPOSITORY": "a/b"}, opener=broken))
            self.assertIsNone(pr_labels.live_labels(9, env={"GH_TOKEN": "t"}, opener=broken))
            self.assertIsNone(pr_labels.live_labels(9, env=self.ENV, opener=broken))


if __name__ == "__main__":
    unittest.main()
