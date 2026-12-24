#!/usr/bin/env python3
"""Tool-selection eval, Claude Code runner (UnBBayes#1496, also task T5 of the R1 pre-registration, #1319).

Does the client call UnBBayes when it should, and leave it alone when it shouldn't? Each prompt in prompts.json is
sent, unchanged, to a fresh headless Claude Code session in an empty folder, with all built-in tools off:

  arm no-tools  no MCP server at all (what the model does by itself)
  arm mcp       the UnBBayes MCP server is connected; the prompt does NOT tell the model to use it

One JSON line per run goes to results/<name>.jsonl (appended, resumable: a prompt already in the file for the same arm
is skipped), with: model, provider, client, client_version, server_version, arm, prompt_id, label, tool_called (a
yes/no for any UnBBayes tool), tools (their names), answer (the final text), expected, quotes_expected (does the answer
contain the computed value, as a percentage or a fraction), cost_usd, turns, and `options`, what else was asked of Claude Code.

A run in which the client itself failed (a timeout over 10 minutes, an error of the API, the server not connected) is run once more. If it fails
again the line has `excluded` with the reason, and no `tool_called`. If the next prompt fails twice as well, the client is down: the runner
stops and writes neither line, so both runs are done when it is started again.

    run_claude_code.py --server DIR --model MODEL --name before-1.0.0 [--arm mcp] [--only u01,n01] [--repeat 1]

    run_claude_code.py --measured --out FOLDER --server DIR --model MODEL --arm mcp [--tier frontier]

`--measured` writes result lines of R1's T5 (#2853) to FOLDER/T5-claude-code-<server>.jsonl: exactly three runs of all 30 prompts, no other option,
the frozen harness (freeze_sha), the published jar, and the fields that every R1 line has. Each server has its own command; the version of
Claude Code must be the same in both, and the analysis checks it.

DIR is an unpacked release zip (it holds unbbayes-mcp, the launcher). Needs the `claude` command (Claude Code) logged in:
every run spends tokens, about a cent each on a small model. summarize.py turns the file into the table.
"""
import argparse, datetime, hashlib, json, os, re, shutil, subprocess, sys, tempfile

HERE = os.path.dirname(os.path.abspath(__file__))
ATTEMPTS = 2                    # section 7 of R1: a failure of the client is run once more
TIMEOUT = 660                   # seconds; section 7 calls a timeout a failure of the client only over 10 minutes
SYNTHETIC = "<synthetic>"       # the "model" of a message that Claude Code wrote itself, after an error
# Claude Code reports a refusal, a reply over the output limit and a full context as errors of the API. They are what the model did, as in the harness's loop:
# not repeated, not excluded, and `failure` says so on the line.
CUT_SHORT = {"max_output_tokens": "length"}
TOO_LONG = "Prompt is too long"
KEPT = ("CLAUDE_CONFIG_DIR", "CLAUDE_CODE_OAUTH_TOKEN")
OWN_LIMIT = "error_max_turns"   # Claude Code ends such a run with an error, but the model did answer: with calls


def server_version(server_dir):
    out = subprocess.run([os.path.join(server_dir, "unbbayes-mcp"), "--help"], capture_output=True, text=True)
    jar = [f for f in os.listdir(server_dir) if f.startswith("unbbayes-mcp") and f.endswith(".jar")]
    m = re.search(r"unbbayes-mcp-(\d[^/]*?)\.jar", " ".join(jar))
    if m:
        return m.group(1)
    # the init reply carries it
    req = '{"jsonrpc":"2.0","id":1,"method":"initialize","params":{"protocolVersion":"2025-06-18","capabilities":{},"clientInfo":{"name":"v","version":"1"}}}\n'
    root = tempfile.mkdtemp()
    r = subprocess.run([os.path.join(server_dir, "unbbayes-mcp"), "--root", root], input=req, capture_output=True, text=True, timeout=60)
    return json.loads(r.stdout.splitlines()[0])["result"]["serverInfo"]["version"]


def quotes(answer, expected):
    """True if the answer contains the computed value, as a fraction or as a percentage (rounded either way)."""
    if not expected:
        return None
    v, tol = expected["value"], expected["tol"]
    nums = [float(x.replace(",", "")) for x in re.findall(r"\d+(?:[.,]\d+)?", answer.replace(" ", ""))]
    for x in nums:
        for cand in (x, x / 100.0):
            if abs(cand - v) <= tol:
                return True
    return False


CHAT = False
EXTRA = None
CHAT_PROMPT = ("You are Claude, an AI assistant made by Anthropic, talking with a person in a desktop chat app. "
               "Answer helpfully and concisely. The person may have connected tools; use them when they help.")


def clean(env):
    """The environment without what a surrounding Claude Code session set for itself, such as its effort level. The login stays."""
    return {k: v for k, v in env.items() if k in KEPT or not k.startswith(("CLAUDE", "MCP_", "ENABLE_TOOL_SEARCH"))}


def run_one(prompt, arm, model, mcp_json, cwd, defer=False, skill=None):
    # defer: the MCP tools are not in the prompt but behind Claude Code's ToolSearch, as a client with many connectors
    # does it (the model sees the server's instructions and tool names, and has to ask for a tool before using it)
    cmd = ["claude", "-p", prompt, "--output-format", "stream-json", "--verbose", "--no-session-persistence",
           "--tools", ",".join(t for t, on in (("ToolSearch", defer), ("Skill", skill)) if on), "--max-turns", "12", "--permission-mode", "bypassPermissions", "--model", model,
           # no CLAUDE.md, hook or plug-in of the person whose machine this is: the model would read them. "project" is the run's own
           # folder, where --skill puts the skill
           "--setting-sources", "project" if skill else ""]
    env = dict(clean(os.environ), DISABLE_AUTOUPDATER="1", **({"ENABLE_TOOL_SEARCH": defer} if defer else {}))     # one version for all runs
    if EXTRA:
        # what a user can add in Claude Desktop (Settings > Profile preferences, or a Project's instructions)
        cmd += ["--append-system-prompt", EXTRA]
    if CHAT:
        # a chat product's system prompt instead of Claude Code's coding one: no push towards using tools
        cmd += ["--system-prompt", CHAT_PROMPT]
    if arm == "mcp":
        cmd += ["--strict-mcp-config", "--mcp-config", mcp_json]
    else:
        cmd += ["--strict-mcp-config", "--mcp-config", '{"mcpServers":{}}']
    try:
        p = subprocess.run(cmd, capture_output=True, text=True, cwd=cwd, timeout=TIMEOUT, env=env)
    except subprocess.TimeoutExpired:
        return {**read_events(""), "exit": None, "stderr": "", "failed": "no answer from Claude Code within %d s" % TIMEOUT}
    found = {**read_events(p.stdout), "exit": p.returncode, "stderr": p.stderr[-300:]}
    return {**found, "failed": why_failed(found, list(json.loads(mcp_json).get("mcpServers", {})) if arm == "mcp" else [])}


def read_events(text):
    """What a run did, from Claude Code's stream of JSON events."""
    found = {"tools": [], "answer": "", "cost": None, "turns": None, "ended": None, "is_error": False, "served_model": None,
             "servers": {}, "failure": None}
    for line in text.splitlines():
        try:
            ev = json.loads(line)
        except ValueError:
            continue
        if ev.get("type") == "system" and ev.get("subtype") == "init":
            found["servers"] = {m.get("name"): m.get("status") for m in ev.get("mcp_servers") or []}
        if ev.get("type") == "assistant":
            model = ev.get("message", {}).get("model")
            if model and model != SYNTHETIC:
                found["served_model"] = model
            if ev.get("error") in CUT_SHORT:
                found["failure"] = CUT_SHORT[ev["error"]]
            for block in ev.get("message", {}).get("content", []):
                if block.get("type") == "tool_use":
                    found["tools"].append(block.get("name", ""))
        if ev.get("type") == "result":
            found.update(answer=ev.get("result", "") or "", cost=ev.get("total_cost_usd"), turns=ev.get("num_turns"),
                         ended=ev.get("subtype"), is_error=bool(ev.get("is_error")))
            if ev.get("stop_reason") == "refusal":
                found["failure"] = "refusal"
            elif found["is_error"] and found["answer"].startswith(TOO_LONG):
                found["failure"] = "context"
    if found["failure"]:        # the "answer" is Claude Code's own error text
        found["answer"] = ""
    return found


def why_failed(found, wanted=()):
    """Why the client failed, or None. Without this a run that never reached the model would count as "not called". Every server in
    `wanted` must be `connected`: any other status, or none, could mean that the model never saw the tools."""
    if found["ended"] is None:
        return "Claude Code ended without a result (exit %s): %s" % (found["exit"], found["stderr"])
    for name in wanted:
        if found["servers"].get(name) != "connected":
            return "the MCP server %s was not connected (%s)" % (name, found["servers"].get(name) or "not in the list")
    if found["ended"] != OWN_LIMIT and not found["failure"] and (found["is_error"] or found["exit"]):
        return "Claude Code reported an error (%s): %s" % (found["ended"], (found["answer"] or found["stderr"])[:300])
    return None


def attempt(run, log=print):
    """Runs `run()` up to ATTEMPTS times: (what the last one did, the reasons of those that failed)."""
    reasons = []
    for _ in range(ATTEMPTS):
        found = run()
        if not found["failed"]:
            break
        reasons.append(found["failed"])
        log("the client failed: %s" % found["failed"])
    return found, reasons


def record(pr, rep, arm, found, reasons, key, facts):
    """The line of one run."""
    used = [t for t in found["tools"] if t.startswith("mcp__" + key + "__")]
    line = {"provider": "anthropic", "client": "claude-code", "arm": arm, "prompt_id": pr["id"], "label": pr["label"], "repeat": rep,
            "expected": pr["expected"], "cost_usd": found["cost"], "turns": found["turns"], "exit": found["exit"], "ended": found["ended"],
            "served_model": found["served_model"], "attempts": len(reasons) + (0 if found["failed"] else 1), **facts}
    if reasons:
        line["failed_attempts"] = reasons
    if found["failed"]:
        line["excluded"] = found["failed"]
    else:
        line.update(tool_called=bool(used), tools=used, answer=found["answer"], failure=found["failure"],
                    quotes_expected=quotes(found["answer"], pr["expected"]))
    if found["exit"]:
        line["stderr"] = found["stderr"]
    if "task" in facts:         # a line of R1
        line.update(seed=rep, item=pr["id"], access_date=datetime.datetime.now(datetime.timezone.utc).date().isoformat())
    return line


def measured_facts(args, client_version, options):
    """What every line of R1 has, after the checks that a measured run needs."""
    sys.path.insert(0, os.path.join(os.path.dirname(HERE), "r1"))
    import results
    import runner
    import t5_run
    if args.only or args.defer or args.extra_system or args.skill or args.chat or args.key != "unbbayes" or args.arm == "both" or args.name:
        raise runner.Stop("a measured run has all prompts and no other option, and one arm at a time")
    if not args.out:
        raise runner.Stop("--measured needs --out, the results folder")
    tier = args.tier or runner.TIER_OF.get(args.model)
    if tier != runner.TIER_OF.get(args.model, tier) or tier not in results.CLOSED_TIERS:
        raise runner.Stop("which tier is %s in? Give --tier, one of %s" % (args.model, ", ".join(results.CLOSED_TIERS)))
    facts = {"task": "T5", "measured": True, "freeze_sha": runner.check_frozen(), "model_id": args.model, "tier": tier,
             "client_version": client_version, "options": options, "server_version": t5_run.NO_SERVER, "server_jar_sha256": None}
    if args.arm == "mcp":
        jar = os.path.join(args.server, "unbbayes-mcp.jar")
        with open(jar, "rb") as f:
            digest = hashlib.sha256(f.read()).hexdigest()
        version = "mcp-v" + server_version(args.server)
        if version not in t5_run.RELEASED or digest != t5_run.RELEASED[version]:
            raise runner.Stop("%s isn't a published jar of T5 (%s): t5_run.RELEASED has their SHA-256" % (jar, " or ".join(t5_run.RELEASED)))
        facts.update(server_version=version, server_jar_sha256=digest)
    return facts


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--server", required=True, help="unpacked release zip folder (has unbbayes-mcp)")
    ap.add_argument("--model", required=True)
    ap.add_argument("--name", help="results/<name>.jsonl")
    ap.add_argument("--measured", action="store_true", help="result lines of R1's T5, with the frozen harness")
    ap.add_argument("--out", help="with --measured: the results folder")
    ap.add_argument("--tier", help="with --measured: for a model that the harness doesn't know")
    ap.add_argument("--arm", choices=["mcp", "no-tools", "both"], default="mcp")
    ap.add_argument("--only", help="comma-separated prompt ids")
    ap.add_argument("--repeat", type=int, default=1)
    ap.add_argument("--defer", nargs="?", const="true", default=None, choices=["true", "auto"],
                    help="MCP tools behind ToolSearch: always (true), or only when they are many (auto, Claude Code's 10%% of the context)")
    ap.add_argument("--key", default="unbbayes", help="the name the client gives the server (tools are mcp__<key>__...)")
    ap.add_argument("--extra-system", help="text added to the system prompt, like a user preference or project instruction in Claude Desktop")
    ap.add_argument("--skill", help="a skill folder (with SKILL.md) put in the run's .claude/skills, with the Skill tool on")
    ap.add_argument("--chat", action="store_true", help="a chat assistant system prompt instead of Claude Code's (closer to Claude Desktop)")
    args = ap.parse_args()
    if not args.measured and not args.name:
        ap.error("--name is missing")
    global CHAT, EXTRA
    CHAT = args.chat
    EXTRA = args.extra_system
    with open(os.path.join(HERE, "prompts.json")) as f:
        prompts = json.load(f)
    if args.only:
        keep = set(args.only.split(","))
        prompts = [p for p in prompts if p["id"] in keep]
    client_version = subprocess.run(["claude", "--version"], capture_output=True, text=True).stdout.strip()
    options = {k: getattr(args, k) for k in ("defer", "key", "extra_system", "skill", "chat")}
    if args.measured:
        try:
            facts = measured_facts(args, client_version, options)
        except RuntimeError as e:
            sys.exit("stopped: %s" % e)
        out = os.path.join(args.out, "T5-claude-code-%s.jsonl" % ("no-server" if args.arm == "no-tools" else facts["server_version"]))
        args.repeat = 3
    else:
        srv = server_version(args.server)
        out = os.path.join(HERE, "results", args.name + ".jsonl")
    cwd = tempfile.mkdtemp(prefix="toolsel-cwd-")
    if args.skill:
        dest = os.path.join(cwd, ".claude", "skills", os.path.basename(os.path.abspath(args.skill)))
        shutil.copytree(args.skill, dest)

    def ask(pr, arm):           # a fresh folder per run: no run sees the networks that another one saved
        root = tempfile.mkdtemp(prefix="toolsel-nets-")
        mcp_json = json.dumps({"mcpServers": {args.key: {"command": os.path.join(os.path.abspath(args.server), "unbbayes-mcp"),
                                                         "args": ["--root", root]}}})
        try:
            return run_one(pr["prompt"], arm, args.model, mcp_json, cwd, args.defer, args.skill)
        finally:
            shutil.rmtree(root, ignore_errors=True)

    def write(rec):
        if args.measured:
            import results
            results.append_line(out, rec)
        else:
            with open(out, "a") as f:
                f.write(json.dumps(rec, ensure_ascii=False) + "\n")
    os.makedirs(os.path.dirname(out), exist_ok=True)
    done = set()
    if os.path.exists(out):
        with open(out) as f:
            before = [json.loads(line) for line in f]
        for r in before:
            if args.measured:
                changed = [k for k in facts if k not in ("model_id", "tier") and r.get(k) != facts[k]]
                if changed:
                    sys.exit("stopped: the lines of %s have another %s: use another --out" % (out, ", ".join(changed)))
            done.add((r.get("model_id", args.model), r["arm"], r["prompt_id"], r.get("repeat", 1)))
    arms = ["no-tools", "mcp"] if args.arm == "both" else [args.arm]
    waiting = None              # an excluded line, until the next run shows that the client works
    for arm in arms:
        if not args.measured:
            facts = {"model": args.model, "client_version": client_version, "server_version": srv if arm == "mcp" else None, "options": options}
        for rep in range(1, args.repeat + 1):
            for pr in prompts:
                if (args.model, arm, pr["id"], rep) in done:
                    continue
                found, reasons = attempt(lambda: ask(pr, arm))
                rec = record(pr, rep, arm, found, reasons, args.key, facts)
                if "excluded" in rec:
                    if waiting:
                        sys.exit("stopped: two runs in a row failed, and neither was counted: %s" % rec["excluded"])
                    waiting = rec
                else:
                    if waiting:
                        write(waiting)
                        waiting = None
                    write(rec)
                # the log of a measured run says that a run is done, not how it went
                shown = "excluded" if "excluded" in rec else "done" if args.measured else "tool=%s quotes=%s" % (
                    rec["tool_called"], rec["quotes_expected"])
                print("%s %s %s %s" % (arm, pr["id"], pr["label"], shown), flush=True)
    if waiting:
        write(waiting)


if __name__ == "__main__":
    main()
