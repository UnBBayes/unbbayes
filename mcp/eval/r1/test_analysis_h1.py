"""Tests for H1's analysis (#2853) on made-up results over the real T1 questions. Needs numpy and scipy (pgmpy's).
Run: (cd mcp/eval/r1 && python3 -m unittest -v test_analysis_h1)"""
import unittest

import results
import test_analysis_h2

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
        r = analysis_h1.report(made_up({"no-tools": 0.4, "mcp": 1.0, "pgmpy-code": 1.0, "problog": 0.9}))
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
        none_fit = analysis_h1.report(out)                                  # no network fits: the rest is still reported
        self.assertIn("missing", none_fit["versions"]["networks that fit no-tools"]["not_computed"])
        self.assertTrue(none_fit["versions"]["main"]["passed"]["not_worse_than_code"])
        self.assertFalse(none_fit["h1_holds"])
        r = analysis_h1.report(lines, {"pgmpy-code": [lines[0]["item"]]})
        self.assertEqual(r["versions"]["without questions a correct program cannot answer"]["n"]["mcp"], 209)


if __name__ == "__main__":
    unittest.main()
