"""R1 chat adapters (#2853, PREREGISTRATION-R1.md section 4): one `chat(messages, tools)` per provider, over plain HTTP.

    model = OllamaModel("qwen3:8b", seed=1, temperature=0)
    reply = model.chat(messages, tools)             # an arms.Reply

The arms own the tool loop; an adapter only translates one request and one reply. No vendor client is used. The
harness's messages are {"role": "user" | "assistant" | "tool", "content", ...}; an assistant message also carries
`raw`, the provider's own form of that reply, which is sent back unchanged, so a model keeps its reasoning between
tool calls.

What a failure means (section 7: only harness failures are excluded, a model's failures are scored as wrong):
- ModelUnavailable: the server cannot be reached, timed out, or answers with an outage. A harness failure.
- RequestRefused: the server refuses the request (a bad key, an unknown model, a field it does not take). The harness
  is wrong, so the run must stop; it is never scored.
- A reply that ran out of room is a model result, told by `Reply.stop`: "length" (the output limit), "context" (the
  prompt does not fit), "bad-tool-call" (Ollama could not read the call the model wrote), "refusal".

The Anthropic and OpenAI adapters cost money. They refuse to call anything but this machine (the tests' fake
server) unless they are given `approval`, the link to Rommel's approval of the spend, which every result line records.
"""
import json
import os
import time
import urllib.error
import urllib.parse
import urllib.request
from http.client import HTTPException

import arms

OLLAMA_URL = "http://localhost:11434"
# The limits, the same for every arm of a model and recorded on every line (the Research lead's ruling on #2853).
NUM_CTX = 49152                  # tokens of context of a local model
NUM_CTX_OF = {"qwen3:8b": 40960}                # the most this one has
MAX_OUTPUT = 12000               # tokens per reply, reasoning included
MAX_OUTPUT_OF = {"T3": 24000}    # by task: a whole network written out takes up to 14,000 before any reasoning
TIMEOUT = 1800                   # seconds per request; section 7 calls a timeout a harness failure only over 10 minutes
# At least twice what the longest prompt and a full reply take each local model, from `runner.py timing`. A measured run
# refuses a local model that is not here: a timeout must mean that the server hangs, not that the model thinks long.
TIMEOUT_OF = {}
# The local models that answer both blocks of T1 (420 questions), as {name: 2}: those whose T1 fits in 150 hours by
# `runner.py timing`. Every other model answers the first 210 (the Research lead's ruling on #2853).
T1_BLOCKS_OF = {}
KEEP_ALIVE = "2h"                # Ollama unloads an idle model after 5 minutes, and loading it would be timed
OLLAMA_TIMES = ("load_duration", "prompt_eval_duration", "eval_duration")      # nanoseconds, from Ollama itself
RETRIES = 4                      # vendors only: a rate limit or an overloaded server is asked again, with a pause
RETRY_STATUS = (408, 409, 429, 500, 502, 503, 504, 529)


class ModelUnavailable(RuntimeError):
    """No answer from the server: an outage or a timeout, not something the model did."""


class RequestRefused(RuntimeError):
    """The server refused the request, so the harness or its settings are wrong."""

    def __init__(self, status, message):
        super().__init__("HTTP %s: %s" % (status, message))
        self.status = status
        self.message = message


class PaidCallRefused(RuntimeError):
    """A vendor adapter was asked to spend money without an approval."""


def http_json(url, body=None, headers=None, timeout=TIMEOUT):
    """POSTs JSON (GETs without a body) and returns the JSON answer. An HTTP error is a RequestRefused with its status
    (the adapter decides which ones are outages); anything that gives no answer is a ModelUnavailable."""
    request = urllib.request.Request(url, data=None if body is None else json.dumps(body).encode(),
                                     headers={"Content-Type": "application/json", **(headers or {})})
    try:
        with urllib.request.urlopen(request, timeout=timeout) as resp:
            return json.loads(resp.read())
    except urllib.error.HTTPError as e:
        with e:
            text = e.read().decode("utf-8", "replace")
        try:
            error = json.loads(text).get("error", text)
            message = error.get("message", text) if isinstance(error, dict) else str(error)
        except (ValueError, AttributeError):
            message = text
        raise RequestRefused(e.code, message[:2000])
    except (OSError, HTTPException, ValueError) as e:       # refused, reset, timed out, cut off, or not JSON
        raise ModelUnavailable("%s: %s" % (type(e).__name__, e))


def is_local(url):
    return urllib.parse.urlsplit(url).hostname in ("localhost", "127.0.0.1", "::1")


def parse_arguments(value):
    """A tool call's arguments as an object. Arguments that are not one are kept under a name no tool has, so the
    server answers with its own error and the model sees it."""
    if isinstance(value, str):
        try:
            value = json.loads(value or "{}")
        except ValueError:
            return {"_unreadable_arguments": value}
    if value is None:
        return {}
    return value if isinstance(value, dict) else {"_unreadable_arguments": value}


# ---------------------------------------------------------------- Ollama

class OllamaModel:
    provider = "ollama"
    paid = False

    def __init__(self, name, seed=1, temperature=0, num_ctx=None, max_output=MAX_OUTPUT, timeout=None, base_url=None):
        num_ctx = num_ctx or NUM_CTX_OF.get(name, NUM_CTX)
        timeout = timeout or TIMEOUT_OF.get(name, TIMEOUT)
        self.name = name
        self.base_url = (base_url or OLLAMA_URL).rstrip("/")
        self.timeout = timeout
        self.options = {"temperature": temperature, "seed": seed, "num_ctx": num_ctx, "num_predict": max_output}
        self._calls = 0

    def identity(self):
        """What pins this model on a result line: Ollama's digest and version, and the model's default thinking level."""
        entry = next((m for m in http_json(self.base_url + "/api/tags", timeout=30)["models"] if m["name"] == self.name),
                     None)
        if entry is None:
            raise RequestRefused(404, "%s is not installed in Ollama" % self.name)
        if entry.get("remote_host"):
            raise PaidCallRefused("%s runs on %s, not on this machine" % (self.name, entry["remote_host"]))
        shown = http_json(self.base_url + "/api/show", {"model": self.name}, timeout=30)
        thinks = "thinking" in (shown.get("capabilities") or [])
        return {"model_id": self.name, "model_digest": entry["digest"],
                "provider_version": "ollama " + http_json(self.base_url + "/api/version", timeout=30)["version"],
                "thinking": ((shown.get("thinking") or {}).get("default") or "on") if thinks else "none"}

    def settings(self):
        return {**self.options, "timeout_s": self.timeout}

    def healthy(self):
        try:
            http_json(self.base_url + "/api/version", timeout=10)
            return True
        except (ModelUnavailable, RequestRefused):
            return False

    def warm(self):
        """Loads the model with the settings of the run, with a request nobody scores, so that no run pays for it."""
        http_json(self.base_url + "/api/chat",
                  {"model": self.name, "messages": [{"role": "user", "content": "Reply with OK."}], "stream": False,
                   "keep_alive": KEEP_ALIVE, "options": {**self.options, "num_predict": 1}}, timeout=self.timeout)

    def unload(self):
        """Frees the model's memory, which Ollama would keep for KEEP_ALIVE."""
        http_json(self.base_url + "/api/generate", {"model": self.name, "keep_alive": 0}, timeout=60)

    @staticmethod
    def convert(messages):
        out = []
        for m in messages:
            if m["role"] == "assistant":
                out.append(m.get("raw") or {"role": "assistant", "content": m["content"]})
            elif m["role"] == "tool":
                out.append({"role": "tool", "tool_name": m["name"], "content": m["content"]})
            else:
                out.append({"role": m["role"], "content": m["content"]})
        return out

    def chat(self, messages, tools=None):
        # By default Ollama drops the oldest messages of a prompt that does not fit, and says nothing: in T4 the first
        # message holds the network. `truncate` and `shift` false make it an error instead.
        body = {"model": self.name, "messages": self.convert(messages), "stream": False, "truncate": False,
                "shift": False, "keep_alive": KEEP_ALIVE, "options": self.options}
        if tools:
            body["tools"] = tools
        try:
            answer = http_json(self.base_url + "/api/chat", body, timeout=self.timeout)
        except RequestRefused as e:
            text = e.message.lower()
            if "context length" in text or "context size" in text or "exceeds the available context" in text:
                return arms.Reply(stop="context", fits=False)
            if e.status == 500 and "tool call" in text:         # the model wrote a call Ollama cannot parse
                return arms.Reply(text="", stop="bad-tool-call")
            if e.status >= 500:
                raise ModelUnavailable(str(e))
            raise
        message = answer["message"]
        calls = []
        for call in message.get("tool_calls") or []:            # Ollama gives no ids: results are matched by order
            self._calls += 1
            calls.append({"id": "call_%d" % self._calls, "name": call["function"]["name"],
                          "arguments": parse_arguments(call["function"].get("arguments"))})
        prompt, written = answer.get("prompt_eval_count") or 0, answer.get("eval_count") or 0
        stop = answer.get("done_reason") or "stop"
        if stop == "length" and prompt + written >= self.options["num_ctx"] - 1:        # the context was full before
            stop = "context"                                                            # the output limit was reached
        return arms.Reply(text=message.get("content") or "", tool_calls=calls,
                          usage={k: answer[k] for k in OLLAMA_TIMES if k in answer},
                          fits=prompt + self.options["num_predict"] <= self.options["num_ctx"],
                          input_tokens=prompt, output_tokens=written, stop=stop,
                          thinking=message.get("thinking") or "", raw=message)


# ---------------------------------------------------------------- the two vendors

def system_text(messages):
    """The system prompt, which both vendors take outside the list of messages. Only T5 has one: the server's instructions."""
    return "\n\n".join(m["content"] for m in messages if m["role"] == "system")


class VendorModel:
    """What the paid adapters share: the approval, the key from the environment, and the retries."""
    provider = key_variable = default_url = path = None
    paid = True

    def __init__(self, name, max_output=MAX_OUTPUT, timeout=TIMEOUT, base_url=None, approval=None, pause=5.0):
        self.name = name
        self.base_url = (base_url or self.default_url).rstrip("/")
        self.max_output = max_output
        self.timeout = timeout
        self.approval = approval
        self.pause = pause

    def identity(self):
        """The vendors publish no digest; `served_model` on the line is the id the server says it used."""
        return {"model_id": self.name, "model_digest": None, "provider_version": self.api_version, "thinking": "default"}

    def settings(self):
        """Neither API takes a seed here, and current models refuse a temperature, so neither is sent."""
        return {"max_output": self.max_output, "timeout_s": self.timeout, "temperature": None, "seed_sent": False}

    def healthy(self):
        return True

    def warm(self):
        """Nothing to load: the vendor keeps its models running, and a request would cost money."""

    def post(self, body):
        if not is_local(self.base_url) and not self.approval:
            raise PaidCallRefused("%s costs money: pass the link to Rommel's approval of the budget" % self.provider)
        key = os.environ.get(self.key_variable)
        if not key:
            raise RequestRefused(401, "%s is not set" % self.key_variable)
        for attempt in range(RETRIES + 1):
            try:
                return http_json(self.base_url + self.path, body, self.headers(key), self.timeout)
            except RequestRefused as e:
                if e.status not in RETRY_STATUS:
                    raise
                if attempt == RETRIES:
                    raise ModelUnavailable(str(e))
            time.sleep(self.pause * 2 ** attempt)

    def chat(self, messages, tools=None):
        try:
            return self.read(self.post(self.body(messages, tools)))
        except RequestRefused as e:
            text = e.message.lower()
            if e.status in (400, 413) and ("prompt is too long" in text or "context window" in text
                                           or "context length" in text or "request_too_large" in text):
                return arms.Reply(stop="context")
            raise


class AnthropicModel(VendorModel):
    """The Messages API. Thinking stays at the model's default, and thinking blocks go back unchanged."""
    provider, key_variable = "anthropic", "ANTHROPIC_API_KEY"
    default_url, path, api_version = "https://api.anthropic.com", "/v1/messages", "2023-06-01"
    STOPS = {"end_turn": "stop", "stop_sequence": "stop", "tool_use": "stop", "max_tokens": "length",
             "model_context_window_exceeded": "context"}

    def headers(self, key):
        return {"x-api-key": key, "anthropic-version": self.api_version}

    def body(self, messages, tools):
        turns = []
        for m in messages:
            if m["role"] == "assistant":
                # the API refuses an empty assistant turn, which a reply without any block would make
                turns.append({"role": "assistant", "content": m.get("raw") or m["content"] or "(no reply)"})
            elif m["role"] == "tool":
                block = {"type": "tool_result", "tool_use_id": m["tool_call_id"], "content": m["content"]}
                if turns and turns[-1]["role"] == "user" and isinstance(turns[-1]["content"], list):
                    turns[-1]["content"].append(block)          # all results of one reply go in one user turn
                else:
                    turns.append({"role": "user", "content": [block]})
            elif m["role"] != "system":
                turns.append({"role": "user", "content": m["content"]})
        body = {"model": self.name, "max_tokens": self.max_output, "messages": turns}
        if system_text(messages):
            body["system"] = system_text(messages)
        if tools:
            body["tools"] = [{"name": t["function"]["name"], "description": t["function"]["description"],
                              "input_schema": t["function"]["parameters"]} for t in tools]
        return body

    def read(self, answer):
        blocks = answer.get("content") or []
        usage = answer.get("usage") or {}
        cached, written = (usage.get(k) or 0 for k in ("cache_read_input_tokens", "cache_creation_input_tokens"))
        reason = answer.get("stop_reason")
        return arms.Reply(
            text="".join(b["text"] for b in blocks if b["type"] == "text"),
            tool_calls=[{"id": b["id"], "name": b["name"], "arguments": parse_arguments(b.get("input"))}
                        for b in blocks if b["type"] == "tool_use"],
            input_tokens=(usage.get("input_tokens") or 0) + cached + written, output_tokens=usage.get("output_tokens") or 0,
            stop=self.STOPS.get(reason, reason or "stop"),
            thinking="\n".join(b.get("thinking") or "" for b in blocks if b["type"] == "thinking").strip(),
            raw=blocks, served_model=answer.get("model"), usage=usage)


class OpenAIModel(VendorModel):
    """The Responses API, without stored state: every output item, reasoning included, goes back in order."""
    provider, key_variable = "openai", "OPENAI_API_KEY"
    default_url, path, api_version = "https://api.openai.com", "/v1/responses", "v1/responses"

    def headers(self, key):
        return {"Authorization": "Bearer " + key}

    def body(self, messages, tools):
        items = []
        for m in messages:
            if m["role"] == "assistant":
                if m.get("raw"):
                    items.extend(m["raw"])
                else:
                    items.append({"role": "assistant", "content": m["content"]})
            elif m["role"] == "tool":
                items.append({"type": "function_call_output", "call_id": m["tool_call_id"], "output": m["content"]})
            elif m["role"] != "system":
                items.append({"role": "user", "content": m["content"]})
        body = {"model": self.name, "input": items, "store": False, "include": ["reasoning.encrypted_content"],
                "max_output_tokens": self.max_output}
        if system_text(messages):
            body["instructions"] = system_text(messages)
        if tools:
            # strict would need every parameter to be required, which the server's schemas are not
            body["tools"] = [{"type": "function", "name": t["function"]["name"], "strict": False,
                              "description": t["function"]["description"], "parameters": t["function"]["parameters"]}
                             for t in tools]
        return body

    def read(self, answer):
        if answer.get("status") == "failed":
            error = answer.get("error") or {}
            if error.get("code") == "context_length_exceeded":
                return arms.Reply(stop="context")
            raise ModelUnavailable("the response failed: %s" % (error.get("message") or error))
        items = answer.get("output") or []
        parts = [p for i in items if i["type"] == "message" for p in i.get("content") or []]
        usage = answer.get("usage") or {}
        stop = "stop"
        if answer.get("status") == "incomplete":
            reason = (answer.get("incomplete_details") or {}).get("reason")
            stop = "length" if reason == "max_output_tokens" else str(reason)
        elif any(p["type"] == "refusal" for p in parts):
            stop = "refusal"
        return arms.Reply(
            text="".join(p.get("text") or p.get("refusal") or "" for p in parts),
            tool_calls=[{"id": i["call_id"], "name": i["name"], "arguments": parse_arguments(i.get("arguments"))}
                        for i in items if i["type"] == "function_call"],
            input_tokens=usage.get("input_tokens") or 0, output_tokens=usage.get("output_tokens") or 0, stop=stop,
            thinking="\n".join(s.get("text") or "" for i in items if i["type"] == "reasoning"
                               for s in i.get("summary") or []).strip(),
            raw=items, served_model=answer.get("model"), usage=usage)


PROVIDERS = {cls.provider: cls for cls in (OllamaModel, AnthropicModel, OpenAIModel)}
