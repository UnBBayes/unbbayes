"""Offline tests for the R1 arms (#2562). Run: (cd mcp/eval/r1 && python3 -m unittest -v)

Every arm runs against a StubModel; no model is called. Tests that need Java with the UnBBayes libraries
(UNBBAYES_EVAL_CLASSPATH, and UNBBAYES_MCP_JAR for the mcp arm), pgmpy or ProbLog (requirements-r1.txt, in the
python named by R1_PGMPY_PYTHON) skip without them.
"""
import json
import os
import re
import shutil
import subprocess
import sys
import tempfile
import unittest

import arms
import t1_generate

HERE = os.path.dirname(os.path.abspath(__file__))
PREREGISTRATION = os.path.join(os.path.dirname(HERE), "PREREGISTRATION-R1.md")

# P(Disease = yes | Test = pos) = 0.01 * 0.9 / (0.01 * 0.9 + 0.99 * 0.08)
TRUTH = [0.009 / (0.009 + 0.0792), 0.0792 / (0.009 + 0.0792)]
SPEC = {"name": "screen", "nodes": [
    {"name": "Disease", "states": ["yes", "no"], "parents": [], "cpt": [{"given": {}, "p": [0.01, 0.99]}]},
    {"name": "Test", "states": ["pos", "neg"], "parents": ["Disease"], "cpt": [
        {"given": {"Disease": "yes"}, "p": [0.9, 0.1]}, {"given": {"Disease": "no"}, "p": [0.08, 0.92]}]}]}
ANSWER = '{"p": {"yes": %.6f, "no": %.6f}}' % tuple(TRUTH)
STDLIB_PROGRAM = ("```python\nimport json\nyes = 0.01 * 0.9\nno = 0.99 * 0.08\n"
                  "print(json.dumps({'p': {'yes': yes / (yes + no), 'no': no / (yes + no)}}))\n```")
PGMPY_PROGRAM = """```python
import json
from pgmpy.inference import VariableElimination
from pgmpy.readwrite import BIFReader
model = BIFReader('network.bif').get_model()
r = VariableElimination(model).query(['Disease'], evidence={'Test': 'pos'}, show_progress=False)
names = r.state_names['Disease']
print(json.dumps({'p': {names[i]: float(r.values[i]) for i in range(len(names))}}))
```"""
PROBLOG_PROGRAM = """```prolog
0.01::disease(yes).
0.9::test(pos) :- disease(yes).
0.08::test(pos) :- \\+disease(yes).
disease(no) :- \\+disease(yes).
evidence(test(pos), true).
query(disease(yes)).
query(disease(no)).
```"""


def setUpModule():
    """The offline tests run harmless stub programs without the sandbox (test_sandbox.py tests the sandbox)."""
    global _saved
    _saved = os.environ.get("R1_SANDBOX")
    os.environ["R1_SANDBOX"] = "off"


def tearDownModule():
    if _saved is None:
        os.environ.pop("R1_SANDBOX", None)
    else:
        os.environ["R1_SANDBOX"] = _saved


def python_with(module):
    """The python that has `module` (R1_PGMPY_PYTHON, else this one), or None."""
    import subprocess
    python = os.environ.get("R1_PGMPY_PYTHON") or sys.executable
    ok = subprocess.run([python, "-c", "import %s" % module], capture_output=True).returncode == 0
    return python if ok else None


def java_ready():
    try:
        t1_generate.classpath()
        return shutil.which("java") is not None
    except Exception:
        return False


def mcp_ready():
    jar = os.environ.get("UNBBAYES_MCP_JAR") or arms.run_eval.JAR
    return java_ready() and os.path.exists(jar)


class ArmTest(unittest.TestCase):

    @classmethod
    def setUpClass(cls):
        cls.tmp = tempfile.mkdtemp(prefix="arms-")
        net = os.path.join(cls.tmp, "screen.net")
        bif = os.path.join(cls.tmp, "screen.bif")
        with open(bif, "w") as f:
            f.write(t1_generate.bif_text(SPEC))
        if java_ready():
            spec = os.path.join(cls.tmp, "screen.spec.json")
            with open(spec, "w") as f:
                json.dump(SPEC, f)
            t1_generate.kit("build", spec, net)
        else:
            open(net, "w").close()       # the fake MCP client never reads it
        cls.item = arms.Item(id="screen-1", spec=SPEC, net=net, bif=bif,
                             query={"target": "Disease", "evidence": {"Test": "pos"}}, states=["yes", "no"], truth=TRUTH)

    @classmethod
    def tearDownClass(cls):
        shutil.rmtree(cls.tmp, ignore_errors=True)

    def work(self):
        return tempfile.mkdtemp(dir=self.tmp)


class Registry(ArmTest):

    def test_arm_list_matches_the_preregistration(self):
        with open(PREREGISTRATION) as f:
            text = f.read()
        section = text.split("## 3. Arms")[1].split("## 4.")[0]
        table = section.split("**Secondary arms**")[0]
        primary = re.findall(r"^\| `([\w-]+)` \|", table, re.M)
        self.assertEqual(list(arms.PRIMARY), primary)
        bullets = section.split("**Secondary arms**")[1]
        named = re.findall(r"^- `([\w-]+)`:", bullets, re.M)
        self.assertEqual(named, ["stdlib-code", "mcp-min"])
        # the third bullet names no arm: "mcp without describe_network; zero against one repair round"
        self.assertIn("without `describe_network`; zero against one repair round", bullets)
        self.assertEqual(list(arms.SECONDARY), named + ["mcp-no-describe", "pgmpy-code-no-repair"])
        self.assertEqual(sorted(arms.ARMS), sorted(arms.PRIMARY + arms.SECONDARY))

    def test_every_arm_has_the_run_interface(self):
        for name, cls in arms.ARMS.items():
            self.assertEqual(cls.name, name)
            self.assertTrue(callable(cls.run))


class NoToolsArm(ArmTest):

    def test_the_prompt_has_the_network_and_the_answer_is_read_and_scored(self):
        model = arms.StubModel(["Bayes' rule gives about 0.102.\n" + ANSWER])
        result = arms.ARMS["no-tools"]().run(self.item, model, self.work())
        prompt = model.requests[0]["messages"][0]["content"]
        self.assertIn("Test", prompt)
        self.assertIn("P(Disease | Test = pos)", prompt)
        self.assertIsNone(model.requests[0]["tools"])
        self.assertTrue(arms.score(result, self.item)["correct"])
        self.assertEqual((result.input_tokens, result.output_tokens), (100, 20))
        self.assertIsNone(result.failure)

    def test_an_unreadable_reply_is_a_parse_failure_scored_as_wrong(self):
        result = arms.ARMS["no-tools"]().run(self.item, arms.StubModel(["I am not sure."]), self.work())
        self.assertEqual(result.failure, "parse")
        self.assertEqual(arms.score(result, self.item), {"max_abs_error": 1.0, "correct": False, "correct_0.001": False})

    def test_a_wrong_answer_is_not_correct_at_either_tolerance(self):
        result = arms.ARMS["no-tools"]().run(self.item, arms.StubModel(['{"p": {"yes": 0.2, "no": 0.8}}']), self.work())
        s = arms.score(result, self.item)
        self.assertFalse(s["correct"])
        self.assertFalse(s["correct_0.001"])


def read_tables(text):
    """The nodes of a structure_text with tables, read back by the rules TABLES gives the model."""
    nodes, states = [], {}
    lines = text.split("\n")
    for line in lines:
        m = re.match(r"- (\w+)(?: \(.*\))?: states (.*?)(?:; parents (.*))?$", line)
        if m:
            nodes.append({"name": m[1], "states": m[2].split(", "), "parents": m[3].split(", ") if m[3] else [], "cpt": []})
            heading = None
            continue
        node = nodes[-1]
        before, _, groups = line.rpartition(": ")
        groups = groups.split(" | ")
        if node["parents"] and heading is None:
            assert before.split() == node["parents"][:-1], line
            heading = [g.split("=") for g in groups]
            assert {name for name, _ in heading} == {node["parents"][-1]}, line
            continue
        for i, group in enumerate(groups):
            given = dict(zip(node["parents"], before.split() + ([heading[i][1]] if node["parents"] else [])))
            node["cpt"].append({"given": given, "p": [float(x) for x in group.split()]})
    return nodes


class NetworkText(unittest.TestCase):

    def test_the_prompt_holds_every_number_of_all_42_networks(self):
        for n, w, rep in t1_generate.sweep_cells():
            spec, _ = t1_generate.make_network(t1_generate.SEED, n, w, rep)
            nodes = [{k: x[k] for k in ("name", "states", "parents", "cpt")} for x in spec["nodes"]]
            self.assertEqual(read_tables(arms.structure_text(spec, tables=True)), nodes, spec["name"])

    def test_the_legends_example_is_in_the_layout_of_the_networks(self):
        rows = [("dry", "low", .9, .1), ("dry", "high", .75, .25), ("wet", "low", .4, .6), ("wet", "high", .3, .7)]
        spec = {"nodes": [{"name": "Season", "states": ["dry", "wet"], "parents": [], "cpt": [{"given": {}, "p": [.5, .5]}]},
                          {"name": "Wind", "states": ["low", "high"], "parents": [], "cpt": [{"given": {}, "p": [.5, .5]}]},
                          {"name": "Rain", "states": ["no", "yes"], "parents": ["Season", "Wind"], "cpt": [
                              {"given": {"Season": s, "Wind": w}, "p": [a, b]} for s, w, a, b in rows]}]}
        text = arms.structure_text(spec, tables=True)
        self.assertIn(text[text.index("- Rain"):], arms.TABLES)

    def test_the_code_arms_get_the_structure_and_a_file_with_the_numbers(self):
        item = arms.Item("i", SPEC, None, None, {"target": "Disease", "evidence": {"Test": "pos"}}, ["yes", "no"], TRUTH)
        for arm, name in (("pgmpy-code", "network.bif"), ("problog", "network.pl"), ("stdlib-code", "network.json")):
            prompt = arms.ARMS[arm]().prompt(item)
            self.assertIn("- Test: states pos, neg; parents Disease", prompt)
            self.assertIn(name, prompt)
            self.assertNotIn(".08", prompt)
        self.assertEqual(arms.problog_text(SPEC), "0.01::disease(yes); 0.99::disease(no).\n"
                         "0.9::test(pos); 0.1::test(neg) :- disease(yes).\n0.08::test(pos); 0.92::test(neg) :- disease(no).\n")


class CodeArms(ArmTest):

    def test_stdlib_code_runs_the_program(self):
        model = arms.StubModel([STDLIB_PROGRAM])
        result = arms.ARMS["stdlib-code"]().run(self.item, model, self.work())
        self.assertTrue(arms.score(result, self.item)["correct"])
        self.assertEqual(result.repairs, 0)

    def test_code_arms_record_the_sandbox_state(self):
        result = arms.ARMS["stdlib-code"]().run(self.item, arms.StubModel([STDLIB_PROGRAM]), self.work())
        self.assertEqual(result.sandbox, "off")           # these offline tests run with R1_SANDBOX=off
        result = arms.ARMS["no-tools"]().run(self.item, arms.StubModel([ANSWER]), self.work())
        self.assertIsNone(result.sandbox)

    def test_one_repair_round_after_an_error(self):
        broken = "```python\nprint(1/0)\n```"
        model = arms.StubModel([broken, STDLIB_PROGRAM])
        result = arms.ARMS["stdlib-code"]().run(self.item, model, self.work())
        self.assertEqual(result.repairs, 1)
        self.assertTrue(arms.score(result, self.item)["correct"])
        self.assertIn("ZeroDivisionError", model.requests[1]["messages"][-1]["content"])

    def test_the_repair_is_only_one_round(self):
        broken = "```python\nprint(1/0)\n```"
        model = arms.StubModel([broken, broken, STDLIB_PROGRAM])
        result = arms.ARMS["stdlib-code"]().run(self.item, model, self.work())
        self.assertEqual(result.failure, "exec")
        self.assertEqual(len(model.requests), 2)
        self.assertFalse(arms.score(result, self.item)["correct"])

    def test_the_no_repair_arm_asks_the_same_question_as_pgmpy_code(self):
        """Research lead's ruling on #2624: the only difference is that the error is not sent back."""
        self.assertEqual(arms.PgmpyCodeNoRepair().prompt(self.item), arms.PgmpyCode().prompt(self.item))
        self.assertNotIn("repair", arms.PgmpyCode().prompt(self.item).lower())
        self.assertEqual((arms.PgmpyCode().repair_rounds, arms.PgmpyCodeNoRepair().repair_rounds), (1, 0))

    def test_no_repair_arm_asks_once(self):
        model = arms.StubModel(["```python\nprint(1/0)\n```", STDLIB_PROGRAM])
        result = arms.ARMS["pgmpy-code-no-repair"]().run(self.item, model, self.work())
        self.assertEqual(len(model.requests), 1)
        self.assertEqual(result.failure, "exec")

    def test_a_program_from_a_reply_that_was_cut_short_is_not_run(self):
        for arm, text in (("stdlib-code", STDLIB_PROGRAM), ("problog", PROBLOG_PROGRAM)):
            model = arms.StubModel([arms.Reply(text=text, stop="length")])
            result = arms.ARMS[arm]().run(self.item, model, self.work())
            self.assertEqual((result.failure, result.answer, result.repairs), ("length", None, 0))

    def test_a_program_with_half_an_emoji_is_run(self):
        out, _, rc = arms.run_code("print('\ud83d' != '')", sys.executable, self.work())
        self.assertEqual((out.strip(), rc), ("True", 0))

    def test_a_reply_without_code_is_an_exec_failure(self):
        result = arms.ARMS["stdlib-code"](repair_rounds=0).run(self.item, arms.StubModel(["no code here"]), self.work())
        self.assertEqual(result.failure, "exec")

    def test_a_program_that_never_ends_is_stopped(self):
        out, err, rc = arms.run_code("while True: pass", sys.executable, self.work(), timeout=1)
        self.assertEqual(rc, -1)
        self.assertIn("timed out", err)

    @unittest.skipUnless(python_with("pgmpy"), "needs pgmpy (R1_PGMPY_PYTHON)")
    def test_pgmpy_code_runs_with_the_network_file(self):
        model = arms.StubModel([PGMPY_PROGRAM])
        result = arms.ARMS["pgmpy-code"](python=python_with("pgmpy")).run(self.item, model, self.work())
        self.assertTrue(arms.score(result, self.item)["correct"], result.text)
        self.assertIn("network.bif", model.requests[0]["messages"][0]["content"])


class ProbLogArm(ArmTest):

    def test_the_output_is_parsed_per_state(self):
        out = "disease(yes):\t0.10204082\ndisease(no):\t0.89795918\n"
        got = arms.parse_problog(out, self.item)
        self.assertAlmostEqual(got[0], 0.10204082, places=7)

    def test_a_missing_state_is_no_answer(self):
        self.assertIsNone(arms.parse_problog("disease(yes):\t0.1\n", self.item))

    def test_a_repair_that_works_leaves_no_failure(self):
        """Offline: the first reply has no program, the second one runs (run_problog is replaced by a canned output)."""
        real = arms.run_problog
        arms.run_problog = lambda program, python, workdir, timeout=0: ("disease(yes):\t0.10204082\ndisease(no):\t0.89795918\n", "")
        try:
            model = arms.StubModel(["I forgot the program.", PROBLOG_PROGRAM])
            result = arms.ARMS["problog"]().run(self.item, model, self.work())
        finally:
            arms.run_problog = real
        self.assertEqual(result.repairs, 1)
        self.assertIsNone(result.failure)
        self.assertTrue(arms.score(result, self.item)["correct"])

    def test_two_bad_replies_are_an_exec_failure(self):
        model = arms.StubModel(["no program", "still none"])
        result = arms.ARMS["problog"]().run(self.item, model, self.work())
        self.assertEqual(result.failure, "exec")
        self.assertEqual(result.repairs, 1)

    @unittest.skipUnless(python_with("problog"), "needs problog (R1_PGMPY_PYTHON)")
    def test_problog_runs_the_program(self):
        model = arms.StubModel([PROBLOG_PROGRAM])
        result = arms.ARMS["problog"](python=python_with("problog")).run(self.item, model, self.work())
        self.assertTrue(arms.score(result, self.item)["correct"], result.text)


class FakeClient:
    """An MCP client stand-in: five tools, and canned results."""
    names = ["open_network", "describe_network", "set_evidence", "query", "compile"]

    def __init__(self, root):
        self.root = root
        self.calls = []
        self.closed = False

    def tools(self):
        return [{"name": n, "description": n, "inputSchema": {"type": "object"}} for n in self.names]

    def call(self, name, arguments):
        self.calls.append((name, arguments))
        return {"ok": name != "compile", "echo": name}

    def close(self):
        self.closed = True


class McpArms(ArmTest):

    def run_arm(self, name, replies, clients):
        def factory(root):
            clients.append(FakeClient(root))
            return clients[-1]
        return arms.ARMS[name](client_factory=factory).run(self.item, arms.StubModel(replies), self.work())

    def call(self, name, **arguments):
        return arms.Reply(tool_calls=[{"id": "1", "name": name, "arguments": arguments}], input_tokens=50, output_tokens=5)

    def test_the_loop_runs_tools_and_reads_the_final_answer(self):
        clients = []
        result = self.run_arm("mcp", [self.call("open_network", path="screen.net"), self.call("query", evidence={}),
                                      arms.Reply(text=ANSWER)], clients)
        self.assertEqual(result.tool_calls, 2)
        self.assertEqual([c[0] for c in clients[0].calls], ["open_network", "query"])
        self.assertTrue(arms.score(result, self.item)["correct"])
        self.assertTrue(clients[0].closed)
        self.assertTrue(os.path.exists(os.path.join(clients[0].root, "screen.net")) or not java_ready())

    def test_the_tool_list_of_each_variant(self):
        for name, expected in [("mcp", set(FakeClient.names)), ("mcp-min", set(arms.MCP_MIN_TOOLS)),
                               ("mcp-no-describe", set(FakeClient.names) - {"describe_network"})]:
            model = arms.StubModel([arms.Reply(text=ANSWER)])
            arms.ARMS[name](client_factory=FakeClient).run(self.item, model, self.work())
            offered = {t["function"]["name"] for t in model.requests[0]["tools"]}
            self.assertEqual(offered, expected, name)

    def test_a_tool_that_is_not_offered_is_refused(self):
        clients = []
        result = self.run_arm("mcp-min", [self.call("compile"), arms.Reply(text="done")], clients)
        self.assertEqual(clients[0].calls, [])
        refused = [t for t in result.transcript if t.get("role") == "tool"]
        self.assertEqual(len(refused), 1)
        self.assertFalse(refused[0]["result"]["ok"])

    def test_an_unrecovered_tool_error_is_a_tool_failure(self):
        clients = []
        result = self.run_arm("mcp", [self.call("compile"), arms.Reply(text="It failed.")], clients)
        self.assertEqual(result.failure, "tool")

    def test_a_server_that_ends_or_hangs_is_gone(self):
        for script, limit in (("import sys; sys.stdin.readline()", 30), ("import time; time.sleep(60)", 0.3)):
            client = arms.McpClient.__new__(arms.McpClient)
            client.next_id, client.timeout = 1, limit
            client.proc = subprocess.Popen([sys.executable, "-c", script], stdin=subprocess.PIPE, stdout=subprocess.PIPE, text=True)
            with self.assertRaises(arms.ServerGone):
                client.call("query", {})
            client.close()
            client.proc.stdout.close()

    def test_a_server_that_is_gone_is_not_the_models_failure(self):
        class Dying(FakeClient):
            def call(self, name, arguments):
                raise arms.ServerGone("ended")
        with self.assertRaises(arms.ServerGone):
            arms.ARMS["mcp"](client_factory=Dying).run(self.item, arms.StubModel([self.call("query")]), self.work())

    def test_the_loop_stops_at_the_round_limit(self):
        clients = []
        replies = [self.call("query")] * 20
        arm = arms.Mcp(client_factory=lambda root: clients.append(FakeClient(root)) or clients[-1], rounds=3)
        result = arm.run(self.item, arms.StubModel(replies), self.work())
        self.assertEqual(result.tool_calls, 3)

    @unittest.skipUnless(mcp_ready(), "needs java, UNBBAYES_EVAL_CLASSPATH and the MCP jar (UNBBAYES_MCP_JAR)")
    def test_against_the_real_server(self):
        replies = [self.call("open_network", path="screen.net"), self.call("query", evidence={"Test": "pos"}, targets=["Disease"]),
                   arms.Reply(text=ANSWER)]
        result = arms.ARMS["mcp"]().run(self.item, arms.StubModel(replies), self.work())
        tool_results = [t["result"] for t in result.transcript if t.get("role") == "tool"]
        self.assertEqual(len(tool_results), 2)
        self.assertTrue(all(r.get("ok") for r in tool_results), tool_results)
        posterior = tool_results[1]["data"]["posteriors"][0]["probabilities"]
        self.assertAlmostEqual(posterior[0], TRUTH[0], places=5)


@unittest.skipUnless(java_ready(), "needs java with the UnBBayes libraries (UNBBAYES_EVAL_CLASSPATH)")
class EngineArm(ArmTest):

    def test_the_engine_answers_without_a_model(self):
        result = arms.ARMS["engine"]().run(self.item, None, self.work())
        self.assertLess(arms.score(result, self.item)["max_abs_error"], 1e-5)
        self.assertEqual((result.input_tokens, result.output_tokens), (0, 0))
        self.assertEqual(result.failure, None)

    def test_with_a_gold_mapping_it_answers_the_mapped_query(self):
        item = arms.Item(**{**self.item.__dict__, "query": {"target": "Disease", "evidence": {"Test": "neg"}},
                            "gold": {"target": "Disease", "evidence": {"Test": "pos"}}})
        result = arms.ARMS["engine"]().run(item, None, self.work())
        self.assertLess(arms.score(result, self.item)["max_abs_error"], 1e-5)


if __name__ == "__main__":
    unittest.main()
