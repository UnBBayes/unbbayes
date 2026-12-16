#!/usr/bin/env python3
"""Claude Code transcript of the gallery demo (issue #1314): the question of demo_gallery.py asked to a
real Claude Code session with the UnBBayes MCP server connected. Writes the tool calls and the final
answer as Markdown, and checks that the answer quotes the engine's number.

    python3 mcp/eval/demo_gallery_claude_code.py --out transcript.md [--model MODEL]

Needs the `claude` command (logged in; one run costs a few cents) and mcp/target/unbbayes-mcp.jar. The session
runs in an empty folder with Claude Code's own tools off, so the only way to a number is the server.
"""
import argparse
import json
import os
import re
import subprocess
import sys
import tempfile

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, HERE)
import demo_gallery as dg  # noqa: E402
import run_eval  # noqa: E402

PROMPT = ("The gallery has the Insurance network (insurance.net). " + dg.QUESTION +
          " Give me the probability as a percentage.")


def main():
    ap = argparse.ArgumentParser(description=__doc__.split("\n")[0])
    ap.add_argument("--out", required=True)
    ap.add_argument("--model", default="sonnet")
    args = ap.parse_args()

    mcp_json = json.dumps({"mcpServers": {"unbbayes": {
        "command": "java", "args": ["-Djava.awt.headless=true", "-jar", run_eval.JAR, "--root", dg.GALLERY, "--read-only"]}}})
    cmd = ["claude", "-p", PROMPT, "--output-format", "stream-json", "--verbose", "--no-session-persistence",
           "--tools", "", "--max-turns", "12", "--permission-mode", "bypassPermissions", "--model", args.model,
           "--strict-mcp-config", "--mcp-config", mcp_json]
    with tempfile.TemporaryDirectory() as cwd:
        p = subprocess.run(cmd, capture_output=True, text=True, cwd=cwd, timeout=600)
    version = subprocess.run(["claude", "--version"], capture_output=True, text=True).stdout.strip()

    lines = ["# Claude Code answers a gallery question with UnBBayes\n",
             "Real run, unedited except that long tool results are cut. Client: Claude Code %s, model `%s`; "
             "UnBBayes MCP server on this computer, `--read-only`, folder `examples/gallery/bnlearn`.\n" % (version, args.model),
             "**You:** %s\n" % PROMPT]
    answer, calls = "", []
    for line in p.stdout.splitlines():
        try:
            ev = json.loads(line)
        except ValueError:
            continue
        if ev.get("type") == "assistant":
            for block in ev["message"]["content"]:
                if block.get("type") == "tool_use":
                    calls.append(block["name"])
                    lines.append("**Claude calls** `%s` `%s`\n" % (block["name"].replace("mcp__unbbayes__", ""), json.dumps(block["input"])))
                elif block.get("type") == "text" and block["text"].strip():
                    answer = block["text"].strip()
                    lines.append("**Claude:** %s\n" % answer)
        elif ev.get("type") == "user":
            content = ev["message"]["content"]
            for block in content if isinstance(content, list) else []:
                if block.get("type") == "tool_result":
                    text = block["content"] if isinstance(block["content"], str) else " ".join(
                        b.get("text", "") for b in block["content"])
                    lines.append("> result: `%s`\n" % (text if len(text) <= 400 else text[:400] + " ..."))

    expected = 100 * sum(dg.reference(dg.EVIDENCE)[0][dg.TARGET][s] for s in dg.AT_LEAST_TEN_THOUSAND)
    quoted = any(abs(float(m) - expected) <= 0.05 for m in re.findall(r"(\d+(?:\.\d+)?)\s*%", answer))
    used = any(c.startswith("mcp__unbbayes__") for c in calls)
    lines.append("## Check\n\nUnBBayes tools called: %s. The engine's number is %.2f%%; the answer quotes it: %s.\n"
                 % ("yes (%s)" % ", ".join(c.replace("mcp__unbbayes__", "") for c in calls) if used else "NO", expected, "yes" if quoted else "NO"))
    with open(args.out, "w") as f:
        f.write("\n".join(lines))
    print("\n".join(lines))
    sys.exit(0 if used and quoted else 1)


if __name__ == "__main__":
    main()
