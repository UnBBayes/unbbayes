"""Tests for H1's analysis (#2853) on made-up results over the real T1 questions. Needs numpy and scipy (pgmpy's).
Run: (cd mcp/eval/r1 && python3 -m unittest -v test_analysis_h1)"""
import unittest
from unittest import mock

import models
import results
import test_analysis_h2
from test_analysis_h2 import filled

try:
    import analysis_h1
except ImportError:
    analysis_h1 = None


def made_up(shares, seed=1, **kw):
    """T1 lines of one model where each arm is right with the probability given for it."""
    lines = []
    for i, (arm, share) in enumerate(shares.items()):
        drawn = test_analysis_h2.made_up(lambda a, q, share=share: share, seed=seed * 100 + i, **kw)
        lines += [dict(l, arm=arm, **({"sandbox": "sandbox-exec/" + "0" * 64} if arm in results.CODE_ARMS else {})) for l in drawn if l["arm"] == "mcp"]
    return lines


@unittest.skipIf(analysis_h1 is None, "needs numpy and scipy")
class H1(unittest.TestCase):

    def test_holm(self):
        self.assertEqual(analysis_h1.holm({"a": 0.04, "b": 0.001}), {"a": True, "b": True})
        self.assertEqual(analysis_h1.holm({"a": 0.04, "b": 0.03}), {"a": False, "b": False})
        self.assertEqual(analysis_h1.holm({"a": 0.2, "b": 0.02}), {"a": False, "b": True})

    def test_a_perfect_mcp(self):
        r = analysis_h1.report(filled(made_up({"no-tools": 0.4, "mcp": 1.0, "pgmpy-code": 1.0, "problog": 0.9})))
        self.assertTrue(r["h1_holds"])
        self.assertEqual(set(r["verdict"].values()), {"shown"})
        self.assertGreater(r["versions"]["main"]["against_no_tools"]["lower95"], 0.4)

    def test_a_worse_mcp_is_not_called_as_good(self):
        r = analysis_h1.h1(made_up({"no-tools": 0.4, "mcp": 0.85, "pgmpy-code": 0.97}))
        self.assertFalse(r["passed"]["not_worse_than_code"])
        self.assertTrue(r["passed"]["better_than_no_tools"])
        self.assertLess(r["against_code"]["difference"], -0.05)

    def test_the_p_value_agrees_with_the_bound(self):
        for seed in range(1, 6):
            c = analysis_h1.h1(made_up({"no-tools": 0.4, "mcp": 0.95, "pgmpy-code": 0.95}, seed=seed))["against_code"]
            self.assertEqual(c["p"] < 0.05, c["lower95"] > -0.03)

    def test_the_fit_gives_back_the_observed_shares(self):
        r = analysis_h1.h1(made_up({"no-tools": 0.4, "mcp": 0.9, "pgmpy-code": 0.8, "problog": 0.6}))
        for arm, share in r["observed"].items():
            self.assertAlmostEqual(r["accuracy"][arm], share, delta=0.01)

    def test_a_missing_arm_and_questions_no_program_can_answer(self):
        lines = made_up({"no-tools": 0.4, "mcp": 1.0, "pgmpy-code": 0.9})
        with self.assertRaises(results.ResultError):
            analysis_h1.h1([l for l in lines if l["arm"] != "pgmpy-code"])
        out = [dict(l, correct=False, failure="context") if l["arm"] == "no-tools" else l for l in lines]
        none_fit = analysis_h1.report(filled(out))                          # no network fits: the rest is still reported
        self.assertIn("missing", none_fit["versions"]["networks that fit no-tools"]["not_computed"])
        self.assertTrue(none_fit["versions"]["main"]["passed"]["not_worse_than_code"])
        self.assertFalse(none_fit["h1_holds"])
        r = analysis_h1.report(filled(lines), {"pgmpy-code": [lines[0]["item"]]})
        self.assertEqual(r["versions"]["without questions a correct pgmpy program cannot answer"]["n"],
                         {"no-tools": 209, "mcp": 209, "pgmpy-code": 209, "problog": 209})

    def test_what_problog_cannot_answer_says_nothing_about_mcp(self):
        lines = made_up({"no-tools": 0.4, "mcp": 1.0, "pgmpy-code": 1.0, "problog": 0.3})
        wide = sorted({l["item"] for l in lines if l["query_width"] >= 5})
        r = analysis_h1.report(filled(lines), {"problog": wide, "pgmpy-code": []})
        self.assertEqual(r["verdict"], analysis_h1.report(filled(lines))["verdict"])
        self.assertEqual(set(r["verdict"].values()), {"shown"})
        self.assertEqual({(v["n"]["mcp"], v["n"]["pgmpy-code"]) for v in r["versions"].values()}, {(210, 210)})
        own = [l["correct"] for l in lines if l["arm"] == "problog" and l["item"] not in wide]
        self.assertEqual(r["own_limits"], {"problog": {"n": len(own), "observed": sum(own) / len(own)}})

    def test_the_test_by_network(self):
        r = analysis_h1.network_test([0.1, -0.1, 0.0, 0.2])                 # by hand: mean 0.05, standard error 0.0645
        self.assertAlmostEqual(r["difference"], 0.05)
        self.assertAlmostEqual(r["p"], 0.2475, places=3)                    # t = 0.7746 with 3 degrees of freedom
        self.assertAlmostEqual(r["lower95"], -0.1019, places=3)
        for equal, margin, passed in ((0.0, 0.03, True), (0.0, 0.0, False), (-0.03, 0.03, False), (0.1, 0.0, True)):
            self.assertEqual(analysis_h1.network_test([equal] * 42, margin)["p"] < 0.025, passed, (equal, margin))

    def test_an_mcp_that_fails_on_whole_networks(self):
        """mcp fails all the questions of two networks, code fails 15 questions of 15 other networks: the main test takes the
        ten failures as ten pieces of evidence and is passed, the test by network isn't."""
        lines = made_up({"no-tools": 0.4, "mcp": 1.0, "pgmpy-code": 1.0})
        nets, first = sorted({l["network"] for l in lines}), {}
        for l in lines:
            first.setdefault(l["network"], l["item"])
        spread = {first[net] for net in nets[1:16]}
        out = [dict(l, correct=False) if (l["arm"] == "mcp" and l["network"] in (nets[0], nets[20]))
               or (l["arm"] == "pgmpy-code" and l["item"] in spread) else l for l in lines]
        r = analysis_h1.report(filled(out))
        main, nets_only = r["versions"]["main"], r["versions"]["by network"]
        self.assertAlmostEqual(nets_only["against_code"]["difference"], 5 / 210)
        self.assertEqual((nets_only["against_code"]["networks"], nets_only["n"]["mcp"]), (42, 210))
        self.assertTrue(main["passed"]["not_worse_than_code"])
        self.assertFalse(nets_only["passed"]["not_worse_than_code"])
        self.assertTrue(nets_only["passed"]["better_than_no_tools"])
        self.assertIn("by network", r["verdict"]["not_worse_than_code"])
        self.assertTrue(r["h1_holds"])                                      # reported beside it: the rule doesn't change

    def test_no_report_before_a_models_last_run(self):
        reports = (analysis_h1.report, test_analysis_h2.analysis_h2.report)
        full = filled(made_up({"no-tools": 0.4, "mcp": 1.0, "pgmpy-code": 1.0}))
        hot = next(l for l in full if l["arm"] == "mcp" and l["seed"] == 3)
        for report in reports:
            for one in (full[0], hot):                      # a run at temperature 0, and one of the two at 0.7
                with self.assertRaisesRegex(results.ResultError, "%s has no line yet for 1 of its 294 runs" % one["arm"]):
                    report([l for l in full if l is not one])
            for arm in ("no-tools", "mcp", "pgmpy-code", "problog"):
                with self.assertRaisesRegex(results.ResultError, "%s has no line yet for 294 of its 294" % arm):
                    report([l for l in full if l["arm"] != arm])
        with mock.patch.dict(models.T1_BLOCKS_OF, {"made-up:1b": 2}):
            for report in reports:
                with self.assertRaisesRegex(results.ResultError, "294 of its 588 runs, on 210 questions"):
                    report(full)
            self.assertTrue(analysis_h1.report(full, blocks=1)["h1_holds"])         # its second block was dropped

    def test_a_closed_model_needs_its_three_runs(self):
        for tier in ("frontier", "mid-open", "small-local"):                # a small closed model isn't a frontier one
            full = filled(made_up({"no-tools": 0.4, "mcp": 1.0, "pgmpy-code": 1.0}, tier=tier, provider="anthropic"))
            self.assertTrue(analysis_h1.report(full)["h1_holds"])
            for report in (analysis_h1.report, test_analysis_h2.analysis_h2.report):
                with self.assertRaisesRegex(results.ResultError, "has no line yet for 420 of its 630 runs, on 210 questions"):
                    report([l for l in full if l["seed"] == 1])
            later_wrong = [dict(l, correct=l["seed"] == 1) if l["arm"] == "mcp" else l for l in full]
            r = analysis_h1.report(later_wrong)                             # all three runs count, not the first one alone
            self.assertAlmostEqual(r["versions"]["main"]["against_code"]["difference"], 1 / 3 - 1, delta=0.01)
            self.assertFalse(r["h1_holds"])

    def test_an_unknown_provider_is_refused(self):
        full = filled(made_up({"no-tools": 0.4, "mcp": 1.0, "pgmpy-code": 1.0}))
        with self.assertRaisesRegex(results.ResultError, "unknown provider 'other'"):
            analysis_h1.report([dict(l, provider="other") for l in full])


if __name__ == "__main__":
    unittest.main()
