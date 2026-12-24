"""Tests for H2's analysis (#2853) on made-up results over the real T1 questions. Needs numpy and scipy (pgmpy's).
Run: (cd mcp/eval/r1 && python3 -m unittest -v test_analysis_h2)"""
import json
import math
import os
import random
import unittest
from unittest import mock

import results

try:
    import numpy as np
    import analysis_h2
except ImportError:
    analysis_h2 = None

HERE = os.path.dirname(os.path.abspath(__file__))


def expit(x):
    return 1 / (1 + math.exp(-x))


def made_up(chance, seed=1, runs=1, tier="mid-open", provider=None):
    """T1 lines of the first 210 questions, with right answers drawn by `chance(arm, query)`. The provider is a closed model's
    in the frontier tier, and Ollama in the others, unless given."""
    provider = provider or ("anthropic" if tier == "frontier" else "ollama")
    rng = random.Random(seed)
    with open(os.path.join(HERE, "t1-manifest.json")) as f:
        manifest = json.load(f)
    networks = {n["id"]: n for n in manifest["networks"]}
    lines = []
    for q in manifest["queries"]:
        if q["block"] > 1:
            continue
        net = networks[q["network"]]
        for arm in ("no-tools", "mcp"):
            for run in range(1, runs + 1):
                lines.append({"model_id": "made-up:1b", "provider": provider, "access_date": "2026-12-24", "client": "r1-harness",
                              "client_version": "1", "server_version": "mcp-v1.3.0", "task": "T1", "arm": arm, "seed": run,
                              "tier": tier, "freeze_sha": "a" * 40, "item": q["id"], "network": q["network"],
                              "query_width": q["width"], "findings": q["findings"], "treewidth": net["treewidth"],
                              "nodes": net["n"], "input_tokens": 200 * net["n"], "correct": rng.random() < chance(arm, q)})
    return lines


def filled(lines):
    """The lines, and one for every other run that a report asks for: an arm's other runs are like its first one, and an arm
    with no line answers like `mcp`."""
    import arms
    import runner
    there = {(l["arm"], l["seed"], l["item"]): l for l in lines}
    out = list(lines)
    for arm in sorted(set(arms.PRIMARY) - {"engine"}):
        code = {"sandbox": "sandbox-exec/" + "0" * 64} if arm in results.CODE_ARMS else {}
        for seed, _, item in runner.schedule(runner.item_ids("T1"), analysis_h2.closed(lines[0])):
            if (arm, seed, item) not in there:
                like = there.get((arm, 1, item)) or there["mcp", 1, item]
                out.append(dict(like, arm=arm, seed=seed, **code))
    return out


@unittest.skipIf(analysis_h2 is None, "needs numpy and scipy")
class H2(unittest.TestCase):

    def test_without_random_effects_it_is_ordinary_logistic_regression(self):
        # 30 of 40 right at x = 0 and 10 of 40 at x = 1: the logits are log 3 and -log 3
        y = [1] * 30 + [0] * 10 + [1] * 10 + [0] * 30
        X = [[1, 0]] * 40 + [[1, 1]] * 40
        _, beta, cov, _ = analysis_h2._laplace([math.log(1e-4)], np.array(y, float), np.array(X, float),
                                               [np.arange(80) % 8], np.full(2, 1e-12), np.zeros(10))
        self.assertAlmostEqual(beta[0], math.log(3), places=5)
        self.assertAlmostEqual(beta[1], -2 * math.log(3), places=5)
        self.assertAlmostEqual(math.sqrt(cov[0, 0]), math.sqrt(1 / 30 + 1 / 10), places=5)

    def test_a_perfect_engine_and_a_falling_model(self):
        r = analysis_h2.h2(made_up(lambda arm, q: 1.0 if arm == "mcp" else expit(3 - 2 * math.log(q["width"]))))
        self.assertTrue(r["no_tools_falls"])
        self.assertLess(r["slopes"]["no-tools"]["slope"], 0)
        self.assertTrue(r["mcp_equivalent"])
        self.assertLess(r["mcp_ci90"][0], r["mcp_ci90"][1])         # never an interval of width zero
        self.assertEqual(r["mcp_questions"], {"easy": 60, "hard": 57})

    def test_a_real_drop_is_not_called_equivalent(self):
        r = analysis_h2.h2(made_up(lambda arm, q: 0.98 if q["width"] < 8 else 0.7))
        self.assertFalse(r["mcp_equivalent"])
        self.assertLess(r["mcp_difference"], -0.05)

    def test_a_flat_model_has_no_falling_slope(self):
        self.assertFalse(analysis_h2.h2(made_up(lambda arm, q: 0.5))["no_tools_falls"])

    def test_repeats_do_not_count_as_new_questions(self):
        once = made_up(lambda arm, q: 0.9 if arm == "mcp" else 0.4, tier="frontier")
        thrice = [dict(l, seed=s) for l in once for s in (1, 2, 3)]
        a, b = analysis_h2.h2(once), analysis_h2.h2(thrice)
        self.assertEqual(a["n"], b["n"])
        self.assertAlmostEqual(a["mcp_ci90"][0], b["mcp_ci90"][0], places=6)

    def test_an_open_models_extra_runs_are_left_out(self):
        lines = made_up(lambda arm, q: 0.9, runs=2)
        for l in lines:
            if l["seed"] == 2:
                l["correct"] = False
        self.assertGreater(np.mean([o["share"] for o in analysis_h2.observations(lines).values()]), 0.8)

    def test_excluded_runs(self):
        lines = made_up(lambda arm, q: 1.0)
        lines[0]["excluded"] = "timeout"
        self.assertEqual(len(analysis_h2.observations(lines)), 419)
        self.assertEqual(sum(o["share"] for o in analysis_h2.observations(lines, True).values()), 419)

    def test_models_are_never_pooled_and_smoke_lines_are_refused(self):
        lines = made_up(lambda arm, q: 0.5)
        with self.assertRaises(results.PoolingError):
            analysis_h2.h2(lines + [dict(l, model_id="other:1b") for l in lines])
        with self.assertRaises(results.ResultError):
            analysis_h2.h2([dict(l, measured=False) for l in lines])
        with self.assertRaises(results.ResultError):
            analysis_h2.h2([l for l in lines if l["arm"] == "mcp"])

    def test_h2c_shows_a_smaller_loss_and_not_an_equal_one(self):
        def falls(q, easy, hard):
            return easy if q["width"] <= 4 else hard if q["width"] >= 8 else (easy + hard) / 2
        apart = analysis_h2.h2(made_up(lambda arm, q: 0.95 if arm == "mcp" else falls(q, 0.7, 0.2)))
        self.assertTrue(apart["h2c"])
        self.assertGreater(apart["h2c_difference"], 0.3)
        self.assertGreater(apart["accuracy"]["no-tools"]["easy"], apart["accuracy"]["no-tools"]["hard"])
        same = analysis_h2.h2(made_up(lambda arm, q: falls(q, 0.8, 0.5)))
        self.assertFalse(same["h2c"])
        self.assertLess(same["h2c_ci90"][0], same["h2c_difference"])

    def test_h2c_never_stands_in_for_the_equivalence_test(self):
        # mcp drops too, but less than no-tools: H2c is shown, H2 does not hold
        r = analysis_h2.report(filled(made_up(lambda arm, q: (0.97 if q["width"] < 8 else 0.85) if arm == "mcp"
                                              else (0.8 if q["width"] < 8 else 0.1))))
        self.assertEqual(r["verdict"]["h2c"], "shown")
        self.assertEqual(r["verdict"]["mcp_equivalent"], "not shown")
        self.assertFalse(r["h2_holds"])
        self.assertIn("prior with a standard deviation of 5", r["versions"])

    def test_h2_holds_by_the_main_result_and_the_networks_that_fit(self):
        lines = made_up(lambda arm, q: 1.0 if arm == "mcp" else expit(3 - 2 * math.log(q["width"])))
        r = analysis_h2.report(filled(lines))
        self.assertTrue(r["h2_holds"])
        self.assertFalse(r["ceiling"])
        # every network with a hard question did not fit: the claim cannot be made on the rest
        wide = {l["network"] for l in lines if l["query_width"] >= 8}
        for l in lines:
            if l["arm"] == "no-tools" and l["network"] in wide:
                l.update(correct=False, failure="context")
        r = analysis_h2.report(filled(lines))
        self.assertIn("no hard question", r["versions"]["networks that fit no-tools"]["not_computed"])
        self.assertIn("networks that fit no-tools", r["verdict"]["no_tools_falls"])
        self.assertFalse(r["h2_holds"])
        self.assertTrue(r["versions"]["main"]["no_tools_falls"])

    def test_a_prompt_refused_without_a_token_count(self):
        # the server refuses one network's prompts as too long and counts no tokens
        lines = made_up(lambda arm, q: 1.0 if arm == "mcp" else expit(3 - 2 * math.log(q["width"])))
        for l in lines:
            if l["arm"] == "no-tools" and l["network"] == "t1_n100_w15_b":
                l.update(correct=False, failure="context", input_tokens=0)
        r = analysis_h2.report(filled(lines))
        check = r["versions"]["findings and prompt length added"]
        self.assertEqual((check["questions_without_length"], check["n"]), (5, 4 * 205))
        self.assertEqual(r["versions"]["main"]["questions_without_length"], 0)
        self.assertTrue(r["h2_holds"])
        for l in lines:
            l["input_tokens"] = 0
        self.assertIn("not_computed", analysis_h2.report(filled(lines))["versions"]["findings and prompt length added"])

    def test_a_smoke_line_stops_the_report(self):
        lines = made_up(lambda arm, q: 0.5)
        with self.assertRaises(results.ResultError):
            analysis_h2.report(filled([dict(lines[0], measured=False)] + lines[1:]))

    def test_a_ceiling_is_for_frontier_models(self):
        perfect = made_up(lambda arm, q: 1.0, tier="frontier")
        r = analysis_h2.report(filled(perfect))
        self.assertTrue(r["ceiling"])
        self.assertFalse(r["h2_holds"])
        for tier in ("mid-open", "small-closed"):
            r = analysis_h2.report(filled([dict(l, tier=tier) for l in perfect]))
            self.assertEqual((r["ceiling"], r["no_tools_at_ceiling"]), (False, True))       # said, and changes no verdict

    def test_a_ceiling_changes_no_verdict_of_a_small_closed_model(self):
        # both parts of H2 pass although no-tools is never below 95%: only a frontier model fails by the ceiling
        falls = made_up(lambda arm, q: 1.0, tier="small-closed", provider="anthropic")
        for tier, holds in (("small-closed", True), ("frontier", False)):
            passed = {"no_tools_falls": True, "mcp_equivalent": True, "h2c": True}
            with mock.patch.object(analysis_h2, "h2", return_value=passed):
                r = analysis_h2.report(filled([dict(l, tier=tier) for l in falls]))
            self.assertEqual((r["h2_holds"], r["no_tools_at_ceiling"]), (holds, True))

    def test_a_drop_that_the_findings_explain_is_reported_so(self):
        # accuracy goes by the findings alone; the wide questions have more of them
        lines = made_up(lambda arm, q: 1.0 if arm == "mcp" else expit(4 - 1.6 * q["findings"]), seed=3)
        r = analysis_h2.report(filled(lines))
        self.assertTrue(r["versions"]["main"]["no_tools_falls"])
        self.assertFalse(r["versions"]["findings and prompt length added"]["no_tools_falls"])
        self.assertIn("findings and prompt length added", r["verdict"]["no_tools_falls"])
        self.assertEqual(sum(n for n, _ in r["by_treewidth"].values()), 4 * 210)


if __name__ == "__main__":
    unittest.main()
