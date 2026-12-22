# /// script
# requires-python = ">=3.11"
# dependencies = ["pgmpy==1.1.2"]
# ///
# Copyright (C) 2026 UnBBayes contributors. Licensed under the GNU LGPL v3 (see LICENSE.txt).
"""Write the reference marginals computed with pgmpy, which the gallery import tests check UnBBayes against (#1317).

Usage, from the repository root (uv reads the pinned dependency above):

    uv run tools/gallery/make_reference_marginals.py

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
import tempfile
import urllib.request

import pgmpy
from pgmpy.inference import VariableElimination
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
        out = os.path.join(FIXTURES, model_id + ".marginals.json")
        with open(out, "w", encoding="utf-8") as f:
            json.dump(doc, f, indent=1, sort_keys=True)
            f.write("\n")
        print("wrote", os.path.relpath(out))


if __name__ == "__main__":
    main()
