"""What there is to learn in a check of the learner, before it runs (#3024): the model to recover, which of its arcs the learner has no way to
express, and how many rows a population gives. Reads files only: no Java, nothing sampled, nothing written. See docs/e2e.md.
"""

from __future__ import annotations

import json
import math
import xml.etree.ElementTree as ET
from collections.abc import Collection, Mapping
from dataclasses import dataclass
from pathlib import Path
from typing import NoReturn, TextIO

from . import coverage
from .e2e import InputError, _read_ubf, guarded, read_population
from .progress import Progress


def owl_of(mtheory_file: Path) -> Path:
    """The OWL file of the MTheory in a ``.ubf`` file. Raises :class:`InputError` when there is none."""
    src = Path(mtheory_file)
    if not src.is_file():
        raise InputError(f"{src}: no such MTheory file")
    if src.suffix.lower() != ".ubf":
        raise InputError(f"{src}: the MTheory must be a .ubf file")
    return _read_ubf(src)[2]


def model(owl: Path, columns: Collection[str] | None = None) -> coverage.Coverage:
    """The analysis of a model, of which ``columns`` are columns in the data (:func:`coverage.analyse`)."""
    try:
        found = coverage.analyse_file(owl, columns)
    except ET.ParseError as e:
        raise InputError(f"{owl}: cannot read the model: {e}") from None
    if not found.resident:
        raise InputError(f"{owl}: no PR-OWL 1 model: it has no resident nodes")
    return found


@dataclass
class Given:
    """What a population gives for a model."""

    many: dict[str, int]  # the entities of each type
    relations: set[str]  # the variables that are links or pairs in the tables, not columns to learn
    pairs: dict[str, tuple[str, int]]  # a relation of two entities: the type of the first, and how many pairs are true
    partly: list[dict]  # what is given for some entities or pairs only: the variable, for how many, and of how many


def given(c: coverage.Coverage, population: Path) -> Given:
    """Read a population, and refuse what the sampler would refuse for this model (``Grounder`` and ``TableWriter`` in Java)."""

    def refuse(why: str) -> NoReturn:
        raise InputError(f"{population}: {why}")

    doc = read_population(population)
    types: dict[str, str] = {}  # the sampler compares names without case
    for t, names in doc["entities"].items():
        if t not in c.entity_types:
            refuse(f"the model has no entity type {t!r}; it has {', '.join(sorted(c.entity_types))}")
        for name in names:
            if not isinstance(name, str) or not name:
                refuse(f"{t}: {json.dumps(name)} is no name in quotes")
            if name.upper() in types:
                refuse(f"the entity name {name!r} is used twice (names are compared without case)")
            types[name.upper()] = t
    found = Given({t: len(names) for t, names in doc["entities"].items()}, set(), {}, [])
    said_of: dict[str, dict[tuple[str, ...], str]] = {}
    rows = doc.get("relations") or []
    if not isinstance(rows, list):
        refuse("'relations' must be a list")
    for r in rows:
        node, args, value = (r.get(k) for k in ("node", "args", "value")) if isinstance(r, dict) else (None, None, None)
        if not isinstance(node, str) or not isinstance(args, list) or not isinstance(value, str):
            refuse(
                f"each of its relations needs a 'node', a list of 'args' and a 'value' in quotes, not {json.dumps(r)}"
            )
        said = f"{node}({', '.join(map(str, args))}) = {value}"
        if node not in c.variables:
            refuse(f"{said}: the model has no variable {node!r}")
        wanted = c.variables[node].arguments
        have = [types.get(a.upper()) if isinstance(a, str) else None for a in args]
        if have != wanted:
            refuse(f"{said}: its arguments must be entities of {', '.join(wanted)}, in this order")
        takes = c.variables[node].values
        if takes == "categorical":
            refuse(f"{said}: {node} has states, so it is drawn and can't be given")
        if takes == "boolean" and value not in ("true", "false"):
            refuse(f"{said}: the value must be true or false")
        if takes.startswith("entity:") and types.get(value.upper()) != takes.removeprefix("entity:"):
            refuse(f"{said}: the value must be an entity of {takes.removeprefix('entity:')}")
        if len(args) > 2 or (len(args) == 2 and takes != "boolean"):
            refuse(f"{said}: a relation has one entity, or two with true or false")
        if len(args) == 2 or takes != "boolean":
            found.relations.add(node)
        before = said_of.setdefault(node, {}).setdefault(tuple(a.upper() for a in args), value)
        if before != value and takes == "boolean":
            refuse(f"{said}: it is given as {before} too")
    for node, values in sorted(said_of.items()):
        arguments = c.variables[node].arguments
        if len(arguments) == 2:
            found.pairs[node] = arguments[0], sum(v == "true" for v in values.values())
        of = math.prod(found.many[t] for t in arguments)
        if len(values) < of:
            found.partly.append({"variable": node, "given": len(values), "of": of})
    return found


def things(c: coverage.Coverage, attributes: list[str], g: Given) -> list[dict]:
    """For each entity type of the population, how many there are and the rows they give: first those of its own table, then those of each
    table of tuples or pairs that starts with it (docs/sampling.md). A table without rows is left out."""
    tables = dict(g.pairs)
    for v in attributes:
        args = c.variables[v].arguments
        if len(args) > 1:
            tables["_".join(args)] = args[0], math.prod(g.many.get(t, 0) for t in args)
    return [
        {
            "type": t,
            "many": n,
            "rows": [n, *(rows for _, (first, rows) in sorted(tables.items()) if first == t and rows)],
        }
        for t, n in g.many.items()
    ]


def describe(mtheory_file: Path, population: Path | None = None) -> dict:
    """The JSON-ready description: ``attributes``, ``arcs`` (how many), ``learnable`` (how many of them) and ``not_learnable`` (each other
    arc, with its reason). With a population also ``not_given`` (the relations it leaves out, which are then drawn like an attribute and
    link nothing), ``partly_given``, ``no_values`` (the ones that can't be drawn, because their values are entities of a type that has none) and
    ``things``. Without a population, every relation counts as given."""
    owl = owl_of(mtheory_file)
    c = model(owl)
    attributes = sorted(set(c.variables) - c.relations)
    more = {}
    if population is not None:
        g = given(c, population)
        attributes = sorted(
            v for v, x in c.variables.items() if v not in g.relations and all(g.many.get(t) for t in x.arguments)
        )
        drawn_from = {
            v: c.variables[v].values.removeprefix("entity:")
            for v in attributes
            if c.variables[v].values.startswith("entity:")
        }
        more = {
            "not_given": [v for v in attributes if v in c.relations],
            "partly_given": g.partly,
            "no_values": [{"variable": v, "type": t} for v, t in drawn_from.items() if not g.many.get(t)],
            "things": things(c, attributes, g),
        }
        c = model(owl, attributes)
    return {
        "attributes": attributes,
        "arcs": len(c.counted),
        "learnable": len(c.stated_arcs),
        "not_learnable": c.not_learnable(),
        **more,
    }


def _count(n: int, what: str) -> str:
    return f"{n:,} {what}{'' if n == 1 else 's'}"


def says(d: Mapping) -> str:
    """The description in words."""
    lines = [
        f"{_count(len(d['attributes']), 'attribute')} to learn.",
        f"The model has {_count(d['arcs'], 'arc')}, and the learner can express {d['learnable']} of them.",
        *(f"  Not {a['arc']}: {a['reason']}" for a in d["not_learnable"]),
        *(
            f"The population doesn't give {r}, so it is drawn like an attribute and links nothing."
            for r in d.get("not_given", [])
        ),
        *(
            f"The population gives {p['variable']} for {p['given']:,} of {p['of']:,} only. A run may refuse that."
            for p in d.get("partly_given", [])
        ),
        *(
            f"{n['variable']} can't be drawn: its values are entities of {n['type']}, and the population has none. A run stops there."
            for n in d.get("no_values", [])
        ),
        *(
            f"{t['type']}: {t['many']:,}, which gives {' + '.join(f'{r:,}' for r in t['rows'])} rows"
            for t in d.get("things", [])
        ),
    ]
    return "\n".join(lines)


def run(mtheory_file: str | Path, population: str | Path | None = None, events: TextIO | None = None) -> int:
    """Print the description, and give it to ``events`` as the ``detail`` of the step ``describe``. The exit code: 0 done, 2 bad input."""
    progress = Progress(events)

    def work() -> str:
        with progress.step("describe") as detail:
            detail.update(describe(Path(mtheory_file), None if population is None else Path(population)))
        return says(detail)

    return guarded(progress, work)
