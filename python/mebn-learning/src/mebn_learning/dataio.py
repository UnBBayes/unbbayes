"""The data folder format: one CSV per entity type plus ``schema.json`` (and ``truth.json`` when generated).

Layout of a folder::

    schema.json   types, relations, templates (attributes with their number of states), subclasses and
                  the order of the templates (the learner takes the order as given)
    <Type>.csv    one row per entity: ``id``, one column per relation that starts at the type (the id of
                  the related entity), one column per attribute (the state index) and one 0/1 column per
                  subclass
    truth.json    only for generated data: the planted theory (the ground truth)

Real databases are converted to this format by ``mebn-learning import`` (``relational.py``).
"""

from __future__ import annotations

import csv
import json
from pathlib import Path

import numpy as np

from .core import FK, Attr, Family, Feature, Gate, Schema, Skeleton, Slot, Step, Theory


def schema_to_dict(schema: Schema, order: list[str]) -> dict:
    """The JSON form of a schema and the template order."""
    return {
        "types": list(schema.types),
        "fks": [{"name": f.name, "src": f.src, "dst": f.dst} for f in schema.fks],
        "attrs": [{"name": a.name, "etype": a.etype, "r": a.r} for a in schema.attrs],
        "subs": {t: list(s) for t, s in schema.subs.items()},
        "order": list(order),
    }


def schema_from_dict(d: dict) -> tuple[Schema, list[str]]:
    """Inverse of :func:`schema_to_dict`; returns the schema and the template order."""
    schema = Schema(
        types=list(d["types"]),
        fks=[FK(f["name"], f["src"], f["dst"]) for f in d["fks"]],
        attrs=[Attr(a["name"], a["etype"], int(a["r"])) for a in d["attrs"]],
        subs={t: list(s) for t, s in d.get("subs", {}).items()},
    )
    return schema, list(d["order"])


def feature_to_dict(f: Feature) -> dict:
    """The JSON form of a feature (slot plus aggregator)."""
    return {"path": [{"fk": s.fk, "fwd": s.fwd} for s in f.slot.path], "attr": f.slot.attr, "agg": list(f.agg)}


def feature_from_dict(d: dict) -> Feature:
    """Inverse of :func:`feature_to_dict`."""
    path = tuple(Step(s["fk"], bool(s["fwd"])) for s in d["path"])
    return Feature(Slot(path, d["attr"]), tuple(d["agg"]))


def gate_to_dict(g: Gate | None) -> dict | None:
    return None if g is None else {"sub": g.sub, "positive": g.positive}


def gate_from_dict(d: dict | None) -> Gate | None:
    return None if d is None else Gate(d["sub"], bool(d["positive"]))


def theory_to_dict(theory: Theory) -> dict:
    """The JSON form of a (planted) theory, with its probability tables."""
    return {
        "order": list(theory.order),
        "families": {
            name: {
                "features": [feature_to_dict(f) for f in fam.features],
                "gate": gate_to_dict(fam.gate),
                "table": fam.table.tolist(),
                "default": None if fam.default is None else fam.default.tolist(),
            }
            for name, fam in theory.families.items()
        },
    }


def theory_from_dict(schema: Schema, d: dict) -> Theory:
    """Inverse of :func:`theory_to_dict`."""
    fams = {
        name: Family(
            name,
            [feature_from_dict(f) for f in fd["features"]],
            gate_from_dict(fd["gate"]),
            np.array(fd["table"], dtype=float),
            None if fd["default"] is None else np.array(fd["default"], dtype=float),
        )
        for name, fd in d["families"].items()
    }
    return Theory(schema, list(d["order"]), fams)


def write_dataset(
    folder: str | Path,
    schema: Schema,
    order: list[str],
    skel: Skeleton,
    values: dict[str, np.ndarray],
    theory: Theory | None = None,
    truth_extra: dict | None = None,
) -> None:
    """Write a data set (and the planted theory, if given) to ``folder`` (created if missing).

    ``schema`` is the schema of the *data* (what the learner sees). ``truth.json`` also carries the schema
    of the planted theory (it differs when a G-out mechanism adds a state for missing values) and the
    optional ``truth_extra`` entries (for example the G-out mechanism).
    """
    out = Path(folder)
    out.mkdir(parents=True, exist_ok=True)
    (out / "schema.json").write_text(json.dumps(schema_to_dict(schema, order), indent=2) + "\n")
    for t in schema.types:
        fks = [f for f in schema.fks if f.src == t]
        attrs = [a for a in schema.attrs if a.etype == t]
        subs = schema.subs.get(t, [])
        with open(out / f"{t}.csv", "w", newline="") as fh:
            w = csv.writer(fh)
            w.writerow(["id"] + [f.name for f in fks] + [a.name for a in attrs] + list(subs))
            for i in range(skel.n[t]):
                w.writerow(
                    [i]
                    + [int(skel.fk[f.name][i]) for f in fks]
                    + [int(values[a.name][i]) for a in attrs]
                    + [int(skel.sub[s][i]) for s in subs]
                )
    if theory is not None:
        truth = theory_to_dict(theory)
        truth["schema"] = schema_to_dict(theory.schema, theory.order)
        truth.update(truth_extra or {})
        (out / "truth.json").write_text(json.dumps(truth, indent=2) + "\n")


def read_dataset(folder: str | Path) -> tuple[Schema, list[str], Skeleton, dict[str, np.ndarray]]:
    """Read a folder written by :func:`write_dataset`.

    Raises ``ValueError`` with a message naming the file when a table is missing a column, an id is not
    the row number, a relation points outside its target table or an attribute value is out of range.
    """
    src = Path(folder)
    schema, order = schema_from_dict(json.loads((src / "schema.json").read_text()))
    n: dict[str, int] = {}
    rows: dict[str, list[dict[str, str]]] = {}
    for t in schema.types:
        path = src / f"{t}.csv"
        if not path.exists():
            raise ValueError(f"{path}: table file is missing")
        with open(path, newline="") as fh:
            rows[t] = list(csv.DictReader(fh))
        n[t] = len(rows[t])
    fk: dict[str, np.ndarray] = {}
    values: dict[str, np.ndarray] = {}
    sub: dict[str, np.ndarray] = {}

    def column(t: str, name: str) -> np.ndarray:
        try:
            return np.array([int(r[name]) for r in rows[t]], dtype=np.int64)
        except KeyError:
            raise ValueError(f"{src / (t + '.csv')}: column '{name}' is missing") from None
        except (TypeError, ValueError):  # a short row (None) or a non-integer cell
            raise ValueError(f"{src / (t + '.csv')}: column '{name}' has a missing or non-integer cell") from None

    for t in schema.types:
        if list(column(t, "id")) != list(range(n[t])):
            raise ValueError(f"{src / (t + '.csv')}: ids must be 0..{n[t] - 1} in row order")
    for f in schema.fks:
        fk[f.name] = column(f.src, f.name)
        if n[f.src] and (fk[f.name].min() < 0 or fk[f.name].max() >= n[f.dst]):
            raise ValueError(f"{src / (f.src + '.csv')}: relation '{f.name}' points outside {f.dst}")
    for a in schema.attrs:
        values[a.name] = column(a.etype, a.name)
        if n[a.etype] and (values[a.name].min() < 0 or values[a.name].max() >= a.r):
            raise ValueError(f"{src / (a.etype + '.csv')}: attribute '{a.name}' has a value outside 0..{a.r - 1}")
    for t, names in schema.subs.items():
        for s in names:
            col = column(t, s)
            if len(col) and (col.min() < 0 or col.max() > 1):  # 0 = not a member, 1 = member; nothing else
                raise ValueError(f"{src / (t + '.csv')}: subclass column '{s}' has a value outside 0..1")
            sub[s] = col.astype(bool)
    return schema, order, Skeleton(n, fk, sub), values


def read_truth(folder: str | Path, schema: Schema) -> Theory | None:
    """The planted theory of a generated folder, or ``None`` when ``truth.json`` is absent.

    The theory is read against the planted schema stored in ``truth.json`` when there is one (it can differ
    from the data schema: a G-out mechanism may add a state for missing values), else against ``schema``.
    """
    p = Path(folder) / "truth.json"
    if not p.exists():
        return None
    d = json.loads(p.read_text())
    planted = schema_from_dict(d["schema"])[0] if "schema" in d else schema
    return theory_from_dict(planted, d)


def read_mechanism(folder: str | Path) -> dict | None:
    """The G-out mechanism recorded in ``truth.json``, or ``None`` when the data has none."""
    p = Path(folder) / "truth.json"
    return json.loads(p.read_text()).get("mechanism") if p.exists() else None
