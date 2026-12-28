#!/usr/bin/env python3
"""R1 arms (#2562, PREREGISTRATION-R1.md section 3): every arm behind one interface, on the same items.

    arm = ARMS["pgmpy-code"]()                      # or "no-tools", "problog", "mcp", "engine", and the secondary arms
    result = arm.run(item, model, workdir)          # an ArmResult; `model` is a ChatModel (StubModel in tests)

An Item is one question on one network (see `item_from_manifest`). All arms of a task see the same network and
question. A ChatModel is the harness's own chat-with-tools interface (section 4: no vendor's agent client);
`StubModel` scripts replies so the arms are tested offline. No model is called from this file.

Primary arms: no-tools, pgmpy-code, problog, mcp, engine. Secondary arms: stdlib-code, mcp-min (4 tools),
mcp-no-describe, pgmpy-code-no-repair. The last two read the third secondary bullet of section 3 ("mcp without
describe_network; zero against one repair round") as: the mcp arm without that tool, and the code arm with zero
repair rounds instead of one. A test compares this list with the preregistration.
"""
import itertools
import json
import math
import os
import re
import shutil
import subprocess
import sys
import threading
import time
from dataclasses import dataclass, field

HERE = os.path.dirname(os.path.abspath(__file__))
EVAL = os.path.dirname(HERE)
sys.path.insert(0, EVAL)
sys.path.insert(0, HERE)
import run_eval  # noqa: E402  (the pilot's helpers: net_text, last_json, answer_vector, extract_code)
import sandbox  # noqa: E402
import t1_generate  # noqa: E402

ANSWER_FORMAT = run_eval.ANSWER_FORMAT
TOLERANCE = 0.01             # the primary measure (section 6)
TIGHT_TOLERANCE = 0.001
CODE_TIMEOUT = 120           # seconds per program
SERVER_TIMEOUT = 600         # seconds per answer of the MCP server
MAX_ROUNDS = 12              # chat rounds of the tool loop
MCP_MIN_TOOLS = ("open_network", "describe_network", "set_evidence", "query")

PROBLOG_COMPILER = "sdd"         # sdd (PySDD) or ddnnf (dsharp); chosen with reference.py, see the log
PRIMARY = ("no-tools", "pgmpy-code", "problog", "mcp", "engine")
SECONDARY = ("stdlib-code", "mcp-min", "mcp-no-describe", "pgmpy-code-no-repair")


# ---------------------------------------------------------------- items, models, results

def structure_text(spec, tables=False):
    """A network for a T1 or T2 prompt: one line per variable with its states and parents. With `tables`, each
    variable's table follows, as TABLES explains it to the model: a heading, then one line per combination of the parents
    but the last, holding a row for each state of the last one. With a line per row, 12 of the 42 T1 networks would not
    fit a context (#2853). test_arms reads the text back and compares every number."""
    def number(x):
        return ("%g" % x).removeprefix("0")
    lines = []
    for n in spec["nodes"]:
        described = n.get("description") and n["description"] != n["name"]
        lines.append("- %s%s: states %s%s" % (n["name"], " (%s)" % n["description"] if described else "",
                                              ", ".join(n["states"]),
                                              "; parents " + ", ".join(n["parents"]) if n["parents"] else ""))
        if not tables:
            continue
        rows = {tuple(r["given"][p] for p in n["parents"]): " ".join(number(x) for x in r["p"]) for r in n["cpt"]}
        states = [next(m["states"] for m in spec["nodes"] if m["name"] == p) for p in n["parents"]]
        if states:
            before, last = n["parents"][:-1], n["parents"][-1]
            lines.append((" ".join(before) + ": " if before else "") + " | ".join("%s=%s" % (last, s) for s in states[-1]))
        for first in itertools.product(*states[:-1]):
            cells = [rows[first + (last,)] for last in states[-1]] if states else [rows[()]]
            lines.append((" ".join(first) + ": " if first else "") + " | ".join(cells))
    return "\n".join(lines)


TABLES = """Under each variable is its conditional probability table. A group of numbers holds the probability of each of the \
variable's own states, in the order the states are listed. A variable without parents has one group. A variable with \
parents has a heading line first: the names of its parents but the last, a colon, and then the last parent's state for \
each group, separated by |. Each line below the heading starts with the states of the parents named before the colon. \
With only one parent there is nothing before the groups, and no colon. An example, which is not part of the network:

- Rain: states no, yes; parents Season, Wind
Season: Wind=low | Wind=high
dry: .9 .1 | .75 .25
wet: .4 .6 | .3 .7

There, P(Rain = yes | Season = wet, Wind = low) = 0.6."""


def problog_text(spec):
    """The network as a ProbLog program: one annotated disjunction per table row, with the atoms name(state) in lower
    case. The harness writes it, so that the arm measures inference and not the copying of numbers."""
    def atom(name, state):
        return "%s(%s)" % (name.lower(), state.lower())
    lines = []
    for n in spec["nodes"]:
        for row in n["cpt"]:
            head = "; ".join("%r::%s" % (p, atom(n["name"], s)) for s, p in zip(n["states"], row["p"]))
            body = ", ".join(atom(p, row["given"][p]) for p in n["parents"])
            lines.append(head + (" :- " + body if body else "") + ".")
    return "\n".join(lines) + "\n"


@dataclass
class Item:
    """One question on one network.

    spec: the network ({name, nodes: [{name, states, parents, cpt}]}); net and bif: its files.
    query: {target, evidence}; states and truth: the answer UnBBayes computed (what scoring uses).
    gold: for T2, the gold mapping {target, evidence} that the engine arm is given instead of the question text.
    text: the question as asked (T1: the formal P(target | findings); T2: natural language).
    """
    id: str
    spec: dict
    net: str
    bif: str
    query: dict
    states: list
    truth: list
    gold: dict = None
    text: str = None
    facts: dict = field(default_factory=dict)       # T1 and T2: what every line says of the question (runner.query_facts)

    def question(self):
        if self.text:
            return self.text
        ev = ", ".join("%s = %s" % kv for kv in self.query["evidence"].items())
        return "P(%s | %s)" % (self.query["target"], ev)


def item_from_manifest(out, query):
    """The T1 item for a manifest query (t1_generate.py writes the files into `out`)."""
    name = query["network"]
    with open(os.path.join(out, name + ".spec.json")) as f:
        spec = json.load(f)
    return Item(id=query["id"], spec=spec, net=os.path.join(out, name + ".net"), bif=os.path.join(out, name + ".bif"),
                query={"target": query["target"], "evidence": query["evidence"]}, states=query["states"],
                truth=query["truth"])


def item_from_t2(out, question):
    """The T2 item for a question of t2-questions.json (t2_generate.py writes the files into `out`): the model
    is given the natural-language text; the engine arm is given the gold mapping."""
    name = question["network"]
    with open(os.path.join(out, name + ".spec.json")) as f:
        spec = json.load(f)
    return Item(id=question["id"], spec=spec, net=os.path.join(out, name + ".net"), bif=os.path.join(out, name + ".bif"),
                query=question["gold"], states=question["states"], truth=question["truth"], gold=question["gold"],
                text=question["text"])


@dataclass
class Reply:
    """What a ChatModel returns: text, tool calls [{id, name, arguments}], and the tokens it used.

    stop: why the reply ended ("stop"; "length", "context", "bad-tool-call" or "refusal" when it was cut short, see
    models.py). raw: the provider's own form of the reply, which the arms hand back unchanged on the next request.
    fits: the context has room for this prompt and a reply of the full length allowed.
    """
    text: str = ""
    tool_calls: list = field(default_factory=list)
    input_tokens: int = 0
    output_tokens: int = 0
    stop: str = "stop"
    thinking: str = ""
    raw: object = None
    served_model: str = None
    usage: dict = None
    fits: bool = True


class CutShort(Exception):
    """A reply that did not end by itself: it ran out of room, or was refused. It is the model's failure, scored as wrong
    whatever it holds: a first guess in unfinished work is not an answer (deviations log, 2026-12-24)."""

    def __init__(self, stop):
        super().__init__(stop)
        self.stop = stop


class ServerGone(Exception):
    """The UnBBayes server or EvalKit ended, hangs or does not start: a harness failure (section 7), never scored."""


class StubModel:
    """A scripted ChatModel for offline tests: returns its replies in order and keeps every request."""

    def __init__(self, replies):
        self.replies = list(replies)
        self.requests = []

    def chat(self, messages, tools=None):
        self.requests.append({"messages": json.loads(json.dumps(messages)), "tools": tools})
        if not self.replies:
            raise RuntimeError("the stub model has no more replies")
        r = self.replies.pop(0)
        return r if isinstance(r, Reply) else Reply(text=r, input_tokens=100, output_tokens=20)


@dataclass
class ArmResult:
    arm: str
    item: str
    answer: list = None         # probabilities in the order of the item's states, or None (unparsed)
    text: str = ""
    failure: str = None         # None, "parse" (no readable answer), "exec" (code failed), "tool" (tool error, unrecovered),
                                # or why the reply was cut short (CutShort): "length", "context", "bad-tool-call", "refusal"
    tool_calls: int = 0
    repairs: int = 0
    input_tokens: int = 0
    output_tokens: int = 0
    seconds: float = 0.0
    transcript: list = field(default_factory=list)
    sandbox: str = None         # code arms: "sandbox-exec" or "off" (results.py requires it on those arms' lines)


def score(result, item):
    """The preregistered measures of one answer (section 6): correct at 0.01 and at 0.001, and the maximum error
    (an unparsed answer counts as 1.0)."""
    if result.answer is None or len(result.answer) != len(item.truth):
        err = 1.0
    elif not all(map(math.isfinite, result.answer)):    # JSON accepts NaN and Infinity, and max() skips some NaNs
        err = 1.0
    else:
        err = max(abs(a - b) for a, b in zip(result.answer, item.truth))
    return {"max_abs_error": err, "correct": err <= TOLERANCE, "correct_0.001": err <= TIGHT_TOLERANCE}


# ---------------------------------------------------------------- arms

class Arm:
    name = None
    needs_model = True

    def run(self, item, model, workdir):
        os.makedirs(workdir, exist_ok=True)
        result = ArmResult(arm=self.name, item=item.id)
        start = time.time()
        try:
            self.execute(item, model, workdir, result)
        except CutShort as cut:
            result.answer, result.failure = None, cut.stop
        result.seconds = time.time() - start
        if result.answer is None and result.failure is None:
            result.failure = "parse"
        return result

    def execute(self, item, model, workdir, result):
        raise NotImplementedError

    @staticmethod
    def ask(model, messages, result, tools=None, one_prompt=False):
        """One request. Raises CutShort for a reply that did not end by itself. An arm with a single prompt (`one_prompt`) also needs
        room for a reply of the full length: an answer that happened to be short does not make a network fit."""
        reply = model.chat(messages, tools)
        result.input_tokens += reply.input_tokens
        result.output_tokens += reply.output_tokens
        result.transcript.append({"role": "assistant", "text": reply.text, "tool_calls": reply.tool_calls})
        if reply.stop != "stop":
            raise CutShort(reply.stop)
        if one_prompt and not reply.fits:
            raise CutShort("context")
        return reply

    @staticmethod
    def read_answer(text, item):
        return run_eval.answer_vector(run_eval.last_json(text, "p"), item.states)


class NoTools(Arm):
    """The network written out in the prompt; the model computes with no code (the pilot's `direct`)."""
    name = "no-tools"

    def prompt(self, item):
        return ("Here is a Bayesian network. %s\n\nThe network:\n\n%s\n\n"
                "Compute the exact posterior %s. Work it out yourself; do not write code. %s"
                % (TABLES, structure_text(item.spec, tables=True), item.question(), ANSWER_FORMAT))

    def execute(self, item, model, workdir, result):
        prompt = self.prompt(item)
        result.transcript.append({"role": "user", "text": prompt})
        reply = self.ask(model, [{"role": "user", "content": prompt}], result, one_prompt=True)
        result.text = reply.text
        result.answer = self.read_answer(reply.text, item)


class CodeArm(Arm):
    """The model writes a program, the harness runs it in a sandbox (sandbox.py: no network,
    writes only in the working folder, no reads of the user's files) with a time limit; after an execution error or an unreadable
    output the model gets `repair_rounds` more tries with the error (the preregistration: one)."""
    needs_files = ()
    libraries = ""

    def __init__(self, repair_rounds=1, python=None):
        self.repair_rounds = repair_rounds
        self.python = python

    def prompt(self, item):
        raise NotImplementedError

    def prepare(self, item, workdir):
        """Writes the files the program may read; returns the python to run it with."""
        return sys.executable

    def execute(self, item, model, workdir, result):
        python = self.prepare(item, workdir)
        result.sandbox = sandbox.state(python)
        prompt = self.prompt(item)
        messages = [{"role": "user", "content": prompt}]
        result.transcript.append({"role": "user", "text": prompt})
        for attempt in range(self.repair_rounds + 1):
            reply = self.ask(model, messages, result)
            messages.append({"role": "assistant", "content": reply.text, "raw": reply.raw})
            code = run_eval.extract_code(reply.text)
            if code is None:
                stdout, stderr, failure = "", "no code block in the reply", "exec"
            else:
                stdout, stderr, rc = run_code(code, python, workdir)
                failure = "exec" if rc != 0 else None
            result.answer = self.read_answer(stdout, item) if failure is None or stdout else None
            result.text = stdout or stderr
            result.failure = failure if result.answer is None else None
            if result.answer is not None:
                return
            if attempt < self.repair_rounds:
                result.repairs += 1
                messages.append({"role": "user", "content": "The program failed or printed no readable answer.\n"
                                 "Output:\n%s\nError:\n%s\nFix it and reply with the whole program in one ```python block."
                                 % (stdout[-500:], stderr[-1500:])})
                result.transcript.append({"role": "user", "text": messages[-1]["content"]})


def run_code(code, python, workdir, timeout=CODE_TIMEOUT):
    """Runs a program in workdir inside the sandbox (sandbox.py); returns (stdout, stderr, returncode)."""
    path = os.path.join(workdir, "answer.py")
    with open(path, "w", encoding="utf-8", errors="replace") as f:      # half of an emoji pair cannot be written
        f.write(code)
    return sandbox.run([python, "-I", path], workdir, python, timeout)


class PgmpyCode(CodeArm):
    """The network and a Python with pgmpy, run in the sandbox; pgmpy exact inference, driven by the model's code."""
    name = "pgmpy-code"

    def __init__(self, repair_rounds=1, python=None):
        super().__init__(repair_rounds, python or os.environ.get("R1_PGMPY_PYTHON") or sys.executable)

    def prepare(self, item, workdir):
        shutil.copy(item.bif, os.path.join(workdir, "network.bif"))
        return self.python

    def prompt(self, item):
        return ("Here are the variables of a Bayesian network, with their states and parents:\n\n%s\n\n"
                "The whole network, with every conditional probability table, is in the file network.bif in the "
                "working directory. Python 3 with pgmpy is installed. Write a complete Python program that computes the "
                "exact posterior %s and prints only the JSON object {\"p\": {\"<state>\": <probability>, ...}}. Reply with the program in one "
                "```python block." % (structure_text(item.spec), item.question()))


class PgmpyCodeNoRepair(PgmpyCode):
    name = "pgmpy-code-no-repair"

    def __init__(self, python=None):
        super().__init__(0, python)


class StdlibCode(CodeArm):
    """Python with the standard library only (the pilot's `code` arm), for continuity with the pilot."""
    name = "stdlib-code"

    def prepare(self, item, workdir):
        with open(os.path.join(workdir, "network.json"), "w") as f:
            json.dump({"nodes": [{k: n[k] for k in ("name", "states", "parents", "cpt")} for n in item.spec["nodes"]]}, f)
        return sys.executable

    def prompt(self, item):
        return ("Here are the variables of a Bayesian network, with their states and parents:\n\n%s\n\n"
                "The whole network, with every conditional probability table, is in the file network.json in the "
                "working directory: {\"nodes\": [{\"name\": \"<variable>\", \"states\": [\"<state>\", ...], "
                "\"parents\": [\"<variable>\", ...], \"cpt\": [{\"given\": {\"<parent>\": \"<state>\", ...}, "
                "\"p\": [<one probability per state, in the order of states>]}, ...]}, ...]}. \"cpt\" has one row for "
                "every combination of the parents' states. Write a complete Python 3 program, standard library only, "
                "that computes the exact posterior %s and prints only the JSON object {\"p\": {\"<state>\": <probability>, ...}}. "
                "Reply with the program in one ```python block." % (structure_text(item.spec), item.question()))


class ProbLog(Arm):
    """The harness writes the network as a ProbLog program, network.pl; the model writes the program that loads it, with
    the evidence and the queries. It runs in the same sandbox, with a time limit (one repair round after an error)."""
    name = "problog"

    def __init__(self, repair_rounds=1, python=None):
        self.repair_rounds = repair_rounds
        self.python = python or os.environ.get("R1_PGMPY_PYTHON") or sys.executable

    def prompt(self, item):
        names = ", ".join(item.states)
        return ("Here are the variables of a Bayesian network, with their states and parents:\n\n%s\n\n"
                "The whole network is a ProbLog program in the file network.pl in the working directory. An atom there "
                "is the lower-case name of the variable followed by the lower-case state in parentheses, e.g. "
                "alarm(yes). Write a ProbLog program that answers %s. Load the network with "
                ":- consult('network.pl'). Declare the evidence with evidence(<atom>, true) and ask for the target with "
                "one query(<atom>) for each of its states (%s). Reply with the program in one ```prolog block."
                % (structure_text(item.spec), item.question(), names))

    def execute(self, item, model, workdir, result):
        result.sandbox = sandbox.state(self.python, sandbox.problog_bin(self.python))
        with open(os.path.join(workdir, "network.pl"), "w") as f:
            f.write(problog_text(item.spec))
        prompt = self.prompt(item)
        messages = [{"role": "user", "content": prompt}]
        result.transcript.append({"role": "user", "text": prompt})
        for attempt in range(self.repair_rounds + 1):
            reply = self.ask(model, messages, result)
            messages.append({"role": "assistant", "content": reply.text, "raw": reply.raw})
            program = extract_problog(reply.text)
            if program is None:
                out, err = "", "no ```prolog block in the reply"
            else:
                out, err = run_problog(program, self.python, workdir)
            answer = parse_problog(out, item)
            result.text = out or err
            if answer is not None:
                result.answer = answer
                result.failure = None        # a repair that worked leaves no failure
                return
            result.failure = "exec"
            if attempt < self.repair_rounds:
                result.repairs += 1
                messages.append({"role": "user", "content": "ProbLog gave no answer for every state.\nOutput:\n%s\n"
                                 "Error:\n%s\nFix it and reply with the whole program in one ```prolog block."
                                 % (out[-500:], err[-1500:])})
                result.transcript.append({"role": "user", "text": messages[-1]["content"]})


def extract_problog(text):
    blocks = re.findall(r"```(?:prolog|problog|pl)?\s*\n(.*?)```", text, re.S)
    return max(blocks, key=len) if blocks else None


def run_problog(program, python, workdir, timeout=CODE_TIMEOUT, compiler=None):
    """Runs a program with a named compiler: ProbLog's own choice depends on what is installed (#2853)."""
    path = os.path.join(workdir, "model.pl")
    with open(path, "w", encoding="utf-8", errors="replace") as f:
        f.write(program)
    stdout, stderr, rc = sandbox.run([python, "-W", "ignore", "-m", "problog", "-k", compiler or PROBLOG_COMPILER, path], workdir, python, timeout,
                                    exec_subpaths=sandbox.problog_bin(python))
    return stdout, stderr if rc else ""


def parse_problog(output, item):
    """ProbLog prints `atom:<tab>probability` per query. The answer is the probability of target(state) for each
    state, as ProbLog printed it (not renormalised: a program whose numbers do not add up is scored as it is);
    None unless every state has a line."""
    target = item.query["target"].lower()
    found = {}
    for line in output.splitlines():
        m = re.match(r"\s*(\w+)\(\s*(\w+)\s*\)\s*:\s*([0-9.eE+-]+)\s*$", line)
        if m and m.group(1).lower() == target:
            try:
                found[m.group(2).lower()] = float(m.group(3))
            except ValueError:                      # a program can print a line of its own
                pass
    if not all(s.lower() in found for s in item.states):
        return None
    return [found[s.lower()] for s in item.states]


class McpClient:
    """A minimal MCP client for the UnBBayes server over stdio (the jar is UNBBAYES_MCP_JAR or mcp/target)."""

    def __init__(self, root, jar=None, timeout=SERVER_TIMEOUT):
        self.timeout = timeout
        jar = jar or os.environ.get("UNBBAYES_MCP_JAR") or run_eval.JAR
        env = dict(os.environ, JAVA_TOOL_OPTIONS="-Djava.awt.headless=true -Dapple.awt.UIElement=true")
        self.proc = subprocess.Popen(["java", "-jar", jar, "--root", root], stdin=subprocess.PIPE,
                                     stdout=subprocess.PIPE, stderr=subprocess.DEVNULL, text=True, env=env)
        self.next_id = 1
        hello = self.request("initialize", {"protocolVersion": "2025-11-25", "capabilities": {},
                                            "clientInfo": {"name": "unbbayes-r1-harness", "version": "1"}})
        self.server_info = hello["result"]["serverInfo"]         # {name, version}: the runner pins it on every line
        self.instructions = hello["result"].get("instructions") or ""       # a client puts them in the system prompt; only T5 uses them

    def request(self, method, params=None):
        msg = {"jsonrpc": "2.0", "id": self.next_id, "method": method}
        if params is not None:
            msg["params"] = params
        self.next_id += 1
        late = threading.Timer(self.timeout, self.proc.kill)    # ends the readline below, which has no time limit
        late.start()
        try:
            self.proc.stdin.write(json.dumps(msg) + "\n")
            self.proc.stdin.flush()
            line = self.proc.stdout.readline()
        except OSError:                                         # a broken pipe
            line = ""
        finally:
            late.cancel()
        if not line.endswith("\n"):
            raise ServerGone("the MCP server ended or did not answer %s within %g s" % (method, self.timeout))
        return json.loads(line)

    def tools(self):
        return self.request("tools/list")["result"]["tools"]

    def call(self, name, arguments):
        reply = self.request("tools/call", {"name": name, "arguments": arguments})
        if "error" in reply:
            return {"ok": False, "error": reply["error"]}
        return reply["result"].get("structuredContent") or {"ok": False, "error": {"message": "no structured result"}}

    def close(self):
        try:
            self.proc.stdin.close()
            self.proc.wait(timeout=10)
        except Exception:
            self.proc.kill()
            self.proc.wait()
        self.proc.stdout.close()


class Mcp(Arm):
    """The network file name and the UnBBayes MCP server, driven by the harness's own tool loop."""
    name = "mcp"
    excluded = ()
    only = None

    def __init__(self, client_factory=McpClient, rounds=MAX_ROUNDS):
        self.client_factory = client_factory
        self.rounds = rounds

    def tool_specs(self, client):
        specs = []
        for t in client.tools():
            if t["name"] in self.excluded or (self.only is not None and t["name"] not in self.only):
                continue
            specs.append({"type": "function", "function": {"name": t["name"], "description": t.get("description", ""),
                                                           "parameters": t["inputSchema"]}})
        return specs

    def converse(self, client, tools, model, messages, result):
        """The tool loop: until a reply without a call, or the last round. Returns the name of the last call if it failed. Also T5's loop."""
        allowed = {t["function"]["name"] for t in tools}
        unrecovered = None
        for _ in range(self.rounds):
            reply = self.ask(model, messages, result, tools)
            messages.append({"role": "assistant", "content": reply.text, "tool_calls": reply.tool_calls, "raw": reply.raw})
            result.text = reply.text
            if not reply.tool_calls:
                break
            for call in reply.tool_calls:
                result.tool_calls += 1
                if call["name"] not in allowed:
                    out = {"ok": False, "error": {"message": "no such tool: %s" % call["name"]}}
                else:
                    try:
                        out = client.call(call["name"], call.get("arguments") or {})
                    except ServerGone:
                        raise
                    except Exception as e:  # arguments the client cannot send
                        out = {"ok": False, "error": {"message": str(e)}}
                unrecovered = None if out.get("ok") else call["name"]
                result.transcript.append({"role": "tool", "name": call["name"], "result": out})
                messages.append({"role": "tool", "tool_call_id": call.get("id"), "name": call["name"],
                                 "content": json.dumps(out)})
        return unrecovered

    def execute(self, item, model, workdir, result):
        root = os.path.join(workdir, "root")
        os.makedirs(root, exist_ok=True)
        file_name = os.path.basename(item.net)
        shutil.copy(item.net, os.path.join(root, file_name))
        prompt = ("The Bayesian network file %s is available in UnBBayes. Use the UnBBayes tools to compute the "
                  "posterior %s. %s" % (file_name, item.question(), ANSWER_FORMAT))
        messages = [{"role": "user", "content": prompt}]
        result.transcript.append({"role": "user", "text": prompt})
        client = self.client_factory(root)
        try:
            unrecovered = self.converse(client, self.tool_specs(client), model, messages, result)
            result.answer = self.read_answer(result.text, item)
            if result.answer is None and unrecovered:
                result.failure = "tool"
        finally:
            client.close()


class McpMin(Mcp):
    """As mcp, with only 4 tools exposed: the cost of a large tool list (secondary)."""
    name = "mcp-min"
    only = MCP_MIN_TOOLS


class McpNoDescribe(Mcp):
    """As mcp, without describe_network (secondary)."""
    name = "mcp-no-describe"
    excluded = ("describe_network",)


class Engine(Arm):
    """No model: the harness sends the formal query to UnBBayes (EvalKit). The reference row: the floor for cost and
    time, and a check that the harness and the network files are right. For T2 it takes the gold mapping."""
    name = "engine"
    needs_model = False

    def execute(self, item, model, workdir, result):
        query = item.gold or item.query
        request = os.path.join(workdir, "engine-query.json")
        with open(request, "w") as f:
            json.dump([{"target": query["target"], "evidence": query["evidence"]}], f)
        answer = t1_generate.kit("query", item.net, request)[0]
        if answer is None:
            result.failure = "tool"
            return
        by_state = dict(zip([s.lower() for s in answer["states"]], answer["p"]))
        result.answer = [by_state[s.lower()] for s in item.states]
        result.text = json.dumps({"p": dict(zip(item.states, result.answer))})


ARMS = {cls.name: cls for cls in (NoTools, PgmpyCode, ProbLog, Mcp, Engine, StdlibCode, McpMin, McpNoDescribe,
                                  PgmpyCodeNoRepair)}
