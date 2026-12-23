"""R24's structural floor, counted on the hidden-cause queries actually drawn (R25), from the drawn case files alone.

For each hidden-cause query, the ground network of its case world is rebuilt from the case file (entities, relations,
subclasses, states) and the theory, with the harness's own ``ve.ground``. The hidden nodes are the query node's ancestors
that are not in its evidence; their number must equal the query's recorded ``hidden`` (a check that the rebuild is the
world the draw used). A family (theory, attribute) counts for a kind when at least one of its hidden-cause queries
checks it:

- two parents: the family has two or more features (parent slots);
- a gate: the family has a gate (observed, R24);
- ANY over a to-many slot: the family has an ANY feature over a path with a backward step, and the query hid an
  instance of a slot that reaches two or more entities (the draw's ``to_many``);
- a hidden ancestor two steps above: some hidden node is a parent of a parent of the queried node.

Usage: python floor.py H9DIR OUT.json   (run with the harness's src on PYTHONPATH)
"""

import json
import sys
from pathlib import Path

import numpy as np

from mebn_learning import ve
from mebn_learning.core import Skeleton
from mebn_learning.dataio import schema_from_dict

KINDS = ("two_parents", "gate", "any_to_many", "hidden_ancestor_two_steps")


def idx(name: str) -> int:
    return int(name.rsplit("x", 1)[1])


def rebuild(theory: dict, fx: dict):
    schema, order = schema_from_dict(theory["schema"])
    n = {t: len(fx["entities"].get(t, [])) for t in schema.types}
    fk = {}
    for f in schema.fks:
        rows = fx["relations"][f.name]
        arr = np.zeros(n[f.src], dtype=np.int64)
        for s, d in rows:
            arr[idx(s)] = idx(d)
        assert len(rows) == n[f.src], (f.name, len(rows), n[f.src])
        fk[f.name] = arr
    sub = {s: np.asarray(v, dtype=bool) for s, v in fx.get("subclasses", {}).items()}
    skel = Skeleton(n, fk, sub)
    values = {a: np.asarray(v, dtype=np.int64) for a, v in fx["states"]["values"].items()}
    return schema, fx["states"]["order"], skel, values


def kinds_of_family(fam: dict) -> dict:
    feats = fam["map"]["features"]
    return {
        "two_parents": len(feats) >= 2,
        "gate": fam["map"].get("gate") is not None,
        "any_family": any(
            f["agg"][0] == "ANY" and any(not st["fwd"] for st in f["path"]) for f in feats
        ),
    }


def count(h9dir: Path) -> dict:
    theories = sorted(p for p in h9dir.iterdir() if p.is_dir() and p.name.startswith("h9-"))
    checked = {k: set() for k in KINDS}
    families_with_parent = 0
    families = 0
    hidden_queries = 0
    mismatches = []
    per_theory = {}
    for t in theories:
        theory = json.loads((t / "theory.json").read_text())
        fams = theory["families"]
        families += len(fams)
        families_with_parent += sum(1 for f in fams.values() if f["map"]["features"])
        fk = {a: kinds_of_family(f) for a, f in fams.items()}
        tchk = {k: set() for k in KINDS}
        for cf in sorted(t.glob("case-*.json")):
            fx = json.loads(cf.read_text())
            schema, order, skel, values = rebuild(theory, fx)
            net = ve.ground(schema, skel, values, theory, order)
            for q in fx["queries"]:
                if q["kind"] != "hidden_cause":
                    continue
                hidden_queries += 1
                node = (q["attr"], idx(q["entity"]))
                ev = {(e["attr"], idx(e["entity"])) for e in q["evidence"]}
                anc = ve._ancestors(net, [node]) - {node}
                hid = anc - ev
                if len(hid) != q["hidden"]:
                    mismatches.append(f"{t.name}:{cf.stem}:{q['attr']}({q['entity']}) hidden {len(hid)} vs {q['hidden']}")
                k = fk[q["attr"]]
                grand = {g for p in net.parents[node] for g in net.parents[p]}
                hits = {
                    "two_parents": k["two_parents"],
                    "gate": k["gate"],
                    "any_to_many": k["any_family"] and bool(q.get("to_many")),
                    "hidden_ancestor_two_steps": bool(grand & hid),
                }
                for kind, hit in hits.items():
                    if hit:
                        checked[kind].add((t.name, q["attr"]))
                        tchk[kind].add(q["attr"])
        per_theory[t.name] = {k: sorted(v) for k, v in tchk.items()}
    return {
        "theories": len(theories),
        "families": families,
        "families_with_a_parent": families_with_parent,
        "hidden_cause_queries": hidden_queries,
        "rebuild_mismatches": mismatches,
        "floor": {k: len(v) for k, v in checked.items()},
        "floor_met": all(len(v) >= 5 for v in checked.values()),
        "families_checked": {k: sorted(f"{a}:{b}" for a, b in v) for k, v in checked.items()},
        "per_theory": per_theory,
    }


if __name__ == "__main__":
    out = count(Path(sys.argv[1]))
    Path(sys.argv[2]).write_text(json.dumps(out, indent=1) + "\n")
    print(json.dumps({k: out[k] for k in ("theories", "families", "families_with_a_parent", "hidden_cause_queries", "floor", "floor_met")}))
    print("rebuild mismatches:", len(out["rebuild_mismatches"]), out["rebuild_mismatches"][:3])
