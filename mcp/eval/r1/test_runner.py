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
        self.script, self.is_healthy, self.num_ctx, self.made, self.warmed = script, healthy, num_ctx, [], 0

    def __call__(self, seed, temperature):                      # the runner's make_model
        self.made.append((seed, temperature))
        return self

    def settings(self):
        return {"num_ctx": self.num_ctx, "seed": self.made[-1][0], "temperature": self.made[-1][1]}

    def healthy(self):
        return self.is_healthy

    def warm(self):
        self.warmed += 1

    def chat(self, messages, tools=None):
        step = self.script.pop(0)
        if isinstance(step, Exception):
            raise step
        if isinstance(step, arms.Reply):
            return step
        return arms.Reply(text=step, input_tokens=10, output_tokens=2, thinking="so", raw={"secret": 1})


class InFolder(unittest.TestCase):
    def setUp(self):
        folder = tempfile.TemporaryDirectory()
        self.addCleanup(folder.cleanup)
        self.out = folder.name
        # sandbox.HIDDEN has the temporary folders of a Mac. On Linux (CI, #3697) this one is elsewhere, and the runner would
        # rightly refuse it: a program could read it.
        hidden = mock.patch.object(runner.sandbox, "HIDDEN", (*runner.sandbox.HIDDEN, os.path.realpath(tempfile.gettempdir())))
        hidden.start()
        self.addCleanup(hidden.stop)

    def cells(self, script, plan, facts=FACTS, identity=IDENTITY, **more):
        r = runner.Runner(self.out, facts, log=lambda *a: None)
        model = script if isinstance(script, Scripted) else Scripted(script, **more)
        return r.cells("T1", ["no-tools"], items(5), identity, plan, model)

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
        self.assertEqual([f["reason"] for f in first["failed_attempts"]], ["timed out"])
        self.assertGreaterEqual(first["failed_attempts"][0]["seconds"], 0)
        self.assertEqual(len(second["failed_attempts"]), 2)
        self.assertEqual((second["excluded"], second["attempts"]), ("timed out", 2))
        self.assertNotIn("correct", second)
        self.assertEqual(list(results.accuracy_table(self.lines()).values()), [{"n": 2, "correct": 2, "excluded": 1, "accuracy": 1.0}])
        self.assertEqual([c["n"] for c in results.accuracy_table(self.lines(), excluded_as_wrong=True).values()], [3])
        self.assertEqual(second["network"], "screen")
        self.assertEqual(self.cells([], PLAN), 0)                                  # and it is not tried a third time

    def test_a_server_that_is_down_costs_no_run(self):
        with self.assertRaisesRegex(runner.Stop, "does not answer"):
            self.cells([models.ModelUnavailable("refused")], PLAN, healthy=False)
        self.assertFalse(os.path.exists(os.path.join(self.out, "T1.jsonl")))
        with open(os.path.join(self.out, "stopped-attempts.jsonl")) as f:
            self.assertEqual(json.load(f)["failed_attempts"][0]["reason"], "refused")

    def test_a_failed_attempt_keeps_the_tokens_of_its_replies(self):
        def execute(task, arm, item, model, workdir):
            model.chat([{"role": "user", "content": "q"}])
            model.chat([{"role": "user", "content": "q"}])
            return {"answer": None, "failure": "parse", "correct": False}
        reply = arms.Reply(text="a", input_tokens=7, output_tokens=5)
        with mock.patch.object(runner, "execute", execute):
            self.cells([reply, models.ModelUnavailable("timed out"), reply, reply], PLAN[:1])
        (line,), (failed,) = self.lines(), self.lines()[0]["failed_attempts"]
        self.assertEqual((line["attempts"], failed["reason"], failed["replies"]), (2, "timed out", 1))
        self.assertEqual((failed["input_tokens"], failed["output_tokens"]), (7, 5))

    def test_two_harness_failures_in_a_row_stop_the_run(self):
        with self.assertRaisesRegex(runner.Stop, "two runs in a row"):
            self.cells([models.ModelUnavailable("x")] * 6, PLAN)
        self.assertEqual(len(self.lines()), 2)

    def test_the_arms_answer_an_item_side_by_side_in_a_drawn_order(self):
        names, plan = ["no-tools", "mcp", "problog"], [(1, 0, "i%d" % n) for n in range(5)]
        ran = []

        def one(self, key, item, identity, temperature, model, place):
            ran.append((key[4], key[1], place))
            return {**FACTS, **IDENTITY, "client": "c", "client_version": "1", "access_date": "2026-12-24", "task": "T1",
                    "arm": key[1], "settings": model.settings(), "seed": key[3], "item": key[4], "sandbox": "sandbox-exec/" + "0" * 64, "excluded": None,
                    "correct": True, "max_abs_error": 0.0, "failure": None}
        model = Scripted([])
        with mock.patch.object(runner.Runner, "one", one):
            r = runner.Runner(self.out, FACTS, log=lambda *a: None)
            self.assertEqual(r.cells("T1", names, items(5), IDENTITY, plan, model), 15)
            self.assertEqual(r.cells("T1", names, items(5), IDENTITY, plan, model), 0)
        self.assertEqual([i for i, _, _ in ran], ["i%d" % n for n in range(5) for _ in names])
        orders = [tuple(a for i, a, _ in ran if i == "i%d" % n) for n in range(5)]
        self.assertTrue(all(sorted(o) == sorted(names) for o in orders))
        self.assertGreater(len(set(orders)), 1)
        self.assertEqual([p for _, _, p in ran], [1, 2, 3] * 5)
        self.assertEqual(runner.arm_order("T1", names, 1, "i0"), runner.arm_order("T1", names[::-1], 1, "i0"))
        self.assertEqual(model.warmed, 1)                       # before the first run, and not when nothing is left

    def test_the_model_is_loaded_again_after_a_failure(self):
        model = Scripted([models.ModelUnavailable("x"), ANSWER])
        self.cells(model, PLAN[:1])
        self.assertEqual(model.warmed, 2)

    def test_a_network_that_does_not_fit_is_wrong_and_reported_apart(self):
        short = arms.Reply(text=ANSWER, input_tokens=9, output_tokens=2, fits=False)       # right, by luck, in little room
        cut = arms.Reply(text="", stop="length", usage={"eval_duration": 7})
        self.cells([short, ANSWER, cut], PLAN)
        first, second, third = self.lines()
        self.assertEqual((first["failure"], first["correct"], first["answer"]), ("context", False, None))
        self.assertEqual(third["ollama_ns"], {"load_duration": 0, "prompt_eval_duration": 0, "eval_duration": 7})
        self.assertNotIn("ollama_ns", second)
        self.assertEqual(results.failure_table(self.lines()), {("small-local", "m:1", "T1", "screen", "no-tools"): {
            "runs": 3, "excluded": 0, "context": 1, "replies": 3, "cut_off": 1}})
        self.assertEqual(results.on_networks_that_fit(self.lines()), [])
        self.assertEqual(results.on_networks_that_fit([second, third]), [second, third])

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
            r.cells("T1", ["mcp"], items(1), IDENTITY, PLAN[:1], Scripted([]))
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


class PaidModel(Scripted):
    max_output = 1000

    def body(self, messages, tools):
        return {"messages": messages}


class Money(InFolder):
    KEY, PRICE = ("T1", "no-tools", "m:1", 1, "i0"), [2.5, 10]
    PAID = {**IDENTITY, "price_per_million": PRICE}

    def paid(self, script, limit, plan=PLAN):
        r = runner.Runner(self.out, FACTS, lambda *a: None, runner.Costs(self.out, limit))
        return r.cells("T1", ["no-tools"], items(5), self.PAID, plan, PaidModel(script))

    def reply(self, output, text=ANSWER, **more):
        return arms.Reply(text=text, input_tokens=100, output_tokens=output, **more)

    def spent(self):
        return runner.Costs(self.out, 1).total()

    def test_the_first_request_must_fit_too(self):
        with self.assertRaisesRegex(runner.Stop, r"\$0.00 of the approved \$0.01 .* ask Rommel"):
            self.paid([], 0.01)
        self.assertFalse(os.path.exists(os.path.join(self.out, "costs.jsonl")))

    def test_a_dear_run_after_cheap_ones_does_not_pass_the_limit(self):
        with self.assertRaisesRegex(runner.Stop, "ask Rommel"):
            self.paid([self.reply(2), self.reply(2), self.reply(1000)] * 9, 0.025, [(1, 0, "i%d" % n) for n in range(5)])
        self.assertLessEqual(self.spent(), 0.025)
        self.assertEqual(len(self.lines()), 3)
        self.assertAlmostEqual(sum(l["cost_usd"] for l in self.lines()), self.spent(), 5)
        with self.assertRaisesRegex(runner.Stop, "ask Rommel"):                 # and a restart knows what was spent
            self.paid([], 0.025, [(1, 0, "i4")])

    def test_a_run_of_many_requests_stops_in_the_middle(self):
        model = PaidModel([self.reply(1000)] * 12)
        recorder = runner.Recorder(model, runner.Costs(self.out, 0.1), self.KEY, self.PRICE)
        with self.assertRaisesRegex(runner.Stop, "ask Rommel"):
            for _ in range(12):
                recorder.chat([{"role": "user", "content": "x"}])
        self.assertTrue(0.05 < self.spent() <= 0.1, self.spent())
        self.assertEqual(len(recorder.replies), 12 - len(model.script))

    def test_the_most_a_request_can_cost_is_never_too_low(self):
        """For both vendors' real request bodies, with tools and text that needs many tokens per character."""
        tools = [{"function": {"name": "f", "description": "d" * 500, "parameters": {"type": "object"}}}]
        for cls in (models.AnthropicModel, models.OpenAIModel):
            asked = []
            recorder = runner.Recorder(cls("x", max_output=50), mock.Mock(allow=asked.append), self.KEY, [1e6, 0])
            with mock.patch.object(cls, "chat", lambda *a: self.reply(1)):
                recorder.chat([{"role": "user", "content": "\u20ac" * 1000}], tools)
            self.assertGreater(asked[0], 3000 + 500)

    def test_a_request_without_an_answer_counts_as_the_most_it_can_cost(self):
        self.paid([models.ModelUnavailable("timed out"), self.reply(2)], 1, PLAN[:1])
        first, second = runner.Costs(self.out, 1).spent
        self.assertEqual((first["answered"], first["output_tokens"], second["answered"]), (False, 1000, True))
        self.assertAlmostEqual(self.lines()[0]["cost_usd"], first["usd"] + second["usd"], 5)

    def test_a_limit_that_is_not_an_amount_stops_nothing_by_accident(self):
        with self.assertRaises(runner.Stop):
            runner.Costs(self.out, float("nan")).allow(0.01)

    def test_the_plan_estimates_the_dollars_from_another_models_tokens(self):
        self.cells([ANSWER] * 3, PLAN)
        said = []
        args = argparse.Namespace(tasks="T1", models="openai:gpt-x", arms="no-tools", price=["openai:gpt-x=1000,50000"], like=self.out, block=1)
        runner.plan(args, said.append)
        self.assertIn("about $69.30", said[0])                                   # 630 runs of 11 cents
        self.assertIn("openai:gpt-x: about $69.30", said[-1])
        args.like, said[:] = None, []
        runner.plan(args, said.append)
        self.assertIn("no estimate", said[0])
        self.assertNotIn("$", "".join(said))


class LastOutput(unittest.TestCase):
    """What the last program printed is in no message, so the transcript keeps it: the judge needs it (#2853)."""

    def test_the_transcript_keeps_it(self):
        r = runner.Recorder(arms.StubModel(["the program"]))
        r.chat([{"role": "user", "content": "q"}])
        self.assertEqual(r.transcript("what it printed")["output"], "what it printed")
        self.assertNotIn("output", r.transcript("the program"))         # the arm's text is the reply itself
        self.assertNotIn("output", r.transcript())
        self.assertLess(len(r.transcript("x" * 10 ** 6)["output"]), runner.OUTPUT_KEPT + 20)


class Plan(unittest.TestCase):

    def test_open_and_closed_models_get_their_runs(self):
        ids = runner.item_ids("T1")
        self.assertEqual(len(ids), 210)
        runs = runner.schedule(ids, paid=False)
        self.assertEqual([sum(1 for s, t, _ in runs if (s, t) == c) for c in ((1, 0), (2, 0.7), (3, 0.7))], [210, 42, 42])
        self.assertEqual({i for s, _, i in runs if s == 2}, {i for s, _, i in runs if s == 3})
        self.assertEqual(len(runner.schedule(ids, paid=True)), 630)
        self.assertEqual([len(runner.item_ids(t)) for t in ("T2", "T3", "T4")], [100, 24, 4])

    def test_the_second_block_is_run_like_the_first(self):
        first, second = runner.item_ids("T1"), runner.item_ids("T1", 2)
        self.assertEqual((len(second), len(set(first) & set(second))), (210, 0))
        self.assertEqual(len(runner.schedule(second, paid=False)), 294)

    def test_the_second_block_is_for_the_models_whose_hours_allow_it(self):
        local = [("ollama", "m:1")]
        runner.check_block(1, ["T1", "T2"], local, smoke=False)
        with self.assertRaisesRegex(runner.Stop, "only T1"):
            runner.check_block(2, ["T1", "T2"], local, smoke=False)
        with self.assertRaisesRegex(runner.Stop, "210 questions, not 420"):
            runner.check_block(2, ["T1"], local, smoke=False)
        with mock.patch.dict(models.T1_BLOCKS_OF, {"m:1": 2}):
            runner.check_block(2, ["T1"], local, smoke=False)
            with self.assertRaisesRegex(runner.Stop, "210 questions"):
                runner.check_block(2, ["T1"], local + [("openai", "gpt-x")], smoke=False)

    def test_the_second_block_waits_for_the_first(self):
        lines = [{"task": "T1", "arm": "mcp", "model_id": "m:1", "seed": seed, "item": item}
                 for seed, _, item in runner.schedule(runner.item_ids("T1"), paid=False)]
        runner.check_first_block(lines, "m:1", ["mcp"])
        with self.assertRaisesRegex(runner.Stop, "mcp of m:1 still has 1 runs"):
            runner.check_first_block(lines[1:], "m:1", ["mcp"])
        with self.assertRaisesRegex(runner.Stop, "no-tools of m:1 still has 294 runs"):
            runner.check_first_block(lines, "m:1", ["mcp", "no-tools"])

    def test_the_hours_decide_the_number_of_questions(self):
        self.assertEqual([runner.questions_allowed(h / 2, h) for h in (150, 151, 300, 301)], [420, 210, 210, None])
        lines = [{"class": c, "seconds": 100} for c in ("easy", "middle", "hard")]
        self.assertAlmostEqual(runner.t1_hours(lines, 1), 294 * 100 / 3600)
        self.assertAlmostEqual(runner.t1_hours(lines * 4, 2), 4 * 588 * 100 / 3600)

    def test_the_log_of_a_measured_run_does_not_say_how_it_went(self):
        line = {"task": "T1", "seconds": 12.3, "correct": False, "max_abs_error": 0.5, "failure": "parse"}
        self.assertEqual(runner.blind(line), "done in 12 s")
        self.assertEqual(runner.blind({**line, "excluded": "no answer"}), "excluded (no answer)")

    def test_the_arms_of_each_task(self):
        self.assertEqual(runner.arms_for("T1", None), list(arms.PRIMARY))
        self.assertEqual(runner.arms_for("T1", {"mcp-min", "mcp", "knowledge"}), ["mcp", "mcp-min"])
        self.assertEqual(runner.arms_for("T3", None), ["no-tools", "knowledge"])
        self.assertEqual(runner.arms_for("T4", {"mcp", "problog"}), ["mcp"])

    def test_every_question_says_how_hard_it_is(self):
        for task, count in (("T1", 420), ("T2", 100)):
            facts = runner.query_facts(task)
            self.assertEqual(sorted(facts), sorted(runner.item_ids(task) + (runner.item_ids(task, 2) if task == "T1" else [])))
            self.assertEqual(len(facts), count)
            for f in facts.values():
                self.assertEqual(sorted(f), (["block"] if task == "T1" else []) + ["findings", "nodes", "query_width", "treewidth"])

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

    def commit_log(self, text):
        """The log as it is on main."""
        self.write(self.log, text)
        self.git("add", "log.md")
        self.git("-c", "user.name=t", "-c", "user.email=t@example.com", "commit", "-qm", "log")
        self.git("update-ref", "refs/remotes/origin/main", "HEAD")

    def test_a_measured_run_needs_the_frozen_harness(self):
        self.assertRaisesRegex(runner.Stop, "cannot read the deviations log", runner.check_frozen)
        self.commit_log("nothing yet")
        self.assertRaisesRegex(runner.Stop, "not frozen", runner.check_frozen)
        frozen = "| 2026 | Harness freeze: `%s` |\n| 2027 | Harness freeze: `%s` |" % ("0" * 40, self.sha)
        self.write(self.log, frozen)                                            # on the disk only: anyone could add it
        self.assertRaisesRegex(runner.Stop, "not frozen", runner.check_frozen)
        self.commit_log(frozen)
        self.assertEqual(runner.check_frozen(), self.sha)
        for path in (self.harness, os.path.join(self.out, "mcp/eval/run_eval.py")):
            self.write(path, "two")
            self.assertRaisesRegex(runner.Stop, os.path.basename(path), runner.check_frozen)
            self.write(path, "one")
        self.write(os.path.join(self.out, "mcp/eval/r1/json.py"), "a new file would be imported")
        self.assertRaisesRegex(runner.Stop, "json.py", runner.check_frozen)

    def test_an_unknown_freeze_commit_stops_the_run(self):
        self.commit_log("Harness freeze: `%s`" % ("0" * 40))
        self.assertRaisesRegex(runner.Stop, "not in this repository", runner.check_frozen)

    def test_a_freeze_commit_that_is_not_on_main_stops_the_run(self):
        self.git("-c", "user.name=t", "-c", "user.email=t@example.com", "commit", "-q", "--allow-empty", "-m", "a branch")
        branch = self.git("rev-parse", "HEAD").strip()
        self.git("reset", "-q", "--soft", self.sha)
        self.commit_log("Harness freeze: `%s`" % branch)
        self.assertRaisesRegex(runner.Stop, "is not on origin/main", runner.check_frozen)


class Command(InFolder):
    """`run` from its arguments to its lines, with a fake Ollama."""

    def args(self, **changes):
        given = {"tasks": "T1", "models": "ollama:m:1", "arms": "no-tools", "nets": self.out, "out": self.out, "smoke": True,
                 "limit": 2, "tier": "small-local", "num_ctx": None, "max_output": None, "paid_approval": None,
                 "price": None, "max_dollars": None, "block": 1, "servers": None}
        return argparse.Namespace(**{**given, **changes})

    def run_it(self, **changes):
        server_facts = {k: v for k, v in FACTS.items() if k.startswith("server_")}
        with mock.patch.object(runner, "check_prepared"), mock.patch.object(runner, "server_facts", lambda: server_facts), \
                mock.patch.object(runner, "load_items", lambda task, nets, block: items(3)):
            return runner.run(self.args(**changes), log=lambda *a: None)

    def test_a_smoke_run_against_a_fake_ollama(self):
        server = FakeServer({"/api/tags": [(200, {"models": [{"name": "m:1", "digest": "abc"}]})],
                             "/api/version": [(200, {"version": "0.40.25"})], "/api/show": [(200, {"capabilities": []})],
                             "/api/chat": [(200, ollama_reply(ANSWER))]})
        self.addCleanup(server.close)
        with mock.patch.object(models, "OLLAMA_URL", server.url):
            limits = {"num_ctx": 4096, "max_output": 50}
            self.assertEqual(self.run_it(**limits), 4)           # two items at temperature 0, one of them twice more
            self.assertEqual(self.run_it(**limits), 0)
        lines = self.lines("smoke-T1.jsonl")
        self.assertEqual({(l["seed"], l["temperature"]) for l in lines}, {(1, 0), (2, 0.7), (3, 0.7)})
        self.assertEqual(lines[0]["settings"], {"temperature": 0, "seed": 1, "num_ctx": 4096, "num_predict": 50, "timeout_s": 1800})
        self.assertEqual((lines[0]["model_digest"], lines[0]["provider_version"]), ("abc", "ollama 0.40.25"))
        chats = [r["body"]["options"]["seed"] for r in server.requests if r["path"] == "/api/chat"]
        self.assertEqual(chats, [1, 1, 1, 2, 3])                 # the first one loads the model

    def test_a_measured_run_needs_its_arms_together_and_a_measured_time_limit(self):
        measured = {"smoke": False, "limit": None, "models": "ollama:qwen3:8b", "tier": None}
        with mock.patch.object(runner, "check_frozen", lambda: "a" * 40), \
                mock.patch("urllib.request.urlopen", side_effect=AssertionError("a call was made")):
            for changes, why in (({"arms": "mcp"}, "run together"), ({"arms": "engine,mcp-min"}, "no time limit"),
                                 ({"arms": ""}, "no time limit"), ({"num_ctx": 9}, "--num-ctx"), ({"max_output": 9}, "--max-output")):
                with self.assertRaisesRegex(runner.Stop, why):
                    self.run_it(**{**measured, **changes})

    def test_t3_allows_a_longer_reply(self):
        made = []

        def cells(self, task, names, items, identity, plan, make):
            made.append((task, make(1, 0).settings()["num_predict"]))
            return 0
        with mock.patch.object(runner.Runner, "cells", cells), \
                mock.patch.object(models.OllamaModel, "identity", lambda self: dict(IDENTITY)):
            self.run_it(tasks="T1,T3")
        self.assertEqual(made, [("T1", 12000), ("T3", 24000)])

    def test_timing_saves_times_and_no_answers(self):
        seconds = 10 ** 9
        server = FakeServer({"/api/tags": [(200, {"models": [{"name": "m:1", "digest": "abc"}]})] * 2,
                             "/api/version": [(200, {"version": "0.40.25"})] * 2, "/api/show": [(200, {"capabilities": []})] * 2,
                             "/api/generate": [(200, {})],
                             "/api/chat": [(200, ollama_reply(ANSWER))] + [(200, ollama_reply(
                                 ANSWER, eval_count=100, prompt_eval_duration=100 * seconds, eval_duration=5 * seconds))] * 3})
        self.addCleanup(server.close)
        asked = items(3)
        for item, name in zip(asked, ("easy", "middle", "hard")):
            item.facts = {"class": name, "query_width": 4, "nodes": 20}
        args, said = argparse.Namespace(out=self.out, models="ollama:m:1"), []
        with mock.patch.object(runner, "timing_items", lambda *a, **k: asked), mock.patch.object(models, "OLLAMA_URL", server.url), \
                mock.patch.dict(runner.ARMS_OF, {"T1": ("no-tools", "engine")}):
            found = runner.timing(args, said.append)["m:1"]
            self.assertEqual(found["timeout"], 2640)                    # 2 * (100 + 24000 / 20), whole minutes
            self.assertEqual(found["questions"], 420)
            self.assertEqual(runner.timing(args, said.append)["m:1"], found)            # nothing is asked again
        with open(os.path.join(self.out, "timing.jsonl")) as f:
            lines = [json.loads(line) for line in f]
        self.assertEqual(len(lines), 3)
        for line in lines:
            self.assertTrue(line["finished"])
            self.assertFalse({"answer", "correct", "max_abs_error", "failure", "text"} & set(line))
        self.assertNotIn("correct", " ".join(said))

    def test_what_cannot_run_is_refused_before_any_call(self):
        paid = {"models": "openai:gpt-x", "tier": "frontier", "price": ["openai:gpt-x=1,2"], "max_dollars": 5,
                "paid_approval": "https://github.com/UnBBayes/unbbayes/issues/2853#issuecomment-1"}
        with mock.patch("urllib.request.urlopen", side_effect=AssertionError("a call was made")):
            for changes, why in (({"smoke": False}, "--limit"), ({"smoke": False, "limit": None}, "not frozen"),
                                 ({"models": "anthropic:claude-x"}, "costs money"), ({"models": "openai:gpt-x"}, "costs money"),
                                 ({"models": "openai:gpt-x", "tier": "frontier", "paid_approval": "yes"}, "link"),
                                 ({**paid, "price": None}, "--price"), ({**paid, "max_dollars": None}, "--max-dollars"),
                                 *(({**paid, "max_dollars": x}, "above zero") for x in (float("nan"), float("inf"), 0, -1)),
                                 ({**paid, "price": ["openai:gpt-y=1,2"]}, "--price"), ({**paid, "price": ["openai:gpt-x=1"]}, "--price is"),
                                 ({**paid, "tier": "mid-open"}, "is a closed model"), ({"tier": "small-closed"}, "is an open model"),
                                 ({"tier": None}, "tier"), ({"models": "m"}, "provider"), ({"tasks": "T6"}, "T6"),
                                 ({"tasks": "T1,T5"}, "run it alone"), ({"tasks": "T5"}, "needs the two jars"), ({"nets": None}, "--nets"),
                                 ({"tasks": "T5", "models": "anthropic:claude-x"}, "Claude Code"),
                                 ({"arms": "rag"}, "no such arm")):
                with mock.patch.object(runner, "freeze_sha", lambda: None), self.assertRaisesRegex(runner.Stop, why):
                    self.run_it(**changes)

    def test_a_known_model_keeps_its_tier(self):
        haiku, sonnet = "claude-haiku-5-5", "claude-sonnet-5-5"
        both = {"models": "anthropic:%s,anthropic:%s" % (haiku, sonnet), "max_dollars": 5,
                "price": ["anthropic:%s=1,2" % m for m in (haiku, sonnet)],
                "paid_approval": "https://github.com/UnBBayes/unbbayes/issues/2853#issuecomment-1"}
        used = {}
        def cells(self, task, arms, items, identity, *rest):
            used[identity["model_id"]] = identity["tier"]
            return 0
        with mock.patch.object(runner.Runner, "cells", cells):
            self.run_it(**both, tier=None)
            self.assertEqual(used, {haiku: "small-closed", sonnet: "frontier"})
            for changes, why in (({**both, "tier": "frontier"}, haiku + " is in the tier small-closed, not frontier"),
                                 ({**both, "tier": "small-closed"}, sonnet + " is in the tier frontier, not small-closed"),
                                 ({"models": "ollama:qwen3:8b", "tier": "mid-open"}, "is in the tier small-local, not mid-open")):
                with self.assertRaisesRegex(runner.Stop, why):
                    self.run_it(**changes)

    def test_a_program_must_not_reach_the_networks_or_the_results(self):
        for changes in ({"nets": "/usr/share"}, {"out": "/usr/share"}):
            with self.assertRaisesRegex(runner.Stop, "could read /usr/share"):
                self.run_it(arms="stdlib-code", **changes)
        with mock.patch.object(runner, "REPO", "/usr/share"), self.assertRaisesRegex(runner.Stop, "could read /usr/share"):
            self.run_it(arms="stdlib-code")

    def test_the_code_arms_need_the_sandbox_and_a_real_interpreter(self):
        with mock.patch.dict(os.environ, {"R1_SANDBOX": "off"}), self.assertRaisesRegex(runner.Stop, "sandbox"):
            runner.interpreter_facts({"pgmpy-code"})
        with mock.patch.dict(os.environ, {"R1_SANDBOX": "required"}), \
                mock.patch.object(runner.sandbox, "why_unusable", lambda python: "a launcher"), \
                self.assertRaisesRegex(runner.Stop, "launcher"):
            runner.interpreter_facts({"stdlib-code"})
        self.assertEqual(runner.interpreter_facts({"no-tools", "mcp"}), {})

    def test_problog_names_its_compiler_and_the_package_is_pinned(self):
        def says(version, code=0):
            return mock.patch.object(runner.subprocess, "run", return_value=mock.Mock(returncode=code, stdout=version, stderr=""))
        with mock.patch.object(arms, "PROBLOG_COMPILER", "sdd"):
            with says(runner.pinned_versions()["PySDD"] + "\n"):
                self.assertIn("sdd (PySDD ", runner.problog_compiler("python")["compiler"])
            for version, code in (("0.1", 0), ("", 1)):
                with says(version, code), self.assertRaises(runner.Stop):
                    runner.problog_compiler("python")
        with mock.patch.object(arms, "PROBLOG_COMPILER", "ddnnf"):
            self.assertEqual(runner.problog_compiler("python"), {"compiler": "ddnnf"})


class Tasks(InFolder):
    """T3 and T4 lines go through the same path as T1's."""

    def cell(self, task, arm, item, replies):
        r = runner.Runner(self.out, FACTS, log=lambda *a: None)
        r.cells(task, [arm], [item], IDENTITY, [(1, 0, item.id)], Scripted(replies))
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
