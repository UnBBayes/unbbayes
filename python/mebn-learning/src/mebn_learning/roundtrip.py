"""Fixtures for the round trip of an exported theory (#1756): the data as findings, and the learner's own answers.

``roundtrip_fixture`` turns a data set and the theory learned from it into a dict with

* ``entities``, ``relations``, ``subclasses`` and ``states``: the data as findings an MTheory can be queried with (entity
  names are ``<type>x<index>``, states are indexes into the template's states);
* ``queries``: for a sample of (template, entity) pairs, the row of probabilities the learner's table gives that entity. The
  row is found with the learner's own aggregate columns (``Grounder.column``), the gate mask and the table of the theory
  file, and *not* with anything of the exporter, so it is an independent answer for the Java side to match.

The Java test of the module ``unbbayes.learning.mebn`` exports the theory, loads the findings of every template that comes
before the queried one in the theory's order (its possible causes), queries UnBBayes and compares. Run
``python -m mebn_learning.roundtrip DATA THEORY OUT.json`` for one data set. New code that no frozen command imports.
"""

from __future__ import annotations

import argparse
import json
from pathlib import Path

import numpy as np

from .core import Grounder, Schema, Skeleton, config_index
from .dataio import feature_from_dict, gate_from_dict, read_dataset


def entity_name(etype: str, i: int) -> str:
    return f"{etype}x{i}"


def expected_rows(schema: Schema, skel: Skeleton, values: dict[str, np.ndarray], theory: dict, attr: str) -> np.ndarray:
    """Row of the learner's table for every entity of ``attr``'s type: shape (entities, states)."""
    g = Grounder(schema, skel)
    fam = theory["families"][attr]
    etype = schema.attr(attr).etype
    n = skel.n[etype]
    table = np.asarray(fam["map"]["table"], dtype=float)
    feats = [feature_from_dict(f) for f in fam["map"]["features"]]
    if feats:
        cols, cards = zip(*[g.column(etype, f, values) for f in feats])
        cfg, _ = config_index(list(cols), list(cards), n)
    else:
        cfg = np.zeros(n, dtype=np.int64)
    gate = gate_from_dict(fam["map"]["gate"])
    if gate is not None:
        mask = g.gate_mask(gate, etype)
        cfg = np.where(mask, cfg, len(table) - 1)  # the last row is the default of a gated table
    return table[cfg]


def related_counts(schema: Schema, skel: Skeleton, values: dict[str, np.ndarray], theory: dict, attr: str) -> list[dict]:
    """For every feature of ``attr``'s family, the number of related instances each entity has and the parent's states.

    An SSBN has one parent node per related instance, so the size of the entity's table in UnBBayes is the child's states
    times the parent's states to the power of this count: the quantity the export's cap K is about.
    """
    g = Grounder(schema, skel)
    fam = theory["families"][attr]
    etype = schema.attr(attr).etype
    out = []
    for fd in fam["map"]["features"]:
        f = feature_from_dict(fd)
        total = g.counts(etype, f.slot, values).sum(axis=1)
        out.append({"attr": f.slot.attr, "states": schema.attr(f.slot.attr).r, "counts": [int(x) for x in total]})
    return out


def roundtrip_fixture(
    schema: Schema,
    order: list[str],
    skel: Skeleton,
    values: dict[str, np.ndarray],
    theory: dict,
    queries_per_template: int = 2,
    seed: int = 0,
) -> dict:
    rng = np.random.default_rng(seed)
    entities = {t: [entity_name(t, i) for i in range(skel.n[t])] for t in schema.types}
    relations = {
        f.name: [[entity_name(f.src, i), entity_name(f.dst, int(j))] for i, j in enumerate(skel.fk[f.name])]
        for f in schema.fks
    }
    subclasses = {
        s: [bool(b) for b in skel.sub[s]] for subs in schema.subs.values() for s in subs if s in skel.sub
    }
    states = {a.name: [int(x) for x in values[a.name]] for a in schema.attrs}
    queries = []
    for attr in order:
        etype = schema.attr(attr).etype
        rows = expected_rows(schema, skel, values, theory, attr)
        related = related_counts(schema, skel, values, theory, attr)
        picks = rng.choice(skel.n[etype], size=min(queries_per_template, skel.n[etype]), replace=False)
        for i in sorted(int(p) for p in picks):
            queries.append(
                {
                    "attr": attr,
                    "entity": entity_name(etype, i),
                    "states": schema.attr(attr).r,
                    "expected": [float(x) for x in rows[i]],
                    "related": [{"attr": r["attr"], "states": r["states"], "count": r["counts"][i]} for r in related],
                }
            )
    return {
        "entities": entities,
        "relations": relations,
        "subclasses": subclasses,
        "states": {"order": list(order), "values": states},
        "queries": queries,
    }


def main(argv: list[str] | None = None) -> int:
    p = argparse.ArgumentParser(description=__doc__.splitlines()[0])
    p.add_argument("data", type=Path, help="a data set folder")
    p.add_argument("theory", type=Path, help="the theory.json learned from it")
    p.add_argument("out", type=Path, help="the fixture to write")
    p.add_argument("--queries", type=int, default=2, help="queries per template (default 2)")
    p.add_argument("--seed", type=int, default=0)
    args = p.parse_args(argv)
    schema, order, skel, values = read_dataset(args.data)
    theory = json.loads(args.theory.read_text())
    fx = roundtrip_fixture(schema, order, skel, values, theory, args.queries, args.seed)
    args.out.write_text(json.dumps(fx, indent=1) + "\n")
    print(f"wrote {args.out} ({len(fx['queries'])} queries)")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
