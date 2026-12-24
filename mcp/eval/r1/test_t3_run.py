"""Tests for the two T3 arms (#2853). Run: (cd mcp/eval/r1 && python3 -m unittest -v test_t3_run)

Offline, against arms.StubModel. The test that builds the model's network needs Java, UNBBAYES_EVAL_CLASSPATH and
UNBBAYES_MCP_JAR, and skips without them.
"""
import json
import os
import tempfile
import unittest
from unittest import mock

import arms
import run_eval
import t1_generate as t1
import t3_run
from test_arms import SPEC, TRUTH, mcp_ready

QUERIES = [{"target": "Disease", "evidence": {"Test": "pos"}, "states": ["yes", "no"], "truth": TRUTH},
           {"target": "Test", "evidence": {"Disease": "yes"}, "states": ["pos", "neg"], "truth": [0.9, 0.1]}]
MODEL_SPEC = {"nodes": [{"name": n["name"], "parents": n["parents"], "cpt": n["cpt"]} for n in SPEC["nodes"]]}


def item(net="/nonexistent.net", original=None):
    return t3_run.T3Item("t3_screen", SPEC, net, QUERIES, "screen", "original", original)


def reply(answers):
    return "My estimates:\n" + json.dumps([{"p": a} for a in answers])


class Direct(unittest.TestCase):

    def run_arm(self, text, original=None):
        model, it = arms.StubModel([text]), item(original=original)
        with tempfile.TemporaryDirectory() as d:
            result = t3_run.run("no-tools", it, model, d)
        return result, t3_run.score(result, it), model

    def test_the_prompt_shows_no_arc_and_no_number(self):
        _, _, model = self.run_arm("")
        prompt = model.requests[0]["messages"][0]["content"]
        self.assertIn("Disease", prompt)
        self.assertNotIn("0.9", prompt)
        self.assertNotIn("parents", prompt)

    def test_exact_answers_are_recall(self):
        result, score, _ = self.run_arm(reply([dict(zip(["yes", "no"], TRUTH)), {"pos": 0.9, "neg": 0.1}]))
        self.assertIsNone(result.failure)
        self.assertEqual((score["exact_recall"], score["answered"]), (True, 2))
        self.assertNotIn("matches_original", score)

    def test_probabilities_written_as_lists_are_read(self):
        _, score, _ = self.run_arm(reply([TRUTH, [0.9, 0.1]]))
        self.assertTrue(score["exact_recall"])

    def test_a_missing_or_unreadable_answer_counts_as_one(self):
        result, score, _ = self.run_arm(reply([TRUTH]))
        self.assertEqual((score["answered"], score["errors"][1]), (1, 1.0))
        result, score, _ = self.run_arm("I cannot say.")
        self.assertEqual((result.failure, score["mean_abs_error"], score["exact_recall"]), ("parse", 1.0, False))
        _, score, _ = self.run_arm('[{"p": [NaN, 0.5]}, {"p": [0.9, 0.1]}]')
        self.assertEqual(score["errors"], [1.0, 0.0])

    def test_nan_and_infinity_are_wrong_wherever_they_stand(self):
        for bad in ("NaN", "Infinity"):
            for p in ("[%s, %r]" % (bad, TRUTH[1]), "[%r, %s]" % (TRUTH[0], bad)):
                _, score, _ = self.run_arm('[{"p": %s}, {"p": [0.9, 0.1]}]' % p, [TRUTH, [0.9, 0.1]])
                self.assertEqual((score["errors"], score["mean_abs_error"], score["exact_recall"], score["matches_original"]),
                                 ([1.0, 0.0], 0.5, False, [False, True]), p)

    def test_a_reply_that_was_cut_short_is_wrong(self):
        text = reply([TRUTH, [0.9, 0.1]])
        result, score, _ = self.run_arm(arms.Reply(text=text, stop="length"))
        self.assertEqual((result.failure, score["errors"]), ("length", [1.0, 1.0]))
        with tempfile.TemporaryDirectory() as d:
            result = t3_run.run("knowledge", item(), arms.StubModel([arms.Reply(text=json.dumps(MODEL_SPEC), stop="length")]), d,
                                client_factory=None)
        self.assertEqual((result.failure, result.answer), ("length", None))

    def test_a_twin_is_compared_with_the_original(self):
        original = [[0.5, 0.5], [0.9, 0.1]]
        _, score, _ = self.run_arm(reply([[0.5, 0.5], [0.8, 0.2]]), original)
        self.assertEqual(score["matches_original"], [True, False])

    def test_one_reply_is_scored_on_the_twins_with_the_same_prompt(self):
        original = t3_run.T3Item("t3_screen", SPEC, None, QUERIES, "screen", "original",
                                 twins={"random": [[0.3, 0.7], [0.9, 0.1]], "plausible": [TRUTH, [0.5, 0.5]]})
        with tempfile.TemporaryDirectory() as d:
            result = t3_run.run("no-tools", original, arms.StubModel([reply([TRUTH, [0.9, 0.1]])]), d)
        score = t3_run.score(result, original)
        self.assertTrue(score["exact_recall"])
        self.assertEqual(score["twins"]["random"]["errors"], [round(abs(TRUTH[0] - 0.3), 6), 0.0])
        self.assertEqual(score["twins"]["plausible"]["errors"], [0.0, 0.4])
        self.assertFalse(score["twins"]["plausible"]["exact_recall"])


class Items(unittest.TestCase):
    """The committed manifest, with made-up specs: UnBBayes builds the real ones."""

    def folder(self, d, change=None):
        with open(os.path.join(os.path.dirname(os.path.abspath(__file__)), "t3-manifest.json")) as f:
            manifest = json.load(f)
        entries = [e for n in manifest["networks"].values() for e in n["versions"].values()] + list(manifest["baselines"].values())
        for e in entries:
            nodes = [{"name": "A", "description": "other" if e["id"] == change else "a", "states": ["x", "y"]}]
            with open(os.path.join(d, e["id"] + ".spec.json"), "w") as f:
                json.dump({"name": e["id"], "nodes": nodes}, f)
        return manifest

    def test_the_twins_with_the_same_prompt_go_with_their_original(self):
        with tempfile.TemporaryDirectory() as d:
            manifest = self.folder(d)
            items = t3_run.items(manifest, d)
        self.assertEqual([i.id for i in items], t3_run.item_ids(manifest))
        self.assertEqual(len(items), 16)
        for i in items:
            self.assertEqual(set(i.twins), {"random", "plausible"} if i.version == "original" else set(), i.id)
        truths = [q["truth"] for q in manifest["networks"]["asia"]["versions"]["plausible"]["queries"]]
        self.assertEqual(items[0].twins["plausible"], truths)

    def test_the_questions_of_these_twins_are_their_originals(self):
        with tempfile.TemporaryDirectory() as d:
            manifest = self.folder(d)
        for network in manifest["networks"].values():
            asked = [[(q["target"], q["evidence"], q["states"]) for q in network["versions"][v]["queries"]]
                     for v in ("original",) + t3_run.SAME_PROMPT]
            self.assertEqual(asked[1:], asked[:1] * 2)

    def test_a_twin_with_another_prompt_is_refused(self):
        with tempfile.TemporaryDirectory() as d, self.assertRaisesRegex(ValueError, "t3_child_random has another prompt"):
            t3_run.items(self.folder(d, "t3_child_random"), d)


class BuildingClient:
    """Stands in for the MCP server: accepts every call but the ones named in `refuse`."""
    refuse = ()

    def __init__(self, root):
        self.calls = []

    def call(self, name, arguments):
        self.calls.append(name)
        return {"ok": name not in self.refuse, "error": {"code": "refused", "message": "no"}}

    def close(self):
        self.calls.append("close")


class Knowledge(unittest.TestCase):

    def test_a_reply_without_a_network_is_unparsed(self):
        for text in ("no idea", '{"nodes": "many"}', '{"nodes": [3, {"name": null}]}'):
            with tempfile.TemporaryDirectory() as d:
                result = t3_run.run("knowledge", item(), arms.StubModel([text]), d, client_factory=None)
            self.assertEqual((result.failure, t3_run.score(result, item())["mean_abs_error"]), ("parse", 1.0), text)

    def test_a_malformed_spec_is_cleaned(self):
        spec = {"nodes": [{"name": "Test", "parents": ["Disease", 4], "cpt": ["x", {"given": None, "p": [1, 0]}]},
                          {"name": "Disease", "parents": None, "cpt": {}}]}
        self.assertEqual(t3_run.clean_spec(spec), {"nodes": [
            {"name": "Test", "parents": ["Disease"], "cpt": [{"given": {}, "p": [1, 0]}]},
            {"name": "Disease", "parents": [], "cpt": []}]})

    def test_a_network_unbbayes_refuses_is_the_models_failure(self):
        class Refusing(BuildingClient):
            refuse = ("set_cpt",)
        with tempfile.TemporaryDirectory() as d:
            result = t3_run.run("knowledge", item(), arms.StubModel([json.dumps(MODEL_SPEC)]), d, client_factory=Refusing)
        self.assertEqual(result.failure, "tool")
        self.assertIn("set_cpt", result.build_issues[0])

    def test_a_table_too_large_to_list_is_the_models_failure(self):
        with tempfile.TemporaryDirectory() as d, mock.patch.object(run_eval, "MAX_TABLE_ROWS", 1):
            result = t3_run.run("knowledge", item(), arms.StubModel([json.dumps(MODEL_SPEC)]), d, client_factory=BuildingClient)
        self.assertEqual(result.failure, "tool")
        self.assertIn("would have 2 rows", result.build_issues[0])

    def test_an_evalkit_that_gives_no_answer_is_an_error_like_the_others(self):
        with mock.patch.object(t1, "classpath", lambda: "x"), \
                mock.patch.object(t1.subprocess, "run", side_effect=t1.subprocess.TimeoutExpired("java", 1)), \
                self.assertRaisesRegex(RuntimeError, "EvalKit compare gave no answer"):
            t1.kit("compare", "a.net", "b.net")

    def test_a_network_unbbayes_cannot_query_is_the_models_failure(self):
        def kit(command, net, *rest):
            if net.endswith("model.net") or rest:
                raise RuntimeError("EvalKit %s failed: a table" % command)
            return {"nodes": []}
        with tempfile.TemporaryDirectory() as d, mock.patch.object(t1, "kit", kit), \
                mock.patch.object(run_eval, "build_network", lambda *a: []):
            result = t3_run.run("knowledge", item(), arms.StubModel([json.dumps(MODEL_SPEC)]), d, client_factory=BuildingClient)
        self.assertEqual((result.failure, result.answer, result.structure), ("tool", None, None))
        self.assertIn("a table", result.build_issues[-1])

    def test_an_engine_that_does_not_work_at_all_is_not_the_models_failure(self):
        with tempfile.TemporaryDirectory() as d, mock.patch.object(t1, "kit", side_effect=RuntimeError("no java")), \
                mock.patch.object(run_eval, "build_network", lambda *a: []), self.assertRaises(arms.ServerGone):
            t3_run.run("knowledge", item(), arms.StubModel([json.dumps(MODEL_SPEC)]), d, client_factory=BuildingClient)

    @unittest.skipUnless(mcp_ready(), "needs Java, UNBBAYES_EVAL_CLASSPATH and UNBBAYES_MCP_JAR")
    def test_unbbayes_builds_and_queries_the_models_network(self):
        with tempfile.TemporaryDirectory() as d:
            spec, net = os.path.join(d, "s.json"), os.path.join(d, "s.net")
            with open(spec, "w") as f:
                json.dump(SPEC, f)
            t1.kit("build", spec, net)
            result = t3_run.run("knowledge", item(net), arms.StubModel(["Here:\n" + json.dumps(MODEL_SPEC)]),
                                os.path.join(d, "w"))
            score = t3_run.score(result, item(net))
        self.assertEqual(result.build_issues, [])
        self.assertTrue(score["exact_recall"], score)
        self.assertEqual((score["shd"], score["arc_precision"], score["arc_recall"]), (0, 1, 1))


if __name__ == "__main__":
    unittest.main()
