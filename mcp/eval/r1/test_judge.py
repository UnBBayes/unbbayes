#!/usr/bin/env python3
"""Tests of the judge step, its check cases and the script that reads mapping errors from a trace (#2853). No model is called."""
import collections
import json
import os
import sys
import tempfile
import unittest

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, HERE)
import arms  # noqa: E402
import judge  # noqa: E402
import judge_cases  # noqa: E402
import results  # noqa: E402
import runner  # noqa: E402
import test_results  # noqa: E402
import trace_mapping  # noqa: E402

QUESTION = {"states": ["low", "high"], "gold": {"target": "yield_a", "evidence": {"frost": "no", "hail": "yes"}}}
STATES = {"yield_a": ["low", "high"], "frost": ["yes", "no"], "hail": ["yes", "no"], "soil": ["dry", "wet"]}


def verdict(label):
    return arms.Reply(text=json.dumps({"class": label, "reason": "the trace says so"}))


def queried(evidence, p, target="yield_a", ok=True):
    """A tool message with a result of `query` as the server writes it."""
    out = ({"ok": True, "action": "query", "data": {"evidence": evidence, "posteriors": [{"node": target, "states": ["low", "high"],
                                                                                            "probabilities": p}]}}
           if ok else {"ok": False, "action": "query", "error": {"code": "unknown_node"}})
    return {"role": "tool", "tool_call_id": "c", "name": "query", "content": json.dumps(out)}


class Stub(arms.StubModel):
    def settings(self):
        return {"temperature": 0, "seed": 1}


class Cases(unittest.TestCase):

    def setUp(self):
        with open(judge.CASES) as f:
            self.cases = json.load(f)["cases"]

    def test_twelve_of_each_class_but_other(self):
        counts = collections.Counter(c["class"] for c in self.cases)
        self.assertEqual(counts, {c: judge_cases.PER_CLASS for c in results.TAXONOMY if c != "other"})
        self.assertGreaterEqual(min(counts.values()), 10)
        self.assertGreaterEqual(len(self.cases), 60)
        self.assertEqual(len({c["id"] for c in self.cases}), len(self.cases))
        self.assertEqual(len({c["question_id"] for c in self.cases}), len(self.cases))

    def test_a_failed_call_alone_does_not_mean_tool(self):
        repaired = collections.Counter(c["class"] for c in self.cases if c["arm"] == "mcp" and '"ok": false' in c["pieces"]["trace"])
        self.assertEqual(repaired, {"tool": 10, "mapping": 3, "numeric": 2})
        twice = [c for c in self.cases if c["class"] == "mapping" and c["pieces"]["trace"].count("Result of query:") == 2
                 and '"ok": false' not in c["pieces"]["trace"]]
        self.assertEqual(len(twice), 1)                                 # the right question, then a wrong one

    def test_no_question_or_network_of_the_study(self):
        texts = {q["text"] for q in runner.manifest("T2")["questions"]}
        for c in self.cases:
            self.assertTrue(c["question_id"].startswith("check_"))
            self.assertFalse([t for t in texts if t in c["pieces"]["question"]])

    def test_the_judge_is_not_told_the_class_or_a_path_of_this_machine(self):
        for c in self.cases:
            asked = results.judge_request(**c["pieces"])
            self.assertNotIn(c["id"], asked)
            self.assertNotIn(c["fault"] + '"', asked)
            for path in ("/Users/", "/private/", "/var/", "/home/"):
                self.assertNotIn(path, asked)


class Check(unittest.TestCase):

    def test_the_rule(self):
        rows = [{"class": c, "judge_class": c} for c in ("parse", "import", "tool", "mapping", "numeric") for _ in range(12)]
        self.assertTrue(judge.verdict(rows)["qualifies"])

        def wrong(cls, n):
            left = n
            out = []
            for r in rows:
                if r["class"] == cls and left:
                    r, left = dict(r, judge_class=None), left - 1
                out.append(r)
            return judge.verdict(out)
        self.assertTrue(wrong("mapping", 2)["qualifies"])               # 10 of 12
        self.assertFalse(wrong("mapping", 3)["qualifies"])              # 9 of 12, and 57 of 60 in all
        self.assertFalse(wrong("numeric", 3)["qualifies"])
        self.assertTrue(wrong("tool", 12)["qualifies"])                 # 48 of 60 is 80%
        self.assertFalse(judge.verdict([dict(r, judge_class="mapping") for r in rows])["qualifies"])

    def test_it_runs_once(self):
        with open(judge.CASES) as f:
            classes = [c["class"] for c in json.load(f)["cases"]]
        with tempfile.TemporaryDirectory() as d:
            r = judge.check(d, Stub([verdict(c) for c in classes]), {"model_id": "stub"}, "abc", log=lambda *a: None)
            self.assertEqual((r["right"], r["qualifies"], r["commit"]), (60, True, "abc"))
            with self.assertRaisesRegex(runner.Stop, "runs once"):
                judge.check(d, Stub([]), {}, "abc")
        with tempfile.TemporaryDirectory() as d:                        # a check that stopped halfway has shown the judge some cases
            with self.assertRaises(RuntimeError):
                judge.check(d, Stub([verdict("tool")]), {}, "abc", log=lambda *a: None)
            with open(os.path.join(d, "judge-check-rows.jsonl")) as f:
                rows = [json.loads(l) for l in f]
            self.assertEqual([(r["judge_class"], r["reason"]) for r in rows], [("tool", "the trace says so")])
            with self.assertRaisesRegex(runner.Stop, "runs once"):
                judge.check(d, Stub([]), {}, "abc")

    def test_a_reply_cut_short_or_unreadable_is_no_label(self):
        asked = dict.fromkeys(("question", "gold", "truth", "answer", "trace"), "x")
        self.assertIsNone(judge.ask(Stub([arms.Reply(text='{"class": "tool"', stop="length")]), asked)[0])
        self.assertIsNone(judge.ask(Stub(["It is a mapping error."]), asked)[0])


class Label(unittest.TestCase):

    def test_only_the_judge_that_passed_may_label(self):
        settings, who = {"temperature": 0, "seed": 1, "num_predict": 8000}, {"model_digest": "d", "provider_version": "ollama 1"}
        passed = {"qualifies": True, "provider_version": "ollama 1", "model_digest": "d", "judge_prompt_sha256": results.JUDGE_PROMPT_SHA256, "settings": dict(settings)}
        said = []
        judge.must_have_passed(json.loads(json.dumps(passed)), who, settings, said.append)
        self.assertEqual(said, [])
        judge.must_have_passed(passed, {**who, "provider_version": "ollama 2"}, settings, said.append)
        self.assertEqual(said, ["NOTE: the check was passed with ollama 1, and this is ollama 2"])
        for change, word in (({"qualifies": False}, "not passed"), ({"model_digest": "e"}, "model_digest"),
                             ({"judge_prompt_sha256": "0"}, "judge_prompt_sha256"), ({"settings": {**settings, "seed": 2}}, "settings")):
            with self.assertRaisesRegex(runner.Stop, word):
                judge.must_have_passed({**passed, **change}, who, settings)

    def test_the_wrong_lines_get_a_copy_with_the_class(self):
        item = arms.Item(id="q1", spec={}, net="", bif="", query=QUESTION["gold"], states=["low", "high"], truth=[0.3, 0.7])
        with tempfile.TemporaryDirectory() as d:
            os.mkdir(os.path.join(d, "transcripts"))
            path = os.path.join(d, "transcripts", "a.json")
            with open(path, "w") as f:
                json.dump({"messages": [{"role": "user", "content": "THE QUESTION"}, {"role": "assistant", "content": "THE PROGRAM"}],
                           "replies": [{"text": "THE PROGRAM"}], "output": "WHAT IT PRINTED"}, f)
            line = test_results.good(task="T1", arm="pgmpy-code", seed=1, item="q1", correct=False, answer=[0.5, 0.5], failure=None,
                                     sandbox="sandbox-exec/" + "0" * 64, transcript="a.json", transcript_sha256=runner.sha256_file(path))
            for key in [k for k in line if k.startswith("judge_")]:
                del line[key]
            lines = [line, dict(line, seed=2, correct=True), dict(line, seed=3, excluded="timed out"), dict(line, arm="engine", tier=results.REFERENCE_TIER)]
            with open(os.path.join(d, "T1.jsonl"), "w") as f:
                f.writelines(json.dumps(l) + "\n" for l in lines)
            model, who = Stub([verdict("numeric")]), {"model_id": "stub", "model_digest": "d", "provider_version": "ollama 1"}
            run = lambda: judge.label(d, {"T1": {"q1": item}}, model, who, log=lambda *a: None)     # noqa: E731
            self.assertEqual((run(), run()), (1, 0))                                                # what has a label is skipped
            asked = model.requests[0]["messages"][0]["content"]
            for part in ("THE QUESTION", "THE PROGRAM", "WHAT IT PRINTED", "frost = no", '{"low": 0.5, "high": 0.5}'):
                self.assertIn(part, asked)
            joined = judge.with_labels(lines, results.read_lines(os.path.join(d, "T1-judged.jsonl")))
            self.assertEqual([l.get("judge_class") for l in joined], ["numeric", None, None, None])
            with open(path, "a") as f:
                f.write(" ")
            os.remove(os.path.join(d, "T1-judged.jsonl"))
            with self.assertRaisesRegex(runner.Stop, "not the transcript"):
                run()


class TraceMapping(unittest.TestCase):

    def of(self, messages, answer=(0.2, 0.8)):
        return trace_mapping.of_run({"messages": messages}, QUESTION, list(answer) if answer else None, STATES)

    def test_the_set_up_that_gave_the_answer_counts(self):
        right, wrong = queried({"frost": "no", "hail": "yes"}, [0.2, 0.8]), queried({"frost": "no"}, [0.6, 0.4])
        self.assertEqual(self.of([right])["kind"], "exact")
        self.assertEqual(self.of([right, wrong])["mapping"], False)
        self.assertEqual(self.of([right, wrong], (0.6, 0.4)), {"mapping": True, "kind": "wrong_node", "matched": True})
        self.assertEqual(self.of([right, wrong], (0.5, 0.5))["mapping"], False)     # neither: the right set-up was there
        self.assertEqual(self.of([wrong], None)["mapping"], True)
        close = queried({"frost": "no"}, [0.205, 0.795])                            # both within the tolerance: the closest one
        self.assertEqual(self.of([right, close])["mapping"], False)

    def test_each_kind(self):
        gold = {"frost": "no", "hail": "yes"}
        self.assertEqual(self.of([queried(gold, [0.2, 0.8], target="soil")])["kind"], "wrong_target")
        self.assertEqual(self.of([queried({"frost": "yes", "hail": "yes"}, [0.2, 0.8])])["kind"], "wrong_state")
        self.assertEqual(self.of([queried({"frost": {"not": "yes"}, "hail": "yes"}, [0.2, 0.8])])["kind"], "exact")

    def test_a_failed_query_says_nothing(self):
        self.assertIsNone(self.of([queried({}, [], ok=False)])["mapping"])

    def test_scenarios_take_their_findings_from_the_call(self):
        call = {"role": "assistant", "tool_calls": [{"id": "s", "name": "query_scenarios",
                                                      "arguments": {"scenarios": [{"frost": "no", "hail": "yes"}, {"frost": "no"}]}}]}
        data = {"scenarios": [{"posteriors": [{"node": "yield_a", "probabilities": p}]} for p in ([0.2, 0.8], [0.6, 0.4])],
                "targets": [{"node": "yield_a", "states": ["low", "high"]}]}
        told = {"role": "tool", "tool_call_id": "s", "name": "query_scenarios", "content": json.dumps({"ok": True, "data": data})}
        self.assertEqual([self.of([call, told], p)["mapping"] for p in ((0.2, 0.8), (0.6, 0.4))], [False, True])

    def test_the_description(self):
        rows = [({"mapping": True}, "mapping"), ({"mapping": False}, "mapping"), ({"mapping": False}, "numeric"), ({"mapping": None}, "tool")]
        d = trace_mapping.describe(rows)
        self.assertEqual((d["runs"], d["told_by_the_trace"], d["mapping"]), (4, 3, 1))
        self.assertAlmostEqual(d["judge_agrees"], 2 / 3)


if __name__ == "__main__":
    unittest.main()
