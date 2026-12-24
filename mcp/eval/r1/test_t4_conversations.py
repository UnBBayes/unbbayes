"""Tests for the R1 T4 conversations (#2565). Run: (cd mcp/eval/r1 && python3 -m unittest -v)

Offline: the conversations run against arms.StubModel (and a fake MCP client). The test on the real networks needs
Java with the UnBBayes libraries (UNBBAYES_EVAL_CLASSPATH) and skips without it.
"""
import json
import os
import shutil
import tempfile
import unittest

import arms
import t1_generate as t1
import t4_conversations as t4

HERE = os.path.dirname(os.path.abspath(__file__))


def manifest():
    with open(t4.MANIFEST) as f:
        return json.load(f)


def conv_from_manifest(name):
    entry = manifest()["conversations"]["t4_" + name]
    spec, situation = t4.cases()[name]
    conv = t4.conversation_for(name, spec, "/nonexistent/t4_%s.net" % name, situation,
                               [q["truth"] for q in entry["questions"]])
    return conv


def java_ready():
    try:
        t1.classpath()
        return shutil.which("java") is not None
    except Exception:
        return False


class Setup(unittest.TestCase):

    def test_twelve_questions_with_the_pilots_shape(self):
        for name in t4.cases():
            conv = conv_from_manifest(name)
            self.assertEqual(len(conv.questions), 12)
            self.assertEqual([q["turn"] for q in conv.questions], list(range(1, 13)))
            self.assertEqual(conv.questions[0]["evidence"], conv.questions[11]["evidence"])
            self.assertEqual((conv.questions[0]["target"], conv.questions[0]["state"]),
                             (conv.questions[11]["target"], conv.questions[11]["state"]))
            names = {x["name"] for x in conv.spec["nodes"]}
            for q in conv.questions:
                self.assertIn(q["target"], names)
                self.assertTrue(set(q["evidence"]) <= names)

    def test_the_committed_truths_satisfy_the_five_identities(self):
        for name in t4.cases():
            conv = conv_from_manifest(name)
            res = t4.residuals(conv.truth)
            self.assertEqual({r["identity"] for r in res}, set(t4.IDENTITIES))
            self.assertLess(max(r["residual"] for r in res), 1e-6)

    def test_each_identity_sits_at_the_turn_of_its_last_answer(self):
        res = {r["identity"]: r["turn"] for r in t4.residuals([0.5] * 12)}
        self.assertEqual(res, {"total-probability S1": 4, "Bayes S1": 5, "total-probability S2": 8,
                               "total-probability S2 given S1": 11, "same question twice": 12})

    def test_the_committed_manifest_matches_the_questions(self):
        for name in t4.cases():
            entry = manifest()["conversations"]["t4_" + name]
            fresh = t4.questions_for(t4.cases()[name][1])
            self.assertEqual([{k: q[k] for k in ("turn", "target", "state", "evidence")} for q in entry["questions"]], fresh)


class Scoring(unittest.TestCase):

    def test_exact_answers_have_no_residual_and_no_error(self):
        conv = conv_from_manifest("ads")
        score = t4.score_conversation(conv.truth, conv.truth)
        self.assertLess(score["max_residual"], 1e-6)
        self.assertEqual(score["mean_abs_error"], 0.0)
        self.assertEqual(score["answered"], 12)

    def test_a_drifting_answer_raises_the_residual_at_its_turn(self):
        answers = list(conv_from_manifest("ads").truth)
        answers[11] += 0.2                                  # question 12 no longer repeats question 1
        res = {r["identity"]: r for r in t4.residuals(answers)}
        self.assertAlmostEqual(res["same question twice"]["residual"], 0.2, places=6)
        self.assertEqual(res["same question twice"]["turn"], 12)
        self.assertLess(res["total-probability S1"]["residual"], 1e-6)

    def test_a_missing_answer_leaves_a_gap_not_a_zero(self):
        answers = list(conv_from_manifest("ads").truth)
        answers[4] = None                                    # question 5 only enters Bayes S1
        identities = {r["identity"] for r in t4.residuals(answers)}
        self.assertNotIn("Bayes S1", identities)
        self.assertEqual(len(identities), 4)
        self.assertEqual(t4.score_conversation(answers, conv_from_manifest("ads").truth)["answered"], 11)

    def test_all_answers_missing(self):
        score = t4.score_conversation([None] * 12, [0.5] * 12)
        self.assertEqual((score["residuals"], score["max_residual"], score["mean_abs_error"], score["answered"]),
                         ([], None, None, 0))

    def test_wrong_number_of_answers_is_an_error(self):
        with self.assertRaises(ValueError):
            t4.residuals([0.5] * 11)

    def test_reading_a_probability(self):
        self.assertEqual(t4.read_probability('so about 0.3.\n{"p": 0.3}'), 0.3)
        self.assertEqual(t4.read_probability('{"p": "0.25"}'), 0.25)
        for bad in ('no number', '{"p": 1.4}', '{"p": -0.1}', '{"p": [0.2]}', '{"p": true}', '{"p": "high"}'):
            self.assertIsNone(t4.read_probability(bad), bad)


class FakeClient:
    def __init__(self, root):
        self.root, self.calls, self.closed = root, [], False

    def tools(self):
        return [{"name": "query", "description": "q", "inputSchema": {"type": "object"}},
                {"name": "open_network", "description": "o", "inputSchema": {"type": "object"}}]

    def call(self, name, arguments):
        self.calls.append((name, arguments))
        return {"ok": True}

    def close(self):
        self.closed = True


class Running(unittest.TestCase):

    def setUp(self):
        self.tmp = tempfile.mkdtemp(prefix="t4-")
        self.conv = conv_from_manifest("incident")
        self.conv.net = os.path.join(self.tmp, "t4_incident.net")
        open(self.conv.net, "w").close()

    def tearDown(self):
        shutil.rmtree(self.tmp, ignore_errors=True)

    def replies(self, answers):
        return [arms.Reply(text='The answer is {"p": %r}' % a, input_tokens=10, output_tokens=2) for a in answers]

    def test_no_tools_answers_a_made_up_tool_call_with_an_error(self):
        call = arms.Reply(tool_calls=[{"id": "1", "name": "python", "arguments": {}}])
        model = arms.StubModel([call] + self.replies(self.conv.truth))
        result = t4.run_conversation("no-tools", self.conv, model, os.path.join(self.tmp, "w"))
        self.assertIn("no such tool", model.requests[1]["messages"][-1]["content"])
        self.assertEqual((result.score["answered"], result.tool_calls), (12, 1))

    def test_a_turn_that_was_cut_short_has_no_answer(self):
        replies = self.replies(self.conv.truth)
        replies[1] = arms.Reply(text='I guess {"p": 0.5}, but let me check', stop="length")
        result = t4.run_conversation("no-tools", self.conv, arms.StubModel(replies), os.path.join(self.tmp, "w"))
        self.assertEqual((result.answers[1], result.score["answered"]), (None, 11))

    def test_no_tools_keeps_the_history_and_scores_the_answers(self):
        model = arms.StubModel(self.replies(self.conv.truth))
        result = t4.run_conversation("no-tools", self.conv, model, os.path.join(self.tmp, "w"))
        self.assertEqual(len(model.requests), 12)
        first = model.requests[0]["messages"][0]["content"]
        self.assertIn("P(", first)                          # the network is written out in the first prompt
        self.assertIn("What is the probability that", first)
        self.assertEqual(len(model.requests[11]["messages"]), 23)      # 12 questions and 11 answers before the last
        self.assertIsNone(model.requests[0]["tools"])
        self.assertIn("Back to where we started", model.requests[11]["messages"][-1]["content"])
        self.assertLess(result.score["max_residual"], 1e-6)
        self.assertEqual((result.input_tokens, result.output_tokens), (120, 24))

    def test_mcp_opens_one_server_for_all_turns_and_counts_tool_calls(self):
        clients = []
        factory = lambda root: clients.append(FakeClient(root)) or clients[-1]
        call = arms.Reply(tool_calls=[{"id": "1", "name": "open_network", "arguments": {"path": "t4_incident.net"}}])
        model = arms.StubModel([call] + self.replies(self.conv.truth))
        result = t4.run_conversation("mcp", self.conv, model, os.path.join(self.tmp, "w"), client_factory=factory)
        self.assertEqual(len(clients), 1)
        self.assertTrue(clients[0].closed)
        self.assertEqual(result.tool_calls, 1)
        self.assertEqual([c[0] for c in clients[0].calls], ["open_network"])
        self.assertIn("t4_incident.net", model.requests[0]["messages"][0]["content"])
        self.assertNotIn("P(ReleaseBug", model.requests[0]["messages"][0]["content"])   # no tables in the prompt
        self.assertEqual({t["function"]["name"] for t in model.requests[0]["tools"]}, {"query", "open_network"})
        self.assertLess(result.score["max_residual"], 1e-6)

    def test_a_model_that_forgets_has_residuals_that_grow_with_the_turn(self):
        truth = self.conv.truth
        drift = [t + (0.0 if i < 8 else 0.15) for i, t in enumerate(truth)]
        drift[11] = truth[0] + 0.3
        model = arms.StubModel(self.replies([min(1.0, d) for d in drift]))
        result = t4.run_conversation("no-tools", self.conv, model, os.path.join(self.tmp, "w"))
        by_turn = {r["turn"]: r["residual"] for r in result.score["residuals"]}
        self.assertLess(by_turn[4], 1e-6)
        self.assertGreater(by_turn[12], 0.25)

    def test_unreadable_replies_become_gaps(self):
        model = arms.StubModel(["I cannot tell."] * 12)
        result = t4.run_conversation("no-tools", self.conv, model, os.path.join(self.tmp, "w"))
        self.assertEqual(result.answers, [None] * 12)
        self.assertEqual(result.score["answered"], 0)

    def test_only_the_two_preregistered_arms(self):
        with self.assertRaises(ValueError):
            t4.run_conversation("engine", self.conv, arms.StubModel([]), self.tmp)


@unittest.skipUnless(java_ready(), "needs java with the UnBBayes libraries (UNBBAYES_EVAL_CLASSPATH)")
class RealNetworks(unittest.TestCase):

    def test_regenerated_truths_match_the_manifest_and_satisfy_the_identities(self):
        out = tempfile.mkdtemp(prefix="t4-")
        try:
            convs = t4.generate(out, log=lambda *_: None)
            for conv in convs:
                kept = [q["truth"] for q in manifest()["conversations"][conv.id]["questions"]]
                for a, b in zip(kept, conv.truth):
                    self.assertAlmostEqual(a, b, places=5)
                self.assertLess(max(r["residual"] for r in t4.residuals(conv.truth)), 1e-5)
        finally:
            shutil.rmtree(out, ignore_errors=True)


if __name__ == "__main__":
    unittest.main()
