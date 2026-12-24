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


def model(owl: Path, drawn: Collection[str] = ()) -> coverage.Coverage:
    """The analysis of a model, whose relations are given as data, except those in ``drawn``."""
    try:
        found = coverage.analyse_file(owl, drawn)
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
            if not isinstance(name, str):
                refuse(f"{t}: {name!r} is no name in quotes")
            if name.upper() in types:
                refuse(f"the entity name {name!r} is used twice (names are compared without case)")
            types[name.upper()] = t
    found = Given({t: len(names) for t, names in doc["entities"].items()}, set(), {})
    true: dict[str, set[tuple[str, ...]]] = {}
    rows = doc.get("relations", [])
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
        truth = value in ("true", "false")
        if not truth and value.upper() not in types:
            refuse(f"{said}: the value must be true, false or an entity of the population")
        if len(args) > 2 or (len(args) == 2 and not truth):
            refuse(f"{said}: a relation has one entity, or two with true or false")
        if len(args) == 2:
            found.relations.add(node)
            pairs = true.setdefault(node, set())
            if value == "true":
                pairs.add(tuple(a.upper() for a in args))
        elif not truth:
            found.relations.add(node)
    found.pairs = {node: (c.variables[node].arguments[0], len(pairs)) for node, pairs in true.items()}
    return found


def _relations(c: coverage.Coverage) -> set[str]:
    return {v for v, x in c.variables.items() if x.rule in ("V2", "V3")}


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
    """The JSON-ready description: ``attributes``, ``arcs`` (how many), ``learnable`` (how many of them), ``not_learnable`` (each other
    arc, with its reason) and, with a population, ``not_given`` (the relations it leaves out, which are then drawn like an attribute and
    link nothing) and ``things``. Without a population, every relation counts as given."""
    owl = owl_of(mtheory_file)
    c = model(owl)
    links = _relations(c)
    g = None if population is None else given(c, population)
    not_given: list[str] = []
    if g is not None:
        not_given = sorted(links - g.relations)
        links = g.relations
        c = model(owl, not_given)
    attributes = sorted(set(c.variables) - links)
    return {
        "attributes": attributes,
        "arcs": len(c.counted),
        "learnable": len(c.stated_arcs),
        "not_learnable": c.not_learnable(),
        **({} if g is None else {"not_given": not_given, "things": things(c, attributes, g)}),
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
