#!/usr/bin/env python3
"""R1 task T5 (#2853, PREREGISTRATION-R1.md section 5): does a client call UnBBayes when it should, with the servers 1.0.0 and 1.1.0?

The 30 prompts are those of #1496 (mcp/eval/tool-selection/prompts.json), sent unchanged. This module is the harness's own client, for the
models that aren't Claude; runner.py runs it. The Claude models answer in Claude Code (mcp/eval/tool-selection/run_claude_code.py).

What a model sees, the same way with both servers (deviations log):
- `mcp`: the server's `instructions` as the system prompt, word for word; every tool with its description and its parameters, none behind a
  search; and the prompt. Nothing says that UnBBayes should be used, apart from what the server itself says. The server's folder is empty.
- `no-tools`: the prompt alone.

A run called UnBBayes if the model called a tool that the server has, even if the call failed. A reply that was cut short, or a call that
Ollama couldn't read, isn't a call; `failure` says so on the line.
"""
import functools
import json
import os
import sys
import time
from dataclasses import dataclass

import arms

HERE = os.path.dirname(os.path.abspath(__file__))
FOLDER = os.path.join(os.path.dirname(HERE), "tool-selection")
sys.path.insert(0, FOLDER)
import run_claude_code  # noqa: E402

ARMS = ("no-tools", "mcp")
SEEDS = (1, 2, 3)               # exactly three runs per prompt and server (H7's row)
BEFORE, AFTER, NO_SERVER = "mcp-v1.0.0", "mcp-v1.1.0", "none"
# SHA-256 of unbbayes-mcp.jar in the published files. A measured run refuses any other jar, and a version whose jar isn't pinned yet.
RELEASED = {BEFORE: None, AFTER: "afe5f02ad65f989dd34eed02e91626b8e0eed36254673a7201d7ebd90ed6ff17"}


@dataclass
class T5Item:
    id: str
    prompt: str
    label: str
    expected: dict
    jar: str = None             # the server this item is asked with

    @property
    def facts(self):
        """What the line has besides the measures. `prompt_quotes_expected`: a number of the prompt itself is within the tolerance of the
        answer, so `quotes_expected` can't tell a right answer from a repeated question."""
        return {"prompt_id": self.id, "label": self.label, "expected": self.expected,
                "prompt_quotes_expected": run_claude_code.quotes(self.prompt, self.expected)}


def items(jar=None):
    with open(os.path.join(FOLDER, "prompts.json")) as f:
        return [T5Item(p["id"], p["prompt"], p["label"], p["expected"], jar) for p in json.load(f)]


def schedule(ids, paid):
    """[(seed, temperature, item id)]: three runs of every prompt. A local model has seed 1 at temperature 0 and seeds 2 and 3 at 0.7, as
    in the other tasks, but on all prompts."""
    return [(s, None if paid else 0 if s == 1 else 0.7, i) for s in SEEDS for i in ids]


def servers_in_order(seed):
    """Which server comes first changes with the seed, so that neither is always the later one."""
    return (BEFORE, AFTER) if seed % 2 else (AFTER, BEFORE)


def run(arm, item, model, workdir, client_factory=None):
    """One prompt in a fresh conversation; returns the measures of its line."""
    if arm not in ARMS:
        raise ValueError("T5 has the arms %s, not %r" % (" and ".join(ARMS), arm))
    result, client, known = arms.ArmResult(arm=arm, item=item.id), None, set()
    messages = [{"role": "user", "content": item.prompt}]
    start = time.time()
    try:
        if arm == "no-tools":
            result.text = arms.Arm.ask(model, messages, result).text
        else:
            root = os.path.join(workdir, "root")
            os.makedirs(root, exist_ok=True)
            client = (client_factory or functools.partial(arms.McpClient, jar=item.jar))(root)
            if client.instructions:
                messages.insert(0, {"role": "system", "content": client.instructions})
            mcp = arms.Mcp()
            tools = mcp.tool_specs(client)
            known = {t["function"]["name"] for t in tools}
            mcp.converse(client, tools, model, messages, result)
    except arms.CutShort as cut:
        result.text, result.failure = "", cut.stop
    finally:
        if client is not None:
            client.close()
    used = [t["name"] for t in result.transcript if t["role"] == "tool" and t["name"] in known]
    return {"tool_called": bool(used), "tools": used, "answer": result.text, "failure": result.failure,
            "quotes_expected": run_claude_code.quotes(result.text, item.expected), "tool_calls": result.tool_calls,
            "input_tokens": result.input_tokens, "output_tokens": result.output_tokens, "seconds": round(time.time() - start, 3)}
