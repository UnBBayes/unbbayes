#!/usr/bin/env python3
"""Turns the filled Claude Desktop sheet (#1496) into results/desktop-<name>.jsonl, the same fields as the
Claude Code runs, so summarize.py reads both.

    python3 desktop_to_jsonl.py results/desktop-after.csv --name after-1.1.0 \
        --client-version 1.2.3 --model "Claude Sonnet 5.5" --server-version 1.1.0
"""
import argparse
import csv
import json
import os

HERE = os.path.dirname(os.path.abspath(__file__))


def yes(value):
    return value.strip().lower() in ("y", "yes", "true", "1")


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("csv_file")
    ap.add_argument("--name", required=True)
    ap.add_argument("--client-version", required=True)
    ap.add_argument("--model", required=True)
    ap.add_argument("--server-version", required=True)
    args = ap.parse_args()
    prompts = {p["id"]: p for p in json.load(open(os.path.join(HERE, "prompts.json")))}
    out = os.path.join(HERE, "results", "desktop-%s.jsonl" % args.name)
    count = 0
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
            count += 1
    print("wrote %d rows to %s" % (count, out))


if __name__ == "__main__":
    main()
