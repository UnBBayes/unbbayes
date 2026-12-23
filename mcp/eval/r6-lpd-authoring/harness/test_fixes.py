#!/usr/bin/env python3
"""Tests for the post-run fixes (#2596): LPD 2 let-bound min/max comparisons, no tracebacks, the empty-script rule,
and --rescore.  Run:  python3 -I harness/test_fixes.py   (no network, no model)"""
import importlib.util
import json
import os
import sys
import unittest

sys.dont_write_bytecode = True
HERE = os.path.dirname(os.path.abspath(__file__))


def load(name, rel):
    spec = importlib.util.spec_from_file_location(name, os.path.join(HERE, rel))
    mod = importlib.util.module_from_spec(spec)
    spec.loader.exec_module(mod)
    return mod


lpd2 = load("lpd2", "lpd2/lpd2.py")
rm = load("run_models", "run_models.py")


def spec(script, child_states, parent_name, parent_states, ents):
    return {"script": script,
            "child": {"name": "Out", "args": ["g"], "vars": [{"name": "g", "type": "Site"}], "states": child_states},
            "parents": [{"name": parent_name, "args": ["h"], "vars": [{"name": "h", "type": "Item"}],
                         "states": parent_states, "instances": [[e] for e in ents]}],
            "grounding": {"Site": ["S1"], "Item": ents}, "child_binding": {"g": "S1"}}


WAVE = """let max_wave = max { WaveHeight(g) for g in Gauge }
case
  max_wave = Calm -> { None: 1 }
  max_wave = Moderate -> { None: 0.8, Advisory: 0.2 }
  max_wave = High -> { Advisory: 0.5, Watch: 0.4, Warning: 0.1 }
  otherwise -> { Watch: 0.3, Warning: 0.7 }
"""
RATE = """let min_r = min { Rating(r) for r in Rater }
let max_r = max { Rating(r) for r in Rater }
case
  (min_r <= Two) and (max_r >= Four) -> { High: 0.85, Low: 0.15 }
  (max_r <= Two) or (min_r >= Four) -> { High: 0.05, Low: 0.95 }
  otherwise -> { High: 0.3, Low: 0.7 }
"""


def wave_spec(script):
    s = spec(script, ["None", "Advisory", "Watch", "Warning"], "WaveHeight", ["Calm", "Moderate", "High", "Rough"],
             ["G1", "G2"])
    s["grounding"] = {"Site": ["S1"], "Gauge": ["G1", "G2"]}
    s["parents"][0]["vars"][0]["type"] = "Gauge"
    return s


def rate_spec(script):
    s = spec(script, ["High", "Low"], "Rating", ["One", "Two", "Three", "Four", "Five"], ["R1", "R2"])
    s["grounding"] = {"Site": ["S1"], "Rater": ["R1", "R2"]}
    s["parents"][0]["vars"][0]["type"] = "Rater"
    return s


def row(res, *states):
    for r in res["rows"]:
        if r["parents"] == list(states):
            return r["dist"]
    raise KeyError(states)


class LetBoundMinMax(unittest.TestCase):
    def test_wave_script_compiles_and_uses_state_order(self):
        res = lpd2.score(wave_spec(WAVE))
        self.assertTrue(res["ok"], res)
        self.assertEqual(row(res, "Calm", "Calm")["None"], 1)
        self.assertEqual(row(res, "Calm", "Moderate")["Advisory"], 0.2)   # max = Moderate
        self.assertEqual(row(res, "Moderate", "High")["Watch"], 0.4)       # max = High
        self.assertEqual(row(res, "Calm", "Rough")["Warning"], 0.7)        # max = Rough: otherwise

    def test_rate_script_compiles_and_uses_state_order(self):
        res = lpd2.score(rate_spec(RATE))
        self.assertTrue(res["ok"], res)
        self.assertEqual(row(res, "Two", "Four")["High"], 0.85)    # min Two, max Four
        self.assertEqual(row(res, "One", "Two")["Low"], 0.95)      # max <= Two
        self.assertEqual(row(res, "Four", "Five")["Low"], 0.95)    # min >= Four
        self.assertEqual(row(res, "Three", "Three")["High"], 0.3)  # otherwise

    def test_state_name_on_the_left_and_arithmetic_free(self):
        res = lpd2.score(wave_spec(WAVE.replace("max_wave = Calm", "Calm = max_wave")))
        self.assertTrue(res["ok"], res)
        self.assertEqual(row(res, "Calm", "Calm")["None"], 1)

    def test_wrong_state_is_a_compile_error_with_line_and_column(self):
        res = lpd2.score(wave_spec(WAVE.replace("= Moderate", "= Stormy")))
        self.assertFalse(res["ok"])
        self.assertEqual(res["stage"], "compile")
        self.assertRegex(res["diagnostics"], r"^line 4, column \d+: 'Stormy' is not a state of WaveHeight")

    def test_unknown_name_in_let_is_a_compile_error(self):
        res = lpd2.score(wave_spec("let x = Calm\ncase\n  x = Calm -> { None: 1 }\n  otherwise -> { Watch: 1 }\n"))
        self.assertFalse(res["ok"])
        self.assertEqual(res["stage"], "compile")
        self.assertRegex(res["diagnostics"], r"^line 1, column \d+: unknown name 'Calm'")

    def test_never_a_traceback(self):
        for bad in ["", "   \n", "let", "case", "{", "case\n  max_wave = Calm -> { None: 1 }\n  otherwise -> { None: 1 }",
                    "let a = 1\ncase\n  a = Calm -> { None: 1 }\n  otherwise -> { None: 1 }"]:
            res = lpd2.score(wave_spec(bad))
            self.assertFalse(res["ok"], bad)
            self.assertNotIn("Traceback", res["diagnostics"], bad)
            self.assertNotIn("\n", res["diagnostics"], bad)
            self.assertIn(res["stage"], ("parse", "compile", "eval"), bad)

    def test_unexpected_exception_in_checker_becomes_compile_error(self):
        class Boom(lpd2.Checker):
            def run(self, lets, d):
                raise IndexError("tuple index out of range")
        orig = lpd2.Checker
        lpd2.Checker = Boom
        try:
            res = lpd2.score(wave_spec(WAVE))
        finally:
            lpd2.Checker = orig
        self.assertEqual(res["ok"], False)
        self.assertEqual(res["stage"], "compile")
        self.assertNotIn("Traceback", res["diagnostics"])
        self.assertEqual(len(res["diagnostics"].splitlines()), 1)


class FakeScorer(rm.Scorer):
    """A Scorer whose harness never runs a subprocess; the answer is a function of the script."""
    def __init__(self, fn):
        self.fn = fn
        self.calls = []

    def harness(self, lang, item, script):
        self.calls.append((lang, item, script))
        return self.fn(script)


def ok_answer(script):
    return {"ok": True, "rows": []}


class EmptyScript(unittest.TestCase):
    def setUp(self):
        self.sc = FakeScorer(ok_answer)
        self.sc.tables = {"r6-01": {"child_states": [], "rows": []}}

    def test_empty_is_a_failure_in_both_languages_without_calling_the_harness(self):
        for lang in ("today", "lpd2"):
            for script in ("", " \n\t\n"):
                r = self.sc.score(lang, "r6-01", script)
                self.assertEqual((r["ok"], r["stage"], r["diagnostics"], r["equal_table"]),
                                 (False, "empty", "the reply contains no script", False))
        self.assertEqual(self.sc.calls, [])

    def test_empty_first_reply_gets_the_repair_turn_and_empty_repair_fails(self):
        class Chat(object):
            def __init__(self):
                self.n = 0
                self.last = None

            def chat(self, model, messages):
                self.n += 1
                self.last = messages
                return "", "length"
        chat = Chat()
        out = rm.converse(chat, "m", "sys", "user", self.sc, "today", "r6-01", "FIX:\n{diagnostics}")
        self.assertEqual(chat.n, 2)
        self.assertIn("the reply contains no script", chat.last[3]["content"])
        self.assertEqual(out["result_first"]["stage"], "empty")
        self.assertEqual(out["result_repair"]["stage"], "empty")
        self.assertEqual((out["m1_compiled_first"], out["m2_compiled_after_repair"]), (False, False))


def line(lang, item, script, first, repair=None, reply_first=None):
    """A stored results line. first/repair: dict(ok, stage, diagnostics) of the old verdicts."""
    def res(d):
        return {"ok": d["ok"], "stage": d["stage"], "diagnostics": d["diagnostics"], "worst_cell_diff": None,
                "equal_table": False, "wall_s": 0.1}
    rep = repair is not None
    d = {"model": "m", "digest": "ab", "lang": lang, "item": item, "expressible_today": True,
         "stop_first": "stop", "wall_s_first": 1.0, "reply_first": reply_first or "```\n%s\n```" % script,
         "script_first": script, "result_first": res(first),
         "reply_repair": "```\nREP\n```" if rep else None, "script_repair": "REP" if rep else None,
         "result_repair": res(repair) if rep else None, "wall_s_repair": 2.0 if rep else None,
         "stop_repair": "stop" if rep else None,
         "m1_compiled_first": first["ok"], "m2_compiled_after_repair": (repair or first)["ok"],
         "m3_equal_table_first": False, "m3_equal_table": False, "worst_cell_diff": None,
         "reply_chars_first": 10, "reply_chars_repair": 8 if rep else None, "wall_s_total": 3.0}
    return d


OK = {"ok": True, "stage": None, "diagnostics": None}
TRACE = {"ok": False, "stage": "harness", "diagnostics": "harness failed: Traceback ... IndexError"}


class Rescore(unittest.TestCase):
    def setUp(self):
        self.calls = []

        def chat_repair(old, diagnostics):
            self.calls.append((old["item"], diagnostics))
            return "```\nNEW REPAIR\n```", "stop", 0.5
        self.chat = chat_repair

        def fn(script):
            if script == "":
                raise AssertionError("empty must not reach the harness")
            if script == "GOOD":
                return {"ok": True, "rows": []}
            return {"ok": False, "stage": "compile", "diagnostics": "line 1, column 1: bad"}
        self.sc = FakeScorer(fn)
        self.sc.tables = {"r6-01": {"child_states": [], "rows": []}}

    def test_unchanged_first_try_is_copied_and_repair_rescored(self):
        old = line("lpd2", "r6-01", "BAD", {"ok": False, "stage": "compile", "diagnostics": "line 1, column 1: bad"},
                   repair={"ok": False, "stage": "compile", "diagnostics": "line 1, column 1: bad"})
        new = rm.rescore_line(old, self.sc, self.chat)
        self.assertEqual(self.calls, [])
        self.assertFalse(new["rescored"])
        self.assertEqual(list(new)[:len(old)], list(old))
        self.assertEqual(new["reply_repair"], old["reply_repair"])
        self.assertEqual(new["reply_first"], old["reply_first"])

    def test_unchanged_first_try_with_changed_repair_verdict(self):
        old = line("lpd2", "r6-01", "BAD", {"ok": False, "stage": "compile", "diagnostics": "line 1, column 1: bad"},
                   repair={"ok": True, "stage": None, "diagnostics": None})
        new = rm.rescore_line(old, self.sc, self.chat)
        self.assertEqual(self.calls, [])
        self.assertTrue(new["rescored"])
        self.assertFalse(new["m2_compiled_after_repair"])

    def test_accepted_empty_script_now_fails_and_gets_a_repair(self):
        old = line("today", "r6-01", "", OK, reply_first="")
        new = rm.rescore_line(old, self.sc, self.chat)
        self.assertEqual(self.calls, [("r6-01", "the reply contains no script")])
        self.assertTrue(new["rescored"])
        self.assertIn("empty", new["rescore_reason"])
        self.assertEqual(new["result_first"]["stage"], "empty")
        self.assertEqual(new["script_repair"].strip(), "NEW REPAIR")
        self.assertEqual(new["stop_repair"], "stop")
        self.assertEqual(new["wall_s_repair"], 0.5)
        self.assertEqual((new["m1_compiled_first"], new["m2_compiled_after_repair"]), (False, False))
        self.assertEqual(new["reply_chars_repair"], len("```\nNEW REPAIR\n```"))

    def test_crash_now_compiles_clears_repair(self):
        old = line("lpd2", "r6-01", "GOOD", TRACE, repair={"ok": False, "stage": "compile", "diagnostics": "x"})
        new = rm.rescore_line(old, self.sc, self.chat)
        self.assertEqual(self.calls, [])
        self.assertTrue(new["rescored"])
        for k in ("reply_repair", "script_repair", "result_repair", "wall_s_repair", "stop_repair",
                  "reply_chars_repair"):
            self.assertIsNone(new[k], k)
        self.assertEqual((new["m1_compiled_first"], new["m2_compiled_after_repair"]), (True, True))

    def test_crash_still_fails_repair_asked_again_on_new_diagnostics(self):
        old = line("lpd2", "r6-01", "BAD", TRACE, repair={"ok": False, "stage": "compile", "diagnostics": "x"})
        new = rm.rescore_line(old, self.sc, self.chat)
        self.assertEqual(self.calls, [("r6-01", "line 1, column 1: bad")])
        self.assertTrue(new["rescored"])
        self.assertEqual(new["script_repair"].strip(), "NEW REPAIR")

    def test_repair_call_is_the_normal_one(self):
        """repair_messages is what converse sends: system, user, assistant reply, repair template."""
        msgs = rm.repair_messages("S", "U", "R", "diag", "T {diagnostics}")
        self.assertEqual([m["role"] for m in msgs], ["system", "user", "assistant", "user"])
        self.assertEqual(msgs[3]["content"], "T diag")

    def test_out_must_differ_from_in(self):
        import tempfile
        with tempfile.TemporaryDirectory() as d:
            open(os.path.join(d, "results.jsonl"), "w").close()
            json.dump({"digest": "ab"}, open(os.path.join(d, "run.json"), "w"))

            class A(object):
                rescore, model, digest, host = d, "m", "ab", "127.0.0.1:1"
            with self.assertRaises(SystemExit):
                rm.rescore_main(A, os.path.realpath(d))


if __name__ == "__main__":
    unittest.main(verbosity=2)
