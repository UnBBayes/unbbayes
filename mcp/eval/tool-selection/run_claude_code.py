#!/usr/bin/env python3
"""Tool-selection eval, Claude Code runner (UnBBayes#1496, also task T5 of the R1 pre-registration, #1319).

Does the client call UnBBayes when it should, and leave it alone when it shouldn't? Each prompt in prompts.json is
sent, unchanged, to a fresh headless Claude Code session in an empty folder, with all built-in tools off:

  arm no-tools  no MCP server at all (what the model does by itself)
  arm mcp       the UnBBayes MCP server is connected; the prompt does NOT tell the model to use it

One JSON line per run goes to results/<name>.jsonl (appended, resumable: a prompt already in the file for the same arm
is skipped), with: model, provider, client, client_version, server_version, arm, prompt_id, label, tool_called (a
yes/no for any UnBBayes tool), tools (their names), answer (the final text), expected, quotes_expected (does the answer
contain the computed value, as a percentage or a fraction), cost_usd, turns.

    run_claude_code.py --server DIR --model MODEL --name before-1.0.0 [--arm mcp] [--only u01,n01] [--repeat 1]

DIR is an unpacked release zip (it holds unbbayes-mcp, the launcher). Needs the `claude` command (Claude Code) logged in:
every run spends tokens, about a cent each on a small model. summarize.py turns the file into the table.
"""
import argparse, json, os, re, shutil, subprocess, sys, tempfile

HERE = os.path.dirname(os.path.abspath(__file__))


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


def run_one(prompt, arm, model, mcp_json, cwd, defer=False, skill=None):
    # defer: the MCP tools are not in the prompt but behind Claude Code's ToolSearch, as a client with many connectors
    # does it (the model sees the server's instructions and tool names, and has to ask for a tool before using it)
    cmd = ["claude", "-p", prompt, "--output-format", "stream-json", "--verbose", "--no-session-persistence",
           "--tools", ",".join(t for t, on in (("ToolSearch", defer), ("Skill", skill)) if on), "--max-turns", "12", "--permission-mode", "bypassPermissions", "--model", model]
    env = dict(os.environ, ENABLE_TOOL_SEARCH=defer) if defer else None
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
    p = subprocess.run(cmd, capture_output=True, text=True, cwd=cwd, timeout=600, env=env)
    tools, answer, cost, turns = [], "", None, None
    for line in p.stdout.splitlines():
        try:
            ev = json.loads(line)
        except ValueError:
            continue
        if ev.get("type") == "assistant":
            for block in ev.get("message", {}).get("content", []):
                if block.get("type") == "tool_use":
                    tools.append(block.get("name", ""))
        if ev.get("type") == "result":
            answer = ev.get("result", "") or ""
            cost = ev.get("total_cost_usd")
            turns = ev.get("num_turns")
    return tools, answer, cost, turns, p.returncode, p.stderr[-300:]


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--server", required=True, help="unpacked release zip folder (has unbbayes-mcp)")
    ap.add_argument("--model", required=True)
    ap.add_argument("--name", required=True, help="results/<name>.jsonl")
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
    global CHAT, EXTRA
    CHAT = args.chat
    EXTRA = args.extra_system
    prompts = json.load(open(os.path.join(HERE, "prompts.json")))
    if args.only:
        keep = set(args.only.split(","))
        prompts = [p for p in prompts if p["id"] in keep]
    client_version = subprocess.run(["claude", "--version"], capture_output=True, text=True).stdout.strip()
    srv = server_version(args.server)
    root = tempfile.mkdtemp(prefix="toolsel-nets-")
    cwd = tempfile.mkdtemp(prefix="toolsel-cwd-")
    if args.skill:
        dest = os.path.join(cwd, ".claude", "skills", os.path.basename(os.path.abspath(args.skill)))
        shutil.copytree(args.skill, dest)
    mcp_json = json.dumps({"mcpServers": {args.key: {"command": os.path.join(os.path.abspath(args.server), "unbbayes-mcp"),
                                                       "args": ["--root", root]}}})
    out = os.path.join(HERE, "results", args.name + ".jsonl")
    os.makedirs(os.path.dirname(out), exist_ok=True)
    done = set()
    if os.path.exists(out):
        for line in open(out):
            r = json.loads(line)
            done.add((r["arm"], r["prompt_id"], r.get("repeat", 1)))
    arms = ["no-tools", "mcp"] if args.arm == "both" else [args.arm]
    for arm in arms:
        for rep in range(1, args.repeat + 1):
            for pr in prompts:
                if (arm, pr["id"], rep) in done:
                    continue
                tools, answer, cost, turns, code, err = run_one(pr["prompt"], arm, args.model, mcp_json, cwd, args.defer, args.skill)
                used = [t for t in tools if t.startswith("mcp__" + args.key + "__")]
                rec = {"model": args.model, "provider": "anthropic", "client": "claude-code", "client_version": client_version,
                       "server_version": srv if arm == "mcp" else None, "arm": arm, "prompt_id": pr["id"], "label": pr["label"],
                       "repeat": rep, "tool_called": bool(used), "tools": used, "answer": answer, "expected": pr["expected"],
                       "quotes_expected": quotes(answer, pr["expected"]), "cost_usd": cost, "turns": turns, "exit": code}
                if code != 0:
                    rec["stderr"] = err
                open(out, "a").write(json.dumps(rec, ensure_ascii=False) + "\n")
                print("%s %s %s tool=%s quotes=%s" % (arm, pr["id"], pr["label"], rec["tool_called"], rec["quotes_expected"]), flush=True)


main()
