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
    def run_event(self, labels, login="rommelnc", typ="User"):
        ev = {"pull_request": {"number": 9, "labels": [{"name": n} for n in labels], "user": {"login": login, "type": typ}}}
        with tempfile.NamedTemporaryFile("w", suffix=".json", delete=False) as f:
            json.dump(ev, f)
        try:
            with mock.patch.dict(os.environ, {"GITHUB_EVENT_PATH": f.name}), mock.patch("builtins.print") as pr:
                return pr_labels.main(), " ".join(str(c.args[0]) for c in pr.call_args_list)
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


if __name__ == "__main__":
    unittest.main()
