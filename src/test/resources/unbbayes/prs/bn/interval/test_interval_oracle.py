import math, random, unittest
from interval_oracle import solve, vertices, joint_query

TWO = {"nodes": [
    {"name": "D", "states": ["y", "n"], "parents": [], "rows": [[0.01, 0.99]],
     "ranges": {"0": [0.005, 0.02]}},
    {"name": "T", "states": ["pos", "neg"], "parents": ["D"],
     "rows": [[0.9, 0.1], [0.05, 0.95]],
     "ranges": {"0": [[0.85, 0.95], [0.05, 0.15]], "1": [0.03, 0.08]}}],
    "query": {"node": "D", "state": "y"}, "evidence": {"T": "pos"}}


def bayes(p, s, f):
    return p * s / (p * s + (1 - p) * f)


class T(unittest.TestCase):
    def test_closed_form(self):
        # P(D|pos) increases in prior and sensitivity, decreases in false-positive rate
        r = solve(TWO)
        self.assertAlmostEqual(r["exact"][0], bayes(0.005, 0.85, 0.08), places=12)
        self.assertAlmostEqual(r["exact"][1], bayes(0.02, 0.95, 0.03), places=12)

    def test_outer_contains_exact(self):
        r = solve(TWO)
        self.assertLessEqual(r["outer"][0], r["exact"][0] + 1e-12)
        self.assertGreaterEqual(r["outer"][1], r["exact"][1] - 1e-12)

    def test_vertices_of_three_state_row(self):
        vs = vertices([0.2, 0.3, 0.5], [[0.1, 0.3], [0.2, 0.4], [0.4, 0.6]])
        for v in vs:
            self.assertAlmostEqual(sum(v), 1.0)
        self.assertIn([0.1, 0.3, 0.6], vs)

    def test_empty_set_refused(self):
        with self.assertRaises(ValueError):
            vertices([0.5, 0.5], [[0.6, 0.7], [0.6, 0.7]])

    def test_random_point_inside(self):
        # any table drawn from the credal sets gives a posterior inside the exact bounds
        r = solve(TWO)
        rnd = random.Random(1)
        for _ in range(200):
            p = rnd.uniform(0.005, 0.02)
            s = rnd.uniform(0.85, 0.95)
            f = rnd.uniform(0.03, 0.08)
            post = bayes(p, s, f)
            self.assertTrue(r["exact"][0] - 1e-12 <= post <= r["exact"][1] + 1e-12)



def diamond(rng_seed):
    """A -> B, A -> C, B -> D, C -> D (multiply connected); evidence on the child D."""
    r = random.Random(rng_seed)
    def row():
        p = r.uniform(0.05, 0.95)
        return [p, 1 - p]
    def ranged(p, w):
        lo, hi = max(0.0, p[0] - w), min(1.0, p[0] + w)
        return [lo, hi]
    nodes = [
        {"name": "A", "states": ["y", "n"], "parents": [], "rows": [row()]},
        {"name": "B", "states": ["y", "n"], "parents": ["A"], "rows": [row(), row()]},
        {"name": "C", "states": ["y", "n"], "parents": ["A"], "rows": [row(), row()]},
        {"name": "D", "states": ["y", "n"], "parents": ["B", "C"], "rows": [row() for _ in range(4)]},
    ]
    w = r.uniform(0.02, 0.2)
    for n in nodes:
        n["ranges"] = {str(i): ranged(n["rows"][i], w) for i in range(len(n["rows"])) if r.random() < 0.6}
    return {"nodes": nodes, "query": {"node": "A", "state": "y"}, "evidence": {"D": "y"}}


def three_state_chain(rng_seed):
    """A -> B -> C with three states each, per-state ranges, evidence on C."""
    r = random.Random(rng_seed)
    def row():
        x = [r.uniform(0.1, 1) for _ in range(3)]
        s = sum(x)
        return [v / s for v in x]
    def rng(p, w):
        return [[max(0.0, v - w), min(1.0, v + w)] for v in p]
    st = ["a", "b", "c"]
    nodes = [
        {"name": "A", "states": st, "parents": [], "rows": [row()]},
        {"name": "B", "states": st, "parents": ["A"], "rows": [row() for _ in range(3)]},
        {"name": "C", "states": st, "parents": ["B"], "rows": [row() for _ in range(3)]},
    ]
    w = r.uniform(0.02, 0.1)
    for n in nodes:
        n["ranges"] = {str(i): rng(n["rows"][i], w) for i in range(len(n["rows"])) if r.random() < 0.5}
    return {"nodes": nodes, "query": {"node": "A", "state": "a"}, "evidence": {"C": "c"}}


def sample_inside(net, r):
    """A table drawn from the credal sets: a random convex combination of each row's vertices."""
    t = {}
    for n in net["nodes"]:
        rows = [list(x) for x in n["rows"]]
        for i, rg in (n.get("ranges") or {}).items():
            vs = vertices(n["rows"][int(i)], rg)
            w = [r.random() for _ in vs]
            s = sum(w)
            rows[int(i)] = [sum(w[k] * vs[k][j] for k in range(len(vs))) / s for j in range(len(vs[0]))]
        t[n["name"]] = rows
    return t


class Soundness(unittest.TestCase):
    """The CoS's check (#1335): outer contains exact, on any shape and with evidence on a child."""

    def check(self, net, draws=300):
        res = solve(net)
        lo, hi = res["exact"]
        olo, ohi = res["outer"]
        self.assertLessEqual(olo, lo + 1e-12)
        self.assertGreaterEqual(ohi, hi - 1e-12)
        idx = {n["name"]: n for n in net["nodes"]}
        r = random.Random(7)
        for _ in range(draws):
            pq, pn = joint_query(net["nodes"], idx, sample_inside(net, r), net["query"], net["evidence"])
            post = pq / (pq + pn)
            self.assertTrue(lo - 1e-12 <= post <= hi + 1e-12)
        return res

    def test_diamond_evidence_on_child(self):
        for seed in range(40):
            self.check(diamond(seed))

    def test_three_state_chain_evidence_downstream(self):
        for seed in range(25):
            self.check(three_state_chain(seed), draws=100)

    def test_outer_is_strictly_wider_somewhere(self):
        # the outer bound is not just the exact one: on some diamond it is strictly looser
        gaps = [solve(diamond(s)) for s in range(40)]
        self.assertTrue(any(g["outer"][0] < g["exact"][0] - 1e-6 or g["outer"][1] > g["exact"][1] + 1e-6 for g in gaps))

    def test_naive_endpoint_posterior_is_not_a_bound(self):
        # the unsound shortcut the spec forbids: normalise the low-end and high-end networks and
        # read their posteriors. On some diamond that pair misses part of the exact range.
        from interval_oracle import vertices as V
        missed = False
        for s in range(40):
            net = diamond(s)
            idx = {n["name"]: n for n in net["nodes"]}
            ex = solve(net)["exact"]
            posts = []
            for which in (min, max):
                t = {}
                for n in net["nodes"]:
                    rows = [list(x) for x in n["rows"]]
                    for i, rg in (n.get("ranges") or {}).items():
                        vs = V(n["rows"][int(i)], rg)
                        raw = [which(v[j] for v in vs) for j in range(2)]
                        rows[int(i)] = [raw[0] / sum(raw), raw[1] / sum(raw)]
                    t[n["name"]] = rows
                pq, pn = joint_query(net["nodes"], idx, t, net["query"], net["evidence"])
                posts.append(pq / (pq + pn))
            if min(posts) > ex[0] + 1e-6 or max(posts) < ex[1] - 1e-6:
                missed = True
                break
        self.assertTrue(missed)


if __name__ == "__main__":
    unittest.main()
