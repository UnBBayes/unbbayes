"""Tests for the R1 runner (#2853). Run: (cd mcp/eval/r1 && python3 -m unittest -v test_runner)

Offline: the model is a stub or a fake Ollama on this machine, and the MCP server's facts are canned.
"""
import argparse
import json
import os
import subprocess
import tempfile
import unittest
from unittest import mock

import arms
import models
import results
import runner
import t3_run
from test_arms import ANSWER, SPEC, TRUTH
from test_models import FakeServer, ollama_reply

FACTS = {"measured": True, "freeze_sha": "a" * 40, "server_version": "mcp-v1.3.0", "server_jar_sha256": "j",
         "server_tools_sha256": "t"}
IDENTITY = {"model_id": "m:1", "model_digest": "abc", "provider_version": "ollama 1", "thinking": "none",
            "provider": "ollama", "tier": "small-local"}


def items(count):
    return [arms.Item("i%d" % n, SPEC, None, None, {"target": "Disease", "evidence": {"Test": "pos"}}, ["yes", "no"], TRUTH)
            for n in range(count)]


class Scripted:
    """A ChatModel whose replies are texts, or exceptions to raise. One script serves a whole run."""

    def __init__(self, script, healthy=True, num_ctx=8):
        self.script, self.is_healthy, self.num_ctx, self.made = script, healthy, num_ctx, []

    def __call__(self, seed, temperature):                      # the runner's make_model
        self.made.append((seed, temperature))
        return self

    def settings(self):
        return {"num_ctx": self.num_ctx, "seed": self.made[-1][0], "temperature": self.made[-1][1]}

    def healthy(self):
        return self.is_healthy

    def chat(self, messages, tools=None):
        step = self.script.pop(0)
        if isinstance(step, Exception):
            raise step
        return arms.Reply(text=step, input_tokens=10, output_tokens=2, thinking="so", raw={"secret": 1})


class InFolder(unittest.TestCase):
    def setUp(self):
        folder = tempfile.TemporaryDirectory()
        self.addCleanup(folder.cleanup)
        self.out = folder.name

    def cells(self, script, plan, facts=FACTS, identity=IDENTITY, **more):
        r = runner.Runner(self.out, facts, log=lambda *a: None)
        model = script if isinstance(script, Scripted) else Scripted(script, **more)
        return r.cells("T1", "no-tools", items(5), identity, plan, model)

    def lines(self, name="T1.jsonl"):
        return results.read_lines(os.path.join(self.out, name))


PLAN = [(1, 0, "i0"), (1, 0, "i1"), (2, 0.7, "i0")]


class Running(InFolder):

    def test_every_run_gets_a_pinned_line_and_a_transcript(self):
        self.assertEqual(self.cells([ANSWER, "no idea", ANSWER], PLAN), 3)
        first, second, third = self.lines()
        self.assertEqual((first["correct"], first["item"], first["seed"], first["temperature"]), (True, "i0", 1, 0))
        self.assertEqual((second["correct"], second["failure"], second["max_abs_error"]), (False, "parse", 1.0))
        self.assertEqual((third["seed"], third["temperature"]), (2, 0.7))
        for key, value in {**FACTS, **IDENTITY}.items():
            self.assertEqual(first[key], value)
        self.assertEqual((first["stops"], first["replies"], first["attempts"]), ({"stop": 1}, 1, 1))
        path = os.path.join(self.out, "transcripts", first["transcript"])
        self.assertEqual(runner.sha256_file(path), first["transcript_sha256"])
        with open(path) as f:
            kept = json.load(f)
        self.assertIn("Bayesian network", kept["messages"][0]["content"])
        self.assertEqual((kept["replies"][0]["text"], kept["replies"][0]["thinking"]), (ANSWER, "so"))

    def test_a_stopped_run_goes_on_where_it_was(self):
        self.cells([ANSWER], PLAN[:1])
        self.assertEqual(self.cells([ANSWER, ANSWER], PLAN), 2)
        self.assertEqual(self.cells([], PLAN), 0)
        self.assertEqual(len({runner.line_key(l) for l in self.lines()}), 3)

    def test_a_line_that_was_cut_off_stops_the_run(self):
        self.cells([ANSWER], PLAN[:1])
        with open(os.path.join(self.out, "T1.jsonl"), "a") as f:
            f.write('{"task": "T1", "ar')
        with self.assertRaisesRegex(runner.Stop, "cut off"):
            self.cells([ANSWER], PLAN)

    def test_another_harness_server_digest_or_setting_is_not_mixed_in(self):
        self.cells([ANSWER], PLAN[:1])
        for change, more in (({"facts": {**FACTS, "freeze_sha": "b" * 40}}, {}),
                             ({"facts": {**FACTS, "server_version": "mcp-v1.4.0"}}, {}),
                             ({"identity": {**IDENTITY, "model_digest": "new"}}, {}), ({}, {"num_ctx": 9})):
            with self.assertRaisesRegex(runner.Stop, "another --out"):
                self.cells([ANSWER], PLAN, **change, **more)
        other = {**IDENTITY, "model_id": "m:2", "model_digest": "other"}
        self.assertEqual(self.cells([ANSWER], PLAN[:1], identity=other), 1)       # another model has its own digest

    def test_a_harness_failure_is_run_once_more_and_then_excluded(self):
        lost = models.ModelUnavailable("timed out")
        self.cells([lost, ANSWER, lost, lost, ANSWER], PLAN)
        first, second, third = self.lines()
        self.assertEqual((first["attempts"], first["correct"]), (2, True))
        self.assertEqual((second["excluded"], second["attempts"]), ("timed out", 2))
        self.assertNotIn("correct", second)
        self.assertEqual(list(results.accuracy_table(self.lines()).values()), [{"n": 2, "correct": 2, "accuracy": 1.0}])
        self.assertEqual(self.cells([], PLAN), 0)                                  # and it is not tried a third time

    def test_a_server_that_is_down_costs_no_run(self):
        with self.assertRaisesRegex(runner.Stop, "does not answer"):
            self.cells([models.ModelUnavailable("refused")], PLAN, healthy=False)
        self.assertFalse(os.path.exists(os.path.join(self.out, "T1.jsonl")))

    def test_two_harness_failures_in_a_row_stop_the_run(self):
        with self.assertRaisesRegex(runner.Stop, "two runs in a row"):
            self.cells([models.ModelUnavailable("x")] * 6, PLAN)
        self.assertEqual(len(self.lines()), 2)

    def test_a_refused_request_is_never_scored(self):
        with self.assertRaises(models.RequestRefused):
            self.cells([models.RequestRefused(400, "no tools")], PLAN)
        self.assertFalse(os.path.exists(os.path.join(self.out, "T1.jsonl")))

    def test_a_model_that_prints_nan_is_wrong_and_the_line_is_json(self):
        self.cells(['{"p": {"yes": NaN, "no": 0.5}}'], PLAN[:1])
        line = self.lines()[0]
        self.assertEqual((line["answer"], line["max_abs_error"], line["correct"]), ([None, 0.5], 1.0, False))

    def test_nan_and_infinity_are_wrong_wherever_they_stand(self):
        for bad in ("NaN", "Infinity", "-Infinity"):
            for text in ('{"p": {"yes": %s, "no": %r}}' % (bad, TRUTH[1]), '{"p": {"yes": %r, "no": %s}}' % (TRUTH[0], bad)):
                item = items(1)[0]
                with tempfile.TemporaryDirectory() as d:
                    score = arms.score(arms.ARMS["no-tools"]().run(item, arms.StubModel([text]), d), item)
                self.assertEqual((score["max_abs_error"], score["correct"], score["correct_0.001"]), (1.0, False, False), text)

    def test_a_reply_that_was_cut_short_is_wrong_even_with_the_right_number_in_it(self):
        for stop in ("length", "context", "bad-tool-call", "refusal", "content_filter"):
            with tempfile.TemporaryDirectory() as d:
                item = items(1)[0]
                result = arms.ARMS["no-tools"]().run(item, arms.StubModel([arms.Reply(text=ANSWER, stop=stop)]), d)
            self.assertEqual((result.failure, result.answer, arms.score(result, item)["correct"]), (stop, None, False))

    def test_a_reply_nobody_can_read_or_print_gets_a_line(self):
        huge, half = '{"p": {"yes": 1%s, "no": 0}}' % ("0" * 400), "half an emoji \ud83d " + ANSWER
        self.cells([huge, half, "[" * 5000], PLAN)
        self.assertEqual([(l["failure"], l["correct"]) for l in self.lines()],
                         [("parse", False), (None, True), ("parse", False)])

    def test_a_server_that_dies_is_a_harness_failure(self):
        def gone(*_):
            raise arms.ServerGone("the MCP server ended")
        r = runner.Runner(self.out, FACTS, log=lambda *a: None)
        with mock.patch.object(arms.Mcp, "execute", gone):
            r.cells("T1", "mcp", items(1), IDENTITY, PLAN[:1], Scripted([]))
        line = self.lines()[0]
        self.assertEqual((line["excluded"], line["attempts"]), ("the MCP server ended", 2))

    def test_another_python_is_not_mixed_in(self):
        self.cells([ANSWER], PLAN[:1], facts={**FACTS, "arm_facts": {"no-tools": {"python_version": "3.13.1"}}})
        self.cells([], PLAN[:1], facts={**FACTS, "arm_facts": {"mcp": {"python_version": "3.13.2"}}})       # another arm
        with self.assertRaisesRegex(runner.Stop, "python_version"):
            self.cells([ANSWER], PLAN, facts={**FACTS, "arm_facts": {"no-tools": {"python_version": "3.13.2"}}})

    def test_smoke_lines_have_their_own_file(self):
        self.cells([ANSWER], PLAN[:1], facts={**FACTS, "measured": False, "freeze_sha": None})
        self.assertEqual(self.lines("smoke-T1.jsonl")[0]["measured"], False)
        self.assertFalse(os.path.exists(os.path.join(self.out, "T1.jsonl")))


class Plan(unittest.TestCase):

    def test_open_and_closed_models_get_their_runs(self):
        ids = runner.item_ids("T1")
        self.assertEqual(len(ids), 210)
        runs = runner.schedule(ids, paid=False)
        self.assertEqual([sum(1 for s, t, _ in runs if (s, t) == c) for c in ((1, 0), (2, 0.7), (3, 0.7))], [210, 42, 42])
        self.assertEqual({i for s, _, i in runs if s == 2}, {i for s, _, i in runs if s == 3})
        self.assertEqual(len(runner.schedule(ids, paid=True)), 630)
        self.assertEqual([len(runner.item_ids(t)) for t in ("T2", "T3", "T4")], [100, 24, 4])

    def test_the_arms_of_each_task(self):
        self.assertEqual(runner.arms_for("T1", None), list(arms.PRIMARY))
        self.assertEqual(runner.arms_for("T1", {"mcp-min", "mcp", "knowledge"}), ["mcp", "mcp-min"])
        self.assertEqual(runner.arms_for("T3", None), ["no-tools", "knowledge"])
        self.assertEqual(runner.arms_for("T4", {"mcp", "problog"}), ["mcp"])

    def test_regenerated_tasks_are_compared_with_the_committed_ones(self):
        m = runner.manifest("T4")
        made = json.loads(json.dumps(m))
        question = made["conversations"]["t4_ads"]["questions"][0]
        question["truth"] += 1e-8
        self.assertEqual(runner.differences(made, m), [])
        question["truth"] += 1e-3
        question["target"] = "Other"
        self.assertEqual(len(runner.differences(made, m)), 2)


class Freeze(InFolder):
    """check_frozen on a small repository of its own."""

    def setUp(self):
        super().setUp()
        self.log = os.path.join(self.out, "log.md")
        self.harness = os.path.join(self.out, "mcp/eval/r1/arms.py")
        os.makedirs(os.path.dirname(self.harness))
        self.write(self.harness, "one")
        self.write(os.path.join(self.out, "mcp/eval/run_eval.py"), "one")
        self.git("init", "-q")
        self.git("add", "mcp")
        self.git("-c", "user.name=t", "-c", "user.email=t@example.com", "commit", "-qm", "harness")
        self.sha = self.git("rev-parse", "HEAD").strip()
        for name, value in (("REPO", self.out), ("PREREGISTRATION", self.log)):
            patcher = mock.patch.object(runner, name, value)
            patcher.start()
            self.addCleanup(patcher.stop)

    def git(self, *args):
        return subprocess.run(["git", "-C", self.out, *args], check=True, capture_output=True, text=True).stdout

    @staticmethod
    def write(path, text):
        with open(path, "w") as f:
            f.write(text)

    def test_a_measured_run_needs_the_frozen_harness(self):
        self.write(self.log, "nothing yet")
        self.assertRaisesRegex(runner.Stop, "not frozen", runner.check_frozen)
        self.write(self.log, "| 2026 | Harness freeze: `%s` |\n| 2027 | Harness freeze: `%s` |" % ("0" * 40, self.sha))
        self.assertEqual(runner.check_frozen(), self.sha)
        for path in (self.harness, os.path.join(self.out, "mcp/eval/run_eval.py")):
            self.write(path, "two")
            self.assertRaisesRegex(runner.Stop, os.path.basename(path), runner.check_frozen)
            self.write(path, "one")
        self.write(os.path.join(self.out, "mcp/eval/r1/json.py"), "a new file would be imported")
        self.assertRaisesRegex(runner.Stop, "json.py", runner.check_frozen)

    def test_an_unknown_freeze_commit_stops_the_run(self):
        self.write(self.log, "Harness freeze: `%s`" % ("0" * 40))
        self.assertRaisesRegex(runner.Stop, "not in this repository", runner.check_frozen)


class Command(InFolder):
    """`run` from its arguments to its lines, with a fake Ollama."""

    def args(self, **changes):
        given = {"tasks": "T1", "models": "ollama:m:1", "arms": "no-tools", "nets": self.out, "out": self.out, "smoke": True,
                 "limit": 2, "tier": "small-local", "num_ctx": 4096, "max_output": 50, "paid_approval": None}
        return argparse.Namespace(**{**given, **changes})

    def run_it(self, **changes):
        server_facts = {k: v for k, v in FACTS.items() if k.startswith("server_")}
        with mock.patch.object(runner, "check_prepared"), mock.patch.object(runner, "server_facts", lambda: server_facts), \
                mock.patch.object(runner, "load_items", lambda task, nets: items(3)):
            return runner.run(self.args(**changes), log=lambda *a: None)

    def test_a_smoke_run_against_a_fake_ollama(self):
        server = FakeServer({"/api/tags": [(200, {"models": [{"name": "m:1", "digest": "abc"}]})],
                             "/api/version": [(200, {"version": "0.40.25"})], "/api/show": [(200, {"capabilities": []})],
                             "/api/chat": [(200, ollama_reply(ANSWER))]})
        self.addCleanup(server.close)
        with mock.patch.object(models, "OLLAMA_URL", server.url):
            self.assertEqual(self.run_it(), 4)                   # two items at temperature 0, one of them twice more
            self.assertEqual(self.run_it(), 0)
        lines = self.lines("smoke-T1.jsonl")
        self.assertEqual({(l["seed"], l["temperature"]) for l in lines}, {(1, 0), (2, 0.7), (3, 0.7)})
        self.assertEqual(lines[0]["settings"], {"temperature": 0, "seed": 1, "num_ctx": 4096, "num_predict": 50, "timeout_s": 1800})
        self.assertEqual((lines[0]["model_digest"], lines[0]["provider_version"]), ("abc", "ollama 0.40.25"))
        chats = [r["body"]["options"]["seed"] for r in server.requests if r["path"] == "/api/chat"]
        self.assertEqual(chats, [1, 1, 2, 3])

    def test_what_cannot_run_is_refused_before_any_call(self):
        with mock.patch("urllib.request.urlopen", side_effect=AssertionError("a call was made")):
            for changes, why in (({"smoke": False}, "--limit"), ({"smoke": False, "limit": None}, "not frozen"),
                                 ({"models": "anthropic:claude-x"}, "costs money"), ({"models": "openai:gpt-x"}, "costs money"),
                                 ({"models": "openai:gpt-x", "tier": "frontier", "paid_approval": "yes"}, "link"),
                                 ({"tier": None}, "tier"), ({"models": "m"}, "provider"), ({"tasks": "T5"}, "T5"),
                                 ({"arms": "rag"}, "no such arm")):
                with mock.patch.object(runner, "freeze_sha", lambda: None), self.assertRaisesRegex(runner.Stop, why):
                    self.run_it(**changes)

    def test_the_code_arms_need_the_sandbox_and_a_real_interpreter(self):
        with mock.patch.dict(os.environ, {"R1_SANDBOX": "off"}), self.assertRaisesRegex(runner.Stop, "sandbox"):
            runner.interpreter_facts({"pgmpy-code"})
        with mock.patch.dict(os.environ, {"R1_SANDBOX": "required"}), \
                mock.patch.object(runner.sandbox, "why_unusable", lambda python: "a launcher"), \
                self.assertRaisesRegex(runner.Stop, "launcher"):
            runner.interpreter_facts({"stdlib-code"})
        self.assertEqual(runner.interpreter_facts({"no-tools", "mcp"}), {})


class Tasks(InFolder):
    """T3 and T4 lines go through the same path as T1's."""

    def cell(self, task, arm, item, replies):
        r = runner.Runner(self.out, FACTS, log=lambda *a: None)
        r.cells(task, arm, [item], IDENTITY, [(1, 0, item.id)], Scripted(replies))
        return self.lines(task + ".jsonl")[0]

    def test_a_t3_line(self):
        query = {"target": "Disease", "evidence": {}, "states": ["yes", "no"], "truth": [0.01, 0.99]}
        item = t3_run.T3Item("t3_x", SPEC, None, [query], "x", "random", [[0.2, 0.8]])
        line = self.cell("T3", "no-tools", item, ['[{"p": {"yes": 0.2, "no": 0.8}}]'])
        self.assertEqual((line["mean_abs_error"], line["matches_original"], line["version"]), (0.19, [True], "random"))

    def test_a_t4_line(self):
        from test_t4_conversations import conv_from_manifest
        conv = conv_from_manifest("ads")
        line = self.cell("T4", "no-tools", conv, ['{"p": %r}' % p for p in conv.truth])
        self.assertEqual((line["answered"], line["replies"], len(line["residuals"])), (12, 12, 5))
        self.assertLess(line["max_residual"], 1e-5)


if __name__ == "__main__":
    unittest.main()
