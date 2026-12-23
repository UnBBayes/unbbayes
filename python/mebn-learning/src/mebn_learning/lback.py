"""The run record of the learn-back demonstration (evaluation plan, section 2.6; #2567): populations, sizes and seeds.

Plan 2.6 asks that the populations, at least two sizes and the seeds of the demonstration be fixed in a *run record*, a
commit made before any learner runs on the data. This module is the part of that record that code computes:

- a **population rule** per model: how many entities of each type a size has, and how each relation given as data (a
  relation to one entity, V2; a true-or-false relation of two entities, V3; a gate) is drawn;
- the **seeds**: each data set's base seed is the first eight hexadecimal digits, read as an integer, of the SHA-256 of
  ``<BASE>:<S>``, where ``BASE`` is a development string of this record and ``S`` names the data set
  (``L-back/<model>/x<scale>/<train|test>``), the derivation of plan section 1, rule 2, with ``BASE`` in place of a
  run-freeze commit. Item ``i`` uses base + ``i``;
- ``populations``: writes every population of the record to a folder, with their SHA-256 in ``populations.json``.

Every number obtained from these data is *learn-back (demonstration)*: development data, never confirmation, and never
pooled with another set (plan 2.6, rule 1). No frozen command imports this module.
"""

from __future__ import annotations

import argparse
import hashlib
import json
import random
import sys
from collections.abc import Callable
from dataclasses import dataclass
from pathlib import Path

#: The development base of the seeds. It is no commit (it is not 40 hexadecimal digits), and no data set of the freeze
#: record is named ``L-back/...``; a test checks both against the committed freeze record.
BASE = "L-back development 2026-12-23"
#: Scale 1 is the committed sample population of each model (#1911); each model's ``scales`` lists the two it runs at.
#: Training worlds per model and scale; each has a test world of its own, drawn by the same rule with its own seed.
ITEMS = 5
#: A smoke run at scale 1, one world per model, to check the pipeline end to end. Its numbers are **not counted**: scale 1
#: has fewer target entities than the decision-quality budget's minimum of 5.
SMOKE_SCALE = 1
SMOKE_ITEMS = 1
ROLES = ("train", "test")


def seed_base(data_set: str, base: str = BASE) -> int:
    """The base seed of a data set: the first eight hex digits of SHA-256(``<base>:<data_set>``) as an integer."""
    return int(hashlib.sha256(f"{base}:{data_set}".encode()).hexdigest()[:8], 16)


def data_set_name(model: str, scale: int, role: str, smoke: bool = False) -> str:
    """``S`` of a data set of this record, for example ``L-back/vehicle-identification/x10/train``; the smoke run's
    data sets are ``L-back/<model>/x1-smoke/<role>``."""
    return f"L-back/{model}/x{scale}{'-smoke' if smoke else ''}/{role}"


def seed(model: str, scale: int, role: str, item: int, smoke: bool = False) -> int:
    """The seed of one world: its data set's base seed plus the item's index. The same integer seeds the population
    rule (Python's ``random.Random``) and the sampler (the Java side), which are separate generators. ``smoke`` names
    the smoke run's data set (``x1-smoke``); ``worlds`` computes every seed through this function."""
    return seed_base(data_set_name(model, scale, role, smoke)) + item


def _names(prefix: str, n: int) -> list[str]:
    return [f"{prefix}{i + 1}" for i in range(n)]


def _rel(node: str, args: list[str], value: str) -> dict:
    return {"node": node, "args": args, "value": value}


def vehicle_identification(scale: int, rng: random.Random) -> dict:
    """Vehicle Identification: per scale 2 regions, 3 objects and 3 reports, and 2 time steps at every scale.

    - ``Location(object)`` (V2): a region drawn uniformly.
    - ``ReportedObject(report)`` (V2): an object drawn uniformly, with replacement.
    - ``ReportedRegion(report)`` (V2): the region of the reported object, ``Location(ReportedObject(report))``. The
      model reads both relations in one MFrag; a report about an object placed in another region would describe no
      situation the model was built for.
    """
    regions, objects, reports = _names("r", 2 * scale), _names("o", 3 * scale), _names("p", 3 * scale)
    location = {o: rng.choice(regions) for o in objects}
    rels = [_rel("Location", [o], location[o]) for o in objects]
    about = {p: rng.choice(objects) for p in reports}
    rels += [_rel("ReportedObject", [p], about[p]) for p in reports]
    rels += [_rel("ReportedRegion", [p], location[about[p]]) for p in reports]
    return {
        "entities": {"Region": regions, "Object": objects, "Report": reports, "TimeStep": ["T0", "T1"]},
        "relations": rels,
    }


#: Fraud v04: participants and committee members per procurement (a fixed fan-in keeps every table of the ground
#: network the same size at every scale), and the chance that two people paired as housemates share an address.
FRAUD_PARTICIPANTS = 3
FRAUD_COMMITTEE = 2
FRAUD_SAME_ADDRESS = 0.5
FRAUD_FINISHED = 0.5


def fraud_v04(scale: int, rng: random.Random) -> dict:
    """Fraud in Public Procurement v04: per scale 2 agencies, 3 enterprises, 4 people and 2 procurements.

    - ``worksFor(person)``, ``hasProcurementOwner(procurement)`` (V2): an agency drawn uniformly (no context reads
      them, so the sampler grounds neither; they are given for completeness).
    - ``isParticipantIn(enterprise, procurement)`` (V3): 3 enterprises per procurement, drawn without replacement;
      every other pair false.
    - ``hasWinnerOfProcurement(procurement)`` (V2): one of its participants, drawn uniformly.
    - ``isMemberOfCommittee(person, procurement)`` (V3): 2 people per procurement, drawn without replacement.
    - ``isResponsibleFor(person, enterprise)`` (V3): one person per enterprise, drawn uniformly; a person may answer
      for several enterprises.
    - ``livesAtSameAddress(person, person)`` (V3, symmetric): the people are shuffled into consecutive pairs, and each
      pair shares an address with probability 0.5, in both orders; a person with themself, and every other pair, false.
    - ``isProcurementFinished(procurement)`` (a gate that two contexts read): true with probability 0.5.

    Every pair of each V3 relation is given, false pairs included: a pair that is not given is unknown, not false.
    """
    agencies, enterprises = _names("a", 2 * scale), _names("e", 3 * scale)
    people, procurements = _names("p", 4 * scale), _names("c", 2 * scale)
    rels = [_rel("worksFor", [p], rng.choice(agencies)) for p in people]
    rels += [_rel("hasProcurementOwner", [c], rng.choice(agencies)) for c in procurements]
    participants = {c: set(rng.sample(enterprises, FRAUD_PARTICIPANTS)) for c in procurements}
    rels += [_rel("hasWinnerOfProcurement", [c], rng.choice(sorted(participants[c]))) for c in procurements]
    rels += [
        _rel("isParticipantIn", [e, c], str(e in participants[c]).lower()) for c in procurements for e in enterprises
    ]
    committee = {c: set(rng.sample(people, FRAUD_COMMITTEE)) for c in procurements}
    rels += [_rel("isMemberOfCommittee", [p, c], str(p in committee[c]).lower()) for c in procurements for p in people]
    responsible = {e: rng.choice(people) for e in enterprises}
    rels += [_rel("isResponsibleFor", [p, e], str(responsible[e] == p).lower()) for p in people for e in enterprises]
    shuffled = people[:]
    rng.shuffle(shuffled)
    same = set()
    for a, b in zip(shuffled[0::2], shuffled[1::2]):
        if rng.random() < FRAUD_SAME_ADDRESS:
            same |= {(a, b), (b, a)}
    rels += [_rel("livesAtSameAddress", [a, b], str((a, b) in same).lower()) for a in people for b in people]
    rels += [_rel("isProcurementFinished", [c], str(rng.random() < FRAUD_FINISHED).lower()) for c in procurements]
    return {
        "entities": {
            "Enterprise": enterprises,
            "Person": people,
            "Procurement": procurements,
            "PublicAgency": agencies,
        },
        "relations": rels,
    }


@dataclass(frozen=True)
class Model:
    """A model of the record: its id in data set names, its MTheory under ``examples/mebn``, its population rule."""

    id: str
    name: str
    mtheory: str
    rule: Callable[[int, random.Random], dict]
    #: The two sizes, as multiples of the committed sample population (a choice of this record). Fraud v04 stops at 5:
    #: its ground network grows with the square of the scale (pairs of people), and at 10 the grounding ran out of a 3 GB
    #: heap (5: 1,980 ground nodes, 3 s, 1.0 GB; 7: 3,752 nodes, 44 s, 1.3 GB).
    scales: tuple[int, int]


MODELS = (
    Model(
        "vehicle-identification",
        "Vehicle Identification",
        "VehicleIdentification/VehicleIdentification.ubf",
        vehicle_identification,
        (10, 20),
    ),
    Model("fraud-v04", "Fraud in Public Procurement v04", "CGU/FraudInPublicProcurement-v04.ubf", fraud_v04, (3, 5)),
)


def template_order(model: Model, examples: Path) -> list[str]:
    """The template order given to the learner (plan 2.6): an order of the reference inside the language in which
    every stated arc goes from an earlier variable to a later one, choosing at each step the first variable by name
    (Python's string order) among those whose stated parents are all placed.

    The variables are the model's resident nodes that the language states (``coverage``), less the relations the
    population gives as data, which are no templates. The arcs are the stated arcs of the reference (an arc whose
    parent the local distribution never names is left out, as coverage leaves it out). The names are the MTheory's; a
    run maps them to the learner's ``Table.Column`` names through ``mapping.json``.
    """
    from .coverage import Graph, analyse

    owl = (examples / model.mtheory).with_suffix(".owl")
    cov = analyse(Graph.from_path(owl), model.name)
    given = {r["node"] for r in model.rule(1, random.Random(0))["relations"]}
    residents = {r.split("#")[-1].removeprefix("Domain_Res.") for r in Graph.from_path(owl).of_type("Domain_Res")}
    variables = sorted(residents - given - set(cov.not_stated_vars))
    parents: dict[str, set[str]] = {v: set() for v in variables}
    for arc in cov.stated_arcs:
        child, parent = (side.strip().split("(")[0] for side in arc.label.split("<-"))
        if child in parents and parent in parents:
            parents[child].add(parent)
    order: list[str] = []
    while len(order) < len(variables):
        ready = [v for v in variables if v not in order and parents[v] <= set(order)]
        if not ready:  # a cycle: the reference of a hand-built model has none, so this is a bug
            raise ValueError(f"{model.name}: the stated arcs have a cycle among {sorted(set(variables) - set(order))}")
        order.append(ready[0])
    return order


def mechanical_targets(model: Model, examples: Path) -> list[str]:
    """The targets of the mechanical decision queries (plan section 4): every variable of the reference inside the
    language that has a stated parent or child there, in template order. Their states are chosen after sampling."""
    from .coverage import analyse_file

    order = template_order(model, examples)
    touched: set[str] = set()
    for arc in analyse_file((examples / model.mtheory).with_suffix(".owl")).stated_arcs:
        child, parent = (side.strip().split("(")[0] for side in arc.label.split("<-"))
        if child in order and parent in order:
            touched |= {child, parent}
    return [v for v in order if v in touched]


def context_check(owl: Path, node: str) -> dict:
    """What every context node of an MTheory reads, for the exactness claim of a two-pass sampler (#2567, option (a)).

    A sampler that draws ``node``'s ancestors and ``node``, then grounds the rest with ``node`` as a finding, samples the
    joint exactly when (1) no context node reads a descendant of ``node``, and (2) the MFrags of ``node`` and of its
    ancestors read in their contexts only relations given as data. This returns, over the whole MTheory (arcs stated
    or not): each top-level context node with its MFrag, its built-in or random variable, and the resident nodes it
    reads (through inner terms; an equality of ordinary variables reads none); ``node``'s descendants and ancestors; the
    contexts of the ancestors' MFrags; and ``reads_descendant``, the context nodes that read a descendant.
    """
    from .coverage import Graph

    g = Graph.from_path(owl)
    short = lambda x: x.split("#")[-1].removeprefix("Domain_Res.")
    res = set(g.of_type("Domain_Res"))

    def args(n: str) -> list[str]:
        items = []
        for r in g.out(n, "hasArgument", "isArgumentOf"):
            num, term = g.lit(r, "hasArgNumber"), g.out(r, "hasArgTerm", "isArgTermIn")
            items.append((int(num[0]) if num and num[0].strip().isdigit() else 99, term[0] if term else ""))
        return [t for _, t in sorted(items) if t]

    def base(n: str) -> str:
        if "Generative_input" in g.types[n]:
            inst = g.out(n, "isInputInstanceOf", "hasInputInstance")
            return inst[0] if inst else n
        return n

    parents = {r: {base(p) for p in g.out(r, "hasParent", "isParentOf")} for r in res}
    children: dict[str, set[str]] = {r: set() for r in res}
    for r, ps in parents.items():
        for q in ps:
            children.setdefault(q, set()).add(r)

    def closure(start: str, step: dict[str, set[str]]) -> set[str]:
        seen, todo = set(), [start]
        while todo:
            for x in step.get(todo.pop(), ()):
                if x not in seen:
                    seen.add(x)
                    todo.append(x)
        return seen

    target = next(r for r in res if short(r) == node)
    down, up = closure(target, children), closure(target, parents)

    def reads(c: str) -> set[str]:
        out = {r for r in g.out(c, "isContextInstanceOf", "hasContextInstance") if r in res}
        for t in args(c) + g.out(c, "hasInnerTerm", "isInnerTermOf"):
            if "Context" in g.types[t]:
                out |= reads(t)
            elif t in res or "Generative_input" in g.types[t]:
                out.add(base(t))
        return out

    ctx = g.of_type("Context")
    inner = {t for c in ctx for t in args(c) if "Context" in g.types[t]}
    inner |= {t for c in ctx for t in g.out(c, "hasInnerTerm", "isInnerTermOf")}
    top = sorted((c for c in ctx if c not in inner and g.out(c, "isContextNodeIn", "hasContextNode")), key=short)
    rows = []
    for c in top:
        mfrag = g.out(c, "isContextNodeIn", "hasContextNode")
        rows.append(
            {
                "context": short(c),
                "mfrag": short(mfrag[0]) if mfrag else "?",
                "variable": [short(x) for x in g.out(c, "isContextInstanceOf", "hasContextInstance")],
                "reads": sorted(short(r) for r in reads(c)),
            }
        )
    ancestor_mfrags = {}
    for a in sorted(up | {target}, key=short):
        mf = g.out(a, "isResidentNodeIn", "hasResidentNode")
        ancestor_mfrags[short(a)] = sorted(r["context"] for r in rows if mf and r["mfrag"] == short(mf[0]))
    names_down = {short(d) for d in down}
    return {
        "node": node,
        "contexts": rows,
        "descendants": sorted(names_down),
        "ancestors": sorted(short(a) for a in up),
        "ancestor_mfrag_contexts": ancestor_mfrags,
        "reads_descendant": [r["context"] for r in rows if set(r["reads"]) & names_down],
    }


def population(model: Model, scale: int, world_seed: int) -> dict:
    """The population of one world: the model's rule at a scale, drawn with the world's seed."""
    return model.rule(scale, random.Random(world_seed))


def canonical(obj) -> bytes:
    """The bytes a population is written as, so that its SHA-256 is the same on every machine."""
    return (json.dumps(obj, sort_keys=True, separators=(",", ":")) + "\n").encode()


def worlds() -> list[dict]:
    """Every world of the record, in a fixed order: model, then the smoke run, then each scale, item and role.
    ``counted`` is false for the smoke run's worlds."""
    out = []
    for m in MODELS:
        runs = [(SMOKE_SCALE, SMOKE_ITEMS, True)] + [(k, ITEMS, False) for k in m.scales]
        for scale, items, smoke in runs:
            for item in range(items):
                for role in ROLES:
                    s = data_set_name(m.id, scale, role, smoke)
                    tag = f"x{scale}-smoke" if smoke else f"x{scale}"
                    out.append(
                        {
                            "model": m.id,
                            "scale": scale,
                            "counted": not smoke,
                            "role": role,
                            "item": item,
                            "data_set": s,
                            "seed": seed(m.id, scale, role, item, smoke),
                            "file": f"{m.id}-{tag}-{role}-{item}.population.json",
                        }
                    )
    return out


def write_populations(out: Path) -> dict:
    """Write every population of the record into ``out`` and ``populations.json``, which lists each world with its
    seed and the SHA-256 of its population file."""
    out.mkdir(parents=True, exist_ok=True)
    by_id = {m.id: m for m in MODELS}
    listing = []
    for w in worlds():
        data = canonical(population(by_id[w["model"]], w["scale"], w["seed"]))
        (out / w["file"]).write_bytes(data)
        listing.append({**w, "sha256": hashlib.sha256(data).hexdigest()})
    record = {"base": BASE, "items": ITEMS, "worlds": listing}
    (out / "populations.json").write_text(json.dumps(record, indent=1) + "\n", encoding="utf-8")
    return record


def main(argv: list[str] | None = None) -> int:
    p = argparse.ArgumentParser(prog="python -m mebn_learning.lback", description=__doc__.splitlines()[0])
    sub = p.add_subparsers(dest="cmd", required=True)
    w = sub.add_parser("populations", help="write every population of the run record to a folder")
    w.add_argument("--out", type=Path, required=True)
    args = p.parse_args(argv)
    if args.cmd == "populations":
        rec = write_populations(args.out)
        print(f"wrote {len(rec['worlds'])} populations to {args.out}")
    return 0


if __name__ == "__main__":
    sys.exit(main())
