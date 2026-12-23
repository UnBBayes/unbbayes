"""Tests for the R1 T3 twins and references (#2564, #2632). Run: (cd mcp/eval/r1 && python3 -m unittest -v)

The pure tests use a small hand-made network and the committed manifest. The tests on the real Asia and Alarm
need Java with the UnBBayes libraries (UNBBAYES_EVAL_CLASSPATH); they skip without it. Child and Insurance are
downloaded from bnlearn only by `t3_generate.py generate`, never by a test.
"""
import json
import os
import re
import shutil
import tempfile
import unittest

import t1_generate as t1
import t3_generate as t3

HERE = os.path.dirname(os.path.abspath(__file__))


def toy():
    """Four nodes: Rain and Sprinkler raise Wet (ordered low < high), Cold lowers Wet; Mood depends on Wet in a
    non-monotone way (its middle state is likelier when Wet is the middle one)."""
    def row(given, p):
        return {"given": given, "p": p}
    return {"name": "toy", "nodes": [
        {"name": "Rain", "description": "it rains", "states": ["no", "yes"], "parents": [], "cpt": [row({}, [0.7, 0.3])]},
        {"name": "Cold", "description": "it is cold", "states": ["no", "yes"], "parents": [], "cpt": [row({}, [0.6, 0.4])]},
        {"name": "Wet", "description": "the grass is wet", "states": ["dry", "damp", "soaked"],
         "parents": ["Rain", "Cold"], "cpt": [
             row({"Rain": "no", "Cold": "no"}, [0.7, 0.2, 0.1]), row({"Rain": "no", "Cold": "yes"}, [0.8, 0.15, 0.05]),
             row({"Rain": "yes", "Cold": "no"}, [0.2, 0.3, 0.5]), row({"Rain": "yes", "Cold": "yes"}, [0.3, 0.4, 0.3])]},
        {"name": "Mood", "description": "the gardener's mood", "states": ["bad", "ok", "good"], "parents": ["Wet"], "cpt": [
            row({"Wet": "dry"}, [0.3, 0.2, 0.5]), row({"Wet": "damp"}, [0.1, 0.8, 0.1]),
            row({"Wet": "soaked"}, [0.5, 0.2, 0.3])]}]}


def java_ready():
    try:
        t1.classpath()
        return shutil.which("java") is not None
    except Exception:
        return False


def manifest():
    with open(t3.MANIFEST) as f:
        return json.load(f)


class Influence(unittest.TestCase):

    def test_signs_of_the_toy_network(self):
        signs = t3.influences(toy())
        self.assertEqual(signs[("Rain", "Wet")], "+")
        self.assertEqual(signs[("Cold", "Wet")], "-")
        self.assertEqual(signs[("Wet", "Mood")], "?")

    def test_an_arc_with_no_effect_is_zero(self):
        spec = toy()
        spec["nodes"][3]["cpt"] = [{"given": {"Wet": s}, "p": [0.3, 0.3, 0.4]} for s in ("dry", "damp", "soaked")]
        self.assertEqual(t3.influences(spec)[("Wet", "Mood")], "0")

    def test_round_row_sums_to_one_with_no_zero(self):
        for w in ([1, 2, 3], [1e-9, 1, 1], [5, 5], [0.3333, 0.3333, 0.3334, 1e-12]):
            row = t3.round_row(w)
            self.assertAlmostEqual(sum(row), 1.0, places=9)
            self.assertGreater(min(row), 0)


class Twins(unittest.TestCase):

    def check_same_structure(self, original, twin):
        self.assertEqual(t3.structure(original), t3.structure(twin))
        self.assertEqual([x["description"] for x in original["nodes"]], [x["description"] for x in twin["nodes"]])
        for a, b in zip(original["nodes"], twin["nodes"]):
            self.assertEqual([r["given"] for r in a["cpt"]], [r["given"] for r in b["cpt"]])
            for r in b["cpt"]:
                self.assertAlmostEqual(sum(r["p"]), 1.0, places=9)
                self.assertGreater(min(r["p"]), 0)

    def test_random_twin_keeps_the_structure_and_redraws_every_table(self):
        spec = toy()
        twin = t3.random_twin(spec, 5)
        self.check_same_structure(spec, twin)
        for a, b in zip(spec["nodes"], twin["nodes"]):
            for r, s in zip(a["cpt"], b["cpt"]):
                self.assertNotEqual(r["p"], s["p"])

    def test_plausible_twin_keeps_the_structure_and_the_signs(self):
        spec = toy()
        twin = t3.plausible_twin(spec, 5)
        self.check_same_structure(spec, twin)
        before, after = t3.influences(spec), t3.influences(twin)
        for edge, sign in before.items():
            if sign in ("+", "-"):
                self.assertEqual(after[edge], sign, edge)
        for a, b in zip(spec["nodes"], twin["nodes"]):
            for r, s in zip(a["cpt"], b["cpt"]):
                self.assertNotEqual(r["p"], s["p"])

    def test_plausible_signs_hold_for_many_seeds(self):
        spec = toy()
        for seed in range(40):
            after = t3.influences(t3.plausible_twin(spec, seed))
            self.assertEqual(after[("Rain", "Wet")], "+")
            self.assertEqual(after[("Cold", "Wet")], "-")

    def test_renamed_twin_keeps_graph_states_and_tables_and_changes_every_name(self):
        spec = toy()
        twin, rename = t3.renamed_twin(spec, "a harbour", 5)
        self.assertEqual(len(set(rename.values())), 4)
        for a, b in zip(spec["nodes"], twin["nodes"]):
            self.assertEqual(b["name"], rename[a["name"]])
            self.assertEqual(a["states"], b["states"])
            self.assertEqual([rename[p] for p in a["parents"]], b["parents"])
            self.assertEqual([r["p"] for r in a["cpt"]], [r["p"] for r in b["cpt"]])
            self.assertEqual([{rename[p]: s for p, s in r["given"].items()} for r in a["cpt"]],
                             [r["given"] for r in b["cpt"]])
            self.assertRegex(b["name"], r"^[A-Za-z0-9_]+$")
            self.assertNotEqual(a["description"], b["description"])
            self.assertIn("harbour", b["description"])
        # the same joint distribution, so the same answers: signs carry over by name
        old, new = t3.influences(spec), t3.influences(twin)
        self.assertEqual({(rename[p], rename[c]): s for (p, c), s in old.items()}, new)

    def test_nothing_of_the_original_names_is_left_in_the_renamed_twin(self):
        spec = toy()
        twin, _ = t3.renamed_twin(spec, "a vineyard", 1)
        text = json.dumps([[x["name"], x["description"]] for x in twin["nodes"]]).lower()
        for x in spec["nodes"]:
            self.assertNotIn(x["name"].lower(), re.findall(r"[a-z]+", text))

    def test_anonymized_twin_keeps_graph_states_and_tables_and_says_nothing_else(self):
        spec = toy()
        twin, rename = t3.anonymized_twin(spec)
        self.assertEqual(rename, {"Rain": "V1", "Cold": "V2", "Wet": "V3", "Mood": "V4"})
        for a, b in zip(spec["nodes"], twin["nodes"]):
            self.assertEqual((b["name"], b["description"]), (rename[a["name"]], ""))
            self.assertEqual(a["states"], b["states"])
            self.assertEqual([rename[p] for p in a["parents"]], b["parents"])
            self.assertEqual([r["p"] for r in a["cpt"]], [r["p"] for r in b["cpt"]])
            self.assertEqual([{rename[p]: s for p, s in r["given"].items()} for r in a["cpt"]],
                             [r["given"] for r in b["cpt"]])
        text = json.dumps(twin["nodes"])
        for x in spec["nodes"]:
            self.assertNotIn(x["name"], text)
            self.assertNotIn(x["description"], text)

    def test_every_twin_is_deterministic_and_the_seed_matters(self):
        spec = toy()
        for make in (t3.random_twin, t3.plausible_twin, lambda s, seed: t3.renamed_twin(s, "a harbour", seed)[0]):
            self.assertEqual(make(spec, 3), make(spec, 3))
            self.assertNotEqual(make(spec, 3), make(spec, 4))

    def test_the_four_domains_have_enough_names_for_the_largest_network(self):
        for domain in t3.RENAMED_DOMAIN.values():
            entities, attributes = t3.DOMAIN_WORDS[domain]
            self.assertGreaterEqual(len(entities) * len(attributes), 37)


class QuerySelection(unittest.TestCase):

    def ans(self, p):
        return None if p is None else {"states": ["a", "b"], "p": [p, 1 - p]}

    def test_a_query_must_be_usable_under_every_version(self):
        per_version = {"original": [self.ans(0.5), self.ans(0.5), self.ans(0.5), self.ans(0.5)],
                       "random": [self.ans(0.4), self.ans(0.999), self.ans(0.4), self.ans(0.3)],
                       "plausible": [self.ans(0.4), self.ans(0.4), None, self.ans(0.3)],
                       "renamed": [self.ans(0.5)] * 4}
        self.assertEqual(t3.select_queries(per_version, 8), [0, 3])      # 1: near-certain in a twin; 2: impossible in one
        self.assertEqual(t3.select_queries(per_version, 1), [0])

    def test_the_bound_is_inclusive_and_symmetric(self):
        per_version = {"original": [self.ans(0.995), self.ans(0.005), self.ans(0.9951)]}
        self.assertEqual(t3.select_queries(per_version, 8), [0, 1])

    def test_zeros_are_impossible_evidence(self):
        """UnBBayes answered P(B | T=yes, E=no) on Asia, where E is "T or L", with [0, 0], not null."""
        zeros = {"states": ["a", "b"], "p": [0, 0]}
        self.assertFalse(t3.possible(zeros))
        self.assertFalse(t3.possible(None))
        self.assertTrue(t3.possible({"states": ["a", "b"], "p": [0.50000006, 0.50000006]}))      # 32-bit tables
        self.assertEqual(t3.select_queries({"original": [zeros, self.ans(0.5)]}, 8), [1])

    def test_a_renamed_query_is_mapped_and_the_others_are_not(self):
        q = {"target": "A", "evidence": {"B": "x"}}
        rename = {"A": "pump_noise", "B": "valve_wear"}
        self.assertEqual(t3.rename_query(q, rename), {"target": "pump_noise", "evidence": {"valve_wear": "x"}})
        self.assertEqual(t3.rename_query(q), q)


class References(unittest.TestCase):

    QUERIES = [{"states": ["a", "b"], "truth": [0.9, 0.1]}, {"states": ["a", "b", "c", "d"], "truth": [0.25] * 4}]

    def test_uniform_and_original_are_scored_on_the_versions_own_truths(self):
        got = t3.references(self.QUERIES, [[0.8, 0.2], [0.25] * 4])
        self.assertEqual(got["uniform"]["errors"], [0.4, 0.0])
        self.assertAlmostEqual(got["uniform"]["mean_abs_error"], 0.2)
        self.assertEqual(got["original"]["errors"], [0.1, 0.0])
        self.assertFalse(got["original"]["exact_recall"])
        self.assertTrue(t3.references(self.QUERIES, [q["truth"] for q in self.QUERIES])["original"]["exact_recall"])

    def test_a_missing_or_misshapen_answer_counts_as_one(self):
        self.assertEqual(t3.query_errors([None, [0.5, 0.5]], [q["truth"] for q in self.QUERIES]), [1.0, 1.0])

    def test_recall_on_a_twin_is_judged_query_by_query_against_the_original(self):
        original = [[0.7, 0.3], [0.2, 0.8]]
        self.assertEqual(t3.matches_original([[0.7004, 0.2996], [0.2, 0.8]], original), [True, True])
        self.assertEqual(t3.matches_original([[0.7, 0.3], [0.21, 0.79]], original), [True, False])
        self.assertEqual(t3.matches_original([[0.7, 0.3], None], original), [True, False])


class CommittedManifest(unittest.TestCase):

    def test_four_networks_in_five_versions_with_eight_queries_each(self):
        m = manifest()
        self.assertEqual(m["seed"], t3.SEED)
        self.assertEqual(sorted(m["networks"]), sorted(t3.NETWORKS))
        for name, entry in m["networks"].items():
            self.assertEqual(sorted(entry["versions"]), sorted(t3.VERSIONS))
            for v, version in entry["versions"].items():
                self.assertEqual(version["id"], "t3_%s_%s" % (name, v))
                self.assertEqual(len(version["queries"]), t3.QUERIES)

    def test_the_renamed_and_anonymized_twins_have_the_originals_answers(self):
        for name, entry in manifest()["networks"].items():
            for v in ("renamed", "anonymized"):
                for a, b in zip(entry["versions"]["original"]["queries"], entry["versions"][v]["queries"]):
                    self.assertEqual(a["states"], b["states"])
                    for x, y in zip(a["truth"], b["truth"]):
                        self.assertAlmostEqual(x, y, places=5)

    def test_the_anonymized_queries_name_only_numbered_variables(self):
        for entry in manifest()["networks"].values():
            names = {"V%d" % i for i in range(1, entry["nodes"] + 1)}
            for q in entry["versions"]["anonymized"]["queries"]:
                self.assertLessEqual({q["target"], *q["evidence"]}, names)

    def test_every_answer_is_a_distribution(self):
        """No query has impossible evidence, which UnBBayes can answer with zeros."""
        for name, entry in manifest()["networks"].items():
            for v, version in entry["versions"].items():
                for q in version["queries"]:
                    self.assertAlmostEqual(sum(q["truth"]), 1.0, places=4, msg=(name, v, q["target"]))

    def test_the_references_are_what_the_committed_answers_give(self):
        for name, entry in manifest()["networks"].items():
            originals = [q["truth"] for q in entry["versions"]["original"]["queries"]]
            for v, version in entry["versions"].items():
                self.assertEqual(version["references"], t3.references(version["queries"], originals), (name, v))
                self.assertFalse(version["references"]["uniform"]["exact_recall"], (name, v))
                # recalling the original is right on the versions that keep its tables and wrong on the redrawn ones
                self.assertEqual(version["references"]["original"]["exact_recall"], v in t3.SAME_ANSWERS, (name, v))

    def test_the_random_and_plausible_twins_have_other_answers(self):
        for name, entry in manifest()["networks"].items():
            original = entry["versions"]["original"]["queries"]
            for v in ("random", "plausible"):
                other = entry["versions"][v]["queries"]
                moved = sum(1 for a, b in zip(original, other)
                            if max(abs(x - y) for x, y in zip(a["truth"], b["truth"])) > 0.01)
                self.assertGreaterEqual(moved, 6, (name, v))

    def test_no_query_is_near_certain_under_any_version(self):
        for entry in manifest()["networks"].values():
            for version in entry["versions"].values():
                for q in version["queries"]:
                    self.assertLessEqual(max(q["truth"]), t3.NEAR_CERTAIN)

    def test_the_never_seen_baselines(self):
        entries = manifest()["baselines"]
        self.assertEqual(sorted(entries), ["ads", "incident", "new_a", "new_b"])
        for name, entry in entries.items():
            self.assertEqual((entry["id"], len(entry["queries"])), ("t3_" + name, t3.QUERIES))
            for q in entry["queries"]:
                self.assertAlmostEqual(sum(q["truth"]), 1.0, places=4)
                self.assertLessEqual(max(q["truth"]), t3.NEAR_CERTAIN)
            truths = [q["truth"] for q in entry["queries"]]
            self.assertEqual(entry["references"], {"uniform": t3.references(entry["queries"], truths)["uniform"]})

    def test_every_version_is_asked_the_same_queries(self):
        for entry in manifest()["networks"].values():
            shapes = {v: [(len(q["evidence"]), q["states"]) for q in version["queries"]]
                      for v, version in entry["versions"].items()}
            self.assertEqual(len({json.dumps(s) for s in shapes.values()}), 1)


@unittest.skipUnless(java_ready(), "needs java with the UnBBayes libraries (UNBBAYES_EVAL_CLASSPATH)")
class RealNetworks(unittest.TestCase):

    def test_asia_and_alarm_twins_and_the_committed_answers(self):
        out = tempfile.mkdtemp(prefix="t3-")
        try:
            fresh = t3.generate(out, ("asia", "alarm"), log=lambda *_: None)
            for name in ("asia", "alarm"):
                original = t3.load_original(name, out)
                versions, _ = t3.make_versions(original)
                before = t3.influences(original)
                after = t3.influences(versions["plausible"])
                for edge, sign in before.items():
                    if sign in ("+", "-"):
                        self.assertEqual(after[edge], sign, (name, edge))
                for v in ("random", "plausible"):
                    self.assertEqual(t3.structure(original), t3.structure(versions[v]))
                for v in ("renamed", "anonymized"):
                    self.assertEqual([[r["p"] for r in x["cpt"]] for x in original["nodes"]],
                                     [[r["p"] for r in x["cpt"]] for x in versions[v]["nodes"]])
                # the uniform reference is what UnBBayes gives with every table uniform
                flat = {"name": name + "_uniform", "nodes": [
                    {**x, "cpt": [{"given": r["given"], "p": [1.0 / len(x["states"])] * len(x["states"])}
                                  for r in x["cpt"]]} for x in original["nodes"]]}
                sp, net = os.path.join(out, "flat.json"), os.path.join(out, "flat.net")
                with open(sp, "w") as f:
                    json.dump(flat, f)
                t1.kit("build", sp, net)
                queries = fresh["networks"][name]["versions"]["original"]["queries"]
                for a in t3.answers(out, net, [t3.rename_query(q) for q in queries]):
                    for x in a["p"]:
                        self.assertAlmostEqual(x, 1.0 / len(a["p"]), places=5)
                for v in t3.VERSIONS:
                    kept, mine = manifest()["networks"][name]["versions"][v], fresh["networks"][name]["versions"][v]
                    self.assertEqual([q["evidence"] for q in kept["queries"]], [q["evidence"] for q in mine["queries"]])
                    for a, b in zip(kept["queries"], mine["queries"]):
                        for x, y in zip(a["truth"], b["truth"]):
                            self.assertAlmostEqual(x, y, places=5)
            for name, entry in t3.baselines(out, log=lambda *_: None).items():
                kept = manifest()["baselines"][name]
                self.assertEqual([q["evidence"] for q in kept["queries"]], [q["evidence"] for q in entry["queries"]])
                for a, b in zip(kept["queries"], entry["queries"]):
                    for x, y in zip(a["truth"], b["truth"]):
                        self.assertAlmostEqual(x, y, places=5)
        finally:
            shutil.rmtree(out, ignore_errors=True)


if __name__ == "__main__":
    unittest.main()
