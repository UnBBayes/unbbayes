#!/usr/bin/env python3
"""Turns the filled Claude Desktop sheet (#1496) into results/desktop-<name>.jsonl, the same fields as the
Claude Code runs, so summarize.py reads both.

    python3 desktop_to_jsonl.py results/desktop-after.csv --name after-1.1.0 \
        --client-version 1.2.3 --model "Claude Sonnet 5.5" --server-version 1.1.0 \\
        --call-log ~/Documents/unbbayes-calls.jsonl

With --call-log (MCP 1.4.0 or later, #1981), the tool names in the sheet are compared with the calls that UnBBayes recorded,
and the prompts to look at are printed. The sheet is not changed.
"""
import argparse
import csv
import difflib
import json
import os

HERE = os.path.dirname(os.path.abspath(__file__))


def yes(value):
    return value.strip().lower() in ("y", "yes", "true", "1")


def logged_tools(path):
    """The tools in a call log, in the order they were called."""
    with open(os.path.expanduser(path), encoding="utf-8") as f:
        return [json.loads(line)["tool"] for line in f if line.strip()]


def differences(records, logged):
    """What the sheet and the log don't agree on, one line each. The sheet has no times, so the two are compared as one
    sequence: the tools of each prompt, in the sheet's order, against the calls."""
    noted = [(tool, r["prompt_id"]) for r in records for tool in r["tools"]]
    found = ["%s: the sheet says a tool was called, but has no name" % r["prompt_id"]
             for r in records if r["tool_called"] and not r["tools"]]
    matcher = difflib.SequenceMatcher(None, [tool for tool, _ in noted], logged, autojunk=False)
    for kind, a, b, c, d in matcher.get_opcodes():
        if kind != "equal":
            near = noted[min(a, len(noted) - 1)][1] if noted else "the start"
            found.append("near %s: the sheet has %s, the log has %s" % (near, ", ".join(t for t, _ in noted[a:b]) or "nothing",
                                                                        ", ".join(logged[c:d]) or "nothing"))
    return found


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("csv_file")
    ap.add_argument("--name", required=True)
    ap.add_argument("--client-version", required=True)
    ap.add_argument("--model", required=True)
    ap.add_argument("--server-version", required=True)
    ap.add_argument("--call-log", help="the server's call log of this run, to check the tool names against")
    args = ap.parse_args()
    prompts = {p["id"]: p for p in json.load(open(os.path.join(HERE, "prompts.json")))}
    out = os.path.join(HERE, "results", "desktop-%s.jsonl" % args.name)
    records = []
    with open(args.csv_file, newline="") as f, open(out, "w") as o:
        for row in csv.reader(f):
            if not row or row[0] == "prompt_id" or not row[0].strip():
                continue
            pid = row[0].strip()
            if pid not in prompts:
                raise SystemExit("unknown prompt id: " + pid)
            if len(row) < 3 or not row[2].strip():
                continue  # not run
            row += [""] * (6 - len(row))
            quoted = row[4].strip().lower()
            rec = {"model": args.model, "provider": "anthropic", "client": "claude-desktop",
                   "client_version": args.client_version, "server_version": args.server_version, "arm": "mcp",
                   "prompt_id": pid, "label": prompts[pid]["label"], "repeat": 1, "tool_called": yes(row[2]),
                   "tools": [t.strip() for t in row[3].split(",") if t.strip()],
                   "answer": row[5].strip(), "expected": prompts[pid].get("expected"),
                   "quotes_expected": None if quoted in ("", "na") else yes(quoted)}
            o.write(json.dumps(rec, ensure_ascii=False) + "\n")
            records.append(rec)
    print("wrote %d rows to %s" % (len(records), out))
    if args.call_log:
        found = differences(records, logged_tools(args.call_log))
        print("\n".join(found) if found else "the tool names match the call log")


if __name__ == "__main__":
    main()
