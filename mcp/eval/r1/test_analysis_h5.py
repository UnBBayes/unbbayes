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

    def test_the_counts_of_a_model_that_recalls_three_originals(self):
        r = analysis_h5.report(made_up(recalls(*ORIGINALS[:3], RENAMED[0])))
        part = r["first_part"]["knowledge"]
        self.assertEqual((part["networks"], part["original"], part["renamed"], part["only_original"], part["only_renamed"]),
                         (4, 3, 1, 2, 0))
        self.assertEqual(part["direction"], "as H5 says")
        self.assertEqual(part["pairs"]["alarm"], (False, False))

    def test_each_direction_has_its_words(self):
        for items, words in (((), "no exact recall in either"), (ORIGINALS + RENAMED, "no difference"), (RENAMED, "against H5")):
            self.assertEqual(analysis_h5.report(made_up(recalls(*items)))["first_part"]["knowledge"]["direction"], words)

    def test_the_arms_are_not_pooled(self):
        r = analysis_h5.report(made_up(lambda arm, item, seed: 0.0 if arm == "knowledge" and item in ORIGINALS else 0.2))
        self.assertEqual([r["first_part"][a]["original"] for a in ("knowledge", "no-tools")], [4, 0])
        self.assertEqual(r["main_arm"], "knowledge")

    def test_the_second_part_is_never_tested(self):
        r = analysis_h5.report(made_up(recalls(*ORIGINALS)))
        self.assertTrue(r["second_part"].startswith("not testable with this design"))
        self.assertEqual(r["cells"]["knowledge"]["asia", "plausible"]["mean_abs_error"], 0.3)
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
        self.assertEqual([r["first_part"]["knowledge"]["pairs"][n][0] for n in ("asia", "child")], [True, False])
        for l in lines:                             # one of two runs left is not more than half
            if l["item"] == ORIGINALS[0] and l["seed"] == 1:
                l["excluded"] = "timeout"
        cell = analysis_h5.report(lines)["cells"]["knowledge"]["asia", "original"]
        self.assertEqual((cell["recalled"], cell["runs"], cell["excluded"]), (False, 2, 1))

    def test_an_open_models_warm_runs_do_not_count(self):
        r = analysis_h5.report(made_up(lambda arm, item, seed: 0.2 if seed == 1 else 0.0))
        self.assertEqual(r["first_part"]["knowledge"]["original"], 0)

    def test_a_network_without_a_run_that_counts_is_left_out_and_shown(self):
        lines = made_up(recalls(*ORIGINALS))
        for l in lines:
            if l["item"] == RENAMED[0]:
                for k in ("errors", "mean_abs_error", "exact_recall"):
                    del l[k]
                l["excluded"] = "no answer"
        part = analysis_h5.report(lines)["first_part"]["knowledge"]
        self.assertEqual((part["networks"], part["original"], part["pairs"]["asia"]), (3, 3, (True, None)))

    def test_known_replies_are_marked_by_the_exact_id(self):
        def notes(model, provider="anthropic", tier="frontier"):
            return analysis_h5.report(made_up(recalls(), provider, model, tier))["notes"]
        for model in ("claude-haiku-5-5", "claude-sonnet-5-5"):
            self.assertIn(analysis_h5.KNOWN_REPLIES, notes(model))
        self.assertEqual(notes("claude-sonnet-5-6"), [analysis_h5.INCIDENT_APART])
        self.assertEqual(notes("gpt-made-up", "openai"), [])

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
