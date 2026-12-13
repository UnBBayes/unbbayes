"""Tests for run_ollama.py with a fake server and a fake model: no Ollama and no Java needed.

    python3 -m unittest discover -s mcp/eval/ollama-e2e
"""
import argparse
import unittest
from unittest import mock

import run_ollama


class FakeServer:
    def __init__(self, *_):
        self.calls = []

    def request(self, method, params=None):
        if method == "tools/list":
            return {"tools": [{"name": "open_network", "description": "d", "inputSchema": {"type": "object"}},
                              {"name": "query", "description": "d", "inputSchema": {"type": "object"}}]}
        self.calls.append(params["name"])
        return {"content": [{"type": "text", "text": "{\"ok\":true}"}]}

    def close(self):
        pass


def call(name):
    return {"tool_calls": [{"function": {"name": name, "arguments": {}}}]}


ARGS = argparse.Namespace(server="x", ollama="http://x", model="m", max_turns=5)


class RunOllamaTest(unittest.TestCase):
    def run_with(self, replies):
        with mock.patch.object(run_ollama, "McpStdio", FakeServer), \
                mock.patch.object(run_ollama, "ollama_chat", side_effect=replies):
            return run_ollama.one_run(ARGS, "/tmp")

    def test_a_run_that_queries_and_quotes_the_figure_passes(self):
        passed, called, _ = self.run_with([call("open_network"), call("query"), {"content": "It is 0.05 (5%)."}])
        self.assertTrue(passed)
        self.assertEqual(["open_network", "query"], called)

    def test_a_guess_without_the_query_fails(self):
        passed, _, _ = self.run_with([call("open_network"), {"content": "The probability is 0.5."}])
        self.assertFalse(passed)

    def test_the_right_number_without_asking_unbbayes_fails(self):
        passed, called, _ = self.run_with([{"content": "I recall 0.05."}])
        self.assertFalse(passed)
        self.assertEqual([], called)

    def test_the_figure_pattern(self):
        for good in ("0.05", ".05", "5%", "5.0 %", "P = 0.050000012"[:8]):
            self.assertTrue(run_ollama.EXPECTED.search(good), good)
        for bad in ("0.5", "0.055", "15%", "50%", "0.0512"):
            self.assertFalse(run_ollama.EXPECTED.search(bad), bad)


if __name__ == "__main__":
    unittest.main()
