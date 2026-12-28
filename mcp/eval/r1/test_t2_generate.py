"""Tests for the R1 T2 questions and the mapping checker (#2563). Run: (cd mcp/eval/r1 && python3 -m unittest -v)"""
import collections
import json
import os
import shutil
import tempfile
import unittest

import arms
import t1_generate as t1
import t2_generate as t2

HERE = os.path.dirname(os.path.abspath(__file__))


def committed():
    with open(t2.MANIFEST) as f:
        return json.load(f)["questions"]


class Questions(unittest.TestCase):

    def test_a_hundred_questions_stratified_on_the_n20_and_n50_networks(self):
        qs = committed()
        self.assertEqual(len(qs), 100)
        self.assertEqual(len({q["id"] for q in qs}), 100)
        self.assertEqual(collections.Counter(q["type"] for q in qs), t2.TYPE_QUOTAS)
        self.assertTrue(all(q["t1_network"].startswith(("t1_n20_", "t1_n50_")) for q in qs))
        self.assertGreater(len({q["domain"] for q in qs}), 1)

    def test_the_committed_manifest_is_what_the_generator_gives(self):
        again, _ = t2.build_questions()
        self.assertEqual(again, committed())

    def test_gold_mappings_name_real_nodes_and_states_of_the_renamed_network(self):
        with open(os.path.join(HERE, "t1-manifest.json")) as f:
            manifest = json.load(f)
        twins = {}
        for q in committed():
            if q["t1_network"] not in twins:
                twins[q["t1_network"]] = t2.build_twin(manifest["seed"], q["t1_network"])
            spec, twin, labels, rename, state_map, domain = twins[q["t1_network"]]
            nodes = {x["name"]: x for x in twin["nodes"]}
            self.assertIn(q["gold"]["target"], nodes)
            self.assertEqual(q["states"], nodes[q["gold"]["target"]]["states"])
            self.assertTrue(1 <= len(q["gold"]["evidence"]) <= 5)
            for name, state in q["gold"]["evidence"].items():
                self.assertIn(state, nodes[name]["states"])
            self.assertNotIn(q["gold"]["target"], q["gold"]["evidence"])

    def test_the_twin_has_the_same_graph_and_tables_with_new_names(self):
        spec, twin, labels, rename, state_map, domain = t2.build_twin(t1.SEED, "t1_n20_w6_a")
        self.assertEqual(len(twin["nodes"]), 20)
        names = [x["name"] for x in twin["nodes"]]
        self.assertEqual(len(set(names)), 20)
        for old, new in zip(spec["nodes"], twin["nodes"]):
            self.assertEqual([rename[p] for p in old["parents"]], new["parents"])
            self.assertEqual([r["p"] for r in old["cpt"]], [r["p"] for r in new["cpt"]])
            self.assertEqual(len(old["states"]), len(new["states"]))
            self.assertTrue(new["description"].endswith("."))
            self.assertRegex(new["name"], r"^[A-Za-z0-9_]+$")
        for i, x in enumerate(spec["nodes"]):
            self.assertNotEqual(x["name"], names[i])

    def test_the_text_mentions_every_finding_and_the_target(self):
        for q in committed():
            self.assertTrue(q["text"].startswith("Suppose "))
            self.assertTrue(q["text"].endswith(")?"))
            self.assertEqual(q["text"].count(" and ") >= 1, len(q["gold"]["evidence"]) > 1)
            for s in q["states"]:
                self.assertIn(s, q["text"])


class Checker(unittest.TestCase):

    def setUp(self):
        self.q = next(q for q in committed() if len(q["gold"]["evidence"]) > 1)     # a test drops one finding
        self.gold = json.loads(json.dumps(self.q["gold"]))

    def test_the_gold_mapping_is_exact(self):
        r = t2.check_mapping(self.q, self.gold)
        self.assertEqual(r["kind"], "exact")
        self.assertTrue(r["exact"] and r["target_ok"])
        self.assertEqual((r["evidence_recall"], r["evidence_precision"], r["state_accuracy"]), (1.0, 1.0, 1.0))

    def test_case_spaces_and_underscores_do_not_matter(self):
        m = {"target": self.gold["target"].upper().replace("_", " "),
             "evidence": {n.replace("_", "").lower(): s.upper() for n, s in self.gold["evidence"].items()}}
        self.assertTrue(t2.check_mapping(self.q, m)["exact"])

    def test_wrong_target(self):
        other = [n for n in self.gold["evidence"]][0]
        m = {"target": other, "evidence": self.gold["evidence"]}
        self.assertEqual(t2.check_mapping(self.q, m)["kind"], "wrong_target")

    def test_a_missing_finding_is_a_wrong_node(self):
        m = json.loads(json.dumps(self.gold))
        dropped = sorted(m["evidence"])[0]
        del m["evidence"][dropped]
        r = t2.check_mapping(self.q, m)
        self.assertEqual(r["kind"], "wrong_node")
        self.assertAlmostEqual(r["evidence_recall"], 1 - 1 / len(self.gold["evidence"]))
        self.assertEqual(r["evidence_precision"], 1.0)

    def test_an_extra_finding_is_a_wrong_node(self):
        m = json.loads(json.dumps(self.gold))
        m["evidence"]["Invented_node"] = "yes"
        r = t2.check_mapping(self.q, m)
        self.assertEqual(r["kind"], "wrong_node")
        self.assertEqual(r["evidence_recall"], 1.0)
        self.assertLess(r["evidence_precision"], 1.0)

    def test_a_wrong_state_is_a_wrong_state(self):
        m = json.loads(json.dumps(self.gold))
        node = sorted(m["evidence"])[0]
        m["evidence"][node] = "not_a_state"
        r = t2.check_mapping(self.q, m)
        self.assertEqual(r["kind"], "wrong_state")
        self.assertLess(r["state_accuracy"], 1.0)
        self.assertEqual(r["evidence_recall"], 1.0)

    def test_unreadable_mappings(self):
        for bad in (None, "text", {"target": "x"}, {"evidence": {}}, {"target": "x", "evidence": [1]}):
            self.assertEqual(t2.check_mapping(self.q, bad)["kind"], "unreadable")

    def test_wrong_target_is_reported_before_wrong_findings(self):
        m = {"target": "nothing", "evidence": {}}
        self.assertEqual(t2.check_mapping(self.q, m)["kind"], "wrong_target")


def java_ready():
    try:
        t1.classpath()
        return shutil.which("java") is not None
    except Exception:
        return False


@unittest.skipUnless(java_ready(), "needs java with the UnBBayes libraries (UNBBAYES_EVAL_CLASSPATH)")
class OnTheRenamedNetworks(unittest.TestCase):

    def test_unbbayes_gives_the_same_answers_on_the_renamed_networks_and_the_engine_arm_uses_the_gold_mapping(self):
        out = tempfile.mkdtemp(prefix="t2-")
        try:
            only = {"t1_n20_w6_a", "t1_n20_w2_b"}
            questions = t2.generate(out, only=only, log=lambda *_: None)
            self.assertGreater(len(questions), 0)
            self.assertLess(t2.verify(out, log=lambda *_: None), 1e-5)
            item = arms.item_from_t2(out, questions[0])
            self.assertEqual(item.text, questions[0]["text"])
            work = tempfile.mkdtemp(dir=out)
            result = arms.ARMS["engine"]().run(item, None, work)
            self.assertTrue(arms.score(result, item)["correct"])
        finally:
            shutil.rmtree(out, ignore_errors=True)


if __name__ == "__main__":
    unittest.main()
