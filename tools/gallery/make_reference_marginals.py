# /// script
# requires-python = ">=3.11"
# dependencies = ["pgmpy==1.1.2"]
# ///
# Copyright (C) 2026 UnBBayes contributors. Licensed under the GNU LGPL v3 (see LICENSE.txt).
"""Write the reference marginals computed with pgmpy, which the gallery import tests check UnBBayes against (#1317).

Usage, from the repository root (uv reads the pinned dependency above):

    uv run tools/gallery/make_reference_marginals.py          # every fixture
    uv run tools/gallery/make_reference_marginals.py --own    # only UnBBayes's own copies (#1799)

**UnBBayes's own copies** (#1799). The gallery offers UnBBayes's own Asia and ALARM files for download
(``catalogue.OWN_COPIES``, #1798). They are not bnlearn's copies: our ALARM's numbers differ from bnlearn's in
25 of its 37 prior marginals (checked 2026-12-22), so bnlearn's reference cannot check it. ``--own`` writes
``<id>-unbbayes.marginals.json`` for each, from the repository file pinned by SHA-256 (``OWN``). pgmpy has
no Hugin NET reader, so ``read_net`` below is a small one of our own, written apart from the core's: the
file is still parsed and solved independently of UnBBayes.

**Reference marginals computed with pgmpy, not published ones** (TL ruling, 2026-12-13). The
issue asks for "bnlearn's published marginals", but the bnlearn repository publishes none: its pages give sizes, citations and downloads only (checked on
2026-12-13). The next best reference is an independent implementation, run on bnlearn's *other*
format of the same network. pgmpy reads the BIF file and runs exact variable elimination.
UnBBayes reads the Hugin ``.net`` file and runs a junction tree. When the two agree, both the
parsing and the inference check out. This needs no R, which isn't installed on the Mac.

The BIF downloads are pinned by SHA-256, like the ``.net`` ones in catalogue.py. Each fixture
records pgmpy's exact version, the BIF file's URL and its SHA-256. For Asia and Cancer, the
fixtures are checked once more against a hand calculation (tests/test_hand_calculation.py). The fixtures are small JSON files, so the
tests themselves need neither pgmpy nor the network for this part.
"""

import gzip
import hashlib
import json
import os
import re
import sys
import tempfile
import urllib.request

import numpy as np

import pgmpy
from pgmpy.inference import VariableElimination
from pgmpy.factors.discrete import TabularCPD
from pgmpy.models import DiscreteBayesianNetwork
from pgmpy.readwrite import BIFReader

HERE = os.path.dirname(os.path.abspath(__file__))
FIXTURES = os.path.join(HERE, "tests", "fixtures")
BASE = "https://www.bnlearn.com/bnrepository/"

#: The BIF files used as the reference, pinned (checked on 2026-12-13).
BIF = {
    "asia": "7d5e7b8549834824c1b05f367eb7860fa3fca3adaf3649f0c7be6035af197197",
    "alarm": "f5860caa7137b5817e0c4f169cce0f1451ce6c246b96f5ce4fb4a8167993be29",
    "child": "2bc3236dcbdbf9c9f1bbdeb060aa93c0bdee389d23a549b7248b9d89ed8a980c",
    # The networks the gallery bundles (#1894), pinned on 2026-12-15.
    "sachs": "ed1830fbde101ed50cce3c7a3c8cbf1d2f5225531cf35ff09fb3cec0af101bce",
    "insurance": "92bcecd1b85387726af564bf1b50cd400ddbbea1b017303cc54d4654e50a8971",
    "hailfinder": "efa122a88c4b550569ec821c7879bed9007f2b1e012e1ea52ea26069c7f26099",
    "win95pts": "a4987cf8c09d3aa034504b03ea3e5dc01c57ca20228e2bd79ec9a861c3aef684",
    # Cancer is a Korb & Nicholson textbook example: linked, never shipped. It is here only so
    # the hand calculation in tests/test_hand_calculation.py has a second small network.
    "cancer": "dcfafbaadabcd1b8c9ec531e16721a19fc06829e980a3967d6345496ea081818",
}

#: Queries with evidence, besides the marginals with none, so explaining away is covered too.
EVIDENCE = {
    "asia": [{"xray": "yes"}, {"xray": "yes", "smoke": "no"}],
    "alarm": [{"HRBP": "HIGH", "BP": "LOW"}],
    "child": [{"LowerBodyO2": "<5", "CO2Report": ">=7.5"}],
    "sachs": [{"PKA": "HIGH"}, {"PKA": "HIGH", "Erk": "LOW"}],
    "insurance": [{"Accident": "Severe", "Age": "Adolescent"}],
    "hailfinder": [{"Scenario": "A", "R5Fcst": "SVR"}],
    "win95pts": [{"Problem1": "No_Output"}, {"Problem1": "No_Output", "PrtCbl": "Connected"}],
    "cancer": [{"Xray": "positive"}, {"Xray": "positive", "Smoker": "False"}],
}


#: UnBBayes's own copies the gallery offers (#1799), pinned on 2026-12-22, with queries in their own node names.
OWN = {
    "asia": ("examples/bn/net/asia.net", "7211f1e54facd367083bc4ccb786bb6bcc805d52e8634f2f77fe6b8500e85c8a",
             [{"X": "yes"}, {"X": "yes", "S": "no"}]),
    "alarm": ("examples/bn/net/alarm.net", "da216fa55cb61fc276d4511b454563f5c0c5de7b75ae39661de2d48db8a6a163",
              [{"HRBP": "High", "BP": "Low"}]),
}

_NODE = re.compile(r'\bnode\s+(\w+)\s*\{(.*?)\}', re.S)
_STATES = re.compile(r'\bstates\s*=\s*\(([^)]*)\)')
_POTENTIAL = re.compile(r'\bpotential\s*\(\s*(\w+)\s*(?:\|([^)]*))?\)\s*\{(.*?)\}', re.S)
_DATA = re.compile(r'\bdata\s*=\s*(.*?);', re.S)


def read_net(text):
    """A discrete Hugin NET file as a pgmpy network: nodes, states, and each ``potential``'s ``data``.

    Enough for the gallery's own Asia and ALARM; ``%`` starts a comment that runs to the end of the line.
    ``data`` lists the table with the first parent slowest and the child's states fastest, which is
    reshaped into pgmpy's (child states x parent configurations) layout, the last parent fastest.
    """
    text = re.sub(r"%[^\n]*", "", text)
    states = {name: re.findall(r'"([^"]*)"', _STATES.search(body).group(1)) for name, body in _NODE.findall(text)}
    model = DiscreteBayesianNetwork()
    model.add_nodes_from(states)
    cpds = []
    for child, parents, body in _POTENTIAL.findall(text):
        parents = (parents or "").split()
        model.add_edges_from((p, child) for p in parents)
        numbers = [float(x) for x in re.findall(r"[-+0-9.eE]+", _DATA.search(body).group(1))]
        shape = [len(states[p]) for p in parents] + [len(states[child])]
        table = np.array(numbers).reshape(shape)
        values = np.moveaxis(table, -1, 0).reshape(len(states[child]), -1)
        cpds.append(TabularCPD(child, len(states[child]), values, evidence=parents or None,
                               evidence_card=[len(states[p]) for p in parents] or None,
                               state_names={n: states[n] for n in parents + [child]}))
    model.add_cpds(*cpds)
    model.check_model()
    return model


def write_fixture(name, doc):
    out = os.path.join(FIXTURES, name + ".marginals.json")
    with open(out, "w", encoding="utf-8") as f:
        json.dump(doc, f, indent=1, sort_keys=True)
        f.write("\n")
    print("wrote", os.path.relpath(out))


def own_fixtures():
    """``<id>-unbbayes.marginals.json`` for each of UnBBayes's own copies (#1799)."""
    root = os.path.dirname(os.path.dirname(HERE))
    for model_id, (path, expected, evidence) in OWN.items():
        with open(os.path.join(root, path), "rb") as f:
            data = f.read()
        actual = hashlib.sha256(data).hexdigest()
        if actual != expected:
            raise SystemExit("%s changed: %s, pinned %s" % (path, actual, expected))
        model = read_net(data.decode("latin-1"))
        queries = [{"evidence": {}, "marginals": marginals(model, {})}]
        queries += [{"evidence": ev, "marginals": marginals(model, ev)} for ev in evidence]
        write_fixture(model_id + "-unbbayes", {
            "model": model_id,
            "reference": "reference marginals computed with pgmpy %s (exact variable elimination) on UnBBayes's "
            "own file, read by make_reference_marginals.read_net" % pgmpy.__version__,
            "pgmpy_version": pgmpy.__version__,
            "source": {"file": path, "sha256": actual},
            "queries": queries,
        })


def download(model_id, expected):
    """Downloads a BIF file into a fresh folder, checks its hash, returns the unpacked text."""
    url = "%s%s/%s.bif.gz" % (BASE, model_id, model_id)
    with urllib.request.urlopen(url, timeout=60) as r:
        data = r.read(8 * 1024 * 1024)
    actual = hashlib.sha256(data).hexdigest()
    if actual != expected:
        raise SystemExit("%s changed: %s, pinned %s" % (url, actual, expected))
    return url, actual, gzip.decompress(data).decode("utf-8")


def marginals(model, evidence):
    """Every non-evidence node's distribution, as {node: {state: probability}}."""
    infer = VariableElimination(model)
    out = {}
    for node in sorted(model.nodes()):
        if node in evidence:
            continue
        factor = infer.query([node], evidence=evidence or None, show_progress=False)
        states = factor.state_names[node]
        out[node] = {s: float(p) for s, p in zip(states, factor.values)}
    return out


def main():
    os.makedirs(FIXTURES, exist_ok=True)
    own_fixtures()
    if "--own" in sys.argv[1:]:
        return
    for model_id, expected in BIF.items():
        url, sha, text = download(model_id, expected)
        with tempfile.TemporaryDirectory(prefix="gallery-bif-") as fresh:
            path = os.path.join(fresh, model_id + ".bif")
            with open(path, "w", encoding="utf-8") as f:
                f.write(text)
            model = BIFReader(path).get_model()
        queries = [{"evidence": {}, "marginals": marginals(model, {})}]
        for ev in EVIDENCE.get(model_id, []):
            queries.append({"evidence": ev, "marginals": marginals(model, ev)})
        doc = {
            "model": model_id,
            "reference": "reference marginals computed with pgmpy %s (exact variable elimination) on the "
            "bnlearn BIF file" % pgmpy.__version__,
            "pgmpy_version": pgmpy.__version__,
            "source": {"url": url, "sha256": sha},
            "queries": queries,
        }
        write_fixture(model_id, doc)


if __name__ == "__main__":
    main()
