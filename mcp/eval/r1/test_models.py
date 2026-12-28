"""Tests for the R1 chat adapters (#2853). Run: (cd mcp/eval/r1 && python3 -m unittest -v test_models)

Every request goes to a fake server on this machine; no model is called and nothing is paid.
"""
import http.server
import json
import os
import tempfile
import threading
import unittest
from unittest import mock

import arms
import models

TOOLS = [{"type": "function", "function": {"name": "query", "description": "Asks.", "parameters": {"type": "object"}}}]


class FakeServer:
    """Answers each path with its queued (status, body) replies, the last one for good, and keeps the requests."""

    def __init__(self, routes):
        self.routes = {k: list(v) for k, v in routes.items()}
        self.requests = []
        outer = self

        class Handler(http.server.BaseHTTPRequestHandler):
            def answer(self):
                size = int(self.headers.get("Content-Length") or 0)
                body = json.loads(self.rfile.read(size)) if size else None
                outer.requests.append({"path": self.path, "body": body, "headers": dict(self.headers)})
                queue = outer.routes[self.path]
                status, reply = queue.pop(0) if len(queue) > 1 else queue[0]
                data = reply if isinstance(reply, bytes) else json.dumps(reply).encode()
                self.send_response(status)
                self.send_header("Content-Length", str(len(data)))
                self.end_headers()
                self.wfile.write(data)
            do_GET = do_POST = answer

            def log_message(self, *args):
                pass
        self.server = http.server.ThreadingHTTPServer(("127.0.0.1", 0), Handler)
        self.url = "http://127.0.0.1:%d" % self.server.server_port
        threading.Thread(target=self.server.serve_forever, kwargs={"poll_interval": 0.01}, daemon=True).start()

    def close(self):
        self.server.shutdown()
        self.server.server_close()


class WithServer(unittest.TestCase):
    def serve(self, **routes):
        server = FakeServer({"/" + k.replace("_", "/"): v for k, v in routes.items()})
        self.addCleanup(server.close)
        return server


def ollama_reply(content="", **more):
    message = {"role": "assistant", "content": content, **{k: more.pop(k) for k in ("tool_calls", "thinking") if k in more}}
    return {"message": message, "done_reason": "stop", "prompt_eval_count": 11, "eval_count": 7, **more}


class Ollama(WithServer):

    def test_the_request_pins_the_settings_and_never_drops_messages(self):
        server = self.serve(api_chat=[(200, ollama_reply("hi", thinking="hmm"))])
        reply = models.OllamaModel("m:1", seed=3, temperature=0.7, base_url=server.url).chat([{"role": "user", "content": "q"}])
        body = server.requests[0]["body"]
        self.assertEqual(body["options"], {"temperature": 0.7, "seed": 3, "num_ctx": 49152, "num_predict": 12000})
        self.assertEqual((body["truncate"], body["shift"], body["stream"]), (False, False, False))
        self.assertNotIn("tools", body)
        self.assertNotIn("think", body)                             # the model's default level, recorded by identity()
        self.assertEqual((reply.text, reply.thinking, reply.input_tokens, reply.output_tokens, reply.stop),
                         ("hi", "hmm", 11, 7, "stop"))

    def test_a_tool_loop_sends_back_the_reply_as_it_came_and_names_the_tool(self):
        call = {"function": {"name": "query", "arguments": {"node": "A"}}}
        server = self.serve(api_chat=[(200, ollama_reply(thinking="use it", tool_calls=[call])), (200, ollama_reply("done"))])
        model = models.OllamaModel("m:1", base_url=server.url)
        first = model.chat([{"role": "user", "content": "q"}], TOOLS)
        self.assertEqual(first.tool_calls, [{"id": "call_1", "name": "query", "arguments": {"node": "A"}}])
        model.chat([{"role": "user", "content": "q"},
                    {"role": "assistant", "content": "", "tool_calls": first.tool_calls, "raw": first.raw},
                    {"role": "tool", "tool_call_id": "call_1", "name": "query", "content": "{}"}], TOOLS)
        self.assertEqual(server.requests[1]["body"]["tools"], TOOLS)
        self.assertEqual(server.requests[1]["body"]["messages"][1:], [
            {"role": "assistant", "content": "", "tool_calls": [call], "thinking": "use it"},
            {"role": "tool", "tool_name": "query", "content": "{}"}])

    def test_a_reply_that_ran_out_of_room_is_a_result(self):
        too_long = {"error": "the prompt is longer than the context length currently available to the model"}
        server = self.serve(api_chat=[(200, ollama_reply("cut", done_reason="length")), (400, too_long),
                                      (500, {"error": "error parsing tool call: raw='{'"})])
        model = models.OllamaModel("m:1", base_url=server.url)
        self.assertEqual([model.chat([{"role": "user", "content": "q"}]).stop for _ in range(3)],
                         ["length", "context", "bad-tool-call"])

    def test_a_full_context_is_told_from_the_output_limit(self):
        server = self.serve(api_chat=[(200, ollama_reply("cut", done_reason="length", prompt_eval_count=80, eval_count=n))
                                      for n in (20, 10)])
        model = models.OllamaModel("m:1", num_ctx=100, max_output=10, base_url=server.url)
        self.assertEqual([model.chat([{"role": "user", "content": "q"}]).stop for _ in range(2)], ["context", "length"])

    def test_a_prompt_fits_with_a_full_reply_or_not_at_all(self):
        server = self.serve(api_chat=[(200, ollama_reply("a", prompt_eval_count=n)) for n in (90, 91)])
        model = models.OllamaModel("m:1", num_ctx=100, max_output=10, base_url=server.url)
        self.assertEqual([model.chat([{"role": "user", "content": "q"}]).fits for _ in range(2)], [True, False])

    def test_each_model_has_its_context_and_its_time_limit(self):
        with mock.patch.dict(models.TIMEOUT_OF, {"qwen3:8b": 900}):
            small, other = (models.OllamaModel(n).settings() for n in ("qwen3:8b", "gpt-oss:20b"))
        self.assertEqual((small["num_ctx"], small["timeout_s"]), (40960, 900))
        self.assertEqual((other["num_ctx"], other["timeout_s"]), (49152, 1800))

    def test_warming_loads_the_model_with_the_settings_of_the_run(self):
        server = self.serve(api_chat=[(200, ollama_reply("OK", load_duration=5, eval_duration=3))])
        model = models.OllamaModel("m:1", num_ctx=100, max_output=10, base_url=server.url)
        model.warm()
        self.assertEqual(model.chat([{"role": "user", "content": "q"}]).usage, {"load_duration": 5, "eval_duration": 3})
        warm, real = (r["body"] for r in server.requests)
        self.assertEqual(warm["options"], {**real["options"], "num_predict": 1})        # another num_ctx would load it again
        self.assertEqual(warm["keep_alive"], real["keep_alive"])

    def test_an_outage_and_a_refusal_are_told_apart(self):
        server = self.serve(api_chat=[(500, {"error": "the runner crashed"}), (400, {"error": "m does not support tools"}),
                                      (200, b"not json")])
        model = models.OllamaModel("m:1", base_url=server.url)
        ask = [{"role": "user", "content": "q"}]
        self.assertRaises(models.ModelUnavailable, model.chat, ask)
        self.assertRaises(models.RequestRefused, model.chat, ask)
        self.assertRaises(models.ModelUnavailable, model.chat, ask)

    def test_no_server_and_a_slow_server_are_outages(self):
        gone = models.OllamaModel("m:1", base_url="http://127.0.0.1:9")
        self.assertFalse(gone.healthy())
        self.assertRaises(models.ModelUnavailable, gone.chat, [{"role": "user", "content": "q"}])
        with mock.patch("urllib.request.urlopen", side_effect=TimeoutError("timed out")):
            self.assertRaises(models.ModelUnavailable, gone.chat, [{"role": "user", "content": "q"}])

    def test_the_identity_has_the_digest_the_version_and_the_thinking_level(self):
        server = self.serve(api_tags=[(200, {"models": [{"name": "m:1", "digest": "abc"},
                                                       {"name": "c", "digest": "d", "remote_host": "https://ollama.com"}]})],
                            api_version=[(200, {"version": "0.40.25"})],
                            api_show=[(200, {"capabilities": ["thinking"], "thinking": {"default": "xhigh"}}),
                                      (200, {"capabilities": ["thinking"]}), (200, {"capabilities": ["tools"]})])
        model = models.OllamaModel("m:1", base_url=server.url)
        self.assertEqual(model.identity(), {"model_id": "m:1", "model_digest": "abc", "provider_version": "ollama 0.40.25",
                                            "thinking": "xhigh"})
        self.assertEqual([model.identity()["thinking"], model.identity()["thinking"]], ["on", "none"])
        self.assertTrue(model.healthy())
        self.assertRaises(models.RequestRefused, models.OllamaModel("other", base_url=server.url).identity)
        self.assertRaises(models.PaidCallRefused, models.OllamaModel("c", base_url=server.url).identity)


CONVERSATION = [{"role": "user", "content": "q"},
                {"role": "assistant", "content": "", "tool_calls": [], "raw": "SET"},
                {"role": "tool", "tool_call_id": "t1", "name": "query", "content": "one"},
                {"role": "tool", "tool_call_id": "t2", "name": "query", "content": "two"}]


@mock.patch.dict(os.environ, {"ANTHROPIC_API_KEY": "test-key", "OPENAI_API_KEY": "test-key"})
class Vendors(WithServer):

    def conversation(self, raw):
        return [dict(m, raw=raw) if m["role"] == "assistant" else m for m in CONVERSATION]

    def test_anthropic(self):
        blocks = [{"type": "thinking", "thinking": "", "signature": "s"}, {"type": "text", "text": "I ask."},
                  {"type": "tool_use", "id": "t1", "name": "query", "input": {"a": 1}}]
        server = self.serve(v1_messages=[(200, {
            "model": "claude-x", "content": blocks, "stop_reason": "tool_use",
            "usage": {"input_tokens": 5, "cache_read_input_tokens": 100, "cache_creation_input_tokens": 20, "output_tokens": 9}})])
        reply = models.AnthropicModel("claude-x", base_url=server.url).chat(self.conversation(blocks), TOOLS)
        sent = server.requests[0]
        self.assertEqual(sent["body"]["messages"], [
            {"role": "user", "content": "q"}, {"role": "assistant", "content": blocks},
            {"role": "user", "content": [{"type": "tool_result", "tool_use_id": "t1", "content": "one"},
                                         {"type": "tool_result", "tool_use_id": "t2", "content": "two"}]}])
        self.assertEqual(sent["body"]["tools"], [{"name": "query", "description": "Asks.", "input_schema": {"type": "object"}}])
        self.assertEqual(set(sent["body"]), {"model", "max_tokens", "messages", "tools"})       # no temperature, no seed
        headers = {k.lower(): v for k, v in sent["headers"].items()}
        self.assertEqual((headers["x-api-key"], headers["anthropic-version"]), ("test-key", "2023-06-01"))
        self.assertEqual((reply.text, reply.stop, reply.input_tokens, reply.output_tokens, reply.served_model),
                         ("I ask.", "stop", 125, 9, "claude-x"))
        self.assertEqual(reply.tool_calls, [{"id": "t1", "name": "query", "arguments": {"a": 1}}])
        self.assertEqual(reply.raw, blocks)

    def test_anthropic_stops(self):
        server = self.serve(v1_messages=[(200, {"content": [], "stop_reason": r}) for r in
                                         ("max_tokens", "refusal", "model_context_window_exceeded")]
                            + [(400, {"error": {"type": "invalid_request_error", "message": "prompt is too long: 9 > 8"}})])
        model = models.AnthropicModel("claude-x", base_url=server.url)
        replies = [model.chat(self.conversation([])) for _ in range(4)]
        self.assertEqual([r.stop for r in replies], ["length", "refusal", "context", "context"])
        self.assertEqual(server.requests[0]["body"]["messages"][1]["content"], "(no reply)")

    def test_openai(self):
        items = [{"type": "reasoning", "summary": [], "encrypted_content": "e"},
                 {"type": "message", "content": [{"type": "output_text", "text": "I ask."}]},
                 {"type": "function_call", "call_id": "t1", "name": "query", "arguments": "{\"a\": 1}"},
                 {"type": "function_call", "call_id": "t2", "name": "query", "arguments": "{oops"}]
        server = self.serve(v1_responses=[(200, {"model": "gpt-x-1", "status": "completed", "output": items,
                                                 "usage": {"input_tokens": 50, "output_tokens": 6}})])
        reply = models.OpenAIModel("gpt-x", base_url=server.url).chat(self.conversation(items), TOOLS)
        body = server.requests[0]["body"]
        self.assertEqual(body["input"], [{"role": "user", "content": "q"}] + items + [
            {"type": "function_call_output", "call_id": "t1", "output": "one"},
            {"type": "function_call_output", "call_id": "t2", "output": "two"}])
        self.assertEqual(body["tools"], [{"type": "function", "name": "query", "strict": False, "description": "Asks.",
                                          "parameters": {"type": "object"}}])
        self.assertIs(body["store"], False)
        self.assertFalse({"temperature", "seed"} & set(body))
        self.assertEqual((reply.text, reply.stop, reply.input_tokens, reply.served_model), ("I ask.", "stop", 50, "gpt-x-1"))
        self.assertEqual([c["arguments"] for c in reply.tool_calls], [{"a": 1}, {"_unreadable_arguments": "{oops"}])

    def test_openai_stops(self):
        refusal = [{"type": "message", "content": [{"type": "refusal", "refusal": "No."}]}]
        server = self.serve(v1_responses=[
            (200, {"status": "incomplete", "incomplete_details": {"reason": "max_output_tokens"}, "output": []}),
            (200, {"status": "completed", "output": refusal}),
            (400, {"error": {"message": "Your input exceeds the context window of this model."}}),
            (200, {"status": "failed", "error": {"code": "server_error", "message": "sorry"}})])
        model = models.OpenAIModel("gpt-x", base_url=server.url)
        ask = [{"role": "user", "content": "q"}]
        self.assertEqual([model.chat(ask).stop for _ in range(3)], ["length", "refusal", "context"])
        self.assertRaises(models.ModelUnavailable, model.chat, ask)

    def test_an_overloaded_vendor_is_asked_again_and_a_bad_request_is_not(self):
        fine = (200, {"content": [{"type": "text", "text": "ok"}], "stop_reason": "end_turn"})
        ask = [{"role": "user", "content": "q"}]
        for replies, calls, outcome in (([(529, {}), (429, {}), fine], 3, None),
                                        ([(503, {})], models.RETRIES + 1, models.ModelUnavailable),
                                        ([(401, {"error": {"message": "bad key"}})], 1, models.RequestRefused)):
            server = self.serve(v1_messages=replies)
            model = models.AnthropicModel("claude-x", base_url=server.url, pause=0)
            if outcome:
                self.assertRaises(outcome, model.chat, ask)
            else:
                self.assertEqual(model.chat(ask).text, "ok")
            self.assertEqual(len(server.requests), calls)

    def test_nothing_is_paid_without_an_approval(self):
        ask = [{"role": "user", "content": "q"}]
        with mock.patch("urllib.request.urlopen", side_effect=AssertionError("a paid call")):
            for cls in (models.AnthropicModel, models.OpenAIModel):
                self.assertRaises(models.PaidCallRefused, cls("x").chat, ask)
                # a look-alike host is not this machine
                self.assertRaises(models.PaidCallRefused, cls("x", base_url="https://localhost.example.com").chat, ask)
                with mock.patch.dict(os.environ, {cls.key_variable: ""}):
                    self.assertRaises(models.RequestRefused, cls("x", approval="link").chat, ask)


class ArmsKeepTheRawReply(unittest.TestCase):

    def test_a_repair_round_sends_the_raw_reply_back(self):
        model = arms.StubModel([arms.Reply(text="no code", raw={"mark": 1}), "still none"])
        item = arms.Item("i", {"name": "n", "nodes": []}, None, None, {"target": "A", "evidence": {}}, ["y", "n"], [0.5, 0.5])
        with mock.patch.dict(os.environ, {"R1_SANDBOX": "off"}), tempfile.TemporaryDirectory() as d:
            arms.StdlibCode().run(item, model, d)
        self.assertEqual(model.requests[1]["messages"][1]["raw"], {"mark": 1})


if __name__ == "__main__":
    unittest.main()
