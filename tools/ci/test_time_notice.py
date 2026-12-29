"""The two notices of the CI time guard (#3624). Run: python3 -m unittest tools/ci/test_time_notice.py"""
import contextlib
import io
import json
import os
import tempfile
import unittest
import zipfile
from pathlib import Path
from unittest import mock

import time_notice as tn

T = tn.thresholds()
SLOW = {"new": True, "job": "build", "class": "unbbayes.prs.id.DecisionOrderTest", "now": 19.2, "p90": None}
FILE = "src/test/java/unbbayes/prs/id/DecisionOrderTest.java"
SHA = "a" * 40


class GitHub:
    """Answers the reads of time_notice from memory, and keeps what it writes."""

    def __init__(self, files=(FILE,), comments=(), labels=(), issues=(), head=SHA, state="open", artifacts=()):
        self.files, self.comments, self.labels, self.issues, self.head, self.state = files, comments, labels, issues, head, state
        self.artifacts, self.sent = artifacts, []

    def __call__(self, path, *args, data=None, raw=False):
        if data is not None:
            self.sent.append((path, data))
            return {"number": 99}
        if path.startswith("commits/"):
            return [{"number": 7, "state": self.state, "head": {"sha": self.head}, "base": {"repo": {"full_name": tn.REPO}},
                     "labels": [{"name": n} for n in self.labels]}]
        if path.startswith("actions/artifacts?name="):
            name = path.split("name=")[1].split("&")[0]
            return {"artifacts": [{"id": i, "expired": False, "created_at": day + "T12:00:00Z", "workflow_run":
                                   {"head_branch": branch, "head_repository_id": 1, "repository_id": 1}}
                                  for i, (n, day, branch, _) in enumerate(self.artifacts) if n == name]}
        if path.startswith("actions/artifacts/"):
            out = io.BytesIO()
            with zipfile.ZipFile(out, "w") as z:
                z.writestr("x.json", json.dumps(self.artifacts[int(path.split("/")[2])][3]))
            return out.getvalue()
        page = {"pulls/7/files": [{"filename": f, "status": "added"} for f in self.files], "issues/7/comments": self.comments, "issues": self.issues}
        return [list(page[path.split("?")[0]])]


def run(github, command, **env):
    out = io.StringIO()
    with mock.patch.object(tn, "gh", github), mock.patch.dict(os.environ, env), contextlib.redirect_stdout(out):
        tn.main([command])
    return out.getvalue().strip()


def by_bot(body, who=tn.BOT):
    return {"id": 5, "user": {"login": who}, "body": body}


class PullRequest(unittest.TestCase):

    def say(self, github, flags=(SLOW,)):
        return run(github, "pr", FLAGS=json.dumps(list(flags)), HEAD_SHA=SHA, RUN_URL="https://x/1")

    def test_a_slow_test_of_its_own_gets_one_comment(self):
        g = GitHub()
        self.assertEqual("#7: comment written", self.say(g, [SLOW, {**SLOW, "job": "headless", "now": 26}]))
        (path, data), = g.sent
        self.assertEqual("issues/7/comments", path)
        self.assertIn("| `DecisionOrderTest` | 19 s in build, 26 s in headless | a new test class: up to 10 s |", data["body"])
        self.assertIn("all of them at night", data["body"])

    def test_the_comment_is_updated_and_says_when_it_is_over(self):
        g = GitHub(comments=[by_bot(tn.MARK, "somebody"), by_bot(tn.MARK + "\nold")])
        self.say(g)
        self.say(g, [])
        self.assertEqual(["issues/comments/5"] * 2, [p for p, _ in g.sent])
        self.assertIn(tn.GONE, g.sent[1][1]["body"])
        g = GitHub(comments=[by_bot(g.sent[1][1]["body"])])
        self.assertEqual("#7: nothing to say", self.say(g, []))
        self.assertEqual([], g.sent)

    def test_somebody_else_s_slow_test_is_not_named(self):
        g = GitHub(files=["src/main/java/unbbayes/A.java", "src/test/java/unbbayes/other/DecisionOrderTest.java"])
        self.assertEqual("#7: nothing to say", self.say(g))
        self.assertEqual([], g.sent)

    def test_nothing_is_written_for_an_older_commit_a_closed_or_an_accepted_pull_request(self):
        for g in (GitHub(head="b" * 40), GitHub(state="closed"), GitHub(labels=[T["accepted_label"]])):
            self.say(g)
            self.assertEqual([], g.sent)

    def test_text_from_a_log_can_t_get_into_the_comment(self):
        for bad in ({"class": "a.B` @everyone"}, {"class": "a.B\n# x"}, {"job": "build](https://x)"}, {"job": "a|b"}):
            self.assertEqual([], tn.clean([{**SLOW, **bad}]))
        self.assertRaises(ValueError, tn.clean, [{**SLOW, "now": "1 @x"}])
        self.assertEqual([SLOW], tn.clean([SLOW]))

    def test_an_older_class_names_main_s_time(self):
        body = tn.pr_comment([{**SLOW, "new": False, "p90": 4.0}], "u", T)
        self.assertIn("9 of 10 Builds of main take up to 4.0 s: not over 25% and 5 s more", body)

    def test_only_test_classes_that_may_fail_are_handed_over(self):
        f = {"kind": "new-class", "name": "build|unbbayes|a.B$C", "now": 12.345, "p90": None, "fails": True}
        flags = [f, {**f, "fails": False}, {**f, "kind": "job", "name": "build"}]
        self.assertEqual([{"new": True, "job": "build", "class": "a.B$C", "now": 12.3, "p90": None}], tn.test_flags(flags))
        self.assertEqual(1, len(tn.own(tn.test_flags(flags), ["src/test/java/a/B.java"])), "a class inside another is in its file")


def night(p50, n=20, **classes):
    return {"jobs": {"build": {"n": n, "p50": p50, "p90": p50}},
            "classes": {**{"build|unbbayes|a." + k: {"n": 20, "p50": v, "p90": v} for k, v in classes.items()}, "headless|unbbayes|a.X": {"p50": 99}}}


class Main(unittest.TestCase):

    def measure(self, now, artifacts=()):
        with tempfile.TemporaryDirectory() as d, mock.patch.object(tn, "gh", GitHub(artifacts=artifacts)):
            good = Path(d) / "good.json"
            return tn.measure(now, good, "2026-12-29"), json.loads(good.read_text()) if good.exists() else None

    def test_what_grew_most_since_the_last_good_night(self):
        old, new = night(250, Old=5, Same=3), night(506, New=33, Old=9, Same=3, Small=1, Tiny=.5, Rare=80)
        new["classes"]["build|unbbayes|a.Rare"]["n"] = 4
        m, good = self.measure(new, [
            ("ci-time-baseline", "2026-12-24", "main", night(240)), ("ci-time-baseline", "2026-12-25", "main", old),
            ("ci-time-baseline", "2026-12-26", "main", night(380)), ("ci-time-baseline", "2026-12-27", "topic", night(100))])
        self.assertEqual(("2026-12-25", 250, 506, 20), (m["good_day"], m["good_median"], m["median"], m["runs"]))
        self.assertEqual([("a.New", None, 33), ("a.Old", 5, 9), ("a.Small", None, 1)], [(r["class"], r["before"], r["now"]) for r in m["grown"]])
        self.assertEqual({"day": "2026-12-25", **old}, good)

    def test_the_night_that_was_handed_on_comes_first_and_keeps_its_day(self):
        m, good = self.measure(night(506), [("ci-time-good", "2027-01-20", "main", {"day": "2026-12-25", **night(250)})])
        self.assertEqual(("2026-12-25", "2026-12-25"), (m["good_day"], good["day"]))

    def test_a_good_night_is_kept_and_too_few_builds_say_nothing(self):
        self.assertEqual("2026-12-29", self.measure(night(280))[1]["day"])
        self.assertEqual((None, None), self.measure(night(500, n=9)))
        m, good = self.measure(night(500))
        self.assertEqual((None, [], None), (m["good_day"], m["grown"], good))

    def tell(self, median, issue=None, day="2026-12-29"):
        m = {"day": day, "median": median, "runs": 20, "good_day": "2026-12-25", "good_median": 270,
             "grown": [{"class": "a.NewTest", "before": None, "now": 33}, {"class": "a.OldTest", "before": 5.5, "now": 9}]}
        g = GitHub(issues=[{"number": 1, "title": tn.TITLE, "user": {"login": "somebody"}, "body": ""}] + ([issue] if issue else []))
        return run(g, "main", MEASURED=json.dumps(m)), g.sent

    def issue(self, body):
        return {"number": 4, "title": tn.TITLE, "user": {"login": tn.BOT}, "body": body}

    def test_over_the_goal_opens_one_issue_and_then_updates_it(self):
        said, ((path, data),) = self.tell(506)
        self.assertEqual(("opened #99", "issues", ["area:ci-speed"]), (said, path, data["labels"]))
        for text in ("For the Chief of Staff to route", "**506 s**", "The goal is 300 s", "| `NewTest` | new | 33 s |", "| `OldTest` | 5.5 s | 9.0 s |"):
            self.assertIn(text, data["body"])
        said, ((path, _),) = self.tell(490, self.issue(data["body"]), "2026-12-30")
        self.assertEqual(("#4: updated", "issues/4"), (said, path))

    def test_it_closes_after_three_nights_in_a_row_under_the_goal(self):
        body, seen = tn.issue_body({"day": "2026-12-29", "median": 506, "runs": 20, "grown": []}, 0, T), []
        for median, day in ((290, "30"), (290, "30"), (280, "31"), (310, "32"), (290, "33"), (290, "34"), (300, "35")):
            said, ((_, data),) = self.tell(median, self.issue(body), "2026-12-" + day)
            body = data["body"]
            seen.append((tn.NIGHTS.search(body).group(1), data.get("state")))
        self.assertEqual([("1", None), ("1", None), ("2", None), ("0", None), ("1", None), ("2", None), ("3", "closed")], seen)

    def test_under_the_goal_opens_nothing(self):
        self.assertEqual(("under the goal, and no issue is open", []), self.tell(250))


if __name__ == "__main__":
    unittest.main()
