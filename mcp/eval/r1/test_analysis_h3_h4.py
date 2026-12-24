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
        self.assertAlmostEqual(main["median_difference"], -300, delta=30)
        self.assertEqual(main["mcp_lower"], 1.0)
        self.assertEqual(r["versions"][analysis_h3.BY_NETWORK]["tests"]["wall time", "problog"]["n"], 42)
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
        self.assertEqual(r["verdict"]["output tokens", "problog"], "shown in the main result, not shown with: by network"
                         + analysis_h3.NOT_TYPICAL)
        self.assertFalse(r["h3_holds"])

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

    def excluded(self, lines, which, reason="timeout"):
        for l in lines:
            if which(l):
                for k in ("seconds", "output_tokens", "input_tokens", "correct"):
                    del l[k]
                l["excluded"] = reason
        return lines

    def test_timeouts_of_mcp_do_not_make_it_faster(self):
        ids = runner.item_ids("T1")
        faster = used({"mcp": 400}, {"mcp": 40})
        r = analysis_h3.report(self.excluded(made_up("T1", faster), lambda l: l["arm"] == "mcp" and l["item"] in ids[:93]))
        self.assertEqual(set(r["verdict"].values()), {"shown in the main result, not shown with: " + analysis_h3.AGAINST_MCP})
        self.assertEqual(r["excluded_runs"], {"mcp": {"runs": 93, "for time": 93}, "pgmpy-code": {"runs": 0, "for time": 0},
                                              "problog": {"runs": 0, "for time": 0}})
        self.assertFalse(r["h3_holds"])
        # one of three runs of a closed model, on every question
        r = analysis_h3.report(self.excluded(made_up("T1", faster, "openai"), lambda l: l["arm"] == "mcp" and l["seed"] == 1))
        self.assertEqual((r["excluded_runs"]["mcp"]["runs"], r["questions_without_a_pair"]["problog"]), (210, 0))
        self.assertEqual({t["p"] for t in r["versions"][analysis_h3.AGAINST_MCP]["tests"].values()}, {1.0})

    def test_an_outage_is_not_held_against_mcp_and_a_timeout_of_the_other_arm_is_left_out(self):
        ids, faster = runner.item_ids("T1"), used({"mcp": 200}, {"mcp": 20})
        for arm, reason in (("mcp", "HTTP 503"), ("problog", "timeout")):
            r = analysis_h3.report(self.excluded(made_up("T1", faster), lambda l: l["arm"] == arm and l["item"] in ids[:93], reason))
            tests = r["versions"][analysis_h3.AGAINST_MCP]["tests"]
            self.assertEqual(tests["wall time", "problog"]["n"], 117)
            self.assertEqual((r["h3_holds"], r["questions_without_a_pair"]["problog"]), (True, 93))

    def test_a_timeout_before_a_success_counts_against_mcp_only(self):
        ids, faster = runner.item_ids("T1"), used({"mcp": 200}, {"mcp": 20})
        for arm, reason, holds, n in (("mcp", "timed out", False, 93), ("mcp", "HTTP 503", True, 0), ("problog", "timed out", True, 0)):
            lines = made_up("T1", faster)
            for l in lines:
                if l["arm"] == arm and l["item"] in ids[:93] and l["seed"] == 1:
                    l["failed_attempts"] = [{"reason": reason, "seconds": 1800.0}]
            r = analysis_h3.report(lines)
            self.assertEqual(r["h3_holds"], holds)
            self.assertEqual(r["second_attempts"][arm], {"runs": 93, "for time": 93 * (reason == "timed out"), "seconds lost": 93 * 1800.0})
            self.assertEqual(r["excluded_runs"][arm]["runs"], 0)
            lost, main = (r["versions"][v]["tests"]["wall time", "problog"] for v in (analysis_h3.AGAINST_MCP, analysis_h3.MAIN))
            self.assertEqual((lost["n"], main["n"], main["mcp_lower"]), (210, 210, 1.0))
            self.assertAlmostEqual(lost["mcp_lower"], 1 - n / 210)

    def test_a_timeout_and_then_an_outage_is_a_timeout(self):
        self.assertTrue(analysis_h3.too_slow({"excluded": "HTTP 503", "failed_attempts": [{"reason": "timed out"}, {"reason": "HTTP 503"}]}))
        self.assertFalse(analysis_h3.too_slow({"excluded": "HTTP 503", "failed_attempts": [{"reason": "HTTP 503"}] * 2}))

    def test_large_savings_on_fewer_than_half_of_the_questions(self):
        ids = runner.item_ids("T1")
        base = used({"mcp": 200}, {}, noise=0)
        lines = made_up("T1", lambda a, i, s: dict(base(a, i, s), **(
            {"seconds": (10 if ids.index(i) % 20 < 9 else 52) + ids.index(i) / 1000} if a == "mcp" else {})))
        r = analysis_h3.report(lines)
        self.assertTrue(r["verdict"]["wall time", "problog"].endswith(analysis_h3.NOT_TYPICAL))
        self.assertAlmostEqual(r["versions"][analysis_h3.MAIN]["tests"]["wall time", "problog"]["mcp_lower"], 0.45, delta=0.03)
        self.assertFalse(r["h3_holds"])

    def test_h3_needs_the_version_by_network(self):
        # lower by 20% on every question of 26 networks, higher by 20% on every question of the other 16
        nets = {q["id"]: q["network"] for q in runner.manifest("T1")["queries"]}
        lower = set(sorted(set(nets.values()))[:26])
        base = used({}, {}, noise=0)
        lines = made_up("T1", lambda a, i, s: dict(base(a, i, s), **({"output_tokens": 400, "seconds": 40} if nets[i] in lower else
                                                                    {"output_tokens": 600, "seconds": 60}) if a == "mcp" else base(a, i, s)))
        r = analysis_h3.report(lines)
        self.assertTrue(all(r["versions"][analysis_h3.MAIN]["passed"].values()))
        self.assertFalse(any(r["versions"][analysis_h3.BY_NETWORK]["passed"].values()))
        self.assertFalse(r["h3_holds"])

    def test_the_reasons_that_are_about_time(self):
        lines = [{"provider": "openai", "seed": 1, "arm": "mcp", "excluded": e} for e in
                 ("TimeoutError: timed out", "URLError: <urlopen error timed out>", "HTTP 503", "Read timeout",
                  "the MCP server ended or did not answer tools/call within 60 s")]
        self.assertEqual(analysis_h3.excluded(lines, "mcp"), {"runs": 5, "for time": 4})

    def test_h3_needs_the_questions_both_arms_got_right(self):
        ids = runner.item_ids("T1")
        base = used({}, {}, noise=0.05)
        lines = made_up("T1", lambda a, i, s: {"output_tokens": 0, "seconds": 0, "input_tokens": 0, "correct": False}
                        if a == "mcp" and ids.index(i) % 20 < 11 else base(a, i, s))
        r = analysis_h3.report(lines)
        self.assertTrue(all(r["versions"][analysis_h3.MAIN]["passed"].values()))
        self.assertFalse(r["h3_holds"])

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
        ids = runner.item_ids("T2")
        for classes, words in (([], "no errors"), (["mapping"] * 3, "too few errors"), (["mapping"] * 18 + ["numeric"] * 2, "shown"),
                               (["mapping"] * 11 + ["numeric"] * 9, "not shown")):
            agrees = {(ids[i], 1): c for i, c in enumerate(classes)}
            self.assertEqual(analysis_h4.report(errors(classes), agrees)["verdict"], words)

    def test_h4_is_not_shown_without_a_judge_that_the_human_confirms(self):
        ids, classes = runner.item_ids("T2"), ["mapping"] * 18 + ["numeric"] * 2
        self.assertEqual(analysis_h4.report(errors(classes))["verdict"], analysis_h4.NO_HUMAN)
        r = analysis_h4.report(errors(classes), {(ids[0], 1): "mapping", (ids[1], 1): "import", (ids[18], 1): "numeric"})
        self.assertLess(r["kappa"], analysis_h4.MIN_KAPPA)
        self.assertEqual(r["verdict"], analysis_h4.NO_AGREEMENT)

    def test_a_question_is_one_case_whatever_its_runs(self):
        r = analysis_h4.report(errors([("mapping",) * 3, ("mapping", None, "mapping"), ("mapping", "numeric", None),
                                       ("mapping", "mapping", "tool"), (None, None, "parse")], "openai"))
        main = r["versions"][analysis_h4.MAIN]
        self.assertEqual((r["wrong_runs"], main["errors"], main["mapping"]), (11, 5, 3))
        self.assertEqual((main["classes"]["mixed"], main["classes"]["parse"]), (1, 1))

    def test_the_humans_labels_are_a_second_version(self):
        classes, ids = ["mapping"] * 16 + ["numeric"] * 6, runner.item_ids("T2")
        r = analysis_h4.report(errors(classes), {(i, 1): c for i, c in zip(ids, ["import"] + classes[1:])})
        self.assertEqual([r["versions"][v]["mapping"] for v in (analysis_h4.MAIN, analysis_h4.HUMAN)], [16, 15])
        self.assertEqual(r["verdict"], "shown in the main result, not shown with: " + analysis_h4.HUMAN)
        self.assertEqual((r["kappa"] > 0.8, r["read_by_the_human"]), (True, 22))

    def test_a_label_on_a_warm_run_is_left_out_and_counted(self):
        spread = sorted(runner.subset(runner.item_ids("T2")))[0]
        lines = errors(["mapping"] * 100)
        first = runner.item_ids("T2")[0]
        r = analysis_h4.report(lines, {(spread, 2): "numeric", (first, 1): "mapping"})
        self.assertEqual((r["read_by_the_human"], r["read_but_not_counted"], r["kappa"]), (1, 1, 1.0))
        self.assertEqual(r["versions"][analysis_h4.HUMAN]["mapping"], 100)
        self.assertEqual(r["verdict"], "shown")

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
