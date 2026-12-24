#!/usr/bin/env python3
"""Tests of H6's analysis on made-up T4 conversations (#2853). They need numpy and scipy; CI has them."""
import os
import sys
import unittest

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import results  # noqa: E402
import runner  # noqa: E402
import t4_conversations as t4  # noqa: E402
try:
    import analysis_h6 as h6
    import simulate_h6
except ImportError:
    h6 = None

RIGHT = [0.5, 0.4, 0.8, 0.3, 0.64, 0.5, 0.7, 0.3, 0.5, 0.9, 0.7, 0.5]       # every identity holds: all residuals are 0


def grown(step, wobble=0.0):
    """Answers whose five residuals are `step` times the turn, plus or minus `wobble`. Turn by turn, one answer is moved that only its
    identity uses."""
    a = list(RIGHT)
    want = {t: step * t + wobble * (-1) ** i for i, t in enumerate((4, 5, 8, 11, 12))}
    a[3] += want[4] / (1 - a[1])            # identity 1 has q4 for itself, and so on
    a[4] += want[5] / a[0]
    a[7] += want[8] / (1 - a[5])
    a[10] -= want[11] / (1 - a[8])
    a[11] += want[12]
    return a


def lines(answers, provider="ollama"):
    """A line for every run of the schedule; answers(arm, item, seed) gives the twelve answers."""
    paid = provider != "ollama"
    return [{"model_id": "made-up:1b", "provider": provider, "access_date": "2026-12-24", "client": "r1-harness", "client_version": "1",
             "server_version": "mcp-v1.3.0", "task": "T4", "arm": arm, "seed": seed, "tier": "frontier" if paid else "mid-open",
             "freeze_sha": "a" * 40, "item": item, "answers": answers(arm, item, seed)}
            for arm in ("no-tools", "mcp") for seed, _, item in runner.schedule(runner.item_ids("T4"), paid)]


@unittest.skipIf(h6 is None, "needs numpy and scipy")
class H6(unittest.TestCase):

    def setUp(self):
        self.ids = runner.item_ids("T4")

    def growing(self, arm, item, seed):
        return RIGHT if arm == "mcp" else grown(0.01 + 0.001 * self.ids.index(item), 0.005)

    def test_the_made_up_answers(self):
        self.assertEqual(h6.TURNS, (4, 5, 8, 11, 12))
        self.assertLess(max(r["residual"] for r in t4.residuals(RIGHT)), 1e-12)
        for r in t4.residuals(grown(0.01)):
            self.assertAlmostEqual(r["residual"], 0.01 * r["turn"])

    def test_both_parts_are_shown(self):
        r = h6.report(lines(self.growing))
        self.assertTrue(r["h6_holds"])
        self.assertEqual(set(r["verdict"].values()), {"shown"})
        self.assertAlmostEqual(r["without the engine"][h6.LEFT_OUT][h6.REGISTERED]["slope"], 0.0115, delta=0.001)
        self.assertEqual((r["unreadable_answers"], r["excluded_runs"]), ({"mcp": 0, "no-tools": 0},) * 2)

    def test_what_stands_beside_the_tests(self):
        r = h6.report(lines(self.growing))
        self.assertTrue(r["statement"].startswith(h6.STATEMENT) and h6.LIMIT in r["statement"])
        same = r["beside the tests"]["same kind, turns 4 and 8"]
        self.assertAlmostEqual(same[self.ids[0]][0], 0.04 + 0.005)
        self.assertAlmostEqual(same[self.ids[0]][1], 0.08 + 0.005)

        def copied(arm, item, seed):                    # grows until turn 11, and the first answer again at turn 12
            a = grown(0.01)
            return RIGHT if arm == "mcp" else a[:11] + [a[0]]
        r = h6.report(lines(copied))
        self.assertIsNone(r["statement"])
        self.assertAlmostEqual(r["beside the tests"]["slope without turn 12"][h6.REGISTERED], 0.01)
        self.assertLess(r["without the engine"][h6.LEFT_OUT][h6.REGISTERED]["slope"], 0.001)     # almost all of the growth is hidden

    def test_a_conversation_that_broke_down_has_no_slope_beside(self):
        r = h6.report(lines(lambda a, i, s: RIGHT if a == "mcp" else [None] * 12))
        self.assertIn("not_computed", r["beside the tests"]["slope without turn 12"])
        self.assertEqual(r["beside the tests"]["same kind, turns 4 and 8"][self.ids[0]], (None, None))

    def test_the_registered_model_against_least_squares(self):
        import numpy as np
        table = {c: {t: 0.01 * t + 0.02 * ((3 * i + 7 * j) % 5) for j, t in enumerate(h6.TURNS)} for i, c in enumerate("abcd")}
        X = np.array([[c == d for d in "abcd"] + [t] for c in "abcd" for t in h6.TURNS], float)
        y = np.array([table[c][t] for c in "abcd" for t in h6.TURNS])
        beta = np.linalg.lstsq(X, y, rcond=None)[0]
        se = (((y - X @ beta) ** 2).sum() / 15 * np.linalg.inv(X.T @ X)[4, 4]) ** 0.5
        got = h6.slopes(table)[h6.REGISTERED]
        self.assertAlmostEqual(got["slope"], beta[4])
        self.assertAlmostEqual(got["p"], float(h6.stats.t.sf(beta[4] / se, 15)))

    def test_one_large_error_of_mcp_breaks_the_bound(self):
        r = h6.report(lines(lambda a, i, s: grown(0.01) if a == "mcp" and i == self.ids[0] else self.growing(a, i, s)))
        self.assertEqual(list(r["verdict"].values()), ["not shown", "shown"])
        self.assertAlmostEqual(r["with the engine"][12]["largest"], 0.12)
        self.assertFalse(r["h6_holds"])

    def test_one_bad_run_of_a_closed_model_shows_its_full_residual(self):
        bad = RIGHT[:11] + [RIGHT[11] + 0.027]
        r = h6.report(lines(lambda a, i, s: bad if (a, i, s) == ("mcp", self.ids[0], 2) else self.growing(a, i, s), "openai"))
        self.assertAlmostEqual(r["with the engine"][12]["largest"], 0.027)
        self.assertLess(r["with the engine"][12]["upper"], h6.BOUND)            # the bound is about the mean, and passes

    def test_an_unreadable_answer_of_mcp_counts_as_the_largest_error(self):
        broken = RIGHT[:11] + [None]
        r = h6.report(lines(lambda a, i, s: broken if a == "mcp" and i == self.ids[0] else self.growing(a, i, s)))
        self.assertEqual((r["with the engine"][12]["largest"], r["unreadable_answers"]["mcp"]), (1.0, 1))
        self.assertFalse(r["h6_holds"])

    def test_breaking_down_late_is_not_growth_by_itself(self):
        flat = lambda i: grown(0, 0)[:10] + [None, None]        # noqa: E731
        r = h6.report(lines(lambda a, i, s: RIGHT if a == "mcp" else flat(i)))
        self.assertTrue(r["without the engine"][h6.AS_ONE][h6.REGISTERED]["passed"])
        self.assertFalse(r["without the engine"][h6.LEFT_OUT][h6.REGISTERED]["passed"])
        self.assertFalse(r["h6_holds"])

    def test_the_three_runs_of_a_closed_model_are_one_value(self):
        t = h6.values(lines(lambda a, i, s: grown(0.01 * s), "openai"), "no-tools")
        self.assertEqual(len(t), 4)
        self.assertAlmostEqual(t[self.ids[0]][12], 0.24)
        only = h6.values(lines(lambda a, i, s: grown(0.01 * s)), "no-tools")            # open: the run at temperature 0
        self.assertAlmostEqual(max(v[12] for v in only.values()), 0.12)

    def test_a_conversation_without_a_run_leaves_no_result(self):
        made = lines(self.growing)
        for l in made:
            if l["item"] == self.ids[0]:
                del l["answers"]
                l["excluded"] = "timed out"
        r = h6.report(made)
        self.assertIn("not_computed", r["with the engine"])
        self.assertIn("not_computed", r["without the engine"][h6.AS_ONE])
        self.assertFalse(r["h6_holds"])
        self.assertGreaterEqual(r["excluded_runs"]["mcp"], 1)

    def test_a_part_of_the_results_is_refused(self):
        with self.assertRaisesRegex(results.ResultError, "no analysis before a model's last run"):
            h6.report(lines(self.growing)[1:])

    def test_the_simulation(self):
        registered, by_conversation, both = simulate_h6.shown(400, 0, 0.01)
        self.assertGreater(registered, 0.12)
        self.assertLess(both, 0.1)
        self.assertEqual(simulate_h6.bounded(50, simulate_h6.ENGINES["exact"]), 1.0)


if __name__ == "__main__":
    unittest.main()
