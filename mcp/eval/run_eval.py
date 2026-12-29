#!/usr/bin/env python3
"""Evaluation of the UnBBayes MCP server (issue #730): when should an LLM call UnBBayes instead of
computing probabilities itself, and can it build the right Bayesian network on the fly?

Two experiments (see README.md in this folder and docs/design/mcp-server.md):

  compute  The network is given. Arms: the LLM answers directly from the network written out in
           the prompt; the LLM writes a Python program (standard library) that the harness runs;
           the LLM calls the UnBBayes MCP tools. Scored against UnBBayes's exact posteriors.
  build    Only variable names, states and descriptions are given. Arms: the LLM answers
           directly; the LLM writes a network spec that UnBBayes builds and queries (knowledge);
           UnBBayes learns from data sampled from the true network (data); the LLM's network is
           refitted to the data (hybrid). Scored on structure (SHD) and on posterior error.

Standard library only. Ground truth, sampling and scoring go through EvalKit.java (UnBBayes);
model networks are built through the real MCP server jar over stdio, and every network learned or
refitted from data goes through the server's learning tools, load_data, learn_network and fit_cpts
(#1092), with the Learning plug-in's jar on the server's class path.

  python3 mcp/eval/run_eval.py compute --models ollama:qwen3:8b,claude:sonnet
  python3 mcp/eval/run_eval.py build   --models ollama:gpt-oss:20b,claude:sonnet
  python3 mcp/eval/run_eval.py report

Results are appended to results/<experiment>.jsonl (one line per run, resumable: a run already
in the file is skipped).
"""

import argparse
import json
import math
import os
import random
import re
import shutil
import subprocess
import sys
import tempfile
import threading
import time
import urllib.request
from concurrent.futures import ThreadPoolExecutor

HERE = os.path.dirname(os.path.abspath(__file__))
REPO = os.path.dirname(os.path.dirname(HERE))
WORK = os.path.join(HERE, "work")          # generated networks, data, scratch (git-ignored)
NETS = os.path.join(WORK, "nets")          # the MCP server's --root
RESULTS = os.path.join(HERE, "results")
JAR = os.path.join(REPO, "mcp", "target", "unbbayes-mcp.jar")


def default_learning_jar():
    """The Learning plug-in's jar: the one built in this checkout, else the last one installed.

    The learning tools (load_data, learn_network, fit_cpts) need a Learning jar that provides
    unbbayes.actions.DataLearner (Learning 1.15.0 on), so a jar built from this checkout
    (mvn package in modules/unbbayes.learning) comes first; UNBBAYES_LEARNING_JAR overrides both.
    """
    import glob
    built = sorted(glob.glob(os.path.join(REPO, "modules", "unbbayes.learning", "target", "unbbayes.learning-*.jar")))
    built = [j for j in built if not j.endswith(("-sources.jar", "-javadoc.jar", "-tests.jar"))]
    if built:
        return built[-1]
    return os.path.expanduser("~/.m2/repository/br/unb/cic/unbbayes.learning/1.4.10/unbbayes.learning-1.4.10.jar")


LEARNING_JAR = os.environ.get("UNBBAYES_LEARNING_JAR") or default_learning_jar()
CLASSPATH = os.path.join(REPO, "mcp", "target", "lib", "*") + os.pathsep + LEARNING_JAR
OLLAMA = os.environ.get("OLLAMA_HOST", "http://localhost:11434")
HYBRID_PRIOR_WEIGHT = 10  # hybrid-fit: the model's tables count as this many cases per row (fit_cpts prior_weight)
# Every arm fitted with prior weight 0 (true-structure-fit, data-k2-random-order, data-hill-climbing-bic and
# hybrid-k2-order's refit) adds this many cases per cell (fit_cpts pseudocount), EvalKit's constant: a fit near
# maximum likelihood, as the arms were fitted before #1092. fit_cpts' own default, one case per cell, dominates
# large tables at 1,000 rows and made the true-structure ceiling worse than hybrid-fit on Insurance (#2451).
EVAL_PSEUDOCOUNT = 1e-6
TOLERANCE = 0.01  # an answer is "correct" when every state is within this of UnBBayes's value


def java_env():
    env = dict(os.environ)
    env["JAVA_TOOL_OPTIONS"] = "-Djava.awt.headless=true"
    return env


# ---------------------------------------------------------------- UnBBayes (EvalKit, MCP server)

def kit(*args):
    """Runs an EvalKit command and returns its JSON result."""
    out = subprocess.run(["java", "-cp", CLASSPATH, os.path.join(HERE, "EvalKit.java")] + [str(a) for a in args],
                         capture_output=True, text=True, env=java_env(), timeout=900)
    if out.returncode != 0:
        raise RuntimeError("EvalKit %s failed: %s" % (args[0], out.stderr[-2000:]))
    return json.loads(out.stdout.strip().splitlines()[-1])


def server_command(root, learning=False):
    """The command line that starts the MCP server over stdio with root as its allowed folder.

    With learning, the Learning plug-in's jar joins the class path, so the server finds its
    DataLearner and offers load_data, learn_network and fit_cpts (#1088, #1092); -jar would ignore
    any -cp, so the main class is named instead.
    """
    if learning:
        return ["java", "-Djava.awt.headless=true", "-cp", JAR + os.pathsep + LEARNING_JAR,
                "unbbayes.mcp.McpMain", "--root", root]
    return ["java", "-Djava.awt.headless=true", "-jar", JAR, "--root", root]


class Mcp:
    """A minimal MCP client for the UnBBayes server over stdio."""

    def __init__(self, root=NETS, learning=False):
        self.proc = subprocess.Popen(server_command(root, learning),
                                     stdin=subprocess.PIPE, stdout=subprocess.PIPE, stderr=subprocess.DEVNULL,
                                     text=True, env=java_env())
        self.next_id = 1
        self.request("initialize", {"protocolVersion": "2025-11-25", "capabilities": {},
                                    "clientInfo": {"name": "unbbayes-eval", "version": "1"}})

    def request(self, method, params=None):
        msg = {"jsonrpc": "2.0", "id": self.next_id, "method": method}
        if params is not None:
            msg["params"] = params
        self.next_id += 1
        self.proc.stdin.write(json.dumps(msg) + "\n")
        self.proc.stdin.flush()
        return json.loads(self.proc.stdout.readline())

    def tools(self):
        return self.request("tools/list")["result"]["tools"]

    def call(self, name, arguments):
        """Returns the tool's structured result ({"ok": ...})."""
        return self.request("tools/call", {"name": name, "arguments": arguments})["result"]["structuredContent"]

    def close(self):
        self.proc.stdin.close()
        self.proc.wait(timeout=10)


MAX_TABLE_ROWS = 100_000        # a model can name so many parents that listing the rows would use up the memory


def build_network(mcp, name, nodes, out_file):
    """Builds a network through the MCP tools from {name, states, parents, cpt:[{given, p}]} nodes.

    This is what a create_network_from_spec tool would do. Problems (cycles, missing rows, bad
    states) are repaired the way a careful client would and counted, never fatal: an arc that
    would make a cycle is dropped, a missing or malformed row becomes uniform.
    """
    issues = []
    r = mcp.call("new_network", {"name": re.sub(r"\W", "_", name)})  # letters, digits and _ only
    if not r["ok"]:
        raise RuntimeError("new_network %s: %s" % (name, r["error"]))
    by_name = {n["name"]: n for n in nodes}
    for n in nodes:
        r = mcp.call("add_node", {"name": n["name"], "states": n["states"]})
        if not r["ok"]:
            raise RuntimeError("add_node %s: %s" % (n["name"], r["error"]))
    parents = {}
    for n in nodes:
        parents[n["name"]] = []
        for p in n.get("parents", []):
            if p not in by_name or p == n["name"]:
                issues.append("unknown parent %s of %s" % (p, n["name"]))
                continue
            r = mcp.call("add_edge", {"from": p, "to": n["name"]})
            if r["ok"]:
                parents[n["name"]].append(p)
            else:
                issues.append("arc %s->%s: %s" % (p, n["name"], r["error"]["code"]))
    for n in nodes:
        states = n["states"]
        count = math.prod(len(by_name[p]["states"]) for p in parents[n["name"]])
        if count > MAX_TABLE_ROWS:
            raise RuntimeError("the table of %s would have %d rows" % (n["name"], count))
        given_rows = {}
        for row in n.get("cpt", []):
            key = tuple(str(row.get("given", {}).get(p, "")).lower() for p in parents[n["name"]])
            given_rows[key] = row.get("p")
        rows = []
        for config in configurations([by_name[p]["states"] for p in parents[n["name"]]]):
            key = tuple(s.lower() for s in config)
            p = given_rows.get(key)
            if not valid_row(p, len(states)):
                issues.append("row %s of %s missing or invalid" % (dict(zip(parents[n["name"]], config)), n["name"]))
                p = [1.0 / len(states)] * len(states)
            rows.append({"given": dict(zip(parents[n["name"]], config)), "probabilities": [max(float(x), 1e-6) for x in p]})
        r = mcp.call("set_cpt", {"node": n["name"], "rows": rows, "normalize": True})
        if not r["ok"]:
            raise RuntimeError("set_cpt %s: %s" % (n["name"], r["error"]))
    r = mcp.call("save_network", {"path": out_file})
    if not r["ok"]:
        raise RuntimeError("save %s: %s" % (out_file, r["error"]))
    return issues


def valid_row(p, size):
    try:
        return isinstance(p, list) and len(p) == size and all(0 <= float(x) < float("inf") for x in p) and sum(float(x) for x in p) > 0
    except (TypeError, ValueError, OverflowError):
        return False


def configurations(state_lists):
    ret = [()]
    for states in state_lists:
        ret = [c + (s,) for c in ret for s in states]
    return ret


class Learner:
    """Learns and refits networks through the MCP server's learning tools (#1092).

    One server process with the Learning plug-in on its class path and WORK as its allowed folder,
    so it reaches both the networks (WORK/nets) and the sampled data (WORK/*.tsv). Every arm that
    uses data goes through here, the true-structure ceiling included, so they share one parameter
    estimator: fit_cpts.

    - fit(): open a network, load the data, fit_cpts with the current tables as a prior worth
      prior_weight cases per row (0: the data alone, with EVAL_PSEUDOCOUNT cases per cell, #2451), save.
    - learn(): learn_network finds the arcs; the tables are then fitted with fit_cpts on a copy
      of those arcs that has the true network's states. learn_network's own network knows only the
      states that occur in the data, and a state that 100 rows never show would make every query
      about it unanswerable, which is a fault of the sample, not of the learner.
    """

    def __init__(self):
        self.mcp = Mcp(WORK, learning=True)

    def close(self):
        self.mcp.close()

    @staticmethod
    def rel(path):
        """A path as the server takes it: relative to its root, WORK."""
        return os.path.relpath(os.path.abspath(path), WORK)

    def _ok(self, tool, args):
        r = self.mcp.call(tool, args)
        if not r["ok"]:
            raise RuntimeError("%s %s: %s" % (tool, json.dumps(args)[:200], r["error"]))
        return r["data"]

    def load(self, data):
        """Loads a data file into the network open now (the server keeps data per network)."""
        return self._ok("load_data", {"path": self.rel(data)})

    @staticmethod
    def varied_columns(data):
        """Returns (a data file without the columns that hold one value, those columns' names).

        The data file itself when every column varies; else a copy next to it, "-varied" added to
        its name. Files are tab-separated with a header row, as EvalKit's sample writes them.
        """
        with open(data) as f:
            rows = [line.rstrip("\n").split("\t") for line in f if line.strip()]
        header, body = rows[0], rows[1:]
        keep = [i for i in range(len(header)) if len({r[i] for r in body}) > 1]
        constant = [header[i] for i in range(len(header)) if i not in keep]
        if not constant:
            return data, []
        out = os.path.splitext(data)[0] + "-varied.tsv"
        with open(out, "w") as f:
            for r in rows:
                f.write("\t".join(r[i] for i in keep) + "\n")
        return out, constant

    def fit(self, net_path, data, out, prior_weight, pseudocount=EVAL_PSEUDOCOUNT):
        """Refits every table of net_path to data and saves the result to out.

        With prior_weight 0 the tables get pseudocount cases per cell (EvalKit's 1e-6 by default,
        #2451); with a prior, fit_cpts takes no pseudocount.
        """
        self._ok("open_network", {"path": self.rel(net_path)})
        self.load(data)
        args = {"prior_weight": prior_weight}
        if prior_weight == 0:
            args["pseudocount"] = pseudocount
        self._ok("fit_cpts", args)
        self._ok("save_network", {"path": self.rel(out)})
        return out

    def learn(self, data, states_net, out, algorithm="K2", order=None):
        """Learns a structure from data with learn_network, then its tables with fit_cpts.

        states_net gives each variable's full list of states (the true network's). Returns the
        learned arcs as [from, to] pairs.

        A column with one value in the sample (Alarm's Anaphylaxis in 100 rows) is left out of the
        search, which learn_network refuses ("a variable needs at least two" states): a constant
        column shows no dependency, so any search would leave it without arcs. It stays in the
        network as an unconnected node, and fit_cpts fits its table from the full data.
        """
        searched, constant = self.varied_columns(data)
        self._ok("new_network", {"name": "learning"})
        self.load(searched)
        args = {"algorithm": algorithm}
        if order:
            args["order"] = [v for v in order if v not in constant]
        arcs = self._ok("learn_network", args)["arcs"]
        parents = {}
        for frm, to in arcs:
            parents.setdefault(to, []).append(frm)
        nodes = [{"name": n["name"], "states": n["states"], "parents": parents.get(n["name"], []), "cpt": []}
                 for n in kit("describe", states_net)["nodes"]]
        build_network(self.mcp, "learned", nodes, self.rel(out))  # uniform tables: "issues" expected
        self.fit(out, data, out, 0)
        return arcs


# ---------------------------------------------------------------- LLM back ends

def ollama_chat(model, messages, tools=None):
    body = {"model": model, "messages": messages, "stream": False,
            "options": {"temperature": 0, "num_ctx": 32768, "seed": 1, "num_predict": 12000}}
    if tools:
        body["tools"] = tools
    req = urllib.request.Request(OLLAMA + "/api/chat", data=json.dumps(body).encode(),
                                 headers={"Content-Type": "application/json"})
    with urllib.request.urlopen(req, timeout=1800) as resp:
        return json.loads(resp.read())


def run_ollama(model, prompt, mcp=None, messages=None, rounds=12):
    """One task with an Ollama model; with mcp, a tool loop over the UnBBayes tools.

    With messages (a list), the prompt is appended to that conversation, which is kept for the next
    turn (the long-conversation experiment)."""
    start = time.time()
    if messages is None:
        messages = []
    messages.append({"role": "user", "content": prompt})
    tools = None
    if mcp is not None:
        tools = [{"type": "function", "function": {"name": t["name"], "description": t["description"],
                                                   "parameters": t["inputSchema"]}} for t in mcp.tools()]
    usage = {"input_tokens": 0, "output_tokens": 0}
    calls = 0
    text = ""
    trace = []
    for _ in range(rounds):
        resp = ollama_chat(model, messages, tools)
        usage["input_tokens"] += resp.get("prompt_eval_count", 0)
        usage["output_tokens"] += resp.get("eval_count", 0)
        msg = resp["message"]
        messages.append(msg)
        text = msg.get("content", "")
        if not msg.get("tool_calls"):
            break
        for tc in msg["tool_calls"]:
            fn = tc["function"]
            args = fn.get("arguments") or {}
            if isinstance(args, str):
                try:
                    args = json.loads(args)
                except ValueError:
                    args = {}
            calls += 1
            trace.append({"tool": fn["name"], "input": args})
            try:
                result = mcp.call(fn["name"], args)
            except Exception as e:  # a tool the model invented, or a server error
                result = {"ok": False, "error": {"message": str(e)}}
            messages.append({"role": "tool", "tool_name": fn["name"], "content": json.dumps(result)})
    return {"text": text, "seconds": time.time() - start, "tool_calls": calls, "trace": trace, **usage}


def claude_command(model, mcp_root=None, sql_db=None):
    """The headless Claude Code command line, and the temporary MCP config file to delete after."""
    cmd = ["claude", "-p", "--model", model, "--tools", "", "--strict-mcp-config", "--setting-sources", "",
           "--no-session-persistence", "--output-format", "stream-json", "--verbose"]
    servers = {}
    if mcp_root is not None:
        servers["unbbayes"] = {"command": "java", "args": ["-Djava.awt.headless=true", "-jar", JAR, "--root", mcp_root]}
    if sql_db is not None:
        servers["company"] = {"command": sys.executable, "args": [os.path.join(HERE, "sqlmcp.py"), sql_db]}
    tmp = None
    if servers:
        tmp = tempfile.NamedTemporaryFile("w", suffix=".json", delete=False)
        json.dump({"mcpServers": servers}, tmp)
        tmp.close()
        cmd += ["--mcp-config", tmp.name, "--allowedTools"] + ["mcp__" + name for name in servers]
    return cmd, tmp


def tool_uses(event, trace):
    if event.get("type") == "assistant":
        for block in (event.get("message") or {}).get("content") or []:
            if isinstance(block, dict) and block.get("type") == "tool_use":
                trace.append({"tool": block.get("name"), "input": block.get("input")})


class ClaudeConversation:
    """One Claude Code process for a whole conversation (stream-json in and out), so the MCP server
    and the network it holds live across turns, as in a chat app."""

    def __init__(self, model, mcp_root=None):
        cmd, self.tmp = claude_command(model, mcp_root)
        cmd += ["--input-format", "stream-json"]
        self.proc = subprocess.Popen(cmd, stdin=subprocess.PIPE, stdout=subprocess.PIPE,
                                     stderr=subprocess.DEVNULL, text=True, cwd=WORK)
        self.cost = 0.0

    def send(self, prompt):
        start = time.time()
        self.proc.stdin.write(json.dumps({"type": "user", "message": {"role": "user", "content": prompt}}) + "\n")
        self.proc.stdin.flush()
        trace = []
        while True:
            line = self.proc.stdout.readline()
            if not line:
                return {"text": "", "error": "claude exited", "seconds": time.time() - start, "trace": trace}
            try:
                event = json.loads(line)
            except ValueError:
                continue
            tool_uses(event, trace)
            if event.get("type") == "result":
                break
        u = event.get("usage", {})
        total = event.get("total_cost_usd") or 0.0  # cumulative over the conversation
        cost, self.cost = total - self.cost, total
        return {"text": event.get("result", ""), "seconds": time.time() - start, "trace": trace,
                "input_tokens": u.get("input_tokens", 0) + u.get("cache_creation_input_tokens", 0)
                + u.get("cache_read_input_tokens", 0), "output_tokens": u.get("output_tokens", 0),
                "cost_usd": cost, "tool_calls": len(trace)}

    def close(self):
        try:
            self.proc.stdin.close()
            self.proc.wait(timeout=60)
        except Exception:
            self.proc.kill()
        if self.tmp:
            os.unlink(self.tmp.name)


class Stop(RuntimeError):
    """No further model call: the money limit, a refused login, or a reply that isn't one. Nothing is recorded for the run."""


class PlanOnly:
    """Claude runs on the login of the user's Claude plan alone, up to an amount in Claude Code's own count (#1009). An API key
    in the environment would be charged per token, so Claude starts without any setting of this kind, and only after
    `claude auth status` names the plan's login. A run that the plan bills as extra usage stops everything."""

    def __init__(self, max_dollars, spent=0.0):
        self.max_dollars, self.spent, self.reason, self.lock = max_dollars, spent, None, threading.Lock()
        self.env = {k: v for k, v in os.environ.items() if not re.match(r"ANTHROPIC|CLAUDE|AWS_|GOOGLE_|AZURE", k)}

    def check_login(self):
        out = subprocess.run(["claude", "auth", "status"], capture_output=True, text=True, env=self.env)
        try:
            status = json.loads(out.stdout)
        except ValueError:
            status = {}
        if not status.get("loggedIn") or status.get("authMethod") != "claude.ai" or status.get("apiKeySource"):
            raise Stop("Claude Code isn't signed in with a Claude plan, or it would use an API key")

    def stop(self, reason):
        with self.lock:
            self.reason = self.reason or reason
        raise Stop(self.reason)

    def left(self):
        """The dollars left for the next reply; raises when there are none, or after a stop."""
        if self.reason:
            raise Stop(self.reason)
        if self.spent >= self.max_dollars:
            self.stop("the limit of $%.2f is reached: $%.2f" % (self.max_dollars, self.spent))
        return self.max_dollars - self.spent

    def count(self, events):
        """Adds one reply's cost, and stops on extra usage or on a reply that is an error."""
        result = next((e for e in reversed(events) if e.get("type") == "result"), {})
        with self.lock:
            self.spent += result.get("total_cost_usd") or 0
        for e in events:
            limits = e.get("rate_limit_info") or {}
            if limits.get("isUsingOverage") or limits.get("overageInUse"):
                self.stop("the plan's limit is used up, and this reply was billed as extra usage")
        if not result or result.get("is_error") or not result.get("result"):
            self.stop("Claude Code gave no reply: %s" % str(result.get("result") or result.get("subtype") or "no result")[:300])


PLAN = None             # a PlanOnly for `--plan-only`; None starts Claude with this process's own settings


def run_claude(model, prompt, mcp_root=None, sql_db=None):
    """One task with Claude through headless Claude Code; with mcp_root, the UnBBayes MCP server;
    with sql_db, the read-only SQL server over that SQLite file (sqlmcp.py)."""
    start = time.time()
    cmd, tmp = claude_command(model, mcp_root, sql_db)
    cmd.insert(2, prompt)
    if PLAN:
        cmd += ["--max-budget-usd", "%.4f" % PLAN.left()]
    try:
        out = subprocess.run(cmd, capture_output=True, text=True, timeout=1800, cwd=WORK, env=PLAN.env if PLAN else None)
    finally:
        if tmp:
            os.unlink(tmp.name)
    data, trace, events = None, [], []
    for line in out.stdout.splitlines():
        try:
            event = json.loads(line)
        except ValueError:
            continue
        events.append(event)
        tool_uses(event, trace)
        if event.get("type") == "result":
            data = event
    if PLAN:
        PLAN.count(events)
    if data is None:
        return {"text": "", "error": (out.stdout + out.stderr)[-1000:], "seconds": time.time() - start,
                "trace": trace}
    u = data.get("usage", {})
    return {"text": data.get("result", ""), "seconds": time.time() - start, "trace": trace,
            "input_tokens": u.get("input_tokens", 0) + u.get("cache_creation_input_tokens", 0)
            + u.get("cache_read_input_tokens", 0),
            "output_tokens": u.get("output_tokens", 0), "cost_usd": data.get("total_cost_usd"),
            "models": sorted({m for m in ((e.get("message") or {}).get("model") for e in events if e.get("type") == "assistant") if m}),
            "turns": data.get("num_turns"), "tool_calls": max(0, (data.get("num_turns") or 1) - 1)}


class SqlTools:
    """The read-only SQL tool for Ollama's tool loop (the same tool sqlmcp.py serves to Claude)."""

    def __init__(self, db_path):
        import sqlmcp
        self.module = sqlmcp
        self.db = sqlmcp.open_db(db_path)

    def tools(self):
        return [self.module.TOOL]

    def call(self, name, arguments):
        if name != "sql":
            return {"ok": False, "error": "unknown tool " + name}
        return self.module.run_query(self.db, arguments.get("query", ""))

    def close(self):
        self.db.close()


def run_model(spec, prompt, use_tools=False, sql_db=None):
    kind, model = spec.split(":", 1)
    if kind == "ollama":
        OLLAMA_LOCK.acquire()  # one local model at a time (the Mac's memory; other sessions use Ollama too)
        try:
            return _run_model(kind, model, prompt, use_tools, sql_db)
        finally:
            OLLAMA_LOCK.release()
    return _run_model(kind, model, prompt, use_tools, sql_db)


OLLAMA_LOCK = threading.Lock()
APPEND_LOCK = threading.Lock()


def _run_model(kind, model, prompt, use_tools, sql_db):
    spec = kind + ":" + model
    if kind == "ollama" and sql_db is not None:
        tools = SqlTools(sql_db)
        try:
            return run_ollama(model, prompt, tools)
        finally:
            tools.close()
    if kind == "claude" and sql_db is not None:
        return run_claude(model, prompt, None, sql_db)
    if kind == "ollama":
        if use_tools:
            mcp = Mcp()
            try:
                return run_ollama(model, prompt, mcp)
            finally:
                mcp.close()
        return run_ollama(model, prompt)
    if kind == "claude":
        return run_claude(model, prompt, NETS if use_tools else None)
    raise ValueError(spec)


# ---------------------------------------------------------------- parsing and code execution

def last_json(text, key=None, want_list=False):
    """The last JSON object (or list) in the text that parses (and has key, if given).

    With want_list, the last top-level list: inner objects of a list are skipped (a bug in the first
    run picked the last inner object, so every direct build answer scored as unparsed)."""
    candidates = re.findall(r"```(?:json)?\s*(.*?)```", text, re.S)
    starts = [m.start() for m in re.finditer(r"[\[{]", text)]
    decoder = json.JSONDecoder()
    found = []
    for c in candidates:
        try:
            found.append(json.loads(c))
        except (ValueError, RecursionError):
            pass
    for s in starts:
        try:
            obj, _ = decoder.raw_decode(text[s:])
            found.append(obj)
        except (ValueError, RecursionError):
            pass
    for obj in reversed(found):
        if want_list:
            if isinstance(obj, list):
                return obj
            continue
        if key is None or (isinstance(obj, dict) and key in obj):
            return obj
    return None


def answer_vector(obj, states):
    """Turns {"p": {state: x}} or {"p": [x, ...]} into a list in the order of states."""
    if not isinstance(obj, dict) or "p" not in obj:
        return None
    p = obj["p"]
    try:
        if isinstance(p, dict):
            low = {str(k).lower(): float(v) for k, v in p.items()}
            return [low.get(s.lower()) for s in states] if all(s.lower() in low for s in states) else None
        if isinstance(p, list) and len(p) == len(states):
            return [float(x) for x in p]
    except (TypeError, ValueError, OverflowError):      # OverflowError: a whole number of 400 digits
        return None
    return None


def run_python(code, timeout=120):
    with tempfile.TemporaryDirectory() as d:
        path = os.path.join(d, "answer.py")
        with open(path, "w") as f:
            f.write(code)
        try:
            out = subprocess.run([sys.executable, "-I", path], capture_output=True, text=True, timeout=timeout, cwd=d)
            return out.stdout, out.stderr[-1500:], out.returncode
        except subprocess.TimeoutExpired:
            return "", "timed out after %d s" % timeout, -1


def extract_code(text):
    blocks = re.findall(r"```(?:python|py)?\s*\n(.*?)```", text, re.S)
    return max(blocks, key=len) if blocks else None


def add_usage(total, part):
    for k in ("input_tokens", "output_tokens", "seconds", "tool_calls"):
        total[k] = total.get(k, 0) + (part.get(k) or 0)
    if part.get("cost_usd") is not None:
        total["cost_usd"] = total.get("cost_usd", 0) + part["cost_usd"]
    return total


# ---------------------------------------------------------------- networks for the experiments

def net_text(desc, with_numbers=True):
    """A network written out for a prompt: states, parents and (optionally) every CPT row."""
    lines = []
    for n in desc["nodes"]:
        head = "- %s (%s): states %s" % (n["name"], n.get("description") or n["name"], ", ".join(n["states"]))
        if n["parents"] and with_numbers:
            head += "; parents %s" % ", ".join(n["parents"])
        lines.append(head)
        if with_numbers:
            for row in n["cpt"]:
                given = ", ".join("%s=%s" % kv for kv in row["given"].items())
                lines.append("    P(%s%s) = [%s]" % (n["name"], " | " + given if given else "",
                                                  ", ".join("%g" % x for x in row["p"])))
    return "\n".join(lines)


def random_network(mcp, name, size, seed, max_parents=3):
    """A random network built through the MCP tools: binary or ternary nodes, random CPTs."""
    rng = random.Random(seed)
    nodes = []
    for i in range(size):
        k = rng.choice([2, 2, 3])
        states = ["s%d" % j for j in range(k)]
        parents = rng.sample(["V%d" % j for j in range(1, i + 1)], min(i, rng.randint(0, max_parents)))
        nodes.append({"name": "V%d" % (i + 1), "states": states, "parents": parents})
    by = {n["name"]: n for n in nodes}
    for n in nodes:
        n["cpt"] = []
        for config in configurations([by[p]["states"] for p in n["parents"]]):
            weights = [rng.random() ** 2 + 0.02 for _ in n["states"]]
            total = sum(weights)
            n["cpt"].append({"given": dict(zip(n["parents"], config)), "p": [round(w / total, 3) for w in weights]})
    build_network(mcp, name, nodes, name + ".net")
    return os.path.join(NETS, name + ".net")


def perturbed_copy(mcp, desc, name, seed):
    """Same structure, states and descriptions; every CPT row redrawn (numbers no model can recall)."""
    rng = random.Random(seed)
    nodes = []
    for n in desc["nodes"]:
        cpt = []
        for row in n["cpt"]:
            weights = [rng.random() ** 2 + 0.02 for _ in n["states"]]
            total = sum(weights)
            cpt.append({"given": row["given"], "p": [round(w / total, 3) for w in weights]})
        nodes.append({"name": n["name"], "states": n["states"], "parents": n["parents"], "cpt": cpt,
                      "description": n.get("description")})
    build_network(mcp, name, nodes, name + ".net")
    return os.path.join(NETS, name + ".net")


def make_queries(net_path, desc, count, seed):
    """Random queries P(target | 1-3 findings) whose evidence is possible, with exact answers."""
    rng = random.Random(seed)
    names = [n["name"] for n in desc["nodes"]]
    states = {n["name"]: n["states"] for n in desc["nodes"]}
    queries = []
    tries = 0
    while len(queries) < count and tries < 200:
        tries += 1
        target = rng.choice(names)
        ev_nodes = rng.sample([x for x in names if x != target], min(len(names) - 1, rng.randint(1, 3)))
        q = {"target": target, "evidence": {e: rng.choice(states[e]) for e in ev_nodes}}
        ans = kit_query(net_path, [q])[0]
        if ans is None or max(ans["p"]) > 0.995:
            continue  # impossible evidence, or a trivially certain answer
        q["truth"] = ans["p"]
        q["states"] = ans["states"]
        queries.append(q)
    return queries


def question(q):
    ev = ", ".join("%s = %s" % kv for kv in q["evidence"].items())
    return "P(%s | %s)" % (q["target"], ev)


# ---------------------------------------------------------------- experiment 1: compute

def setup_compute():
    os.makedirs(NETS, exist_ok=True)
    mcp = Mcp()
    nets = {}
    nets["disease"] = os.path.join(NETS, "disease.net")
    build_network(mcp, "disease", [
        {"name": "Disease", "states": ["yes", "no"], "parents": [], "cpt": [{"given": {}, "p": [0.01, 0.99]}]},
        {"name": "Test", "states": ["positive", "negative"], "parents": ["Disease"],
         "cpt": [{"given": {"Disease": "yes"}, "p": [0.9, 0.1]}, {"given": {"Disease": "no"}, "p": [0.05, 0.95]}]}],
        "disease.net")
    for n in ("asia", "alarm"):
        shutil.copy(os.path.join(REPO, "examples", "bn", "net", n + ".net"), os.path.join(NETS, n + ".net"))
        nets[n] = os.path.join(NETS, n + ".net")
    nets["random10"] = random_network(mcp, "random10", 10, 10)
    nets["random20"] = random_network(mcp, "random20", 20, 20)
    mcp.close()
    tasks = []
    for name, path in nets.items():
        desc = kit("describe", path)
        queries = [] if name == "disease" else make_queries(path, desc, 3, sum(map(ord, name)))
        # fixed classics: base-rate neglect, and explaining away (lung cancer explains the X-ray)
        fixed = {"disease": [{"target": "Disease", "evidence": {"Test": "positive"}}],
                 "asia": [{"target": "T", "evidence": {"X": "yes", "L": "yes"}}]}.get(name, [])
        for q in fixed:
            with open(os.path.join(WORK, "q.json"), "w") as f:
                json.dump([q], f)
            ans = kit("query", path, os.path.join(WORK, "q.json"))[0]
            queries.append(dict(q, truth=ans["p"], states=ans["states"]))
        for i, q in enumerate(queries):
            tasks.append({"net": name, "file": name + ".net", "size": len(desc["nodes"]), "qid": i, **q})
    with open(os.path.join(WORK, "compute-tasks.json"), "w") as f:
        json.dump(tasks, f, indent=1)
    return tasks


ANSWER_FORMAT = ('Answer with a JSON object {"p": {"<state>": <probability>, ...}} giving the probability of every '
                 'state of the target, as the last thing in your reply.')


def compute_prompt(task, desc, arm):
    q = question(task)
    if arm == "direct":
        return ("Here is a Bayesian network (every conditional probability table is given):\n\n%s\n\n"
                "Compute the exact posterior %s. Work it out yourself; do not write code. %s"
                % (net_text(desc), q, ANSWER_FORMAT))
    if arm == "code":
        return ("Here is a Bayesian network (every conditional probability table is given):\n\n%s\n\n"
                "Write a complete Python 3 program, standard library only, that computes the exact posterior %s "
                "and prints only the JSON object {\"p\": {\"<state>\": <probability>, ...}}. "
                "Reply with the program in one ```python block." % (net_text(desc), q))
    if arm == "tool":
        return ("The Bayesian network file %s is available in UnBBayes. Use the UnBBayes tools to compute the "
                "posterior %s. %s" % (task["file"], q, ANSWER_FORMAT))
    raise ValueError(arm)


def run_compute_task(model, task, arm, desc):
    prompt = compute_prompt(task, desc, arm)
    usage = {}
    if arm == "code":
        r = run_model(model, prompt)
        add_usage(usage, r)
        code = extract_code(r.get("text", ""))
        stdout, stderr, rc = run_python(code) if code else ("", "no code block", 1)
        answer = last_json(stdout, "p")
        repaired = False
        if answer_vector(answer, task["states"]) is None:
            # one repair round with the error, as a code-running chat app would allow
            repaired = True
            r2 = run_model(model, prompt + "\n\nYour previous program:\n```python\n%s\n```\nfailed with:\n%s\n%s\n"
                           "Fix it and reply with the whole program." % (code or "", stdout[-500:], stderr))
            add_usage(usage, r2)
            code = extract_code(r2.get("text", ""))
            stdout, stderr, rc = run_python(code) if code else ("", "no code block", 1)
            answer = last_json(stdout, "p")
        text = stdout
        usage["repaired"] = repaired
    else:
        r = run_model(model, prompt, use_tools=(arm == "tool"))
        add_usage(usage, r)
        text = r.get("text", "")
        answer = last_json(text, "p")
        if r.get("error"):
            usage["error"] = r["error"]
    vec = answer_vector(answer, task["states"])
    err = None if vec is None else max(abs(a - b) for a, b in zip(vec, task["truth"]))
    return {"answer": vec, "error": err, "correct": err is not None and err <= TOLERANCE,
            "reply_tail": text[-300:], **usage}


# ---------------------------------------------------------------- experiment 2: build on the fly

ALARM_DESCRIPTIONS = {
    "MinVol": "minute ventilation measured", "Press": "breathing pressure measured", "PAP": "pulmonary artery pressure",
    "ExpCO2": "expired CO2 measured", "HRBP": "heart rate from the blood pressure monitor",
    "ErrLowOutput": "error: low cardiac output distorts the blood-pressure heart rate",
    "HRSat": "heart rate from the oximeter", "HREKG": "heart rate from the EKG",
    "ErrCauter": "error: electrocautery interferes with the monitors", "BP": "arterial blood pressure",
    "History": "history of left ventricular failure", "CO": "cardiac output", "HR": "heart rate",
    "Catechol": "catecholamine level", "ArtCO2": "arterial CO2", "TPR": "total peripheral resistance",
    "Anaphylaxis": "anaphylaxis", "SaO2": "arterial oxygen saturation", "PVSat": "pulmonary venous oxygen saturation",
    "FiO2": "fraction of inspired oxygen", "VentAlv": "alveolar ventilation", "VentLung": "lung ventilation",
    "VentTube": "ventilation in the breathing tube", "Disconnect": "breathing tube disconnected",
    "VentMach": "ventilator machine output", "MinVolSet": "minute volume set on the ventilator",
    "KinkedTube": "kinked breathing tube", "Shunt": "pulmonary shunt", "Intubation": "intubation status",
    "PulmEmbolus": "pulmonary embolus", "InsuffAnesth": "insufficient anesthesia", "PCWP": "pulmonary capillary wedge pressure",
    "CVP": "central venous pressure", "StrokeVolume": "stroke volume", "LVEDVolume": "left ventricular end-diastolic volume",
    "LVFailure": "left ventricular failure", "Hypovolemia": "hypovolemia (low blood volume)",
}


ADS_NETWORK = [
    # A campaign's reported numbers dropped: which cause? Ground truth defined here (synthetic, so no
    # model can have memorized it); the structure follows how ad delivery and measurement work.
    ("AuctionChange", "the ad platform changed its auction rules this week", ["yes", "no"], [], [[0.2, 0.8]]),
    ("DemandDrop", "seasonal drop in consumer demand for the product", ["yes", "no"], [], [[0.25, 0.75]]),
    ("TrackingBug", "a bug in the site's tracking tag", ["yes", "no"], [], [[0.1, 0.9]]),
    ("CreativeFatigue", "users are tired of the ad's creative", ["yes", "no"], [], [[0.3, 0.7]]),
    ("CompetitorBids", "competitors' bids in the auction", ["higher", "same"], ["AuctionChange"],
     [[0.75, 0.25], [0.2, 0.8]]),
    ("CPC", "cost per click", ["up", "same"], ["CompetitorBids"], [[0.85, 0.15], [0.1, 0.9]]),
    ("Impressions", "number of times the ad was shown", ["down", "stable"], ["CompetitorBids", "DemandDrop"],
     [[0.9, 0.1], [0.6, 0.4], [0.5, 0.5], [0.08, 0.92]]),
    ("TrueCTR", "the real click-through rate", ["down", "stable"], ["CreativeFatigue", "DemandDrop"],
     [[0.8, 0.2], [0.55, 0.45], [0.45, 0.55], [0.05, 0.95]]),
    ("ReportedCTR", "click-through rate in the dashboard", ["down", "stable"], ["TrueCTR", "TrackingBug"],
     [[0.97, 0.03], [0.9, 0.1], [0.7, 0.3], [0.04, 0.96]]),
    ("ReportedConversions", "conversions in the dashboard", ["down", "stable"], ["TrackingBug", "TrueCTR",
     "Impressions"], [[0.98, 0.02], [0.95, 0.05], [0.93, 0.07], [0.9, 0.1],
                      [0.85, 0.15], [0.6, 0.4], [0.55, 0.45], [0.05, 0.95]]),
    ("Revenue", "revenue from the campaign", ["down", "stable"], ["TrueCTR", "Impressions"],
     [[0.92, 0.08], [0.7, 0.3], [0.65, 0.35], [0.06, 0.94]]),
]


def ads_network(mcp):
    """Builds the synthetic ads network (ADS_NETWORK) through the MCP tools; returns its path."""
    nodes = []
    by = {}
    for name, description, states, parents, rows in ADS_NETWORK:
        by[name] = states
        configs = configurations([by[p] for p in parents])
        nodes.append({"name": name, "description": description, "states": states, "parents": parents,
                      "cpt": [{"given": dict(zip(parents, c)), "p": row} for c, row in zip(configs, rows)]})
    build_network(mcp, "true-ads", nodes, "true-ads.net")
    return os.path.join(NETS, "true-ads.net"), {n["name"]: n["description"] for n in nodes}


def setup_build_ads(tasks_path):
    """Adds the synthetic ads network to an existing build task list."""
    tasks = json.load(open(tasks_path))
    if "ads" in tasks:
        return tasks
    mcp = Mcp()
    path, descriptions = ads_network(mcp)
    mcp.close()
    desc = kit("describe", path)
    for n in desc["nodes"]:
        n["description"] = descriptions[n["name"]]
    queries = make_queries(path, desc, 8, 103)
    data = {}
    for size in (100, 1000, 10000):
        out = os.path.join(WORK, "ads-%d.tsv" % size)
        kit("sample", path, size, 42, out)
        data[size] = out
    tasks["ads"] = {"file": path, "desc": desc, "queries": queries, "data": data}
    with open(tasks_path, "w") as f:
        json.dump(tasks, f, indent=1)
    return json.load(open(tasks_path))


# Less famous networks (#742): Child and Insurance from the bnlearn repository, downloaded on first
# use (they are not in the repository), and a second synthetic network. Each has a perturbed twin
# with every table redrawn, the control for memorized numbers.

BNLEARN_URL = "https://www.bnlearn.com/bnrepository/%s/%s.net.gz"
# SHA-256 of the decompressed files as downloaded for #742; a changed file fails instead of
# silently changing the experiment
BNLEARN_SHA256 = {"child": "7baa8ffe6a52154ce4a3e5dbdbdc1202daba1079f2117d2fb536381d3c5e8fa3",
                  "insurance": "c9e3bb9b0a144e784cf6f35b56e2703361b2beedac2b260ec86840c8ded0e651"}

CHILD_DESCRIPTIONS = {
    "BirthAsphyxia": "lack of oxygen to the baby during birth",
    "HypDistrib": "whether low blood oxygen is equal or unequal between the upper and lower body",
    "HypoxiaInO2": "low blood oxygen while the baby breathes added oxygen",
    "CO2": "carbon dioxide level in the blood",
    "ChestXray": "what the chest X-ray shows (Grd_Glass = ground glass, Asy/Patch = asymmetric or patchy)",
    "Grunting": "the baby grunts while breathing",
    "LVHreport": "the echocardiogram report says left ventricular hypertrophy",
    "LowerBodyO2": "oxygen saturation measured in the lower body (kPa)",
    "RUQO2": "oxygen saturation measured in the right upper quadrant (kPa)",
    "CO2Report": "reported blood carbon dioxide (kPa)",
    "XrayReport": "the radiologist's reading of the chest X-ray",
    "Disease": ("the newborn's underlying disease: PFC persistent fetal circulation, TGA transposition of the "
                "great arteries, Fallot tetralogy of Fallot, PAIVS pulmonary atresia with intact ventricular "
                "septum, TAPVD total anomalous pulmonary venous drainage, Lung lung disease"),
    "GruntingReport": "grunting reported by the referring doctor",
    "Age": "the newborn's age when presented",
    "LVH": "left ventricular hypertrophy",
    "DuctFlow": "direction of blood flow through the ductus arteriosus (Lt_to_Rt = left to right)",
    "CardiacMixing": "mixing of oxygenated and deoxygenated blood in the heart",
    "LungParench": "state of the lung tissue (parenchyma)",
    "LungFlow": "blood flow to the lungs",
    "Sick": "the baby is generally sick",
}

INSURANCE_DESCRIPTIONS = {
    "GoodStudent": "the driver is a good student",
    "Age": "the driver's age group",
    "SocioEcon": "the driver's socio-economic class",
    "RiskAversion": "the driver's attitude to risk",
    "VehicleYear": "the car's model year",
    "ThisCarDam": "damage to the insured car in accidents this year",
    "RuggedAuto": "how rugged the car's body is in a crash",
    "Accident": "the worst accident the driver has this year",
    "MakeModel": "the class of the car",
    "DrivQuality": "how well the driver actually drives on the road",
    "Mileage": "miles driven per year (Domino = very high)",
    "Antilock": "the car has antilock brakes",
    "DrivingSkill": "the driver's skill",
    "SeniorTrain": "the driver took a senior driver training course",
    "ThisCarCost": "cost of the insured car's claims this year",
    "Theft": "the car is stolen this year",
    "CarValue": "market value of the car",
    "HomeBase": "where the car is kept",
    "AntiTheft": "the car has an anti-theft device",
    "PropCost": "total property cost of claims this year",
    "OtherCarCost": "cost of claims for other cars this year",
    "OtherCar": "another car is involved in an accident",
    "MedCost": "medical cost of claims this year",
    "Cushioning": "how well the car protects its occupants in a crash",
    "Airbag": "the car has airbags",
    "ILiCost": "liability cost of claims this year",
    "DrivHist": "number of claims or violations in the driver's history",
}

INCIDENT_NETWORK = [
    # An online store's on-call engineer is paged: what is going on? Synthetic ground truth, written for
    # this evaluation (no model can have seen it), following how web incidents usually unfold.
    ("DeployToday", "a new release of the store's software was deployed today", ["yes", "no"], [], [[0.3, 0.7]]),
    ("Promotion", "a marketing promotion is bringing unusual traffic", ["yes", "no"], [], [[0.15, 0.85]]),
    ("DBMaintenance", "a database maintenance job is running", ["yes", "no"], [], [[0.1, 0.9]]),
    ("PaymentOutage", "the external payment provider has an outage", ["yes", "no"], [], [[0.05, 0.95]]),
    ("ReleaseBug", "the running release has a serious bug", ["yes", "no"], ["DeployToday"],
     [[0.25, 0.75], [0.03, 0.97]]),
    ("DBSlow", "the database answers slowly", ["yes", "no"], ["Promotion", "DBMaintenance"],
     [[0.85, 0.15], [0.55, 0.45], [0.6, 0.4], [0.04, 0.96]]),
    ("ServerCPU", "CPU load on the web servers", ["high", "normal"], ["Promotion", "ReleaseBug"],
     [[0.9, 0.1], [0.7, 0.3], [0.55, 0.45], [0.08, 0.92]]),
    ("PageLatency", "time to load a page", ["high", "elevated", "normal"], ["DBSlow", "ServerCPU"],
     [[0.8, 0.17, 0.03], [0.5, 0.35, 0.15], [0.3, 0.45, 0.25], [0.03, 0.12, 0.85]]),
    ("ErrorRate", "share of requests that fail", ["high", "normal"], ["ReleaseBug", "DBSlow"],
     [[0.9, 0.1], [0.75, 0.25], [0.35, 0.65], [0.03, 0.97]]),
    ("CheckoutFailures", "customers' checkouts failing", ["high", "normal"], ["ErrorRate", "PaymentOutage"],
     [[0.97, 0.03], [0.65, 0.35], [0.9, 0.1], [0.04, 0.96]]),
    ("PagerAlert", "the on-call pager alert fired", ["yes", "no"], ["PageLatency", "ErrorRate"],
     [[0.98, 0.02], [0.85, 0.15], [0.9, 0.1], [0.55, 0.45], [0.8, 0.2], [0.02, 0.98]]),
    ("SupportTickets", "customer support tickets", ["up", "normal"], ["CheckoutFailures", "PageLatency"],
     [[0.92, 0.08], [0.85, 0.15], [0.75, 0.25], [0.6, 0.4], [0.3, 0.7], [0.05, 0.95]]),
    ("HourlySales", "sales in the last hour", ["down", "normal"], ["CheckoutFailures", "Promotion"],
     [[0.7, 0.3], [0.9, 0.1], [0.03, 0.97], [0.08, 0.92]]),
]


def fetch_bnlearn(name):
    """Downloads a bnlearn network (Hugin .net) once, byte for byte as published.

    The state names are kept as they are ("<5", "5-12", "Asy/Patch", "0-3_days"): the MCP tools
    and the learning tools' data reader take them (#1089, #1092), so the copy no longer needs the
    renaming it had for #742. A cached copy is checked against the pinned SHA-256 too: one made
    before #1092 has renamed states, and so do the data and queries made from it, so it stops the
    run with a message to delete work/ rather than mixing the two spellings.
    """
    import gzip
    import hashlib
    path = os.path.join(NETS, "true-%s.net" % name)
    if os.path.exists(path):
        with open(path, "rb") as f:
            digest = hashlib.sha256(f.read()).hexdigest()
        if digest != BNLEARN_SHA256[name]:
            raise RuntimeError("%s is not bnlearn's file as published (a copy with renamed states, from before "
                               "#1092?): delete %s and run again" % (path, WORK))
        return path
    with urllib.request.urlopen(BNLEARN_URL % (name, name), timeout=60) as resp:
        raw = gzip.decompress(resp.read())
    digest = hashlib.sha256(raw).hexdigest()
    if digest != BNLEARN_SHA256[name]:
        raise RuntimeError("%s.net from bnlearn has SHA-256 %s, expected %s" % (name, digest, BNLEARN_SHA256[name]))
    with open(path, "wb") as f:
        f.write(raw)
    return path


def synthetic_network(mcp, spec, name):
    """Builds a synthetic network given as (name, description, states, parents, rows) tuples."""
    nodes, by = [], {}
    for var, description, states, parents, rows in spec:
        by[var] = states
        configs = configurations([by[p] for p in parents])
        nodes.append({"name": var, "description": description, "states": states, "parents": parents,
                      "cpt": [{"given": dict(zip(parents, c)), "p": row} for c, row in zip(configs, rows)]})
    build_network(mcp, name, nodes, name + ".net")
    return os.path.join(NETS, name + ".net"), {n["name"]: n["description"] for n in nodes}


def setup_build_more(tasks_path):
    """Adds Child, Insurance and the incident network, each with a perturbed twin (#742)."""
    tasks = json.load(open(tasks_path))
    if all(n in tasks for n in MORE_NETS):
        return tasks
    mcp = Mcp()
    nets = {}
    for name, descriptions in (("child", CHILD_DESCRIPTIONS), ("insurance", INSURANCE_DESCRIPTIONS)):
        nets[name] = (fetch_bnlearn(name), descriptions)
    nets["incident"] = synthetic_network(mcp, INCIDENT_NETWORK, "true-incident")
    for name in ("child", "insurance", "incident"):
        path, descriptions = nets[name]
        desc = kit("describe", path)
        for n in desc["nodes"]:
            n["description"] = descriptions[n["name"]]
        nets[name + "-perturbed"] = (perturbed_copy(mcp, desc, "true-%s-perturbed" % name, 11), descriptions)
    mcp.close()
    for name in MORE_NETS:
        if name in tasks:
            continue
        path, descriptions = nets[name]
        desc = kit("describe", path)
        for n in desc["nodes"]:
            n["description"] = descriptions[n["name"]]
        queries = make_queries(path, desc, 8, 200 + sum(map(ord, name)))
        data = {}
        for size in (100, 1000, 10000):
            out = os.path.join(WORK, "%s-%d.tsv" % (name, size))
            kit("sample", path, size, 42, out)
            data[size] = out
        tasks[name] = {"file": path, "desc": desc, "queries": queries, "data": data}
    with open(tasks_path, "w") as f:
        json.dump(tasks, f, indent=1)
    return json.load(open(tasks_path))


MORE_NETS = ["child", "child-perturbed", "insurance", "insurance-perturbed", "incident", "incident-perturbed"]


def setup_build():
    os.makedirs(NETS, exist_ok=True)
    nets = {}
    for n in ("asia", "alarm"):
        shutil.copy(os.path.join(REPO, "examples", "bn", "net", n + ".net"), os.path.join(NETS, "true-" + n + ".net"))
        nets[n] = os.path.join(NETS, "true-" + n + ".net")
    mcp = Mcp()
    nets["asia-perturbed"] = perturbed_copy(mcp, kit("describe", nets["asia"]), "true-asia-perturbed", 7)
    mcp.close()
    tasks = {}
    for name, path in nets.items():
        desc = kit("describe", path)
        for n in desc["nodes"]:
            if name == "alarm":
                n["description"] = ALARM_DESCRIPTIONS.get(n["name"], n["name"])
        queries = make_queries(path, desc, 8, 100 + len(name))
        data = {}
        for size in (100, 1000, 10000):
            out = os.path.join(WORK, "%s-%d.tsv" % (name, size))
            kit("sample", path, size, 42, out)
            data[size] = out
        tasks[name] = {"file": path, "desc": desc, "queries": queries, "data": data}
    with open(os.path.join(WORK, "build-tasks.json"), "w") as f:
        json.dump(tasks, f, indent=1)
    return tasks


def variables_text(desc):
    return "\n".join("- %s: %s; states %s" % (n["name"], n.get("description") or n["name"], ", ".join(n["states"]))
                     for n in desc["nodes"])


SPEC_FORMAT = ('Reply with one JSON object: {"nodes": [{"name": "<variable>", "parents": ["<variable>", ...], '
               '"cpt": [{"given": {"<parent>": "<state>", ...}, "p": [<one probability per state, in the order '
               'listed>]}, ...]}]}. Give one cpt row for every combination of the parents\' states ("given": {} for a '
               'node without parents). Use at most 3 parents per node. Use the exact variable and state names.')


def build_prompt(task, arm):
    desc = task["desc"]
    if arm == "direct":
        qs = "\n".join("%d. %s" % (i + 1, question(q)) for i, q in enumerate(task["queries"]))
        return ("Consider these variables of a domain:\n\n%s\n\nUsing your knowledge of the domain, estimate these "
                "probabilities:\n%s\n\nReply with a JSON list, one object {\"p\": {\"<state>\": <probability>, ...}} per "
                "question, in order, as the last thing in your reply." % (variables_text(desc), qs))
    if arm == "knowledge":
        return ("Build a Bayesian network for this domain from your knowledge. The variables:\n\n%s\n\n"
                "Choose the arcs (causes to effects) and estimate every conditional probability. %s"
                % (variables_text(desc), SPEC_FORMAT))
    raise ValueError(arm)


def kit_query(net_path, queries):
    """Exact posteriors from UnBBayes for [{target, evidence}] (None for impossible evidence)."""
    fd, path = tempfile.mkstemp(suffix=".json", dir=WORK)
    try:
        with os.fdopen(fd, "w") as f:
            json.dump([{"target": q["target"], "evidence": q["evidence"]} for q in queries], f)
        return kit("query", net_path, path)
    finally:
        os.unlink(path)


def query_errors(net_path, queries):
    answers = kit_query(net_path, queries)
    errs = []
    for q, a in zip(queries, answers):
        errs.append(1.0 if a is None else max(abs(x - y) for x, y in zip(a["p"], q["truth"])))
    return errs


def summarize_errors(errs):
    return {"mean_error": sum(errs) / len(errs), "max_error": max(errs),
            "within_0.05": sum(e <= 0.05 for e in errs) / len(errs), "errors": [round(e, 4) for e in errs]}


def spec_nodes(spec, desc):
    """Merges the model's spec with the true states (the model may only choose arcs and numbers)."""
    by = {n["name"].lower(): n for n in (spec or {}).get("nodes", []) if isinstance(n, dict) and "name" in n}
    nodes = []
    for n in desc["nodes"]:
        m = by.get(n["name"].lower(), {})
        nodes.append({"name": n["name"], "states": n["states"],
                      "parents": [p for p in m.get("parents", []) if isinstance(p, str)],
                      "cpt": m.get("cpt", []) if isinstance(m.get("cpt", []), list) else []})
    # parent names to the true spelling
    names = {n["name"].lower(): n["name"] for n in desc["nodes"]}
    for n in nodes:
        n["parents"] = [names.get(p.lower(), p) for p in n["parents"]]
        for row in n["cpt"]:
            if isinstance(row, dict) and isinstance(row.get("given"), dict):
                row["given"] = {names.get(k.lower(), k): v for k, v in row["given"].items()}
    return nodes


def topological_names(net_path):
    desc = kit("describe", net_path)
    placed, order = set(), []
    while len(order) < len(desc["nodes"]):
        for n in desc["nodes"]:
            if n["name"] not in placed and all(p in placed for p in n["parents"]):
                placed.add(n["name"])
                order.append(n["name"])
    return order


def file_tag(model, rep=1):
    return re.sub(r"\W", "_", model) + ("" if rep == 1 else "_r%d" % rep)


def spec_arcs(nodes):
    return sorted("%s->%s" % (p, n["name"]) for n in nodes for p in n["parents"])


REPLIES = None          # `build --out` keeps the knowledge arm's replies in this file


def knowledge_reply(model, name, task, rep):
    """The model's reply with its network. With REPLIES, the whole reply is kept before anything is done with it, and a reply
    that is already there is used again: a change in the fitting, or a run that broke off, needs no new model call. A reply that
    failed stays in the file and is asked again."""
    if REPLIES is None:
        return run_model(model, build_prompt(task, "knowledge"))
    key = rep_key(model + "|" + name, rep)
    if os.path.exists(REPLIES):
        with open(REPLIES) as f:
            for kept in map(json.loads, f):
                if kept["key"] == key and not kept.get("error"):
                    return kept
    r = run_model(model, build_prompt(task, "knowledge"))
    kept = {"key": key, "date": time.strftime("%Y-%m-%d", time.gmtime()),
            **{k: r.get(k) for k in ("models", "input_tokens", "output_tokens", "seconds", "cost_usd", "error", "text")}}
    append(REPLIES, kept)
    return kept


def run_build_llm(model, name, task, rep=1):
    """The LLM arms of one network: knowledge -> UnBBayes, then the hybrids."""
    out = []
    tag = file_tag(model, rep)

    # knowledge: the model writes the network; UnBBayes builds and queries it
    r = knowledge_reply(model, name, task, rep)
    spec = last_json(r.get("text", ""), "nodes")
    usage = {k: r.get(k) for k in ("input_tokens", "output_tokens", "seconds", "cost_usd")}
    if r.get("models"):
        usage["models"] = r["models"]
    if spec is None:
        out.append({"arm": "knowledge", "parsed": False, "mean_error": None, **usage})
        return out
    llm_net = "llm-%s-%s.net" % (tag, name)
    nodes = spec_nodes(spec, task["desc"])
    mcp = Mcp()
    try:
        issues = build_network(mcp, "llm_" + re.sub(r"\W", "_", name), nodes, llm_net)
    finally:
        mcp.close()
    llm_path = os.path.join(NETS, llm_net)
    structure = kit("compare", task["file"], llm_path)
    out.append({"arm": "knowledge", "parsed": True, "issues": len(issues), "issue_samples": issues[:5],
                "arcs": spec_arcs(nodes), **summarize_errors(query_errors(llm_path, task["queries"])), "structure": structure, **usage})

    # hybrids, through the learning tools (#1092): the model's network as a prior refitted to data
    # (fit_cpts, prior weight 10), and the model's order for K2 (learn_network's order argument)
    order = topological_names(llm_path)
    learner = Learner()
    try:
        for size, data in task["data"].items():
            fitted = learner.fit(llm_path, data, os.path.join(WORK, "hybrid-%s-%s-%s.net" % (tag, name, size)),
                                 HYBRID_PRIOR_WEIGHT)
            out.append({"arm": "hybrid-fit", "n": int(size),
                        **summarize_errors(query_errors(fitted, task["queries"])), "structure": structure})
            learned = os.path.join(WORK, "hybrid-k2-%s-%s-%s.net" % (tag, name, size))
            learner.learn(data, task["file"], learned, "K2", order)
            out.append({"arm": "hybrid-k2-order", "n": int(size),
                        **summarize_errors(query_errors(learned, task["queries"])),
                        "structure": kit("compare", task["file"], learned)})
    finally:
        learner.close()
    return out


def run_build_data(name, task, seeds=(1, 2, 3)):
    """The data-only arm: K2 in a random column order (no domain knowledge), then parameters."""
    out = []
    names = [n["name"] for n in task["desc"]["nodes"]]
    learner = Learner()  # the learning tools, as for the hybrids (#1092)
    try:
        for size, data in task["data"].items():
            for seed in seeds:
                order = names[:]
                random.Random(seed).shuffle(order)
                learned = os.path.join(WORK, "data-%s-%s-%d.net" % (name, size, seed))
                learner.learn(data, task["file"], learned, "K2", order)
                out.append({"arm": "data-k2-random-order", "n": int(size), "seed": seed,
                            **summarize_errors(query_errors(learned, task["queries"])),
                            "structure": kit("compare", task["file"], learned)})
            # hill climbing needs no order (#377): one run per size; learn_network scores every search
            # with BIC, so the arm is no longer the BDeu one of #742's results
            learned = os.path.join(WORK, "data-hc-%s-%s.net" % (name, size))
            learner.learn(data, task["file"], learned, "HillClimbing")
            out.append({"arm": "data-hill-climbing-bic", "n": int(size),
                        **summarize_errors(query_errors(learned, task["queries"])),
                        "structure": kit("compare", task["file"], learned)})
            # the ceiling: the true structure, tables from data (the best any structure can do with
            # this data), fitted the same way as every other arm
            oracle = learner.fit(task["file"], data, os.path.join(WORK, "oracle-%s-%s.net" % (name, size)), 0)
            out.append({"arm": "true-structure-fit", "n": int(size),
                        **summarize_errors(query_errors(oracle, task["queries"]))})
    finally:
        learner.close()
    return out


# ---------------------------------------------------------------- messy business data, coherence

def make_business_db(name, task, seed=5):
    """Spreads 10,000 cases of the true network over three 'business tables' of different shapes.

    - case_records: a random 60% of the variables per case, 5,000 cases, 10% of the cells empty;
    - pair_counts: counts grouped by pairs of variables, for every variable not in case_records,
      each paired with one other variable (an actual neighbour in the true graph or not);
    - variable_rates: the share of each state of every variable, in percent, rounded to 0.1.
    Nothing says which pairs are causes: the agent must decide, as with real company data.
    """
    import sqlite3
    path = os.path.join(WORK, "business-%s.db" % name)
    if os.path.exists(path):
        return path
    final, path = path, path + ".%d.tmp" % os.getpid()  # written aside, then moved into place
    rng = random.Random(seed)
    with open(task["data"]["10000"] if "10000" in task["data"] else task["data"][10000]) as f:
        rows = [line.rstrip("\n").split("\t") for line in f if line.strip()]
    header, cases = rows[0], rows[1:]
    names = header[:]
    in_records = sorted(rng.sample(names, max(1, int(round(0.6 * len(names))))), key=names.index)
    rest = [n for n in names if n not in in_records]
    db = sqlite3.connect(path)
    cols = ", ".join('"%s" TEXT' % c for c in in_records)
    db.execute('CREATE TABLE case_records (case_id INTEGER, %s)' % cols)
    for i, case in enumerate(cases[:5000]):
        values = [None if rng.random() < 0.10 else case[header.index(c)] for c in in_records]
        db.execute("INSERT INTO case_records VALUES (%s)" % ",".join("?" * (len(in_records) + 1)), [i] + values)
    db.execute("CREATE TABLE pair_counts (variable_a TEXT, state_a TEXT, variable_b TEXT, state_b TEXT, cases INTEGER)")
    desc = {n["name"]: n for n in task["desc"]["nodes"]}
    for v in rest:
        neighbours = list(desc[v]["parents"]) + [n for n in names if v in desc[n]["parents"]]
        partner = rng.choice(neighbours) if neighbours and rng.random() < 0.7 else rng.choice([n for n in names if n != v])
        counts = {}
        for case in cases:
            key = (case[header.index(v)], case[header.index(partner)])
            counts[key] = counts.get(key, 0) + 1
        for (a, b), c in sorted(counts.items()):
            db.execute("INSERT INTO pair_counts VALUES (?,?,?,?,?)", (v, a, partner, b, c))
    db.execute("CREATE TABLE variable_rates (variable TEXT, state TEXT, percent REAL)")
    for v in names:
        col = [case[header.index(v)] for case in cases]
        for st in desc[v]["states"]:
            db.execute("INSERT INTO variable_rates VALUES (?,?,?)", (v, st, round(100.0 * col.count(st) / len(col), 1)))
    db.commit()
    db.close()
    os.replace(path, final)  # atomic: a parallel run never opens a half-written file
    return final


def run_build_messy(model, name, task, rep=1):
    """The agent queries the business tables, adds its own knowledge, and writes the network."""
    db = make_business_db(name, task)
    prompt = ("You are helping a team model this domain as a Bayesian network. The variables:\n\n%s\n\n"
              "You have read-only SQL access to the team's database through the sql tool. It is not a clean "
              "training set: some tables hold partial records with missing values, some hold counts or rates "
              "only. Explore it, use what it supports, and use your own knowledge for anything it does not. "
              "Then give the network. %s" % (variables_text(task["desc"]), SPEC_FORMAT))
    r = run_model(model, prompt, sql_db=db)
    usage = {k: r.get(k) for k in ("input_tokens", "output_tokens", "seconds", "cost_usd", "tool_calls")}
    spec = last_json(r.get("text", ""), "nodes")
    if spec is None:
        return [{"arm": "messy-data", "parsed": False, "mean_error": None, **usage}]
    net = "messy-%s-%s.net" % (file_tag(model, rep), name)
    nodes = spec_nodes(spec, task["desc"])
    mcp = Mcp()
    try:
        issues = build_network(mcp, "messy_" + re.sub(r"\W", "_", name), nodes, net)
    finally:
        mcp.close()
    path = os.path.join(NETS, net)
    # what the agent looked at, and its explanation (the text before the JSON), to trace its choices
    text = r.get("text", "")
    cut = text.rfind("{\"nodes\"")
    return [{"arm": "messy-data", "parsed": True, "issues": len(issues), **usage, "arcs": spec_arcs(nodes),
             "queries": [str((t.get("input") or {}).get("query", ""))[:400] for t in r.get("trace", [])],
             "explanation": (text[:cut] if cut > 0 else "")[-3000:],
             **summarize_errors(query_errors(path, task["queries"])), "structure": kit("compare", task["file"], path)}]


def coherence_questions(task):
    """Four questions about one pair of variables whose answers must satisfy Bayes' rule."""
    q = task["queries"][0]
    x = q["target"]
    y = sorted(q["evidence"])[0]
    states = {n["name"]: n["states"] for n in task["desc"]["nodes"]}
    xs, ys = states[x][0], states[y][0]
    return x, xs, y, ys


def run_build_direct(model, name, task, rep=1):
    """The model estimates the 8 query answers from its knowledge, with no network and no tool."""
    r = run_model(model, build_prompt(task, "direct"))
    answers = last_json(r.get("text", ""), want_list=True)
    errs = []
    for i, q in enumerate(task["queries"]):
        vec = answer_vector(answers[i], q["states"]) if isinstance(answers, list) and i < len(answers) else None
        errs.append(1.0 if vec is None else max(abs(a - b) for a, b in zip(vec, q["truth"])))
    return [{"arm": "direct", **summarize_errors(errs), "parsed": isinstance(answers, list),
             "reply_tail": r.get("text", "")[-600:],
             **{k: r.get(k) for k in ("input_tokens", "output_tokens", "seconds", "cost_usd")}}]


def run_coherence(model, name, task, rep=1):
    """Asks P(x), P(y), P(x|y), P(y|x) in one reply; a coherent answer has P(x|y)P(y) = P(y|x)P(x)."""
    x, xs, y, ys = coherence_questions(task)
    prompt = ("Consider these variables of a domain:\n\n%s\n\nUsing your knowledge of the domain, estimate:\n"
              "1. P(%s = %s)\n2. P(%s = %s)\n3. P(%s = %s | %s = %s)\n4. P(%s = %s | %s = %s)\n\n"
              "Reply with a JSON list of the four numbers, in order, as the last thing in your reply."
              % (variables_text(task["desc"]), x, xs, y, ys, x, xs, y, ys, y, ys, x, xs))
    r = run_model(model, prompt)
    nums = last_json(r.get("text", ""))
    usage = {k: r.get(k) for k in ("input_tokens", "output_tokens", "seconds", "cost_usd")}
    try:
        px, py, pxy, pyx = [float(v) for v in nums][:4]
        gap = abs(pxy * py - pyx * px)
        joint = max(pxy * py, pyx * px, 1e-9)
        return [{"arm": "coherence-direct", "answers": [px, py, pxy, pyx], "joint_gap": gap,
                 "relative_gap": gap / joint, **usage}]
    except (TypeError, ValueError):
        return [{"arm": "coherence-direct", "parsed": False, **usage}]


# ---------------------------------------------------------------- experiment 3: a long what-if conversation

# One situation per network, then twelve what-if questions in one conversation. T is the cause asked
# about, e0 the situation, S1 and S2 two findings (state a, or the other state b).
SITUATIONS = {
    "ads": {"e0": {"ReportedConversions": "down"}, "T": ("TrackingBug", "yes"),
            "S1": ("ReportedCTR", "down", "stable"), "S2": ("Revenue", "down", "stable"),
            "story": "The campaign's reported conversions dropped this week."},
    "incident": {"e0": {"PagerAlert": "yes"}, "T": ("ReleaseBug", "yes"),
                 "S1": ("DeployToday", "yes", "no"), "S2": ("ErrorRate", "high", "normal"),
                 "story": "The on-call engineer was just paged by the store's alert."},
}


def conversation_questions(sit):
    """The twelve questions: (kind, variable, state, evidence). Answers are single probabilities."""
    e0 = sit["e0"]
    t, ts = sit["T"]
    s1, a1, b1 = sit["S1"]
    s2, a2, b2 = sit["S2"]
    ev = lambda **kw: dict(e0, **kw)
    return [
        (t, ts, ev()),                                  # 1  P(T | e0)
        (s1, a1, ev()),                                 # 2  P(S1=a | e0)
        (t, ts, ev(**{s1: a1})),                        # 3  P(T | e0, S1=a)
        (t, ts, ev(**{s1: b1})),                        # 4  P(T | e0, S1=b)
        (s1, a1, ev(**{t: ts})),                        # 5  P(S1=a | e0, T)
        (s2, a2, ev()),                                 # 6  P(S2=a | e0)
        (t, ts, ev(**{s2: a2})),                        # 7  P(T | e0, S2=a)
        (t, ts, ev(**{s2: b2})),                        # 8  P(T | e0, S2=b)
        (s2, a2, ev(**{s1: a1})),                       # 9  P(S2=a | e0, S1=a)
        (t, ts, ev(**{s1: a1, s2: a2})),                # 10 P(T | e0, S1=a, S2=a)
        (t, ts, ev(**{s1: a1, s2: b2})),                # 11 P(T | e0, S1=a, S2=b)
        (t, ts, ev()),                                  # 12 P(T | e0) again
    ]


def coherence_identities(a):
    """Residuals of five identities that every single joint distribution satisfies (a = 12 answers)."""
    if any(x is None for x in a):
        return None
    q = [None] + a  # 1-based, as in conversation_questions
    return {
        "total-probability S1": abs(q[1] - (q[3] * q[2] + q[4] * (1 - q[2]))),
        "Bayes S1": abs(q[3] * q[2] - q[5] * q[1]),
        "total-probability S2": abs(q[1] - (q[7] * q[6] + q[8] * (1 - q[6]))),
        "total-probability S2 given S1": abs(q[3] - (q[10] * q[9] + q[11] * (1 - q[9]))),
        "same question twice": abs(q[12] - q[1]),
    }


def conversation_turn(i, var, state, evidence, story):
    ev = ", ".join("%s = %s" % kv for kv in evidence.items())
    lead = "Question %d. " % (i + 1) if i else ""
    if i == 11:
        lead = "Question 12. Back to where we started, with only the first observation. "
    return ('%sSuppose we know only: %s. What is the probability that %s = %s? End your reply with a JSON '
            'object {"p": <probability>}.' % (lead, ev, var, state))


def conversation_opening(name, task, setting, arm, sit):
    story = sit["story"]
    if setting == "given" and arm == "direct":
        ctx = ("Here is a Bayesian network for this situation (every conditional probability table is given):\n\n"
               "%s\n\nWork the answers out yourself; do not write code." % net_text(task["desc"]))
    elif setting == "given":
        ctx = ("A Bayesian network for this situation is in the file %s, available in UnBBayes. Use the "
               "UnBBayes tools for the answers." % os.path.basename(task["file"]))
    elif arm == "direct":
        ctx = ("The variables of this domain:\n\n%s\n\nThere is no data: use your judgment of the domain."
               % variables_text(task["desc"]))
    else:
        ctx = ("The variables of this domain:\n\n%s\n\nThere is no data: use your judgment of the domain. You "
               "have the UnBBayes tools: you may build a Bayesian network for the domain (new_network, "
               "add_node, add_edge, set_cpt) and query it." % variables_text(task["desc"]))
    return ("%s I will ask you a series of what-if questions about it, one at a time.\n\n%s\n\n"
            % (story, ctx))


def run_conversation(model, name, task, setting, arm, rep=1):
    """One conversation of twelve what-if questions; scored on the identities and against the truth."""
    sit = SITUATIONS[name]
    qs = conversation_questions(sit)
    truth = [a["p"][a["states"].index(state)] if a else None
             for a, (var, state, ev) in zip(kit_query(task["file"], [{"target": v, "evidence": e} for v, s, e in qs]), qs)]
    kind, m = model.split(":", 1)
    use_tools = arm == "tool"
    messages = []
    # given: the network is in work/nets; knowledge: an empty folder of its own, so the true
    # networks (the answer keys) are out of reach by construction
    root = NETS if setting == "given" else tempfile.mkdtemp(prefix="converse-", dir=WORK)
    mcp = Mcp(root) if (kind == "ollama" and use_tools) else None
    chat = ClaudeConversation(m, root if use_tools else None) if kind == "claude" else None
    answers, turns, usage = [], [], {}
    try:
        for i, (var, state, ev) in enumerate(qs):
            prompt = conversation_turn(i, var, state, ev, sit["story"])
            if i == 0:
                prompt = conversation_opening(name, task, setting, arm, sit) + prompt
            if kind == "claude":
                r = chat.send(prompt)
            else:
                with OLLAMA_LOCK:
                    r = run_ollama(m, prompt, mcp, messages=messages, rounds=40 if i == 0 else 12)
            add_usage(usage, r)
            obj = last_json(r.get("text", ""), "p")
            try:
                p = float(obj["p"]) if obj is not None and not isinstance(obj["p"], (dict, list)) else None
            except (TypeError, ValueError):
                p = None
            if p is not None and not 0 <= p <= 1:
                p = None
            answers.append(p)
            turns.append({"tools": [t.get("tool") for t in r.get("trace", [])], "tail": r.get("text", "")[-200:]})
    finally:
        if mcp is not None:
            mcp.close()
        if chat is not None:
            chat.close()
    residuals = coherence_identities(answers)
    errors = [None if a is None or t is None else abs(a - t) for a, t in zip(answers, truth)]
    known = [e for e in errors if e is not None]
    return {"setting": setting, "arm": arm, "answers": answers, "truth": truth, "residuals": residuals,
            "max_residual": max(residuals.values()) if residuals else None,
            "answered": len(known), "mean_abs_error": sum(known) / len(known) if known else None,
            "turns": turns, **usage}


def cmd_converse(args):
    tasks = load_build_tasks(args)
    out = os.path.join(RESULTS, "converse.jsonl")
    done = done_keys(out)
    jobs = []
    for model in args.models.split(","):
        for name in SITUATIONS:
            if args.nets and name not in args.nets.split(","):
                continue
            for setting in ("given", "knowledge"):
                for arm in ("direct", "tool"):
                    for rep in model_reps(model, args):
                        key = rep_key("|".join([model, name, setting, arm]), rep)
                        if key not in done:
                            jobs.append((key, model, name, setting, arm, rep))

    def one(job):
        key, model, name, setting, arm, rep = job
        print("converse", key, flush=True)
        try:
            result = run_conversation(model, name, tasks[name], setting, arm, rep)
        except Exception as e:
            result = {"setting": setting, "arm": arm, "failure": repr(e)[:500]}
        append(out, {"key": key, "model": model, "net": name, "rep": rep, **result})

    run_jobs(jobs, one, args.jobs)


# ---------------------------------------------------------------- driver

def done_keys(path):
    keys = set()
    if os.path.exists(path):
        with open(path) as f:
            for line in f:
                keys.add(json.loads(line)["key"])
    return keys


def append(path, record):
    with APPEND_LOCK:
        with open(path, "a") as f:
            f.write(json.dumps(record) + "\n")


def setup_compute_large(tasks_path):
    """Adds the larger random networks (35 and 50 nodes) to an existing task list."""
    tasks = json.load(open(tasks_path))
    have = {t["net"] for t in tasks}
    mcp = Mcp()
    for size in (35, 50):
        name = "random%d" % size
        if name in have:
            continue
        path = random_network(mcp, name, size, size)
        desc = kit("describe", path)
        for i, q in enumerate(make_queries(path, desc, 3, size)):
            tasks.append({"net": name, "file": name + ".net", "size": size, "qid": i, **q})
    mcp.close()
    with open(tasks_path, "w") as f:
        json.dump(tasks, f, indent=1)
    return tasks


def run_jobs(jobs, fn, workers):
    """Runs the jobs: Claude jobs on `workers` threads; Ollama jobs one at a time, model by model, on
    one more thread (one local model in memory at a time)."""
    local = sorted([j for j in jobs if j[1].startswith("ollama:")], key=lambda j: j[1])
    remote = [j for j in jobs if not j[1].startswith("ollama:")]

    def sequential(js):
        for j in js:
            fn(j)

    with ThreadPoolExecutor(max_workers=max(1, workers) + 1) as pool:
        futures = [pool.submit(sequential, local)] if local else []
        futures += [pool.submit(fn, j) for j in remote]
        for f in futures:
            f.result()


def rep_key(key, rep):
    return key if rep == 1 else "%s|r%d" % (key, rep)


def model_reps(model, args):
    # Ollama runs at temperature 0 with a fixed seed: a repeat gives the same answer
    return range(1, (1 if model.startswith("ollama:") else args.reps) + 1)


def cmd_compute(args):
    tasks_path = os.path.join(WORK, "compute-tasks.json")
    tasks = json.load(open(tasks_path)) if os.path.exists(tasks_path) and not args.fresh else setup_compute()
    if args.large:
        tasks = setup_compute_large(tasks_path)
    out = os.path.join(RESULTS, "compute.jsonl")
    done = done_keys(out)
    descs = {}
    jobs = []
    for model in args.models.split(","):
        for task in tasks:
            if args.nets and task["net"] not in args.nets.split(","):
                continue
            descs.setdefault(task["net"], kit("describe", os.path.join(NETS, task["file"])))
            for arm in args.arms.split(","):
                for rep in model_reps(model, args):
                    key = rep_key("|".join([model, task["net"], str(task["qid"]), arm]), rep)
                    if key not in done:
                        jobs.append((key, model, task, arm, rep))

    def one(job):
        key, model, task, arm, rep = job
        print("compute", key, flush=True)
        try:
            result = run_compute_task(model, task, arm, descs[task["net"]])
        except Exception as e:
            result = {"answer": None, "error": None, "correct": False, "failure": repr(e)[:500]}
        result.pop("trace", None)
        append(out, {"key": key, "model": model, "net": task["net"], "size": task["size"], "qid": task["qid"],
                     "arm": arm, "rep": rep, "question": question(task), "truth": task["truth"], **result})

    run_jobs(jobs, one, args.jobs)


def load_build_tasks(args):
    tasks_path = os.path.join(WORK, "build-tasks.json")
    if not os.path.exists(tasks_path) or args.fresh:
        setup_build()
    setup_build_ads(tasks_path)
    return setup_build_more(tasks_path)


# The famous originals whose perturbed twin is the messy-data case: in the originals, the numbers could
# come from memory instead of the tables.
NO_MESSY = {"asia", "child", "insurance"}


def cmd_build(args):
    global PLAN, REPLIES
    out = os.path.join(RESULTS, args.out)
    if args.out != "build.jsonl":
        REPLIES = os.path.splitext(out)[0] + "-replies.jsonl"
    if args.plan_only:
        spent = 0.0
        if REPLIES and os.path.exists(REPLIES):
            with open(REPLIES) as f:
                spent = sum(json.loads(line).get("cost_usd") or 0 for line in f)
        PLAN = PlanOnly(args.max_dollars, spent)
        PLAN.check_login()
    tasks = load_build_tasks(args)
    done = done_keys(out)
    for name, task in tasks.items():
        if args.nets and name not in args.nets.split(","):
            continue
        key = "data|" + name
        if key not in done:
            print("build", key, flush=True)
            append(out, {"key": key, "model": None, "net": name, "runs": run_build_data(name, task)})
    jobs = []
    parts = (("knowledge", run_build_llm), ("direct", run_build_direct), ("coherence", run_coherence),
             ("messy", run_build_messy))
    for model in args.models.split(","):
        for rep in model_reps(model, args):
            for name, task in tasks.items():
                if args.nets and name not in args.nets.split(","):
                    continue
                for part, fn in parts:
                    if part == "messy" and name in NO_MESSY:
                        continue
                    if args.parts and part not in args.parts.split(","):
                        continue
                    base = model + "|" + name if part == "knowledge" else "%s|%s|%s" % (model, name, part)
                    key = rep_key(base, rep)
                    if key not in done:
                        jobs.append((key, model, name, fn, rep))

    def one(job):
        key, model, name, fn, rep = job
        print("build", key, flush=True)
        try:
            runs = fn(model, name, tasks[name], rep)
        except Stop:
            raise
        except Exception as e:
            runs = [{"arm": "failure", "failure": repr(e)[:500]}]
        append(out, {"key": key, "model": model, "net": name, "rep": rep, "runs": runs})

    run_jobs(jobs, one, args.jobs)


def cmd_report(args):
    import report  # same folder
    report.main()


def main():
    ap = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    ap.add_argument("experiment", choices=["compute", "build", "converse", "report"])
    ap.add_argument("--models", default="ollama:qwen3:8b")
    ap.add_argument("--arms", default="direct,code,tool")
    ap.add_argument("--nets", default="")
    ap.add_argument("--fresh", action="store_true", help="regenerate networks, queries and data")
    ap.add_argument("--large", action="store_true", help="also the 35- and 50-node random networks (compute)")
    ap.add_argument("--reps", type=int, default=1, help="runs per cell for Claude models (Ollama runs once: temperature 0)")
    ap.add_argument("--jobs", type=int, default=1, help="Claude runs in parallel (Ollama always runs one at a time)")
    ap.add_argument("--out", default="build.jsonl", help="build: the results file, in results/; another name than the default "
                    "also keeps the knowledge arm's replies, in <name>-replies.jsonl")
    ap.add_argument("--plan-only", action="store_true", help="build: Claude only on the login of a Claude plan, never with an API key")
    ap.add_argument("--max-dollars", type=float, default=6.0, help="with --plan-only: stop at this amount, by Claude Code's count")
    ap.add_argument("--parts", default="", help="build: only these parts (knowledge,direct,coherence,messy)")
    args = ap.parse_args()
    os.makedirs(WORK, exist_ok=True)
    os.makedirs(RESULTS, exist_ok=True)
    {"compute": cmd_compute, "build": cmd_build, "converse": cmd_converse, "report": cmd_report}[args.experiment](args)


if __name__ == "__main__":
    sys.path.insert(0, HERE)
    main()
