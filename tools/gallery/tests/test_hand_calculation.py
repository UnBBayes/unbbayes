# Copyright (C) 2026 UnBBayes contributors. Licensed under the GNU LGPL v3 (see LICENSE.txt).
"""Checks the pgmpy reference marginals for Asia and Cancer by hand (issue #1317, TL ruling 2026-12-13).

The gallery tests compare UnBBayes with reference marginals computed with pgmpy
(make_reference_marginals.py). This file checks that reference itself for the two smallest
networks, in two ways that depend on neither pgmpy nor UnBBayes:

* closed-form sums written out by hand, for a few marginals. For example, in Cancer,
  P(Cancer = True) = sum over Pollution and Smoker of P(p) P(s) P(Cancer = True | p, s);
* brute-force enumeration of the whole joint distribution (2^8 = 256 terms for Asia, 2^5 = 32
  for Cancer). It gives every marginal, with and without evidence, by the definition of
  conditional probability: P(X | e) = P(X, e) / P(e).

The tables are typed in below from their published sources, not read from the downloaded files:
Lauritzen & Spiegelhalter (1988) for Asia, and Korb & Nicholson (2010), section 2.2.2, for
Cancer. They are the same numbers as bnlearn's copies. So the check also catches a wrong
download or a parser that misreads a file.

No network or Java is needed. The end-to-end tests (test_import_bnlearn.py) then check UnBBayes
against the same fixtures, so the chain is: hand = pgmpy = UnBBayes.
"""

import itertools
import json
import os
import unittest

FIXTURES = os.path.join(os.path.dirname(os.path.abspath(__file__)), "fixtures")

#: Asia (Lauritzen & Spiegelhalter 1988). Every node has the states (yes, no). Each table maps a
#: tuple of parent states to P(node = yes); "either" is the logical OR of tub and lung.
ASIA = {
    "asia": ((), {(): 0.01}),
    "tub": (("asia",), {("yes",): 0.05, ("no",): 0.01}),
    "smoke": ((), {(): 0.5}),
    "lung": (("smoke",), {("yes",): 0.1, ("no",): 0.01}),
    "bronc": (("smoke",), {("yes",): 0.6, ("no",): 0.3}),
    "either": (
        ("lung", "tub"),
        {("yes", "yes"): 1.0, ("yes", "no"): 1.0, ("no", "yes"): 1.0, ("no", "no"): 0.0},
    ),
    "xray": (("either",), {("yes",): 0.98, ("no",): 0.05}),
    "dysp": (
        ("bronc", "either"),
        {("yes", "yes"): 0.9, ("yes", "no"): 0.8, ("no", "yes"): 0.7, ("no", "no"): 0.1},
    ),
}
ASIA_STATES = {n: ("yes", "no") for n in ASIA}

#: Cancer (Korb & Nicholson 2010, section 2.2.2). Each table maps parent states to P(first state).
CANCER = {
    "Pollution": ((), {(): 0.9}),
    "Smoker": ((), {(): 0.3}),
    "Cancer": (
        ("Pollution", "Smoker"),
        {("low", "True"): 0.03, ("high", "True"): 0.05, ("low", "False"): 0.001, ("high", "False"): 0.02},
    ),
    "Xray": (("Cancer",), {("True",): 0.9, ("False",): 0.2}),
    "Dyspnoea": (("Cancer",), {("True",): 0.65, ("False",): 0.3}),
}
CANCER_STATES = {
    "Pollution": ("low", "high"),
    "Smoker": ("True", "False"),
    "Cancer": ("True", "False"),
    "Xray": ("positive", "negative"),
    "Dyspnoea": ("True", "False"),
}

#: Exact for sums of a few hundred products of numbers like these.
TOLERANCE = 1e-12


def enumerate_marginals(net, states, evidence):
    """Every non-evidence node's P(node | evidence), by summing the full joint distribution.

    ``net`` maps each binary node to (parents, {parent states: P(first state)}).
    """
    nodes = list(net)
    totals = {n: dict.fromkeys(states[n], 0.0) for n in nodes}
    p_evidence = 0.0
    for values in itertools.product(*(states[n] for n in nodes)):
        world = dict(zip(nodes, values))
        if any(world[k] != v for k, v in evidence.items()):
            continue
        p = 1.0
        for n in nodes:
            parents, table = net[n]
            first = table[tuple(world[q] for q in parents)]
            p *= first if world[n] == states[n][0] else 1.0 - first
        p_evidence += p
        for n in nodes:
            totals[n][world[n]] += p
    return {
        n: {s: v / p_evidence for s, v in totals[n].items()} for n in nodes if n not in evidence
    }


def load(model_id):
    with open(os.path.join(FIXTURES, model_id + ".marginals.json")) as f:
        return json.load(f)


class ClosedForm(unittest.TestCase):
    """A few marginals written out as sums, checked against the pgmpy fixture's prior query."""

    def test_asia(self):
        prior = load("asia")["queries"][0]["marginals"]
        tub = 0.01 * 0.05 + 0.99 * 0.01  # 0.0104
        lung = 0.5 * 0.1 + 0.5 * 0.01  # 0.055
        either = 1 - (1 - tub) * (1 - lung)  # tub and lung are independent a priori
        xray = 0.98 * either + 0.05 * (1 - either)
        self.assertAlmostEqual(prior["tub"]["yes"], tub, delta=TOLERANCE)
        self.assertAlmostEqual(prior["lung"]["yes"], lung, delta=TOLERANCE)
        self.assertAlmostEqual(prior["either"]["yes"], either, delta=TOLERANCE)
        self.assertAlmostEqual(prior["xray"]["yes"], xray, delta=TOLERANCE)

    def test_cancer(self):
        queries = load("cancer")["queries"]
        cancer = 0.9 * 0.3 * 0.03 + 0.9 * 0.7 * 0.001 + 0.1 * 0.3 * 0.05 + 0.1 * 0.7 * 0.02  # 0.01163
        xray = 0.9 * cancer + 0.2 * (1 - cancer)
        dysp = 0.65 * cancer + 0.3 * (1 - cancer)
        prior = queries[0]["marginals"]
        self.assertAlmostEqual(prior["Cancer"]["True"], cancer, delta=TOLERANCE)
        self.assertAlmostEqual(prior["Xray"]["positive"], xray, delta=TOLERANCE)
        self.assertAlmostEqual(prior["Dyspnoea"]["True"], dysp, delta=TOLERANCE)
        # Diagnostic reasoning, by Bayes' rule: P(Cancer | Xray = positive).
        self.assertEqual(queries[1]["evidence"], {"Xray": "positive"})
        posterior = queries[1]["marginals"]["Cancer"]["True"]
        self.assertAlmostEqual(posterior, 0.9 * cancer / xray, delta=TOLERANCE)


class Enumeration(unittest.TestCase):
    """Every marginal of every fixture query, against brute-force enumeration."""

    def check(self, model_id, net, states):
        fixture = load(model_id)
        self.assertRegex(fixture["source"]["sha256"], r"^[0-9a-f]{64}$")
        self.assertTrue(fixture["pgmpy_version"])
        for q in fixture["queries"]:
            expected = enumerate_marginals(net, states, q["evidence"])
            self.assertEqual(sorted(q["marginals"]), sorted(expected))
            for node, dist in q["marginals"].items():
                for state, p in dist.items():
                    with self.subTest(model=model_id, evidence=q["evidence"], node=node, state=state):
                        self.assertAlmostEqual(p, expected[node][state], delta=TOLERANCE)

    def test_asia(self):
        self.check("asia", ASIA, ASIA_STATES)

    def test_cancer(self):
        self.check("cancer", CANCER, CANCER_STATES)

    def test_enumeration_catches_a_wrong_number(self):
        """The check has teeth: one wrong table entry moves a marginal well past the tolerance."""
        wrong = dict(CANCER, Smoker=((), {(): 0.31}))
        good = enumerate_marginals(CANCER, CANCER_STATES, {})["Cancer"]["True"]
        bad = enumerate_marginals(wrong, CANCER_STATES, {})["Cancer"]["True"]
        self.assertGreater(abs(good - bad), 1e-5)


if __name__ == "__main__":
    unittest.main()
