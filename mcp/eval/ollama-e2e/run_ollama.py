#!/usr/bin/env python3
"""End-to-end check of the UnBBayes MCP server (the release zip) with a local Ollama model (issue #1013).

Ollama has no MCP client of its own, so this script is the smallest one: it starts the zip's launcher over
stdio, offers the server's tools to an Ollama model through /api/chat, runs the tool calls the model asks
for, and checks that the final answer quotes the number UnBBayes computed. No dependency beyond Python 3.9.

    python3 run_ollama.py --server <unzipped folder>/unbbayes-mcp [--model qwen3:8b] [--repeat 3]

Exit status 0 when every run passed. Nothing is sent anywhere but to the Ollama address (default localhost).
"""
import argparse
import json
import os
import re
import subprocess
import sys
import urllib.request

# P(T = yes | A = yes) in asia.net is 0.05 (the same figure tools/release/mcp/smoke-test.sh checks)
PROMPT = ("Use UnBBayes. Open the network asia.net, and tell me the probability that T is yes when A is yes. "
          "Quote the number UnBBayes gives.")
EXPECTED = re.compile(r"(?<![\d.])0?\.05(?!\d)|(?<![\d.])5(?:\.0+)?\s?%")


class McpStdio:
    """A minimal MCP client over the server's stdin and stdout (one JSON message per line)."""

    def __init__(self, command, root):
        self.proc = subprocess.Popen([command, "--root", root], stdin=subprocess.PIPE, stdout=subprocess.PIPE,
                                     stderr=subprocess.DEVNULL, text=True, bufsize=1)
        self.next_id = 0
        self.request("initialize", {"protocolVersion": "2025-06-18", "capabilities": {},
                                    "clientInfo": {"name": "ollama-e2e", "version": "1"}})
        self.send({"jsonrpc": "2.0", "method": "notifications/initialized"})

    def send(self, message):
        self.proc.stdin.write(json.dumps(message) + "\n")
        self.proc.stdin.flush()

    def request(self, method, params=None):
        self.next_id += 1
        message = {"jsonrpc": "2.0", "id": self.next_id, "method": method}
        if params is not None:
            message["params"] = params
        self.send(message)
        while True:
            line = self.proc.stdout.readline()
            if not line:
                raise RuntimeError("the server closed its output")
            reply = json.loads(line)
            if reply.get("id") == self.next_id:
                if "error" in reply:
                    raise RuntimeError(reply["error"])
                return reply["result"]

    def close(self):
        self.proc.stdin.close()
        self.proc.wait(timeout=30)


def ollama_chat(url, model, messages, tools):
    body = json.dumps({"model": model, "messages": messages, "tools": tools, "stream": False,
                       "options": {"temperature": 0}}).encode()
    request = urllib.request.Request(url + "/api/chat", body, {"Content-Type": "application/json"})
    with urllib.request.urlopen(request, timeout=600) as response:
        return json.load(response)["message"]


def one_run(args, root):
    """One conversation. Returns (passed, tools called, final answer)."""
    server = McpStdio(args.server, root)
    try:
        listed = server.request("tools/list")["tools"]
        tools = [{"type": "function", "function": {"name": t["name"], "description": t.get("description", ""),
                                                   "parameters": t["inputSchema"]}} for t in listed]
        messages = [{"role": "user", "content": PROMPT}]
        called, answer = [], ""
        for _ in range(args.max_turns):
            message = ollama_chat(args.ollama, args.model, messages, tools)
            messages.append(message)
            calls = message.get("tool_calls") or []
            if not calls:
                answer = message.get("content") or ""
                break
            for call in calls:
                name = call["function"]["name"]
                called.append(name)
                result = server.request("tools/call", {"name": name, "arguments": call["function"].get("arguments") or {}})
                text = "".join(part.get("text", "") for part in result.get("content", []))
                messages.append({"role": "tool", "tool_name": name, "content": text})
        # the answer must quote the figure, and UnBBayes must have been asked (not a guess from memory)
        passed = bool(called) and "query" in called and bool(EXPECTED.search(answer))
        return passed, called, answer
    finally:
        server.close()


def main():
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.add_argument("--server", required=True, help="the unbbayes-mcp launcher inside the unzipped release")
    parser.add_argument("--root", help="folder of networks (default: examples/bn/net of this checkout)")
    parser.add_argument("--model", default="qwen3:8b", help="an Ollama model that supports tools")
    parser.add_argument("--ollama", default=os.environ.get("OLLAMA_HOST_URL", "http://localhost:11434"))
    parser.add_argument("--repeat", type=int, default=1)
    parser.add_argument("--max-turns", type=int, default=8)
    args = parser.parse_args()
    root = args.root or os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "..", "..", "examples", "bn", "net")
    failures = 0
    for i in range(args.repeat):
        passed, called, answer = one_run(args, os.path.abspath(root))
        failures += 0 if passed else 1
        print("run %d: %s | tools: %s | answer: %s" % (i + 1, "PASS" if passed else "FAIL", " ".join(called) or "none",
                                                      " ".join(answer.split())[:200]))
    print("%s: %d of %d passed (model %s)" % ("OK" if not failures else "FAILED", args.repeat - failures, args.repeat, args.model))
    return 1 if failures else 0


if __name__ == "__main__":
    sys.exit(main())
