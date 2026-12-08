#!/usr/bin/env python3
"""A tiny read-only SQL MCP server (stdio) over one SQLite file, for the evaluation's messy-data arm.

It stands in for the connectors a chat app has to company data (a warehouse, spreadsheets): the
agent can list tables and run SELECT queries, nothing else. Standard library only.

  python3 sqlmcp.py business.db
"""

import json
import sqlite3
import sys

MAX_ROWS = 200

TOOL = {
    "name": "sql",
    "description": ("Runs one read-only SQL query (SQLite dialect) on the company's database and returns at most "
                    "%d rows. List the tables with: SELECT name, sql FROM sqlite_master WHERE type='table'. "
                    "Prefer aggregates (COUNT, GROUP BY) to reading raw rows." % MAX_ROWS),
    "inputSchema": {"type": "object", "properties": {"query": {"type": "string", "description": "One SELECT statement"}},
                    "required": ["query"]},
}


def run_query(db, query):
    """Returns {"ok", "columns", "rows", "truncated"} or {"ok": false, "error"}; only SELECT is allowed."""
    if not query.strip().lower().startswith(("select", "with")):
        return {"ok": False, "error": "only SELECT queries are allowed"}
    try:
        cur = db.execute(query)
        rows = cur.fetchmany(MAX_ROWS + 1)
        return {"ok": True, "columns": [d[0] for d in cur.description or []], "rows": rows[:MAX_ROWS],
                "truncated": len(rows) > MAX_ROWS}
    except sqlite3.Error as e:
        return {"ok": False, "error": str(e)}


def open_db(path):
    # read-only at the SQLite level too
    return sqlite3.connect("file:%s?mode=ro" % path, uri=True)


def main():
    db = open_db(sys.argv[1])
    for line in sys.stdin:
        if not line.strip():
            continue
        msg = json.loads(line)
        if "id" not in msg:
            continue  # notifications
        method, mid = msg.get("method"), msg["id"]
        if method == "initialize":
            result = {"protocolVersion": msg.get("params", {}).get("protocolVersion", "2025-06-18"),
                      "capabilities": {"tools": {"listChanged": False}},
                      "serverInfo": {"name": "company-sql", "version": "1"}}
        elif method == "tools/list":
            result = {"tools": [TOOL]}
        elif method == "tools/call":
            out = run_query(db, msg["params"].get("arguments", {}).get("query", ""))
            result = {"content": [{"type": "text", "text": json.dumps(out)}], "isError": not out["ok"]}
        elif method == "ping":
            result = {}
        else:
            sys.stdout.write(json.dumps({"jsonrpc": "2.0", "id": mid,
                                         "error": {"code": -32601, "message": "method not found"}}) + "\n")
            sys.stdout.flush()
            continue
        sys.stdout.write(json.dumps({"jsonrpc": "2.0", "id": mid, "result": result}) + "\n")
        sys.stdout.flush()


if __name__ == "__main__":
    main()
