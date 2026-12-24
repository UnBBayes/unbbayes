"""Tests for H5's analysis (#2853) on made-up T3 lines. No model, no Java, no numpy.
Run: (cd mcp/eval/r1 && python3 -m unittest -v test_analysis_h5)"""
import unittest

import analysis_h5
import results
import runner
import t3_run


def scored(error):
    return {"errors": [error] * 8, "mean_abs_error": error, "exact_recall": error <= 0.0005}


def made_up(error, provider="ollama", model="made-up:1b", tier="mid-open"):
    """A line for every run of the schedule; `error(arm, item id, seed)` is the error of all eight answers."""
    task, lines = runner.manifest("T3"), []
    originals = {n["versions"]["original"]["id"] for n in task["networks"].values()}
    for arm in t3_run.ARMS:
        for seed, _, item in runner.schedule(runner.item_ids("T3"), provider != "ollama"):
            lines.append({"model_id": model, "provider": provider, "access_date": "2026-12-24", "client": "r1-harness",
                          "client_version": "1", "server_version": "mcp-v1.3.0", "task": "T3", "arm": arm, "seed": seed,
                          "tier": tier, "freeze_sha": "a" * 40, "item": item, **scored(error(arm, item, seed)),
                          **({"twins": {v: scored(0.3) for v in t3_run.SAME_PROMPT}} if item in originals else {})})
    return lines


def recalls(*items):
    return lambda arm, item, seed: 0.0 if item in items else 0.2


ORIGINALS = ["t3_%s_original" % n for n in analysis_h5.NETWORKS]
RENAMED = ["t3_%s_renamed" % n for n in analysis_h5.NETWORKS]


class H5(unittest.TestCase):

    def said(self, *items):
        return analysis_h5.report(made_up(recalls(*items)))["renamed"]["knowledge"]

    def test_no_original_recalled(self):
        r = self.said()
        self.assertEqual(r["statement"], "No original was recalled exactly, so there was no exact recall to compare.")
        self.assertEqual(r["no_recall_to_compare"], list(analysis_h5.NETWORKS))

    def test_one_original_recalled(self):
        self.assertEqual(self.said(ORIGINALS[0])["statement"], "Asia was recalled exactly; its renamed twin was not recalled. "
                         "This is one network, and says nothing about the others.")
        self.assertIn("its renamed twin was also recalled", self.said(ORIGINALS[0], RENAMED[0])["statement"])

    def test_several_originals_recalled(self):
        r = self.said(*ORIGINALS[:3], RENAMED[0])
        self.assertEqual((r["both"], r["original_only"], r["no_recall_to_compare"]), (["asia"], ["child", "insurance"], ["alarm"]))
        self.assertEqual(r["statement"], "3 originals were recalled exactly (Asia, Child, Insurance). Also recalled "
                         "as renamed twins: 1 (Asia). This is about these networks only.")

    def test_a_twin_recalled_without_its_original_is_only_shown(self):
        r = self.said(*RENAMED)
        self.assertEqual(r["twin_without_original"], list(analysis_h5.NETWORKS))
        self.assertTrue(r["statement"].startswith("No original was recalled"))

    def test_the_report_has_no_verdict(self):
        for items in ((), ORIGINALS[:1], ORIGINALS, ORIGINALS + RENAMED, RENAMED):
            text = repr(analysis_h5.report(made_up(recalls(*items)))).lower()
            for word in ("h5 holds", "as h5 says", "against h5", "no difference", "supports", "p_value"):
                self.assertNotIn(word, text)

    def test_anonymized_twins_are_counted_too(self):
        r = analysis_h5.report(made_up(recalls(*ORIGINALS[:2], "t3_child_anonymized")))
        self.assertEqual(r["recalled"]["knowledge"], {"original": ["asia", "child"], "renamed": [], "anonymized": ["child"]})
        self.assertEqual(r["anonymized"]["knowledge"]["both"], ["child"])

    def test_the_arms_are_not_pooled(self):
        r = analysis_h5.report(made_up(lambda arm, item, seed: 0.0 if arm == "knowledge" and item in ORIGINALS else 0.2))
        self.assertEqual([len(r["recalled"][a]["original"]) for a in ("knowledge", "no-tools")], [4, 0])
        self.assertEqual(r["main_arm"], "knowledge")

    def test_the_second_part_is_never_tested(self):
        r = analysis_h5.report(made_up(recalls(*ORIGINALS)))
        self.assertTrue(r["second_part"].startswith("not testable with this design"))
        self.assertEqual(r["cells"]["knowledge"]["asia", "plausible"]["mean_abs_error"], [0.3])
        self.assertEqual(r["cells"]["knowledge"]["asia", "original"]["exact_answers"], [8])
        self.assertIn(analysis_h5.ONE_REPLY, r["notes"])
        self.assertEqual(r["references"]["asia", "plausible"], {"uniform": 0.303999, "original": 0.353062})

    def test_all_answers_of_these_twins_differ_from_the_originals(self):
        # what SECOND_PART says, from the committed answers
        for network in runner.manifest("T3")["networks"].values():
            for version in t3_run.SAME_PROMPT:
                self.assertGreater(min(network["versions"][version]["references"]["original"]["errors"]), 0.001)

    def test_a_closed_model_recalls_a_network_in_most_of_its_runs(self):
        exact = {ORIGINALS[0]: 2, ORIGINALS[1]: 1}
        lines = made_up(lambda arm, item, seed: 0.0 if seed <= exact.get(item, 0) else 0.2, "openai", "gpt-made-up", "frontier")
        r = analysis_h5.report(lines)
        self.assertEqual(r["recalled"]["knowledge"]["original"], ["asia"])
        for l in lines:                             # one of two runs left is not more than half
            if l["item"] == ORIGINALS[0] and l["seed"] == 1:
                l["excluded"] = "timeout"
        cell = analysis_h5.report(lines)["cells"]["knowledge"]["asia", "original"]
        self.assertEqual((cell["recalled"], cell["runs"], cell["excluded"]), (False, 2, 1))
        for l in lines:                             # one run left decides nothing
            if l["item"] == ORIGINALS[0] and l["seed"] == 3:
                l["excluded"] = "timeout"
        r = analysis_h5.report(lines)
        self.assertIsNone(r["cells"]["knowledge"]["asia", "original"]["recalled"])
        self.assertEqual(r["renamed"]["knowledge"]["original_not_decided"], ["asia"])

    def test_an_open_models_warm_runs_do_not_count(self):
        r = analysis_h5.report(made_up(lambda arm, item, seed: 0.2 if seed == 1 else 0.0))
        self.assertEqual(r["recalled"]["knowledge"]["original"], [])

    def test_a_network_without_a_run_that_counts_is_left_out_and_shown(self):
        lines = made_up(recalls(*ORIGINALS))
        for l in lines:
            if l["item"] == RENAMED[0]:
                for k in ("errors", "mean_abs_error", "exact_recall"):
                    del l[k]
                l["excluded"] = "no answer"
        r = analysis_h5.report(lines)["renamed"]["knowledge"]
        self.assertEqual((r["twin_not_decided"], r["original_only"]), (["asia"], ["child", "insurance", "alarm"]))
        self.assertIn("; not decided: Asia.", r["statement"])

    def test_known_replies_are_marked_by_the_exact_id(self):
        def notes(model, provider="anthropic", tier="frontier"):
            return analysis_h5.report(made_up(recalls(), provider, model, tier))["notes"]
        for model in ("claude-haiku-5-5", "claude-sonnet-5-5"):
            self.assertIn(analysis_h5.KNOWN_REPLIES, notes(model))
        self.assertEqual(notes("claude-sonnet-5-6"), [analysis_h5.ONE_REPLY, analysis_h5.INCIDENT_APART])
        self.assertEqual(notes("gpt-made-up", "openai"), [analysis_h5.ONE_REPLY])

    def test_what_is_refused(self):
        lines = made_up(recalls())
        for bad, words in ((lines[1:], "1 of"), (lines + lines[:1], "two lines"), ([], "no T3 lines"),
                           ([dict(lines[0], measured=False)] + lines[1:], "smoke")):
            with self.assertRaisesRegex(results.ResultError, words):
                analysis_h5.report(bad)
        with self.assertRaises(results.PoolingError):
            analysis_h5.report(lines + [dict(lines[0], model_id="other:1b")])


if __name__ == "__main__":
    unittest.main()
