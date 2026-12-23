#!/usr/bin/env python3
"""Test of run_models.py against a fake Ollama on localhost.  Run:  python3 -I harness/test_run_models.py

The fake answers from references/ (it may read them) and prints no table values. Per item:
  r6-01  first reply does not parse, the repair reply is the reference script   -> M1 no, M2 yes, M3 yes
  r6-02  every reply is broken                                                    -> M1 no, M2 no,  M3 no
  r6-03  compiles first time but two numbers are swapped                          -> M1 yes, M2 yes, M3 no
  r6-28  the reference script                                                     -> M1 yes, M2 yes, M3 yes
"""
import json
import os
import re
import subprocess
import sys
import tempfile
import threading
import unittest
from http.server import BaseHTTPRequestHandler, HTTPServer

sys.dont_write_bytecode = True
HERE = os.path.dirname(os.path.abspath(__file__))
BASE = os.path.dirname(HERE)
RUNNER = os.path.join(HERE, "run_models.py")
DIGEST = "ab" * 32
ITEMS = ["r6-01", "r6-02", "r6-03", "r6-28"]


def read(p):
    return open(os.path.join(BASE, p), encoding="utf-8").read()


DESC = {i["id"]: i["description"] for i in json.load(open(os.path.join(BASE, "items", "descriptions.json")))}
SCRIPTS = {"today": json.load(open(os.path.join(BASE, "references", "scripts_today.json"))),
           "lpd2": json.load(open(os.path.join(BASE, "references", "scripts_lpd2.json")))}
SYSTEMS = {read("prompts/system_today.md"): "today", read("prompts/system_lpd2.md"): "lpd2"}
BROKEN = "this is not ((a script"


def rl(p):
    with open(p) as f:
        return f.readlines()


def swapped(script):
    nums = re.findall(r"\d*\.\d+", script)
    a = nums[0]
    b = next(n for n in nums if float(n) != float(a))
    return script.replace(a, "@@").replace(b, a).replace("@@", b, 1)


class Fake(BaseHTTPRequestHandler):
    log = []

    def log_message(self, *a):
        pass

    def _send(self, obj):
        data = json.dumps(obj).encode()
        self.send_response(200)
        self.send_header("Content-Type", "application/json")
        self.send_header("Content-Length", str(len(data)))
        self.end_headers()
        self.wfile.write(data)

    def do_GET(self):
        if self.path == "/api/version":
            self._send({"version": "0.0-fake"})
        elif self.path == "/api/tags":
            self._send({"models": [{"name": "fake:1b", "model": "fake:1b", "digest": DIGEST}]})
        else:
            self.send_error(404)

    def do_POST(self):
        body = json.loads(self.rfile.read(int(self.headers["Content-Length"])))
        Fake.log.append(body)
        msgs = body["messages"]
        lang = SYSTEMS[msgs[0]["content"]]
        item = next(i for i, d in DESC.items() if d in msgs[1]["content"])
        repair = len(msgs) > 2
        ref = SCRIPTS[lang][item]
        if ref is None:
            ref = SCRIPTS["lpd2"][item]
        if item == "r6-01":
            text = ref if repair else BROKEN
        elif item == "r6-02":
            text = BROKEN
        elif item == "r6-03":
            text = swapped(ref)
        else:
            text = ref
        self._send({"message": {"role": "assistant", "content": "Here it is:\n```\n%s\n```\n" % text}})


class RunnerTest(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.srv = HTTPServer(("127.0.0.1", 0), Fake)
        cls.port = cls.srv.server_address[1]
        threading.Thread(target=cls.srv.serve_forever, daemon=True).start()

    @classmethod
    def tearDownClass(cls):
        cls.srv.shutdown()

    def run_runner(self, out, *extra, digest=DIGEST):
        cmd = [sys.executable, "-I", RUNNER, "--model", "fake:1b", "--digest", digest, "--lang", "both",
               "--items", ",".join(ITEMS), "--out", out, "--host", "127.0.0.1:%d" % self.port] + list(extra)
        return subprocess.run(cmd, capture_output=True, text=True)

    def test_full_run_and_resume(self):
        Fake.log.clear()
        with tempfile.TemporaryDirectory() as out:
            r = self.run_runner(out)
            self.assertEqual(r.returncode, 0, r.stderr)
            with open(os.path.join(out, "results.jsonl")) as f:
                lines = [json.loads(x) for x in f]
            self.assertEqual([(x["lang"], x["item"]) for x in lines],
                             [(l, i) for l in ("today", "lpd2") for i in ITEMS])
            for x in lines:
                got = (x["m1_compiled_first"], x["m2_compiled_after_repair"], x["m3_equal_table"])
                want = {"r6-01": (False, True, True), "r6-02": (False, False, False),
                        "r6-03": (True, True, False), "r6-28": (True, True, True)}[x["item"]]
                self.assertEqual(got, want, (x["lang"], x["item"]))
                self.assertEqual(x["digest"], DIGEST)
                self.assertEqual(x["reply_repair"] is not None, x["item"] in ("r6-01", "r6-02"))
                self.assertFalse(x["m3_equal_table_first"] and x["item"] == "r6-01")
                if x["item"] == "r6-02":
                    self.assertEqual(x["result_repair"]["stage"], "parse")
                    self.assertIsNone(x["worst_cell_diff"])
                if x["item"] == "r6-03":
                    self.assertGreater(x["worst_cell_diff"], 1e-6)
            with open(os.path.join(out, "run.json")) as f:
                run = json.load(f)
            self.assertTrue(run["prompts_sha256sums_ok"])
            self.assertEqual(run["ollama_version"], "0.0-fake")
            self.assertTrue(run["ended"] and run["git_commit"])
            # conversation shape: system, user; the repair adds assistant + user (the repair template + diagnostics)
            for b in Fake.log:
                self.assertEqual(b["options"], {"temperature": 0, "seed": 1, "num_predict": 8192})
                self.assertFalse(b["stream"])
            repairs = [b for b in Fake.log if len(b["messages"]) == 4]
            self.assertEqual(len(repairs), 4)   # r6-01 and r6-02, in two languages
            self.assertTrue(repairs[0]["messages"][3]["content"].startswith("The script did not compile."))
            self.assertEqual(len(Fake.log), 8 + 4)
            # resume: nothing more is asked
            n = len(Fake.log)
            self.assertNotEqual(self.run_runner(out).returncode, 0)          # exists, no --resume
            self.assertEqual(self.run_runner(out, "--resume").returncode, 0)
            self.assertEqual(len(Fake.log), n)
            self.assertEqual(len(rl(os.path.join(out, "results.jsonl"))), 8)

    def test_resume_after_partial(self):
        with tempfile.TemporaryDirectory() as out:
            self.assertEqual(self.run_runner(out).returncode, 0)
            p = os.path.join(out, "results.jsonl")
            lines = rl(p)
            with open(p, "w") as f:
                f.writelines(lines[:5])
            Fake.log.clear()
            self.assertEqual(self.run_runner(out, "--resume").returncode, 0)
            self.assertEqual(len(rl(p)), 8)
            self.assertEqual(len(Fake.log), 3 + 1)   # r6-02 (first reply and repair), r6-03, r6-28 of LPD 2

    def test_refusals(self):
        with tempfile.TemporaryDirectory() as out:
            r = self.run_runner(out, digest="cd" * 32)
            self.assertNotEqual(r.returncode, 0)
            self.assertIn("digest", r.stderr)
            self.assertFalse(os.path.exists(os.path.join(out, "results.jsonl")))
        r = self.run_runner(os.path.join(BASE, "harness", "_not_allowed_out"))
        self.assertNotEqual(r.returncode, 0)
        self.assertIn("inside the repository", r.stderr)
        self.assertFalse(os.path.exists(os.path.join(BASE, "harness", "_not_allowed_out")))


if __name__ == "__main__":
    unittest.main(verbosity=2)


class TimeoutIsScoredNotFatal(unittest.TestCase):
    """PROTOCOL §10, deviation 2: a call past the timeout gives an empty reply marked "timeout", not an abort."""

    def test_timeout_returns_empty_reply(self):
        import http.server
        import threading
        import time as _t

        class Slow(http.server.BaseHTTPRequestHandler):
            def do_POST(self):
                _t.sleep(2)
                try:
                    self.send_response(200)
                    self.end_headers()
                except OSError:
                    pass

            def log_message(self, *a):
                pass

        import importlib.util
        spec = importlib.util.spec_from_file_location("run_models", RUNNER)
        run_models = importlib.util.module_from_spec(spec)
        spec.loader.exec_module(run_models)
        srv = http.server.ThreadingHTTPServer(("127.0.0.1", 0), Slow)
        threading.Thread(target=srv.serve_forever, daemon=True).start()
        old = run_models.CALL_TIMEOUT_S
        run_models.CALL_TIMEOUT_S = 0.5
        try:
            reply, stop = run_models.Ollama("127.0.0.1:%d" % srv.server_address[1]).chat("m", [])
        finally:
            run_models.CALL_TIMEOUT_S = old
            srv.shutdown()
        self.assertEqual((reply, stop), ("", "timeout"))
