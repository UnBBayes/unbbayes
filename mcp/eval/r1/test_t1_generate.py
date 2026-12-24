"""Tests for the R1 T1 generator (#2561). Run: (cd mcp/eval/r1 && python3 -m unittest -v)

The pure-Python tests run anywhere. The cross-check test needs Java with the UnBBayes libraries (EvalKit) and
pgmpy (requirements-r1.txt); it is skipped without them. It cross-checks a small, fixed set of networks; the
whole sweep is `t1_generate.py generate` then `crosscheck`, and the numbers of that run are in t1-manifest.json.
"""
import collections
import json
import os
import shutil
import tempfile
import unittest
from unittest import mock

import t1_generate as t1

HERE = os.path.dirname(os.path.abspath(__file__))


def treewidth_upper_bound(spec):
    """Min-fill elimination on the moral graph: an upper bound on the treewidth, computed here without UnBBayes."""
    adj = {x["name"]: set() for x in spec["nodes"]}
    for x in spec["nodes"]:
        family = [x["name"]] + x["parents"]
        for a in family:
            adj[a].update(b for b in family if b != a)
    width = 0
    while adj:
        v = min(adj, key=lambda u: (sum(1 for a in adj[u] for b in adj[u] if a < b and b not in adj[a]), len(adj[u])))
        width = max(width, len(adj[v]))
        for a in adj[v]:
            adj[a].update(b for b in adj[v] if b != a)
            adj[a].discard(v)
        del adj[v]
    return width


class Generation(unittest.TestCase):

    def test_the_sweep_has_42_networks_and_two_blocks_of_210_queries(self):
        cells = t1.sweep_cells()
        self.assertEqual(len(cells), 42)
        self.assertEqual(len(cells) * t1.QUERIES_PER_NETWORK, 210)
        for block in (slice(0, 5), slice(5, 10)):
            types = collections.Counter(q for i in range(42) for q in t1.query_types_for(i)[block])
            self.assertEqual(types, {"causal": 70, "evidential": 70, "intercausal": 70})

    def test_a_network_is_deterministic_from_the_seed_and_ignores_other_cells(self):
        a, _ = t1.make_network(t1.SEED, 50, 6, 1)
        b, _ = t1.make_network(t1.SEED, 50, 6, 1)
        c, _ = t1.make_network(t1.SEED + 1, 50, 6, 1)
        self.assertEqual(a, b)
        self.assertNotEqual(a, c)

    def test_ktree_before_deletion_has_the_target_treewidth(self):
        import random
        for n, w in [(20, 2), (20, 6), (50, 10)]:
            arcs = t1.ktree_arcs(random.Random(7), n, w)
            spec = {"nodes": [{"name": "V%d" % i, "parents": ["V%d" % u for u, v in arcs if v == i]} for i in range(n)]}
            self.assertEqual(treewidth_upper_bound(spec), w, (n, w))

    def test_network_shape_follows_the_preregistration(self):
        for n, w in [(20, 4), (50, 8)]:
            spec, facts = t1.make_network(t1.SEED, n, w, 0)
            self.assertEqual(len(spec["nodes"]), n)
            self.assertLessEqual(treewidth_upper_bound(spec), w)           # deletion never raises the width
            for x in spec["nodes"]:
                self.assertIn(len(x["states"]), (2, 3))
                self.assertLessEqual(len(x["parents"]), t1.MAX_PARENTS)
                rows = 1
                for p in x["parents"]:
                    rows *= len(next(y for y in spec["nodes"] if y["name"] == p)["states"])
                self.assertEqual(len(x["cpt"]), rows)
                for row in x["cpt"]:
                    self.assertAlmostEqual(sum(row["p"]), 1.0, places=9)
                    self.assertGreater(min(row["p"]), 0)

    def test_the_graph_is_acyclic(self):
        spec, _ = t1.make_network(t1.SEED, 50, 8, 1)
        order = {x["name"]: i for i, x in enumerate(spec["nodes"])}
        for x in spec["nodes"]:
            for p in x["parents"]:
                self.assertLess(order[p], order[x["name"]])

    def test_queries_have_the_type_they_claim(self):
        for index, (n, w, rep) in enumerate(t1.sweep_cells()):
            if n != 50:
                continue
            spec, _ = t1.make_network(t1.SEED, n, w, rep)
            rel = t1.relations(spec)
            with mock.patch.object(t1, "CANDIDATES", 50):
                ranked = t1.ranked_queries(t1.SEED, spec, (n, w, rep), t1.query_types_for(index))
            self.assertEqual([c[0]["type"] for c in ranked], t1.query_types_for(index))
            for q in (q for candidates in ranked for q in candidates):
                self.assertFalse(t1.is_lookup(spec, rel, q))
                found = set(q["evidence"])
                self.assertTrue(1 <= len(found) <= t1.MAX_FINDINGS)
                self.assertNotIn(q["target"], found)
                if q["type"] == "causal":
                    self.assertTrue(found <= rel["ancestors"][q["target"]])
                elif q["type"] == "evidential":
                    self.assertTrue(found <= rel["descendants"][q["target"]])
                else:
                    self.assertTrue(any(f in rel["children"][q["target"]] and len(rel["parents"][f]) > 1 for f in found))

    def test_the_width_of_a_query_is_that_of_the_part_it_needs(self):
        def net(**parents):
            return {"nodes": [{"name": k, "parents": list(v)} for k, v in parents.items()]}
        chain = net(A="", B="A", C="B", D="C")
        self.assertEqual(t1.query_width(chain, "A", {"D"}), 1)
        self.assertEqual(t1.query_width(chain, "A", {"B"}), 0)              # B cuts C and D off
        self.assertEqual(t1.query_width(chain, "D", {"C"}), 0)
        self.assertEqual(t1.query_width(net(A="", B="", C="AB"), "A", set()), 0)        # nobody asked about C
        self.assertEqual(t1.query_width(net(A="", B="", C="AB"), "A", {"C"}), 1)        # explaining away joins A and B
        self.assertEqual(t1.query_width(net(A="", B="A", C="AB", D="ABC", E="D"), "E", set()), 3)
        for n, w in ((20, 6), (50, 15)):
            spec, _ = t1.make_network(t1.SEED, n, w, 0)
            whole = treewidth_upper_bound(spec)
            for x in spec["nodes"]:
                self.assertLessEqual(t1.query_width(spec, x["name"], {spec["nodes"][-1]["name"]} - {x["name"]}), whole + 1)

    def test_a_lookup_is_told_from_inference(self):
        rel = t1.relations({"nodes": [{"name": k, "parents": list(v)} for k, v in dict(A="", B="", C="AB", D="C").items()]})
        for target, found, expected in (("C", "AB", True), ("C", "A", False), ("C", "ABD", False), ("A", "B", True), ("A", "C", False)):
            self.assertEqual(t1.is_lookup(None, rel, {"target": target, "evidence": dict.fromkeys(found, "s0")}), expected)

    def test_the_widest_usable_query_is_kept(self):
        q = [{"target": "T", "evidence": {"E": "s%d" % i}, "width": 9 - i} for i in range(4)]
        fine, certain = {"p": [0.4, 0.6]}, {"p": [0.001, 0.999]}
        said = {"s0": certain, "s1": None, "s2": {"p": [0.0, 0.0]}, "s3": fine}
        with mock.patch.object(t1, "BATCH", 2):
            self.assertEqual(t1.choose_queries([q], lambda asked: [said[x["evidence"]["E"]] for x in asked]), [(q[3], fine)])
        with self.assertRaises(RuntimeError):
            t1.choose_queries([q[:3]], lambda asked: [said[x["evidence"]["E"]] for x in asked])
        kept = t1.choose_queries([q, q], lambda asked: [fine] * len(asked))
        self.assertEqual([k for k, _ in kept], [q[0], q[1]])                 # the same question is not asked twice

    def test_bif_text_lists_every_variable_and_row(self):
        spec, _ = t1.make_network(t1.SEED, 20, 2, 0)
        text = t1.bif_text(spec)
        for x in spec["nodes"]:
            self.assertIn("variable %s {" % x["name"], text)
        self.assertEqual(text.count("probability ("), 20)

    def test_committed_manifest_matches_the_generator(self):
        """Each query in t1-manifest.json is among the seed's candidates today, and as wide as the widest of them, unless
        that one was not usable (UnBBayes decides; `generate` repeats it)."""
        manifest = json.load(open(os.path.join(HERE, "t1-manifest.json")))
        self.assertEqual(manifest["seed"], t1.SEED)
        self.assertEqual(len(manifest["networks"]), 42)
        self.assertEqual(len(manifest["queries"]), 420)
        self.assertEqual(sum(q["block"] == 1 for q in manifest["queries"]), 210)
        by_net = collections.defaultdict(list)
        for q in manifest["queries"]:
            by_net[q["network"]].append(q)
        for index, (n, w, rep) in enumerate(t1.sweep_cells()):
            spec, _ = t1.make_network(t1.SEED, n, w, rep)
            if n == 100:
                continue                                                    # `prepare` regenerates them all
            again = t1.ranked_queries(t1.SEED, spec, (n, w, rep), t1.query_types_for(index))
            for q, candidates in zip(by_net[spec["name"]], again):
                kept = {k: q[k] for k in ("type", "target", "evidence", "width", "findings")}
                self.assertIn(kept, candidates[:t1.BATCH], q["id"])
        for net in manifest["networks"]:
            self.assertLessEqual(net["treewidth"], net["target_treewidth"])


def engines_available():
    try:
        import pgmpy  # noqa: F401
        t1.classpath()
        return shutil.which("java") is not None
    except Exception:
        return False


@unittest.skipUnless(engines_available(), "needs java with the UnBBayes libraries (UNBBAYES_EVAL_CLASSPATH) and pgmpy")
class CrossCheck(unittest.TestCase):

    def test_unbbayes_and_pgmpy_agree_on_a_sample_of_the_sweep(self):
        cells = [(20, 2, 0), (20, 6, 1), (20, 12, 0), (50, 4, 0)]
        out = tempfile.mkdtemp(prefix="t1-")
        try:
            t1.generate(out, cells=cells, log=lambda *_: None)
            report = t1.crosscheck(out, log=lambda *_: None)
            self.assertEqual(report["failures"], [])
            self.assertEqual(report["checked"], len(cells) * t1.QUERIES_PER_NETWORK * t1.BLOCKS)
            self.assertLess(report["max_abs_diff"], t1.CROSSCHECK_TOLERANCE)
        finally:
            shutil.rmtree(out, ignore_errors=True)

    def test_a_wrong_answer_is_caught(self):
        out = tempfile.mkdtemp(prefix="t1-")
        try:
            t1.generate(out, cells=[(20, 2, 0)], log=lambda *_: None)
            path = os.path.join(out, "manifest.json")
            manifest = json.load(open(path))
            manifest["queries"][0]["truth"][0] += 0.01
            json.dump(manifest, open(path, "w"))
            report = t1.crosscheck(out, log=lambda *_: None)
            self.assertEqual(len(report["failures"]), 1)
        finally:
            shutil.rmtree(out, ignore_errors=True)


if __name__ == "__main__":
    unittest.main()
