#!/usr/bin/env python3
"""Tests of H7's analysis on made-up T5 runs (#2853). They need numpy and scipy; CI has them."""
import json
import os
import sys
import unittest

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import results  # noqa: E402
try:
    import analysis_h7 as h7
    import simulate_h7
except ImportError:
    h7 = None


def lines(call, repeats=3, **fields):
    """A line per prompt, server and repeat; call(server, place of the prompt within its label, label, repeat) says if UnBBayes was called."""
    places = {}
    out = []
    for i, label in h7.prompts().items():
        k = places[label] = places.get(label, -1) + 1
        for server in (h7.BEFORE, h7.AFTER):
            for r in range(1, repeats + 1):
                out.append({"client": "claude-code", "client_version": "1", "model_id": "made-up", "arm": "mcp", "server_version": server,
                            "prompt_id": i, "label": label, "repeat": r, "tool_called": call(server, k, label, r),
                            "freeze_sha": "a" * 40, **fields})
    return out


def better(gained, false_runs=0):
    """1.0 calls on the first 8 should-use prompts, 1.1 on `gained` more, and in the first `false_runs` of the 30 other runs."""
    return lambda s, k, label, r: (k < 8 + (gained if s == h7.AFTER else 0) if label == "should-use"
                                   else s == h7.AFTER and 3 * k + r <= false_runs)


@unittest.skipIf(h7 is None, "needs numpy and scipy")
class H7(unittest.TestCase):

    def test_the_prompts(self):
        labels = list(h7.prompts().values())
        self.assertEqual((labels.count("should-use"), labels.count("should-not-use"), len(labels)), (20, 10, 30))

    def test_more_calls_with_few_false_ones_hold(self):
        r = h7.report(lines(better(6, 3)))
        self.assertTrue(r["h7_holds"])
        self.assertEqual((r["should-use"]["gained"], r["should-use"]["lost"], r["should-use"]["verdict"]), (6, 0, "shown"))
        self.assertAlmostEqual(r["should-use"]["p"], 0.5 ** 6)
        self.assertAlmostEqual(r["should-not-use"]["false_call_rate"], 0.1)             # "at or below 10%"
        self.assertEqual((r["call_rate"][h7.BEFORE], r["call_rate"][h7.AFTER]), (0.4, 0.7))
        self.assertEqual({k: v["gained"] for k, v in r["by_repeat"].items()}, {1: 6, 2: 6, 3: 6})

    def test_one_false_call_too_many(self):
        r = h7.report(lines(better(6, 4)))
        self.assertEqual((r["should-use"]["verdict"], r["should-not-use"]["at_most_10_percent"], r["h7_holds"]), ("shown", False, False))

    def test_a_reply_that_was_cut_short_does_not_help(self):
        made = lines(better(6, 2))                                  # two false calls in 30 runs
        others = [l for l in made if l["label"] == "should-not-use" and l["server_version"] == h7.AFTER and not l["tool_called"]]
        others[0]["failure"] = "length"
        r = h7.report(made)
        self.assertEqual((r["h7_holds"], r["cut_short"]), (True, {h7.BEFORE: {}, h7.AFTER: {"length": 1}}))      # 3 of 30: exactly 10%
        others[1]["failure"] = "bad-tool-call"
        r = h7.report(made)
        rates = [r["should-not-use"][k] for k in ("false_call_rate", "false_call_rate_with_cut_short_as_calls")]
        self.assertEqual([round(x, 4) for x in rates], [0.0667, 0.1333])
        self.assertEqual((r["should-use"]["verdict"], r["h7_holds"], r["statement"]), ("shown", False, None))
        self.assertEqual(r["cut_short"][h7.AFTER], {"length": 1, "bad-tool-call": 1})

    def test_gains_that_come_from_replies_cut_short_with_1_0_do_not_count(self):
        made = lines(better(6))
        for l in made:                                              # with 1.0.0 every run of the six gained prompts was cut short
            if l["label"] == "should-use" and l["server_version"] == h7.BEFORE and not l["tool_called"] and l["prompt_id"] < "u15":
                l["failure"] = "context"
        r = h7.report(made)
        self.assertEqual((r["h7_holds"], r["statement"]), (False, None))
        r = r["should-use"]
        self.assertEqual((r["verdict"], r["passed"], r["gained"], r["if_cut_short_with_before_were_calls"]["gained"]), ("not shown", True, 6, 0))

    def test_both_servers_were_asked_by_the_same_model(self):
        made = lines(better(6), served_model="m-1", access_date="2027-01-05")
        self.assertEqual(h7.report(made)["access_dates"], {h7.BEFORE: ["2027-01-05"], h7.AFTER: ["2027-01-05"]})
        for l in made:
            if l["server_version"] == h7.AFTER:
                l["served_model"] = "m-2"
        with self.assertRaisesRegex(results.ResultError, "different models"):
            h7.report(made)

    def test_four_changes_can_never_pass(self):
        self.assertEqual(h7.report(lines(better(4)))["should-use"]["verdict"], "too few changes")
        self.assertEqual(h7.report(lines(better(h7.FEWEST_CHANGES)))["should-use"]["verdict"], "shown")

    def test_a_client_that_already_calls_has_no_room(self):
        def call(base):
            return lambda s, k, label, r: label == "should-use" and k < (base if s == h7.BEFORE else 20)
        verdicts = {n: h7.report(lines(call(n)))["should-use"] for n in (15, 16, 20)}
        self.assertEqual([(v["called_with_before"], v["five_gains_possible"], v["verdict"]) for v in verdicts.values()],
                         [(15, True, "shown"), (16, False, "no room to show it"), (20, False, "no room to show it")])

    def test_an_earlier_result_of_the_same_model_and_client_is_named(self):
        self.assertIsNone(h7.report(lines(better(6)))["known_before_the_freeze"])
        r = h7.report(lines(better(6), model_id="claude-haiku-5-5"))
        self.assertIn("19 of 20", r["known_before_the_freeze"])
        self.assertIn("CLAUDE.md", r["known_before_the_freeze"])
        self.assertIsNone(h7.report(lines(better(6), model_id="claude-haiku-5-5", client="other"))["known_before_the_freeze"])

    def test_the_known_results_are_those_of_the_pilot_files(self):
        folder = os.path.join(os.path.dirname(h7.PROMPTS), "results")
        for (_, model), count in h7.KNOWN.items():
            runs = {}
            with open(os.path.join(folder, "before-1.0.0-%s.jsonl" % model)) as f:
                for l in map(json.loads, f):
                    if l["arm"] == "mcp" and l["label"] == "should-use":
                        runs.setdefault(l["prompt_id"], {})[l["repeat"]] = l["tool_called"]
            self.assertEqual((len(runs), sum(h7.called(r, True) for r in runs.values())), (20, count))

    def test_mcnemar_by_hand(self):
        r = h7.mcnemar([(False, True)] * 7 + [(True, False)] * 2 + [(True, True)] * 5)
        self.assertAlmostEqual(r["p"], (36 + 9 + 1) / 512)                              # 7, 8 or 9 of 9 changes
        self.assertEqual(h7.mcnemar([(True, False)] * 9)["p"], 1.0)
        self.assertEqual(h7.mcnemar([(True, True)] * 20)["p"], 1.0)

    def test_two_of_three_runs_decide_a_prompt_and_a_tie_counts_against_h7(self):
        self.assertTrue(h7.called({1: True, 2: False, 3: True}, tie=False))
        self.assertFalse(h7.called({1: True, 2: False, 3: False}, tie=True))
        self.assertEqual([h7.called({1: True, 2: False, 3: None}, tie=t) for t in (True, False)], [True, False])
        made = lines(better(5))
        for l in made:                      # one of the five gained prompts loses a run and has a miss: a tie with 1.1
            if l["server_version"] == h7.AFTER and l["prompt_id"] == "u09" and l["repeat"] < 3:
                l.update({"excluded": "outage"} if l["repeat"] == 1 else {"tool_called": False})
        r = h7.report(made)
        self.assertEqual((r["should-use"]["gained"], r["should-use"]["verdict"]), (4, "too few changes"))
        self.assertEqual(r["excluded_runs"], {h7.BEFORE: 0, h7.AFTER: 1})

    def test_what_is_refused(self):
        good = lines(better(6))
        for change, words in (({"freeze_sha": None}, "pilot data"), ({"arm": "no-tools"}, "not a run of H7"), ({"model_id": "other"}, "at a time"),
                              ({"model_digest": "new"}, "at a time"), ({"settings": {"num_ctx": 9}}, "at a time"),
                              ({"server_version": "1.1.0-SNAPSHOT"}, "not a run of H7")):
            with self.assertRaisesRegex(results.ResultError, words):
                h7.report([dict(good[0], **change)] + good[1:])
        with self.assertRaisesRegex(results.ResultError, "1 runs are missing"):
            h7.report(good[1:])
        with self.assertRaisesRegex(results.ResultError, "two runs"):
            h7.report(good + good[:1])

    def test_extra_runs_are_refused(self):
        good = lines(better(4))
        more = [dict(l, repeat=r, tool_called=True) for l in good for r in (4, 5, 6, 7)
                if (l["prompt_id"], l["server_version"], l["repeat"]) == ("u13", h7.AFTER, 1)]
        self.assertEqual(len(more), 4)
        with self.assertRaisesRegex(results.ResultError, r"runs \[4, 5, 6, 7\] are extra"):
            h7.report(good + more)
        with self.assertRaisesRegex(results.ResultError, "are extra"):
            h7.report(lines(better(6), repeats=5))

    def test_claude_desktop_has_one_run_by_hand(self):
        r = h7.report(lines(better(6), repeats=1, client=h7.BY_HAND))
        self.assertTrue(r["by_hand"] and r["h7_holds"])

    def test_the_simulation(self):
        self.assertLess(simulate_h7.passed(500, 0.5, 0.5), 0.06)
        self.assertGreater(simulate_h7.passed(300, 0.2, 0.8), 0.9)


if __name__ == "__main__":
    unittest.main()
