#!/usr/bin/env python3
"""The R1 runner (#2853, PREREGISTRATION-R1.md): tasks T1 to T5, one result line per run.

    python3 mcp/eval/r1/runner.py prepare --nets DIR                   # builds the networks and checks the manifests
    python3 mcp/eval/r1/runner.py plan    --tasks T1,T2 --models ollama:qwen3:8b            # counts the runs
    python3 mcp/eval/r1/runner.py run     --nets DIR --out DIR --tasks T1 --models ollama:qwen3:8b [--arms mcp,no-tools]
    python3 mcp/eval/r1/runner.py run     ... --smoke --limit 2        # lines marked as not measured, in their own file
    python3 mcp/eval/r1/runner.py run     --out DIR --tasks T5 --models ollama:qwen3:8b --servers JAR_1.0.0,JAR_1.1.0

- A run is one (task, arm, model, seed, item). Its line goes to OUT/<task>.jsonl through results.append_line, and its
  whole exchange with the model to OUT/transcripts/. A run that has a line is skipped, so a stopped run goes on.
- A measured run needs the frozen harness: the deviations log names the commit ("Harness freeze: `<sha>`"), and
  mcp/eval/r1/ and the two files it uses must be as they were there. A smoke run needs neither.
- One file has one harness, one server and one digest per model: `run` stops when they differ from the lines there.
- Open models (section 4): seed 1 at temperature 0 on every item, and seeds 2 and 3 at temperature 0.7 on a fixed 20%
  of the items. Closed models: three runs per item; their `seed` is the number of the run, as nothing is sent.
- All arms answer an item one after the other, in an order drawn with a fixed seed, so that their times compare (H3).
  A local model is loaded by an unscored request first. Measured runs have the machine to themselves.
- `timing` measures a local model's time limit (models.TIMEOUT_OF), which a measured run needs, and the hours of T1, which
  decide between 210 and 420 questions (models.T1_BLOCKS_OF). `run --block 2` runs the second 210, after the first.
- The log of a measured run says that a run is done, not how it went.
- Section 7: a harness failure (no answer from the server, or a timeout) is run once more. If that fails too the line
  is written with `excluded`, and has no score. When the server is down, or two runs in a row end so, `run` stops.
- The paid models refuse to run without --paid-approval, the link to Rommel's approval of the budget, their --price and
  --max-dollars, the amount: `run` stops before a request that could pass it (costs.jsonl). `plan` estimates the dollars beforehand.

T5 (t5_run.py) needs no networks and compares two servers: it runs alone, with one file per server. Here it is for the models that aren't
Claude; the Claude models answer it in Claude Code (mcp/eval/tool-selection/run_claude_code.py --measured).
"""
import argparse
import contextlib
import datetime
import functools
import hashlib
import json
import math
import os
import platform
import random
import re
import subprocess
import sys
import tempfile
import time

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, HERE)
import arms  # noqa: E402
import models  # noqa: E402
import results  # noqa: E402
import run_eval  # noqa: E402
import sandbox  # noqa: E402
import t1_generate as t1  # noqa: E402
import t2_generate as t2  # noqa: E402
import t3_generate as t3  # noqa: E402
import t3_run  # noqa: E402
import t4_conversations as t4  # noqa: E402
import t5_run  # noqa: E402

REPO = t1.REPO
PREREGISTRATION = os.path.join(os.path.dirname(HERE), "PREREGISTRATION-R1.md")
FROZEN_PATHS = ("mcp/eval/r1", "mcp/eval/run_eval.py", "mcp/eval/EvalKit.java",             # r1/ runs the last two
                "mcp/eval/tool-selection/run_claude_code.py", "mcp/eval/tool-selection/prompts.json")          # T5
CLIENT, CLIENT_VERSION = "unbbayes-r1-harness", "1"
TASKS = results.TASKS
NETWORK_TASKS = TASKS[:4]                           # T5 has prompts, and no networks to prepare
ARMS_OF = {"T1": arms.PRIMARY, "T2": arms.PRIMARY, "T3": t3_run.ARMS, "T4": ("no-tools", "mcp"), "T5": t5_run.ARMS}
SUBSET_SEED, SUBSET_SHARE = 20261224, 0.2           # the items that are also run at temperature 0.7
SPREAD_TEMPERATURE = 0.7
ORDER_SEED = 20261225                               # the order of the arms on each item
ATTEMPTS = 2                                        # section 7: a harness failure is re-run once
# The tier each model is reported in (never pooled). A model that is not here needs --tier; for one that is
# here, any other --tier is refused. The vendor's own small line decides which closed model is small-closed, before the first
# run and never by results.
TIER_OF = {"qwen3:8b": "small-local", "gpt-oss:20b": "mid-open", "muse-glimmer-1.5:30b": "mid-open",
           "llama3.3:70b": "mid-open", "claude-haiku-5-5": "small-closed",
           "claude-sonnet-5-5": "frontier", "claude-sonnet-5-6": "frontier"}


class Stop(RuntimeError):
    """The run cannot go on, and says why. Nothing was scored for the run that was under way."""


def sha256_file(path):
    digest = hashlib.sha256()
    with open(path, "rb") as f:
        for block in iter(lambda: f.read(1 << 20), b""):
            digest.update(block)
    return digest.hexdigest()


def manifest(task):
    with open(os.path.join(HERE, task.lower() + "-manifest.json")) as f:
        return json.load(f)


# ---------------------------------------------------------------- the networks

def differences(made, committed, path=""):
    """The first places where a regenerated manifest differs from the committed one (answers within 1e-6: UnBBayes
    computes in 32-bit floats)."""
    if isinstance(made, dict) and isinstance(committed, dict) and set(made) == set(committed):
        return [d for k in made for d in differences(made[k], committed[k], path + "/" + str(k))]
    if isinstance(made, list) and isinstance(committed, list) and len(made) == len(committed):
        return [d for i, (a, b) in enumerate(zip(made, committed)) for d in differences(a, b, "%s/%d" % (path, i))]
    if isinstance(made, float) and isinstance(committed, (int, float)) and math.isclose(made, committed, abs_tol=1e-6):
        return []
    return [] if made == committed else ["%s: %r is not %r" % (path, made, committed)]


def prepare(nets, tasks=NETWORK_TASKS, log=print):
    """Builds every network with UnBBayes, checks the four manifests against the committed ones, and records each
    file's SHA-256, which `run` checks again."""
    for task in tasks:
        folder = os.path.join(nets, task)
        if task == "T1":
            made = t1.generate(folder, log=log)
        elif task == "T2":
            made = {"task": "T2", "seed": t2.SEED, "questions": t2.generate(folder, log=log)}
        elif task == "T3":
            made = t3.generate(folder, log=log)
        else:
            made = t4.manifest_of(t4.generate(folder, log=log))
        wrong = differences(json.loads(json.dumps(made)), manifest(task))
        if wrong:
            raise Stop("%s is not the committed task (%d differences): %s" % (task, len(wrong), "; ".join(wrong[:3])))
        files = {name: sha256_file(os.path.join(folder, name)) for name in sorted(os.listdir(folder))
                 if name.endswith((".net", ".bif", ".spec.json"))}
        with open(os.path.join(folder, "prepared.json"), "w") as f:
            json.dump(files, f, indent=1)
        log("%s: %d files, as committed" % (task, len(files)))


def check_prepared(folder):
    path = os.path.join(folder, "prepared.json")
    if not os.path.exists(path):
        raise Stop("no networks in %s: run `prepare` first" % folder)
    with open(path) as f:
        files = json.load(f)
    changed = [n for n, digest in files.items()
               if not os.path.exists(os.path.join(folder, n)) or sha256_file(os.path.join(folder, n)) != digest]
    if changed:
        raise Stop("networks changed after `prepare`: %s" % ", ".join(changed[:5]))


def query_facts(task):
    """{item id: how hard the question is}, for every line of T1 and T2: the width the query needs (H2's measure, see
    t1_generate.query_width), the network's treewidth, the findings and the nodes."""
    networks = {n["id"]: n for n in manifest("T1")["networks"]}
    return {q["id"]: {"query_width": q["width"], "findings": q["findings"], "treewidth": networks[name]["treewidth"],
                      "nodes": networks[name]["n"], **({"block": q["block"]} if task == "T1" else {})}
            for q in manifest(task)["queries" if task == "T1" else "questions"]
            for name in [q["network"] if task == "T1" else q["t1_network"]]}


def in_block(task, query, block):
    """T1 has two blocks of 210 questions; every other task has one."""
    return task != "T1" or query["block"] == block


def load_items(task, nets, block=1):
    """The items of a task (of T1: of one block), in the manifest's order."""
    folder, m = os.path.join(nets, task), manifest(task)
    if task in ("T1", "T2"):
        items = ([arms.item_from_manifest(folder, q) for q in m["queries"] if in_block(task, q, block)] if task == "T1"
                 else [arms.item_from_t2(folder, q) for q in m["questions"]])
        facts = query_facts(task)
        for item in items:
            item.facts = facts[item.id]
        return items
    if task == "T3":
        return t3_run.items(m, folder)
    return [t4.conversation_for(name, spec, os.path.join(folder, "t4_%s.net" % name), situation,
                                [q["truth"] for q in m["conversations"]["t4_" + name]["questions"]])
            for name, (spec, situation) in t4.cases().items()]


def item_ids(task, block=1):
    """The same ids without the files, for `plan`."""
    if task == "T5":
        return [i.id for i in t5_run.items()]
    m = manifest(task)
    if task == "T1":
        return [q["id"] for q in m["queries"] if in_block(task, q, block)]
    if task == "T2":
        return [q["id"] for q in m["questions"]]
    if task == "T3":
        return ([v["id"] for n in m["networks"].values() for v in n["versions"].values()]
                + [b["id"] for b in m["baselines"].values()])
    return list(m["conversations"])


# ---------------------------------------------------------------- what is run

def subset(ids):
    """The fixed 20% of a task's items (of each block of T1) that are also run at temperature 0.7."""
    return set(results.human_sample(ids, SUBSET_SEED, SUBSET_SHARE))


def schedule(ids, paid):
    """[(seed, temperature, item id)] for one arm and one model (section 4, "Runs per cell")."""
    if paid:
        return [(run, None, i) for run in (1, 2, 3) for i in ids]
    spread = subset(ids)
    return [(1, 0, i) for i in ids] + [(s, SPREAD_TEMPERATURE, i) for s in (2, 3) for i in ids if i in spread]


def arm_order(task, names, seed, item_id):
    """The arms in the order they answer this item: drawn once, the same for every model, whatever was run before."""
    names = sorted(names)
    random.Random("%d/%s/%s/%s" % (ORDER_SEED, task, seed, item_id)).shuffle(names)
    return names


def split_model(text):
    provider, _, name = text.partition(":")
    if provider not in models.PROVIDERS or not name:
        raise Stop("a model is <provider>:<name>, with the provider one of %s: %r" % (", ".join(models.PROVIDERS), text))
    return provider, name


def arms_for(task, asked):
    """The arms of a task: the primary ones, or those of `asked` that the task has."""
    allowed = ARMS_OF[task] + (arms.SECONDARY if task in ("T1", "T2") else ())
    return [a for a in allowed if a in asked] if asked else list(ARMS_OF[task])


# ---------------------------------------------------------------- the frozen harness, the server, the interpreters

MAIN = "origin/main"


def git(*args):
    return subprocess.run(["git", "-C", REPO, *args], capture_output=True, text=True)


def freeze_sha(text=None):
    """The commit that the deviations log names last as the frozen harness, or None before the freeze. The log is read from
    main as committed, not from the disk, where anyone could add the line."""
    if text is None:
        shown = git("show", "%s:%s" % (MAIN, os.path.relpath(PREREGISTRATION, REPO)))
        if shown.returncode:
            raise Stop("git cannot read the deviations log on %s: %s" % (MAIN, shown.stderr.strip()))
        text = shown.stdout
    found = re.findall(r"Harness freeze:\W*([0-9a-f]{40})\b", text)
    return found[-1] if found else None


def check_frozen():
    """The freeze commit, if the harness in this checkout is the frozen one; else Stop."""
    sha = freeze_sha()
    if sha is None:
        raise Stop("the harness is not frozen: the deviations log on main has no \"Harness freeze: `<sha>`\" yet. Use --smoke to "
                   "try the runner")
    if git("cat-file", "-e", sha + "^{commit}").returncode:
        raise Stop("the freeze commit %s is not in this repository: fetch main" % sha)
    if git("merge-base", "--is-ancestor", sha, MAIN).returncode:
        raise Stop("the freeze commit %s is not on %s" % (sha, MAIN))
    changed = git("diff", "--name-only", sha, "--", *FROZEN_PATHS)
    untracked = git("ls-files", "--others", "--exclude-standard", "--", *FROZEN_PATHS)
    if changed.returncode or untracked.returncode:
        raise Stop("git cannot compare the harness with the freeze: %s" % (changed.stderr + untracked.stderr).strip())
    files = (changed.stdout + untracked.stdout).split()
    if files:
        raise Stop("the harness is not the frozen one (%s): %s differ" % (sha[:9], ", ".join(files)))
    return sha


def server_facts(client_factory=arms.McpClient, jar=None):
    """The server's version, its jar and its tool list, read from the server itself."""
    client_factory = functools.partial(client_factory, jar=jar) if jar else client_factory
    jar = jar or os.environ.get("UNBBAYES_MCP_JAR") or run_eval.JAR
    if not os.path.exists(jar):
        raise Stop("no MCP server at %s: build mcp/, or name the released jar in UNBBAYES_MCP_JAR" % jar)
    with tempfile.TemporaryDirectory(prefix="r1-server-") as root:
        client = client_factory(root)
        try:
            tools = json.dumps(client.tools(), sort_keys=True)
            version = client.server_info["version"]
        finally:
            client.close()
    return {"server_version": "mcp-v" + version, "server_jar_sha256": sha256_file(jar),
            "server_tools_sha256": hashlib.sha256(tools.encode()).hexdigest()}


def interpreter_facts(wanted):
    """Checks, before any run, that each code arm's interpreter works inside the sandbox and has its library."""
    if not set(wanted) & set(results.CODE_ARMS):
        return {}
    if not sandbox.enabled():
        raise Stop("R1_SANDBOX=off is for the tests: the runner does not run a model's programs without the sandbox")
    facts = {}
    engines = os.environ.get("R1_PGMPY_PYTHON") or sys.executable
    for arm in set(wanted) & set(results.CODE_ARMS):
        python = sys.executable if arm == "stdlib-code" else engines
        reason = sandbox.why_unusable(python)
        if reason:
            raise Stop(reason)
        version = platform.python_version()
        if arm != "stdlib-code":
            library = "problog" if arm == "problog" else "pgmpy"
            asked = subprocess.run([python, "-c", "import platform, importlib.metadata as m, %s; "
                                    "print(platform.python_version(), m.version(%r))" % (library, library)],
                                   capture_output=True, text=True)
            pinned = pinned_versions()[library]
            if asked.returncode or asked.stdout.split()[-1] != pinned:
                raise Stop("%s needs %s %s in %s (R1_PGMPY_PYTHON): %s"
                           % (arm, library, pinned, python, (asked.stdout + asked.stderr).strip()[-200:]))
            version, installed = asked.stdout.split()[-2:]
            facts[arm] = {"python_version": version, "library": "%s %s" % (library, installed)}
            if arm == "problog":
                facts[arm].update(problog_compiler(python))
        else:
            facts[arm] = {"python_version": version}
    return facts


def problog_compiler(python):
    """The compiler that the problog arm names, after a check that its package is the pinned one."""
    facts = {"compiler": arms.PROBLOG_COMPILER}
    if arms.PROBLOG_COMPILER == "sdd":
        asked = subprocess.run([python, "-c", "import pysdd.sdd, importlib.metadata as m; print(m.version('PySDD'))"],
                               capture_output=True, text=True)
        pinned = pinned_versions()["PySDD"]
        if asked.returncode or asked.stdout.strip() != pinned:
            raise Stop("problog needs PySDD %s in %s (R1_PGMPY_PYTHON): %s"
                       % (pinned, python, (asked.stdout + asked.stderr).strip()[-200:]))
        facts["compiler"] += " (PySDD %s)" % pinned
    return facts


def pinned_versions():
    with open(os.path.join(HERE, "requirements-r1.txt")) as f:
        return dict(line.strip().split("==") for line in f if "==" in line and not line.startswith("#"))


# ---------------------------------------------------------------- one run

class Costs:
    """The money that paid models cost in one results folder. Before every request, `allow` stops the run if the most that
    the request can cost would pass the limit. Every reply is written down when it arrives, so a run that failed or was
    killed counts too. A request without an answer may have been billed, so it counts as the most it can cost. Cached input
    counts at the full price."""
    MARGIN = 2000                   # input tokens that a vendor may add to a request of ours, for example about its tools

    def __init__(self, out, limit):
        self.path, self.limit = os.path.join(out, "costs.jsonl"), limit
        self.spent = []
        if os.path.exists(self.path):
            with open(self.path) as f:
                try:
                    self.spent = [json.loads(line) for line in f]
                except ValueError:
                    raise Stop("a line of %s was cut off while it was written: correct it by its transcript" % self.path)

    def total(self):
        return sum(s["usd"] for s in self.spent)

    def of_run(self, key):
        return sum(s["usd"] for s in self.spent if s["key"] == list(key))

    def allow(self, most):
        if not self.total() + most <= self.limit:
            raise Stop("$%.2f of the approved $%.2f are spent, and the next request can cost up to $%.4f: ask Rommel before "
                       "going on" % (self.total(), self.limit, most))

    def add(self, key, price, input_tokens, output_tokens, answered=True):
        entry = {"key": list(key), "price_per_million": list(price), "input_tokens": input_tokens,
                 "output_tokens": output_tokens, "usd": dollars(price, input_tokens, output_tokens), "answered": answered}
        self.spent.append(entry)
        with open(self.path, "a") as f:
            f.write(json.dumps(entry) + "\n")


def dollars(price, input_tokens, output_tokens):
    return (price[0] * input_tokens + price[1] * output_tokens) / 1e6


def prices(texts):
    """{"openai:gpt-x": (dollars per million input tokens, and output tokens)} from "openai:gpt-x=2.5,10"."""
    found = {}
    for text in texts or []:
        m = re.fullmatch(r"([^=]+)=(\d+(?:\.\d+)?),(\d+(?:\.\d+)?)", text)
        if not m or not float(m.group(2)) or not float(m.group(3)):
            raise Stop("--price is <provider>:<name>=<input>,<output> in dollars per million tokens, not %r" % text)
        found[m.group(1)] = (float(m.group(2)), float(m.group(3)))
    return found


OUTPUT_KEPT = 20000             # characters of a program's last output in its transcript


class Recorder:
    """A ChatModel that passes every request on and keeps what the transcript needs."""

    def __init__(self, model, costs=None, key=None, price=None):
        self.model, self.costs, self.key, self.price = model, costs, key, price
        self.replies = []
        self.messages = []

    def chat(self, messages, tools=None):
        self.messages = messages                    # the arms grow one list, so the last request holds them all
        start = time.time()
        reply = self.paid(messages, tools) if self.price else self.model.chat(messages, tools)
        self.replies.append({"text": reply.text, "thinking": reply.thinking, "tool_calls": reply.tool_calls,
                             "stop": reply.stop, "input_tokens": reply.input_tokens, "output_tokens": reply.output_tokens,
                             "usage": reply.usage, "served_model": reply.served_model,
                             "seconds": round(time.time() - start, 3)})
        return reply

    def paid(self, messages, tools):
        """One request within the limit. A token has at least one byte, so the bytes of the request are more than its input
        tokens. The reasoning that goes back can be encrypted, so what the model wrote before is added to be safe."""
        most = (len(json.dumps(self.model.body(messages, tools))) + sum(r["output_tokens"] for r in self.replies) + Costs.MARGIN,
                self.model.max_output)
        self.costs.allow(dollars(self.price, *most))
        try:
            reply = self.model.chat(messages, tools)
        except models.ModelUnavailable:
            self.costs.add(self.key, self.price, *most, answered=False)
            raise
        self.costs.add(self.key, self.price, reply.input_tokens, reply.output_tokens)
        return reply

    def transcript(self, text=""):
        """`text` is the arm's last text. For a code arm that is what the last program printed, or its error, which no message
        holds: without it nobody can say later why the answer was wrong."""
        out = {"messages": [{k: v for k, v in m.items() if k != "raw"} for m in self.messages], "replies": self.replies}
        if text and (not self.replies or text != self.replies[-1]["text"]):
            out["output"] = text if len(text) <= OUTPUT_KEPT else text[:OUTPUT_KEPT // 2] + "\n[...]\n" + text[-OUTPUT_KEPT // 2:]
        return out


def finite(value):
    """The value with every NaN and infinity as null: JSON has neither."""
    if isinstance(value, float):
        return value if math.isfinite(value) else None
    if isinstance(value, dict):
        return {k: finite(v) for k, v in value.items()}
    if isinstance(value, (list, tuple)):
        return [finite(v) for v in value]
    return value


def network_of(task, item):
    """The network a line is about. An excluded line has it too, for the counts per network."""
    return {"T3": lambda: item.network, "T4": lambda: item.id, "T5": lambda: None}.get(task, lambda: item.spec["name"])()


def execute(task, arm, item, model, workdir):
    """Runs one item and returns the measures of its line, and in T1 and T2 `last_text`, which goes to the transcript instead."""
    if task == "T5":
        return t5_run.run(arm, item, model, workdir)
    if task == "T4":
        r = t4.run_conversation(arm, item, model, workdir)
        return {"answers": r.answers, "tool_calls": r.tool_calls, "input_tokens": r.input_tokens,
                "output_tokens": r.output_tokens, "seconds": round(r.seconds, 3), **r.score}
    if task == "T3":
        r = t3_run.run(arm, item, model, workdir)
        extra = {**t3_run.score(r, item), "version": item.version,
                 "build_issues": len(r.build_issues), "build_issue_samples": r.build_issues[:5]}
    else:
        r = arms.ARMS[arm]().run(item, model, workdir)
        extra = {**arms.score(r, item), "last_text": r.text}
        if r.sandbox:
            extra["sandbox"] = r.sandbox
    return {"answer": r.answer, "failure": r.failure, "tool_calls": r.tool_calls, "repairs": r.repairs,
            "input_tokens": r.input_tokens, "output_tokens": r.output_tokens, "seconds": round(r.seconds, 3), **extra}


def fixed(settings):
    """The settings that are the same for every run of a model."""
    return {k: v for k, v in (settings or {}).items() if k not in ("temperature", "seed")}


def line_key(line):
    return line["task"], line["arm"], line["model_id"], line["seed"], line["item"]


def transcript_name(key):
    return "-".join(re.sub(r"[^\w.]+", "_", str(k)) for k in key) + ".json"


class Runner:
    """Runs what is not in the results yet. `make_model(seed, temperature)` gives the ChatModel of a run."""
    PINNED = ("measured", "freeze_sha", "server_version", "server_jar_sha256", "server_tools_sha256")

    def __init__(self, out, facts, log=print, costs=None, server=""):
        """`server` names T5's server in the files and keys, because T5 asks the same prompts with two of them."""
        self.server = server
        self.out, self.facts, self.log, self.costs = out, facts, log, costs
        self.failures_in_a_row = 0
        os.makedirs(os.path.join(out, "transcripts"), exist_ok=True)

    def path(self, task):
        return os.path.join(self.out, ("" if self.facts["measured"] else "smoke-") + task + ("-" + self.server if self.server else "") + ".jsonl")

    def existing(self, task):
        path = self.path(task)
        if not os.path.exists(path):
            return []
        with open(path) as f:
            text = f.read()
        if text and not text.endswith("\n"):
            raise Stop("the last line of %s was cut off while it was written: remove that line, then run again" % path)
        return results.read_lines(path)

    def check_pins(self, lines, identity, settings):
        """The lines of a file come from one harness and one server, and each model has one digest and one set of
        settings (the temperature and the seed apart, which the schedule sets)."""
        for line in lines:
            pins = [(k, line.get(k), self.facts.get(k)) for k in self.PINNED]
            pins += [(k, line.get(k), v) for k, v in self.facts.get("arm_facts", {}).get(line["arm"], {}).items()]
            if line["model_id"] == identity["model_id"]:
                pins += [(k, line.get(k), identity.get(k)) for k in ("model_digest", "provider_version", "thinking", "tier")]
                pins.append(("settings", fixed(line.get("settings")), fixed(settings)))
            for name, was, now in pins:
                if was != now:
                    raise Stop("the results have %s %r and this run has %r: use another --out" % (name, was, now))

    def cells(self, task, arm_names, items, identity, plan, make_model):
        """Runs `plan`, [(seed, temperature, item id)], with every arm on an item before the next item; returns how many
        lines were written."""
        lines = self.existing(task)
        sample = make_model(plan[0][0], plan[0][1]) if plan else None
        self.check_pins(lines, identity, sample.settings() if sample else None)
        done = {line_key(l) for l in lines}
        by_id = {i.id: i for i in items}
        written = 0
        runs = [(place, (task, arm, identity["model_id"], seed, item_id), temperature) for seed, temperature, item_id in plan
                for place, arm in enumerate(arm_order(task, arm_names, seed, item_id), 1)]
        runs = [r for r in runs if r[1] not in done]
        if runs and sample:
            sample.warm()
        for place, key, temperature in runs:
            _, arm, _, seed, item_id = key
            line = self.one(key, by_id[item_id], identity, temperature, make_model(seed, temperature), place)
            results.append_line(self.path(task), line)
            written += 1
            shown = blind(line) if self.facts["measured"] else summary(line)
            self.log("%s %s %s seed %d %s: %s" % (task, arm, identity["model_id"], seed, item_id, shown))
            if line.get("excluded"):
                self.failures_in_a_row += 1
                if self.failures_in_a_row == 2:
                    raise Stop("two runs in a row ended in a harness failure: %s" % line["excluded"])
            else:
                self.failures_in_a_row = 0
        return written

    def one(self, key, item, identity, temperature, model, place=1):
        task, arm, _, seed, item_id = key
        line = {**self.facts, **self.facts.get("arm_facts", {}).get(arm, {}), **identity, "client": CLIENT,
                "client_version": CLIENT_VERSION, "task": task, "arm": arm, "seed": seed, "item": item_id,
                "network": network_of(task, item), "arm_position": place, **getattr(item, "facts", {}),
                "temperature": temperature, "settings": model.settings() if model else None,
                "access_date": datetime.datetime.now(datetime.timezone.utc).date().isoformat()}
        line.pop("arm_facts", None)
        if task == "T5":
            line["repeat"] = seed
        named = (*key, self.server) if self.server else key         # the costs and the transcript of this server's run
        failed = []
        for attempt in range(1, ATTEMPTS + 1):
            started = time.time()
            recorder = Recorder(model, self.costs, named, identity.get("price_per_million")) if model else None
            # a fresh folder per attempt: no program or server sees another run's files
            with tempfile.TemporaryDirectory(prefix="r1-run-") as workdir:
                try:
                    measures = execute(task, arm, item, recorder, workdir)
                    error = None
                except (models.ModelUnavailable, arms.ServerGone) as e:
                    error = str(e)[:500]
            if error is None:
                break
            got = recorder.replies if recorder else []          # the replies before the failure; the tokens of a lost one aren't known
            failed.append({"reason": error, "seconds": round(time.time() - started, 3), "replies": len(got),
                           "input_tokens": sum(r["input_tokens"] for r in got), "output_tokens": sum(r["output_tokens"] for r in got)})
            self.log("%s: harness failure, attempt %d: %s" % (item_id, attempt, error))
            if not model.healthy():
                with open(os.path.join(self.out, "stopped-attempts.jsonl"), "a", encoding="utf-8") as f:       # this run gets no line now
                    f.write(json.dumps({"key": named, "failed_attempts": failed}) + "\n")
                raise Stop("the model's server does not answer (%s): this run was not counted; run again when it is up" % error)
            model.warm()                            # the server may have lost the model: the next run must not pay for it
        line["attempts"] = attempt
        if failed:              # a run that succeeds after a timeout has only the time of the attempt that worked: this shows the wait
            line["failed_attempts"] = failed
        last_text = "" if error is not None else measures.pop("last_text", "")
        if error is not None:
            line["excluded"] = error
            if arm in results.CODE_ARMS:            # validate_line asks for the sandbox on every line of a code arm
                line["sandbox"] = arm_sandbox(arm)
        else:
            line.update(measures)
        if identity.get("price_per_million"):
            line["cost_usd"] = round(self.costs.of_run(named), 6)
        if recorder:
            stops = [r["stop"] for r in recorder.replies]
            line.update(replies=len(stops), stops={s: stops.count(s) for s in sorted(set(stops))},
                        served_model=next((r["served_model"] for r in recorder.replies if r["served_model"]), None))
            times = [r["usage"] for r in recorder.replies if r["usage"]] if identity["provider"] == "ollama" else []
            if times:                               # Ollama's own times: they show where it reused the start of a prompt
                line["ollama_ns"] = {k: sum(t.get(k, 0) for t in times) for k in models.OLLAMA_TIMES}
            name = transcript_name(named)
            path = os.path.join(self.out, "transcripts", ("" if self.facts["measured"] else "smoke-") + name)
            with open(path, "w", encoding="utf-8") as f:
                json.dump(finite({"key": named, **recorder.transcript(last_text)}), f)      # ASCII: a reply can hold half of an emoji pair
            line.update(transcript=os.path.basename(path), transcript_sha256=sha256_file(path))
        return finite(line)


def arm_sandbox(arm):
    python = sys.executable if arm == "stdlib-code" else os.environ.get("R1_PGMPY_PYTHON") or sys.executable
    return sandbox.state(python, sandbox.problog_bin(python) if arm == "problog" else ())


def blind(line):
    """What the log says of a measured run: that it is done, not how it went. Nobody opens a result before the last block of
    a model is in (the Research lead's ruling on #2853), and the log is on the screen all the time."""
    return summary(line) if line.get("excluded") else "done in %.0f s" % line.get("seconds", 0)


def summary(line):
    if line.get("excluded"):
        return "excluded (%s)" % line["excluded"]
    if line["task"] == "T5":
        return "%s, %s" % (line["label"], "called" if line["tool_called"] else "not called")
    if line["task"] == "T4":
        return "%d of 12 answered, largest residual %s" % (line["answered"], line["max_residual"])
    if line["task"] == "T3":
        return "mean error %s%s" % (line["mean_abs_error"], ", exact" if line["exact_recall"] else "")
    return "%s, error %.4g%s" % ("correct" if line["correct"] else "wrong", line["max_abs_error"],
                                 ", " + line["failure"] if line["failure"] else "")


# ---------------------------------------------------------------- the commands

TIMEOUT_FLOOR = 660             # section 7: only a timeout over 10 minutes is a harness failure

APPROVAL = r"https://github\.com/UnBBayes/[\w.-]+/(issues|pull)/\d+#issuecomment-\d+$"
ENGINE = {"model_id": "none", "provider": "unbbayes", "tier": results.REFERENCE_TIER, "model_digest": None,
          "provider_version": None, "thinking": None}


@contextlib.contextmanager
def only_one(out):
    """Two runners on one results folder would run the same items twice."""
    import fcntl
    os.makedirs(out, exist_ok=True)
    with open(os.path.join(out, ".lock"), "w") as f:
        try:
            fcntl.flock(f, fcntl.LOCK_EX | fcntl.LOCK_NB)
        except OSError:
            raise Stop("another runner is writing to %s" % out)
        yield


def run(args, log=print):
    tasks, asked = args.tasks.split(","), set(args.arms.split(",")) if args.arms else None
    for task in tasks:
        if task not in TASKS:
            raise Stop("%r is not one of %s" % (task, ", ".join(TASKS)))
    unknown = (asked or set()) - set(results.ARMS)
    if unknown:
        raise Stop("no such arm: %s" % ", ".join(sorted(unknown)))
    if args.limit is not None and not args.smoke:
        raise Stop("--limit is for --smoke: a measured cell runs every item (section 7, no optional stopping)")
    if (args.num_ctx or args.max_output) and not args.smoke:
        raise Stop("--num-ctx and --max-output are for --smoke: a measured run has the limits of models.py")
    chosen = [split_model(m) for m in args.models.split(",")] if args.models else []
    check_block(args.block, tasks, chosen, args.smoke)
    if "T5" in tasks:
        check_t5(tasks, chosen)
    wanted = {t: arms_for(t, asked) for t in tasks}
    everything = {a for w in wanted.values() for a in w}
    # everything that can refuse the run refuses it here, before the first model call
    frozen = None if args.smoke else check_frozen()
    if not args.smoke:
        check_comparable(wanted, chosen)
    if "T5" not in tasks:
        if not args.nets:
            raise Stop("--nets is missing: the folder `prepare` wrote")
        for task in tasks:
            check_prepared(os.path.join(args.nets, task))
    if everything & set(results.CODE_ARMS):
        for folder in (args.nets, args.out, REPO):              # the manifests in the checkout hold the answers too
            for python in {sys.executable, os.environ.get("R1_PGMPY_PYTHON") or sys.executable}:
                if sandbox.readable(folder, python):
                    raise Stop("a model's program could read %s: it must be under one of %s" % (folder, ", ".join(sandbox.HIDDEN)))
    facts = {"measured": not args.smoke, "freeze_sha": frozen, "harness_commit": git("rev-parse", "HEAD").stdout.strip(),
             **({} if "T5" in tasks else server_facts()), "arm_facts": interpreter_facts(everything), "machine": platform.machine(),
             "os": platform.platform()}
    if args.max_dollars is not None and not 0 < args.max_dollars < math.inf:
        raise Stop("--max-dollars is an amount above zero, not %s" % args.max_dollars)
    servers = t5_servers(args.servers, args.smoke) if "T5" in tasks else None
    identities, price_of = [], prices(args.price)
    for provider, name in chosen:
        cls = models.PROVIDERS[provider]
        tier = args.tier or TIER_OF.get(name)
        if tier != TIER_OF.get(name, tier):
            raise Stop("%s is in the tier %s, not %s. Run it without --tier" % (name, TIER_OF[name], tier))
        if tier not in results.TIERS:
            raise Stop("which tier is %s in? Give --tier, one of %s" % (name, ", ".join(results.TIERS)))
        if cls.paid and not args.paid_approval:
            raise Stop("%s:%s costs money: give --paid-approval, the link to Rommel's approval of the budget" % (provider, name))
        if cls.paid and not re.match(APPROVAL, args.paid_approval):
            raise Stop("--paid-approval is the link to the comment where the budget was approved, not %r" % args.paid_approval)
        if cls.paid != (tier in results.CLOSED_TIERS):
            raise Stop("%s:%s is %s model, so its tier isn't %s" % (provider, name, "a closed" if cls.paid else "an open", tier))
        identity = {**(cls(name).identity()), "provider": provider, "tier": tier}
        if cls.paid:
            if "%s:%s" % (provider, name) not in price_of or not args.max_dollars:
                raise Stop("%s:%s costs money: give its --price, and --max-dollars, the amount Rommel approved" % (provider, name))
            identity.update(paid_approval=args.paid_approval, price_per_million=list(price_of["%s:%s" % (provider, name)]))
        identities.append((cls, name, identity))


    def maker(cls, name, limit):
        def make(seed, temperature):
            if cls.paid:
                return cls(name, max_output=limit, approval=args.paid_approval)
            return cls(name, seed=seed, temperature=temperature, num_ctx=args.num_ctx, max_output=limit)
        return make
    if servers:
        with only_one(args.out):
            written = run_t5(args, facts, servers, identities, wanted["T5"], maker, log)
        log("%d lines written" % written)
        return written
    with only_one(args.out):
        runner = Runner(args.out, facts, log, Costs(args.out, args.max_dollars or 0))
        written = 0
        for task in tasks:
            items = load_items(task, args.nets, args.block)
            items = items[:args.limit] if args.limit is not None else items
            ids = [i.id for i in items]
            if "engine" in wanted[task]:
                written += runner.cells(task, ["engine"], items, ENGINE, [(1, None, i) for i in ids], lambda s, t: None)
            for cls, name, identity in identities:
                asking = [a for a in wanted[task] if a != "engine"]
                if not asking:
                    continue
                if args.block > 1 and not args.smoke:
                    check_first_block(runner.existing(task), identity["model_id"], asking)
                limit = args.max_output or models.MAX_OUTPUT_OF.get(task, models.MAX_OUTPUT)
                written += runner.cells(task, asking, items, identity, schedule(ids, cls.paid), maker(cls, name, limit))
    log("%d lines written" % written)
    return written


def check_t5(tasks, chosen):
    if tasks != ["T5"]:
        raise Stop("T5 compares two servers and the other tasks have one: run it alone")
    for provider, name in chosen:
        if provider == "anthropic":
            raise Stop("%s answers T5 in Claude Code (section 5): use mcp/eval/tool-selection/run_claude_code.py --measured" % name)


def t5_servers(text, smoke, facts_of=server_facts):
    """{"mcp-v1.0.0": its jar and facts, "mcp-v1.1.0": ...} from the two jars of --servers. A measured run takes only the published jars."""
    jars = [os.path.abspath(j) for j in (text or "").split(",") if j]
    found = {}
    for jar in jars:
        facts = facts_of(jar=jar)
        found[facts["server_version"]] = {"jar": jar, "facts": facts}
    if len(jars) != 2 or set(found) != set(t5_run.RELEASED):
        raise Stop("--servers needs the two jars of %s, and has %s" % (" and ".join(t5_run.RELEASED), ", ".join(sorted(found)) or "none"))
    for version, server in found.items():
        if not smoke and server["facts"]["server_jar_sha256"] != t5_run.RELEASED[version]:
            raise Stop("%s isn't the published %s, whose SHA-256 is %s in t5_run.RELEASED" % (server["jar"], version, t5_run.RELEASED[version]))
    return found


def run_t5(args, facts, servers, identities, names, maker, log):
    """Three runs of every prompt with each server, and without one. A repeat is done with both servers before the next one starts, so that
    a run that is stopped has no server far ahead."""
    costs, written = Costs(args.out, args.max_dollars or 0), 0
    none = {"server_version": t5_run.NO_SERVER, "server_jar_sha256": None, "server_tools_sha256": None}
    runners = {t5_run.NO_SERVER: Runner(args.out, {**facts, **none}, log, costs, server="no-server")}
    for version, server in servers.items():
        runners[version] = Runner(args.out, {**facts, **server["facts"]}, log, costs, server=version)
    for cls, name, identity in identities:
        make = maker(cls, name, args.max_output or models.MAX_OUTPUT_OF.get("T5", models.MAX_OUTPUT))
        ids = item_ids("T5")[:args.limit] if args.limit is not None else item_ids("T5")
        for seed in t5_run.SEEDS:
            cells = [r for r in t5_run.schedule(ids, cls.paid) if r[0] == seed]
            asked = ([("no-tools", t5_run.NO_SERVER)] if "no-tools" in names else []) + (
                [("mcp", version) for version in t5_run.servers_in_order(seed)] if "mcp" in names else [])
            for arm, version in asked:
                items = t5_run.items(servers[version]["jar"] if arm == "mcp" else None)
                written += runners[version].cells("T5", [arm], items, identity, cells, make)
    return written


def check_block(block, tasks, chosen, smoke):
    """The second block of T1 is for the local models whose hours allow it, and no other task has one."""
    if block == 1:
        return
    if tasks != ["T1"]:
        raise Stop("only T1 has a second block of questions: run it alone")
    for provider, name in chosen:
        if not smoke and models.T1_BLOCKS_OF.get(name, 1) < block:
            raise Stop("%s has 210 questions, not 420: models.T1_BLOCKS_OF says which models have the second block" % name)


def check_first_block(lines, model_id, names):
    """The second block of T1 starts when every run of the first one has its line, in the same arms."""
    there = {line_key(l) for l in lines}
    for arm in names:
        missing = sum(("T1", arm, model_id, seed, item) not in there for seed, _, item in schedule(item_ids("T1"), paid=False))
        if missing:
            raise Stop("the first block comes first: %s of %s still has %d runs without a line" % (arm, model_id, missing))


def check_comparable(wanted, chosen):
    """What a measured run needs for its times and its exclusions to mean something."""
    for task, names in wanted.items():
        primary = set(ARMS_OF[task]) - {"engine"}
        if primary & set(names) and not primary <= set(names):
            raise Stop("the primary arms of %s run together, or their times do not compare: %s"
                       % (task, ", ".join(a for a in ARMS_OF[task] if a in primary)))
    for provider, name in chosen:
        if not models.PROVIDERS[provider].paid and name not in models.TIMEOUT_OF:
            raise Stop("no time limit was measured for %s: run `timing` and put it in models.TIMEOUT_OF" % name)


# Three networks that are not in the study: made like its networks, from another seed. The last one's text is longer than
# that of any network of the study, so the time limit covers the longest prompt, and UnBBayes's largest table for it has
# 314,928 entries, against up to 1.3 million in the study.
TIMING_SEED, TIMING_CELLS = 20261234, ((20, 4, 0), (50, 6, 0), (100, 12, 0))
WIDTHS = (("easy", 0, 4), ("middle", 5, 7), ("hard", 8, math.inf))       # one question of each, on the network in the same place
MOST_HOURS = 150                                    # for T1 with 420 questions; the ruling on #2853


def width_class(width):
    return next(name for name, low, high in WIDTHS if low <= width <= high)


def timing_items(folder, log=print):
    """One question of each width class, from the networks above."""
    made = t1.generate(folder, seed=TIMING_SEED, cells=TIMING_CELLS, log=log)
    networks = {n["id"]: n for n in made["networks"]}
    found = []
    for (name, _, _), cell in zip(WIDTHS, TIMING_CELLS):
        query = next((q for q in made["queries"]
                      if q["network"] == t1.network_id(*cell) and width_class(q["width"]) == name), None)
        if query is None:
            raise Stop("no %s question in %s" % (name, t1.network_id(*cell)))
        item = arms.item_from_manifest(folder, query)
        item.facts = {"class": name, "query_width": query["width"], "nodes": networks[query["network"]]["n"]}
        found.append(item)
    return found


def timing(args, log=print):
    """Times each local model on three questions, in each arm of T1 that asks a model. It saves times, tokens and whether
    the run finished in OUT/timing.jsonl: no answer is scored, saved or shown. What has a line there is skipped. Then it
    prints the hours of T1, the number of questions they allow, and the time limit of a request."""
    chosen = [split_model(m) for m in args.models.split(",")]
    for provider, name in chosen:
        if models.PROVIDERS[provider].paid:
            raise Stop("timing is for local models, not %s" % name)
    names = [a for a in ARMS_OF["T1"] if a != "engine"]
    interpreter_facts(names)
    longest = max(models.MAX_OUTPUT, *models.MAX_OUTPUT_OF.values())
    summaries = {}
    with only_one(args.out):
        items = timing_items(os.path.join(args.out, "timing-nets"), log=lambda *a: None)
        for python in {sys.executable, os.environ.get("R1_PGMPY_PYTHON") or sys.executable}:
            if sandbox.readable(args.out, python):
                raise Stop("a model's program could read %s: it must be under one of %s" % (args.out, ", ".join(sandbox.HIDDEN)))
        path = os.path.join(args.out, "timing.jsonl")
        lines = []
        if os.path.exists(path):
            with open(path) as f:
                lines = [json.loads(line) for line in f]
        for provider, name in chosen:
            model = models.PROVIDERS[provider](name, timeout=4 * 3600)
            digest = model.identity()["model_digest"]
            done = {(l["arm"], l["item"]) for l in lines if l["model_id"] == name and l["model_digest"] == digest}
            todo = [(item, arm) for item in items for arm in arm_order("T1", names, 1, item.id) if (arm, item.id) not in done]
            if todo:
                model.warm()
            for item, arm in todo:
                recorder = Recorder(model)
                with tempfile.TemporaryDirectory(prefix="r1-timing-") as workdir:
                    r = arms.ARMS[arm]().run(item, recorder, workdir)
                line = {"model_id": name, "model_digest": digest, "arm": arm, "item": item.id, **item.facts,
                        "seconds": round(r.seconds, 1), "input_tokens": r.input_tokens, "output_tokens": r.output_tokens,
                        "finished": r.failure not in ("length", "context", "bad-tool-call", "refusal"),
                        "replies": [{"input_tokens": x["input_tokens"], "output_tokens": x["output_tokens"], **(x["usage"] or {})}
                                    for x in recorder.replies]}
                lines.append(line)
                with open(path, "a") as f:
                    f.write(json.dumps(line) + "\n")
                log("%s %s, %s: %.0f s, %d tokens written%s" % (name, arm, line["class"], line["seconds"], line["output_tokens"],
                                                                 "" if line["finished"] else ", over a limit of the context or the reply"))
            if todo:
                model.unload()                      # the next model needs the memory
            mine = [l for l in lines if l["model_id"] == name and l["model_digest"] == digest]
            hours = {blocks: t1_hours(mine, blocks) for blocks in (1, 2)}
            summaries[name] = {"hours_210": round(hours[1], 1), "hours_420": round(hours[2], 1),
                               "questions": questions_allowed(hours[1], hours[2]), "timeout": time_limit(mine, longest)}
            log("%s: T1 takes %.0f h with 210 questions and %.0f h with 420, so it gets %s. Time limit: %d s"
                % (name, hours[1], hours[2], summaries[name]["questions"] or "neither: ask the Research lead",
                   summaries[name]["timeout"]))
    return summaries


def t1_hours(lines, blocks):
    """The hours of T1 for one model: each arm's time per question, by the width classes of the questions, times its runs."""
    queries = [q for q in manifest("T1")["queries"] if q["block"] <= blocks]
    share = {name: sum(1 for q in queries if width_class(q["width"]) == name) / len(queries) for name, _, _ in WIDTHS}
    runs = sum(len(schedule(item_ids("T1", b), paid=False)) for b in range(1, blocks + 1))
    return runs * sum(share[l["class"]] * l["seconds"] for l in lines) / 3600


def questions_allowed(hours_210, hours_420):
    """420 questions if they fit in MOST_HOURS, else 210 if those do, else None."""
    return 420 if hours_420 <= MOST_HOURS else 210 if hours_210 <= MOST_HOURS else None


def time_limit(lines, longest):
    """Twice what the longest prompt and the longest reply any task allows take, in whole minutes."""
    reply = next(l for l in lines if l["arm"] == "no-tools" and l["class"] == "hard")["replies"][0]
    if not reply["output_tokens"] or not reply.get("eval_duration"):
        raise Stop("no reply to time in the longest prompt")
    speed = reply["output_tokens"] / (reply["eval_duration"] / 1e9)
    return max(TIMEOUT_FLOOR, 60 * math.ceil(2 * (reply.get("prompt_eval_duration", 0) / 1e9 + longest / speed) / 60))


def tokens_like(folder):
    """{(task, arm): (mean input tokens, mean output tokens) per run} from the lines in a results folder."""
    seen = {}
    for task in TASKS:
        for name in sorted(n for n in os.listdir(folder) if re.fullmatch(r"(smoke-)?%s(-.*)?\.jsonl" % task, n)):
            path = os.path.join(folder, name)
            for line in results.read_lines(path):
                if line.get("input_tokens"):
                    seen.setdefault((task, line["arm"]), []).append((line["input_tokens"], line["output_tokens"]))
    return {k: tuple(sum(x) / len(v) for x in zip(*v)) for k, v in seen.items()}


def plan(args, log=print):
    """Counts the runs, without networks, a server or a model. For a paid model it also estimates the dollars, from --price
    and the mean tokens per run of each task and arm in another model's results (--like)."""
    asked, total = set(args.arms.split(",")) if args.arms else None, 0
    price_of, tokens, cost = prices(args.price), tokens_like(args.like) if args.like else {}, {}
    for task in args.tasks.split(","):
        ids = item_ids(task, args.block)
        for arm in arms_for(task, asked):
            for text in ["none"] if arm == "engine" else args.models.split(","):
                paid = arm != "engine" and models.PROVIDERS[split_model(text)[0]].paid
                count = (len(ids) if arm == "engine" else len(t5_run.schedule(ids, paid)) * (2 if arm == "mcp" else 1) if task == "T5"
                         else len(schedule(ids, paid)))              # T5's mcp runs with two servers
                total += count
                note = ""
                if arm != "engine" and models.PROVIDERS[split_model(text)[0]].paid:
                    known = text in price_of and (task, arm) in tokens
                    usd = count * dollars(price_of[text], *tokens[task, arm]) if known else None
                    cost.setdefault(text, []).append(usd)
                    note = ", about $%.2f" % usd if known else ", no estimate: it needs --price, and lines of this arm in --like"
                log("%s %-22s %-28s %5d runs%s" % (task, arm, text, count, note))
    log("%d runs" % total)
    for text, parts in cost.items():
        if None not in parts:
            log("%s: about $%.2f, if it reads and writes as much as the models in %s" % (text, sum(parts), args.like))
    return total


def main(argv=None):
    ap = argparse.ArgumentParser(description=__doc__.split("\n")[0])
    sub = ap.add_subparsers(dest="command", required=True)
    p = sub.add_parser("prepare", help="build the networks and check them against the committed manifests")
    p.add_argument("--nets", required=True)
    p.add_argument("--tasks", default=",".join(NETWORK_TASKS))
    for name, text in (("plan", "count the runs"), ("run", "run what has no result line yet")):
        p = sub.add_parser(name, help=text)
        p.add_argument("--tasks", required=True)
        p.add_argument("--models", default="", help="comma-separated <provider>:<name>, for example ollama:qwen3:8b")
        p.add_argument("--arms", default="", help="comma-separated; the primary arms by default")
        p.add_argument("--block", type=int, default=1, choices=[1, 2], help="of T1's questions: the first 210, or the second")
        p.add_argument("--price", action="append", help="of a paid model: <provider>:<name>=<input>,<output>, dollars per million tokens")
        if name == "plan":
            p.add_argument("--like", help="a results folder, for the tokens per run in the estimate of the dollars")
        if name == "run":
            p.add_argument("--nets", help="the folder `prepare` wrote; every task but T5 needs it")
            p.add_argument("--servers", help="for T5: the unbbayes-mcp.jar of 1.0.0 and of 1.1.0, comma-separated")
            p.add_argument("--out", required=True, help="the results folder")
            p.add_argument("--smoke", action="store_true", help="try the runner: the lines are marked as not measured")
            p.add_argument("--limit", type=int, help="with --smoke: only the first items of each task")
            p.add_argument("--tier", help="for a model the harness does not know")
            p.add_argument("--num-ctx", type=int, help="with --smoke: instead of the model's own")
            p.add_argument("--max-output", type=int, help="with --smoke: instead of the task's own")
            p.add_argument("--paid-approval", help="the link to Rommel's approval of the budget")
            p.add_argument("--max-dollars", type=float, help="the amount he approved, for everything in --out")
    p = sub.add_parser("timing", help="measure the hours and the time limit of local models, on questions outside the study")
    p.add_argument("--out", required=True, help="where timing.jsonl and its three networks go")
    p.add_argument("--models", required=True)
    args = ap.parse_args(argv)
    try:
        if args.command == "prepare":
            prepare(args.nets, args.tasks.split(","))
        elif args.command == "plan":
            plan(args)
        elif args.command == "timing":
            timing(args)
        else:
            run(args)
    except (Stop, models.RequestRefused, models.PaidCallRefused, models.ModelUnavailable, sandbox.SandboxUnavailable,
            arms.ServerGone) as e:
        sys.exit("stopped: %s" % e)


if __name__ == "__main__":
    sandbox.stop_programs_with_me()
    main()
