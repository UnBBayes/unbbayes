#!/usr/bin/env python3
"""Tests of T5's two runners (#2853): the harness's own loop and Claude Code's. Offline: the models, the server and `claude` are stubs."""
import json
import os
import sys
import tempfile
import types
import unittest
from unittest import mock

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import arms  # noqa: E402
import models  # noqa: E402
import results  # noqa: E402
import runner  # noqa: E402
import t5_run  # noqa: E402
from test_runner import FACTS, IDENTITY, InFolder, Scripted  # noqa: E402

claude = t5_run.run_claude_code
SAYS = "Use UnBBayes whenever a question needs a probability."
CALL = arms.Reply(text="", tool_calls=[{"id": "1", "name": "bayes_update", "arguments": {"prior": 0.01}}], raw={})


class Server:
    """The MCP client of a server with one tool."""
    instructions = SAYS

    def __init__(self, root, jar=None):
        self.empty = not os.listdir(root)

    def tools(self):
        return [{"name": "bayes_update", "description": "Base rates.", "inputSchema": {"type": "object"}}]

    def call(self, name, arguments):
        return {"ok": self.empty}

    def close(self):
        pass


class Keeps:
    """A model that keeps what it was sent."""

    def __init__(self, *replies):
        self.replies, self.sent = list(replies), []

    def chat(self, messages, tools=None):
        self.sent.append((json.loads(json.dumps(messages)), tools))
        return self.replies.pop(0)


class OneRun(unittest.TestCase):
    item = t5_run.items()[0]

    def go(self, arm, *replies):
        model = Keeps(*replies)
        with tempfile.TemporaryDirectory() as work:
            return model, t5_run.run(arm, self.item, model, work, Server)

    def test_the_model_sees_the_instructions_every_tool_and_the_plain_prompt(self):
        model, r = self.go("mcp", CALL, arms.Reply(text="It is 7.8%."))
        messages, tools = model.sent[0]
        self.assertEqual(messages, [{"role": "system", "content": SAYS}, {"role": "user", "content": self.item.prompt}])
        self.assertEqual([(t["function"]["name"], t["function"]["description"]) for t in tools], [("bayes_update", "Base rates.")])
        self.assertEqual((r["tool_called"], r["tools"], r["quotes_expected"], r["failure"]), (True, ["bayes_update"], True, None))

    def test_without_a_server_there_is_only_the_prompt(self):
        model, r = self.go("no-tools", arms.Reply(text="About 50%."))
        self.assertEqual(model.sent, [([{"role": "user", "content": self.item.prompt}], None)])
        self.assertEqual((r["tool_called"], r["quotes_expected"]), (False, False))

    def test_what_is_not_a_call(self):
        made_up = arms.Reply(text="", tool_calls=[{"id": "1", "name": "calculator", "arguments": {}}], raw={})
        self.assertFalse(self.go("mcp", made_up, arms.Reply(text="7.8%"))[1]["tool_called"])
        for stop in ("length", "bad-tool-call"):
            r = self.go("mcp", arms.Reply(text="", stop=stop))[1]
            self.assertEqual((r["tool_called"], r["failure"], r["answer"]), (False, stop, ""))

    def test_a_call_before_a_reply_that_was_cut_short_counts(self):
        r = self.go("mcp", CALL, arms.Reply(text="It is", stop="length"))[1]
        self.assertEqual((r["tool_called"], r["failure"]), (True, "length"))

    def test_both_vendors_get_the_instructions_as_the_system_prompt(self):
        messages = [{"role": "system", "content": SAYS}, {"role": "user", "content": "Hi"}]
        a, o = models.AnthropicModel("a").body(messages, None), models.OpenAIModel("o").body(messages, None)
        self.assertEqual((a["system"], a["messages"]), (SAYS, [{"role": "user", "content": "Hi"}]))
        self.assertEqual((o["instructions"], o["input"]), (SAYS, [{"role": "user", "content": "Hi"}]))
        for body in (models.AnthropicModel("a").body(messages[1:], None), models.OpenAIModel("o").body(messages[1:], None)):
            self.assertFalse({"system", "instructions"} & set(body))
        self.assertEqual(models.OllamaModel.convert(messages), messages)

    def test_the_prompts_whose_own_numbers_pass_as_the_answer(self):
        self.assertEqual([i.id for i in t5_run.items() if i.facts["prompt_quotes_expected"]], ["u04", "u08"])


class Harness(InFolder):
    servers = {v: {"jar": v + ".jar", "facts": {"server_version": v, "server_jar_sha256": v, "server_tools_sha256": v}}
               for v in t5_run.RELEASED}

    def go(self, script, limit=2):
        args = types.SimpleNamespace(out=self.out, max_dollars=None, max_output=None, limit=limit)
        facts = {k: v for k, v in FACTS.items() if not k.startswith("server")}
        cls = types.SimpleNamespace(paid=False)
        with mock.patch.object(arms, "McpClient", Server):
            return runner.run_t5(args, facts, self.servers, [(cls, "m:1", IDENTITY)], ["no-tools", "mcp"],
                                 lambda cls, name, limit: script, lambda *a: None)

    def test_three_runs_with_each_server_and_without_one(self):
        script = Scripted([arms.Reply(text="50%", raw={}) for _ in range(18)])
        self.assertEqual(self.go(script), 18)
        self.assertEqual(self.go(script), 0)                    # nothing is run twice
        seen = {}
        for name, version, arm in (("no-server", "none", "no-tools"), ("mcp-v1.0.0", "mcp-v1.0.0", "mcp"), ("mcp-v1.1.0", "mcp-v1.1.0", "mcp")):
            lines = self.lines("T5-%s.jsonl" % name)
            self.assertEqual({(l["server_version"], l["arm"]) for l in lines}, {(version, arm)})
            self.assertEqual([(l["prompt_id"], l["repeat"], l["temperature"]) for l in lines],
                             [(p, s, 0 if s == 1 else 0.7) for s in (1, 2, 3) for p in ("u01", "u02")])
            seen[name] = {l["transcript"] for l in lines}
        self.assertEqual(len(set.union(*seen.values())), 18)    # no server writes over another one's transcripts

    def test_the_first_server_changes_with_the_repeat(self):
        self.assertEqual([t5_run.servers_in_order(s)[0] for s in t5_run.SEEDS], [t5_run.BEFORE, t5_run.AFTER, t5_run.BEFORE])

    def test_the_analysis_reads_these_lines(self):
        try:
            import analysis_h7
        except ImportError:
            self.skipTest("needs pgmpy or scipy")
        no, reply = arms.Reply(text="", raw={}), []
        for seed in t5_run.SEEDS:
            reply += [no] * 30                                  # without a server
            for version in t5_run.servers_in_order(seed):       # 1.1.0: a call on each of the 20 should-use prompts
                reply += [r for i in t5_run.items() for r in ([CALL, no] if version == t5_run.AFTER and i.label == "should-use" else [no])]
        self.go(Scripted(reply), limit=None)
        r = analysis_h7.report(self.lines("T5-mcp-v1.0.0.jsonl") + self.lines("T5-mcp-v1.1.0.jsonl"))
        self.assertEqual((r["should-use"]["gained"], r["h7_holds"], r["should-not-use"]["false_call_rate"]), (20, True, 0))

    def test_only_the_published_jars_are_measured(self):
        def facts(versions, digest):
            left = list(versions)
            return lambda jar: {"server_version": left.pop(0), "server_jar_sha256": digest}
        both = list(t5_run.RELEASED)
        self.assertEqual(set(runner.t5_servers("a,b", True, facts(both, "x"))), set(both))
        with self.assertRaisesRegex(runner.Stop, "isn't the published"):
            runner.t5_servers("a,b", False, facts(both, "x"))
        for text, versions in (("a", both), ("a,b", [both[0]] * 2), ("a,b", [both[0], "mcp-v1.3.0"]), ("", both)):
            with self.assertRaisesRegex(runner.Stop, "needs the two jars"):
                runner.t5_servers(text, True, facts(versions, "x"))

    def test_t5_runs_alone_and_without_claude(self):
        with self.assertRaisesRegex(runner.Stop, "run it alone"):
            runner.check_t5(["T1", "T5"], [])
        with self.assertRaisesRegex(runner.Stop, "Claude Code"):
            runner.check_t5(["T5"], [("anthropic", "claude-haiku-5-5")])

    def test_the_plan_counts_both_servers(self):
        said = []
        args = types.SimpleNamespace(arms="", price=None, like=None, tasks="T5", block=1, models="ollama:qwen3:8b")
        self.assertEqual(runner.plan(args, said.append), 270)


def stream(*events):
    return "\n".join(json.dumps(e) for e in events)


INIT = {"type": "system", "subtype": "init", "mcp_servers": [{"name": "unbbayes", "status": "connected"}]}
USED = {"type": "assistant", "message": {"model": "claude-x", "content": [{"type": "tool_use", "name": "mcp__unbbayes__bayes_update"}]}}
DONE = {"type": "result", "subtype": "success", "is_error": False, "result": "7.8%", "total_cost_usd": 0.01, "num_turns": 2}


class ClaudeCode(unittest.TestCase):

    def found(self, *events, code=0):
        f = {**claude.read_events(stream(*events)), "exit": code, "stderr": "err"}
        return {**f, "failed": claude.why_failed(f, ["unbbayes"])}

    def test_a_good_run(self):
        f = self.found(INIT, USED, DONE)
        self.assertEqual((f["failed"], f["tools"], f["answer"], f["served_model"]), (None, ["mcp__unbbayes__bayes_update"], "7.8%", "claude-x"))

    def test_a_client_that_failed_is_not_a_prompt_without_a_call(self):
        for servers in ([{"name": "unbbayes", "status": s}] for s in ("failed", "pending", "needs-auth", None)):
            self.assertIn("not connected", self.found({**INIT, "mcp_servers": servers}, DONE)["failed"])
        for events, code, why in ((({**INIT, "mcp_servers": []}, DONE), 0, "not in the list"), ((INIT,), 1, "without a result"),
                                  ((INIT, {**DONE, "is_error": True, "result": "API Error"}), 1, "API Error")):
            self.assertIn(why, self.found(*events, code=code)["failed"])
        self.assertIsNone(self.found(INIT, USED, {**DONE, "subtype": claude.OWN_LIMIT, "is_error": True}, code=1)["failed"])

    def test_what_the_model_did_is_not_a_failure_of_the_client(self):
        """The events are those of Claude Code 2.1.332 with a stand-in for the API."""
        own = {"type": "assistant", "error": "invalid_request", "message": {"model": claude.SYNTHETIC, "content": [{"type": "text", "text": "API Error"}]}}
        error = {**DONE, "is_error": True, "result": "API Error: x"}
        for name, last in (("refusal", [own, {**error, "stop_reason": "refusal"}]),
                           ("length", [{**own, "error": "max_output_tokens"}, {**error, "stop_reason": "stop_sequence"}]),
                           ("context", [own, {**error, "result": "Prompt is too long · the request is ~250000 tokens"}])):
            f = self.found(INIT, USED, *last, code=1)
            self.assertEqual((f["failed"], f["failure"], f["answer"], f["tools"], f["served_model"]),
                             (None, name, "", ["mcp__unbbayes__bayes_update"], "claude-x"))      # the call before it still counts
            line = claude.record({"id": "n01", "label": "should-not-use", "expected": None}, 1, "mcp", self.found(INIT, *last, code=1), [], "unbbayes", {})
            self.assertEqual((line["failure"], line["tool_called"], line["attempts"], "excluded" in line), (name, False, 1, False))

    def test_an_excluded_line_names_no_model(self):
        own = {"type": "assistant", "error": "server_error", "message": {"model": claude.SYNTHETIC, "content": []}}
        f = self.found(INIT, own, {**DONE, "is_error": True, "result": "API Error: 500"}, code=1)
        self.assertEqual((f["served_model"], f["failure"]), (None, None))
        self.assertIn("API Error: 500", f["failed"])

    def test_nothing_of_the_person_or_the_session_around_it_goes_in(self):
        said = types.SimpleNamespace(stdout=stream(INIT, DONE), stderr="", returncode=0)
        around = {"CLAUDE_EFFORT": "high", "CLAUDECODE": "1", "MCP_TIMEOUT": "1", "CLAUDE_CODE_OAUTH_TOKEN": "made-up", "HOME": "/h"}
        with mock.patch.dict(os.environ, around, clear=True), mock.patch.object(claude.subprocess, "run", return_value=said) as run:
            claude.run_one("Hi", "mcp", "m", "{}", ".")
        cmd = run.call_args.args[0]
        self.assertEqual(cmd[cmd.index("--setting-sources") + 1], "")
        self.assertEqual(run.call_args.kwargs["env"], {"CLAUDE_CODE_OAUTH_TOKEN": "made-up", "HOME": "/h", "DISABLE_AUTOUPDATER": "1"})

    def test_a_run_with_a_skill_reads_the_settings_of_its_own_folder_only(self):
        """Without "project", Claude Code leaves out the run's own .claude/skills too, and says nothing."""
        said = types.SimpleNamespace(stdout=stream(INIT, DONE), stderr="", returncode=0)
        with mock.patch.object(claude.subprocess, "run", return_value=said) as run:
            claude.run_one("Hi", "mcp", "m", "{}", ".", skill="made-up")
        cmd = run.call_args.args[0]
        self.assertEqual(cmd[cmd.index("--setting-sources") + 1], "project")

    def test_the_server_has_to_be_connected_only_where_there_is_one(self):
        said = types.SimpleNamespace(stdout=stream({**INIT, "mcp_servers": []}, DONE), stderr="", returncode=0)
        with mock.patch.object(claude.subprocess, "run", return_value=said):
            self.assertIsNone(claude.run_one("Hi", "no-tools", "m", "{}", ".")["failed"])
            self.assertIn("unbbayes was not connected", claude.run_one("Hi", "mcp", "m", '{"mcpServers": {"unbbayes": {}}}', ".")["failed"])

    def test_a_timeout_is_a_failure(self):
        late = claude.subprocess.TimeoutExpired("claude", claude.TIMEOUT)
        with mock.patch.object(claude.subprocess, "run", side_effect=late):
            f = claude.run_one("Hi", "mcp", "m", "{}", ".")
        self.assertIn("no answer", f["failed"])

    def test_one_more_attempt_and_no_more(self):
        good, bad = self.found(INIT, USED, DONE), self.found(INIT, code=1)
        for script, reasons, failed in (([good], 0, False), ([bad, good], 1, False), ([bad, bad, good], 2, True)):
            f, why = claude.attempt(lambda: script.pop(0), log=lambda *a: None)
            self.assertEqual((len(why), bool(f["failed"])), (reasons, failed))

    def test_a_line_of_r1_is_valid(self):
        with open(os.path.join(t5_run.FOLDER, "prompts.json")) as f:
            pr = json.load(f)[0]
        facts = {"task": "T5", "measured": True, "freeze_sha": "a" * 40, "model_id": "claude-haiku-5-5", "tier": "small-closed",
                 "client_version": "2", "options": {}, "server_version": t5_run.BEFORE, "server_jar_sha256": "x"}
        good, bad = self.found(INIT, USED, DONE), self.found(INIT, code=1)
        line = results.validate_line(claude.record(pr, 2, "mcp", good, ["once"], "unbbayes", facts))
        self.assertEqual((line["tool_called"], line["attempts"], line["failed_attempts"], line["seed"]), (True, 2, ["once"], 2))
        line = results.validate_line(claude.record(pr, 2, "mcp", bad, ["a", "b"], "unbbayes", facts))
        self.assertNotIn("tool_called", line)
        self.assertEqual((line["excluded"], line["attempts"]), (bad["failed"], 2))
        with self.assertRaisesRegex(results.ResultError, "freeze_sha"):
            results.validate_line({**line, "freeze_sha": None})

    def main(self, folder, script):
        """The whole runner on two prompts, with the runs of `script`: the lines it wrote, and why it stopped."""
        answers = types.SimpleNamespace(stdout="2.1 (Claude Code)")
        argv = ["x", "--server", folder, "--model", "m", "--name", "n", "--only", "u01,u02,u03", "--repeat", "1"]
        with mock.patch.object(claude, "HERE", folder), mock.patch.object(claude, "run_one", side_effect=lambda *a: script.pop(0)), \
                mock.patch.object(claude, "server_version", return_value="1.0.0"), mock.patch.object(sys, "argv", argv), \
                mock.patch.object(claude.subprocess, "run", return_value=answers), mock.patch("builtins.print"):
            why = None
            try:
                claude.main()
            except SystemExit as e:
                why = str(e)
        path = os.path.join(folder, "results", "n.jsonl")
        with open(path) as f:
            return [json.loads(l) for l in f], why

    def test_a_client_that_is_down_stops_the_runner_and_nothing_is_lost(self):
        good, bad = self.found(INIT, USED, DONE), self.found(INIT, code=1)
        with tempfile.TemporaryDirectory() as folder:
            with open(os.path.join(t5_run.FOLDER, "prompts.json")) as f, open(os.path.join(folder, "prompts.json"), "w") as g:
                g.write(f.read())
            lines, why = self.main(folder, [good, bad, bad, bad, bad])
            self.assertEqual([l["prompt_id"] for l in lines], ["u01"])
            self.assertIn("neither was counted", why)
            lines, why = self.main(folder, [bad, bad, good])            # started again: one prompt fails, the next one works
            self.assertEqual([(l["prompt_id"], "excluded" in l) for l in lines], [("u01", False), ("u02", True), ("u03", False)])
            self.assertIsNone(why)


if __name__ == "__main__":
    unittest.main()
