"""Tests for the analyses of H3 and H4 (#2853) on made-up results over the real questions. Needs numpy and scipy (pgmpy's).
Run: (cd mcp/eval/r1 && python3 -m unittest -v test_analysis_h3_h4)"""
import random
import unittest

import arms
import results
import runner

try:
    import analysis_h2 as mixed
    import analysis_h3
    import analysis_h4
except ImportError:
    analysis_h3 = None

SANDBOX = "sandbox-exec/" + "0" * 64


def made_up(task, measures, provider="ollama"):
    """A line for every run of the schedule in every primary arm that asks a model; `measures(arm, item, seed)` adds its fields."""
    networks = {q["id"]: q.get("network") for q in runner.manifest(task)["queries" if task == "T1" else "questions"]}
    paid = provider != "ollama"
    return [{"model_id": "made-up:1b", "provider": provider, "access_date": "2026-12-24", "client": "r1-harness", "client_version": "1",
             "server_version": "mcp-v1.3.0", "task": task, "arm": arm, "seed": seed, "tier": "frontier" if paid else "mid-open",
             "freeze_sha": "a" * 40, "item": item, "network": networks[item], "correct": True,
             **({"sandbox": SANDBOX} if arm in results.CODE_ARMS else {}), **measures(arm, item, seed)}
            for arm in arms.PRIMARY if arm != "engine" for seed, _, item in runner.schedule(runner.item_ids(task), paid)]


def used(tokens, seconds, noise=0.2):
    """Tokens and seconds around each arm's own level."""
    rng = random.Random(1)

    def measures(arm, item, seed):
        around = lambda x: x * rng.uniform(1 - noise, 1 + noise)
        return {"output_tokens": around(tokens.get(arm, 500)), "seconds": around(seconds.get(arm, 50)),
                "input_tokens": 3000 if arm == "mcp" else 1000}
    return measures


@unittest.skipIf(analysis_h3 is None, "needs numpy and scipy")
class H3(unittest.TestCase):

    def test_fewer_tokens_and_less_time_are_shown(self):
        r = analysis_h3.report(made_up("T1", used({"mcp": 200}, {"mcp": 20})))
        self.assertTrue(r["h3_holds"])
        self.assertEqual(set(r["verdict"].values()), {"shown"})
        main = r["versions"][analysis_h3.MAIN]["tests"]["output tokens", "problog"]
        self.assertEqual(main["n"], 210)
        self.assertAlmostEqual(main["median_ratio"], 0.4, delta=0.05)
        self.assertEqual(r["versions"][analysis_h3.BY_NETWORK]["tests"]["wall time", "problog"]["networks"], 42)
        self.assertEqual(r["input_tokens"]["problog"]["median_difference"], 2000)

    def test_one_test_that_is_not_passed_and_h3_does_not_hold(self):
        r = analysis_h3.report(made_up("T1", used({"mcp": 200}, {"mcp": 20, "problog": 10})))
        self.assertFalse(r["h3_holds"])
        self.assertEqual(r["verdict"]["wall time", "problog"], "not shown")
        self.assertEqual(r["verdict"]["wall time", "pgmpy-code"], "shown")

    def test_equal_values_show_nothing(self):
        r = analysis_h3.report(made_up("T1", used({}, {}, noise=0)))
        self.assertEqual({t["p"] for t in r["versions"][analysis_h3.MAIN]["tests"].values()}, {1.0})

    def test_a_few_networks_do_not_carry_the_version_by_network(self):
        few = set(sorted({q["network"] for q in runner.manifest("T1")["queries"]})[:3])
        base = used({}, {}, noise=0)
        nets = {q["id"]: q["network"] for q in runner.manifest("T1")["queries"]}
        lines = made_up("T1", lambda a, i, s: dict(base(a, i, s), **({"output_tokens": 100} if a == "mcp" and nets[i] in few else {})))
        r = analysis_h3.report(lines)
        self.assertEqual(r["verdict"]["output tokens", "problog"], "shown in the main result, not shown with: by network")

    def test_the_median_of_three_runs_counts_and_an_excluded_run_does_not(self):
        lines = made_up("T1", lambda a, i, s: {"output_tokens": {1: 10, 2: 20, 3: 900}[s], "seconds": 1, "input_tokens": 1}, "openai")
        item = lines[0]["item"]
        self.assertEqual(analysis_h3.values(lines, "output_tokens")["mcp"][item][1], 20)
        for l in lines:
            if l["item"] == item and l["arm"] == "mcp" and l["seed"] == 3:
                l["excluded"] = "timeout"
        self.assertEqual(analysis_h3.values(lines, "output_tokens")["mcp"][item][1], 15)

    def test_a_failed_run_counts_in_the_main_result_only(self):
        lines = made_up("T1", used({"mcp": 200}, {"mcp": 20}))
        wrong = lines[0]["item"]
        for l in lines:
            if l["item"] == wrong and l["arm"] == "problog":
                l["correct"] = False
        r = analysis_h3.report(lines)
        n = [r["versions"][v]["tests"]["wall time", "problog"]["n"] for v in (analysis_h3.MAIN, analysis_h3.BOTH_RIGHT)]
        self.assertEqual(n, [210, 209])

    def test_a_question_without_a_pair_is_counted(self):
        lines = made_up("T1", used({}, {}))
        for l in lines:
            if l["item"] == lines[0]["item"] and l["arm"] == "problog":
                del l["seconds"], l["output_tokens"], l["input_tokens"]
                l["excluded"] = "timeout"
        self.assertEqual(analysis_h3.report(lines)["questions_without_a_pair"], {"pgmpy-code": 0, "problog": 1})

    def test_a_part_of_the_results_is_refused(self):
        with self.assertRaisesRegex(results.ResultError, "no analysis before a model's last run"):
            analysis_h3.report(made_up("T1", used({}, {}))[1:])


def errors(classes, provider="ollama"):
    """T2 lines where `mcp` is wrong on the first questions; classes[i] is a class, or one per run (None: that run is right)."""
    ids = runner.item_ids("T2")

    def measures(arm, item, seed):
        i = ids.index(item)
        if arm != "mcp" or i >= len(classes):
            return {}
        label = classes[i] if isinstance(classes[i], str) else classes[i][seed - 1]
        return {"correct": False, "judge_class": label, "judge_prompt_sha256": results.JUDGE_PROMPT_SHA256} if label else {}
    return made_up("T2", measures, provider)


@unittest.skipIf(analysis_h3 is None, "needs numpy and scipy")
class H4(unittest.TestCase):

    def test_wilson_as_published(self):
        low, high = analysis_h4.wilson(8, 10)               # 0.4902 to 0.9433
        self.assertAlmostEqual(low, 0.4902, places=4)
        self.assertAlmostEqual(high, 0.9433, places=4)

    def test_fewer_cases_than_the_minimum_can_never_pass(self):
        n = analysis_h4.MIN_CASES
        self.assertLess(analysis_h4.wilson(n - 1, n - 1)[0], 0.5)
        self.assertGreater(analysis_h4.wilson(n, n)[0], 0.5)

    def test_the_verdicts(self):
        for classes, words in (([], "no errors"), (["mapping"] * 3, "too few errors"), (["mapping"] * 18 + ["numeric"] * 2, "shown"),
                               (["mapping"] * 11 + ["numeric"] * 9, "not shown")):
            self.assertEqual(analysis_h4.report(errors(classes))["verdict"], words)

    def test_a_question_is_one_case_whatever_its_runs(self):
        r = analysis_h4.report(errors([("mapping",) * 3, ("mapping", None, "mapping"), ("mapping", "numeric", None),
                                       ("mapping", "mapping", "tool"), (None, None, "parse")], "openai"))
        main = r["versions"][analysis_h4.MAIN]
        self.assertEqual((r["wrong_runs"], main["errors"], main["mapping"]), (11, 5, 3))
        self.assertEqual((main["classes"]["mixed"], main["classes"]["parse"]), (1, 1))

    def test_the_humans_labels_are_a_second_version(self):
        lines = errors(["mapping"] * 10)
        ids = runner.item_ids("T2")
        r = analysis_h4.report(lines, {(i, 1): "import" for i in ids[:4]})
        self.assertEqual([r["versions"][v]["mapping"] for v in (analysis_h4.MAIN, analysis_h4.HUMAN)], [10, 6])
        self.assertEqual(r["verdict"], "shown in the main result, not shown with: " + analysis_h4.HUMAN)
        self.assertEqual((r["kappa"], r["read_by_the_human"]), (0.0, 4))

    def test_what_is_refused(self):
        lines = errors(["mapping"] * 5)
        with self.assertRaisesRegex(results.ResultError, "for no wrong run"):
            analysis_h4.report(lines, {("t2_nothing", 1): "mapping"})
        for l in lines:
            l.pop("judge_class", None)
        with self.assertRaisesRegex(results.ResultError, "5 wrong runs of mcp have no label"):
            analysis_h4.report(lines)
        with self.assertRaisesRegex(results.ResultError, "no analysis before"):
            analysis_h4.report(errors([])[1:])


if __name__ == "__main__":
    unittest.main()
