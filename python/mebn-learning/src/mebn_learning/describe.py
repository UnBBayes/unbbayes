"""What a check of the learner would do, before it runs (#3024): the model to recover, which of its arcs the learner has no way to
express, and how many rows a population gives. Reads files only: no Java, nothing sampled, nothing written. See docs/e2e.md.
"""

from __future__ import annotations

import math
import xml.etree.ElementTree as ET
from collections.abc import Mapping
from pathlib import Path
from typing import TextIO

from . import coverage
from .e2e import InputError, _read_ubf, guarded, read_population
from .progress import Progress


def model(mtheory_file: Path) -> coverage.Coverage:
    """The analysis of the MTheory in a ``.ubf`` file. Raises :class:`InputError` when it can't be read."""
    src = Path(mtheory_file)
    if not src.is_file():
        raise InputError(f"{src}: no such MTheory file")
    if src.suffix.lower() != ".ubf":
        raise InputError(f"{src}: the MTheory must be a .ubf file")
    owl = _read_ubf(src)[2]
    try:
        found = coverage.analyse_file(owl)
    except ET.ParseError as e:
        raise InputError(f"{owl}: cannot read the model: {e}") from None
    if not found.resident:
        raise InputError(f"{owl}: no PR-OWL 1 model: it has no resident nodes")
    return found


def attributes(c: coverage.Coverage, given: set[str]) -> list[str]:
    """The variables whose values are drawn, and so learned: all but the relations, which are data, and what the population gives."""
    return sorted(v for v, x in c.variables.items() if v not in given and x.rule not in ("V2", "V3"))


def things(c: coverage.Coverage, population: Mapping) -> list[dict]:
    """For each entity type of the population, how many there are and the rows they give: first those of its own table, then those of each
    table of tuples that starts with it (docs/sampling.md)."""
    many = {t: len(names) for t, names in population["entities"].items()}
    relations = population.get("relations", [])
    tuples: dict[str, tuple[str, int]] = {}
    for v in attributes(c, {r["node"] for r in relations}):
        args = c.variables[v].arguments
        if len(args) > 1:
            tuples["_".join(args)] = args[0], math.prod(many.get(t, 0) for t in args)
    for v, x in c.variables.items():
        if x.rule == "V3":  # a table of its true pairs
            true = sum(r["node"] == v and str(r["value"]).lower() == "true" for r in relations)
            tuples[v] = x.arguments[0], true
    return [
        {
            "type": t,
            "many": n,
            "rows": [n, *(rows for _, (first, rows) in sorted(tuples.items()) if first == t and rows)],
        }
        for t, n in many.items()
    ]


def describe(mtheory_file: Path, population: Path | None = None) -> dict:
    """The JSON-ready description: ``attributes``, ``arcs`` (how many), ``learnable`` (how many of them), ``not_learnable`` (each other
    arc, with its reason) and, with a population, ``things``."""
    c = model(mtheory_file)
    pop = None if population is None else read_population(population)
    relations = [] if pop is None else pop.get("relations", [])
    if not isinstance(relations, list) or not all(
        isinstance(r, dict) and "node" in r and "value" in r for r in relations
    ):
        raise InputError(f"{population}: each of the population's relations needs a 'node', its 'args' and a 'value'")
    given = {r["node"] for r in relations}
    return {
        "attributes": attributes(c, given),
        "arcs": len(c.counted),
        "learnable": len(c.stated_arcs),
        "not_learnable": c.not_learnable(),
        **({} if pop is None else {"things": things(c, pop)}),
    }


def _count(n: int, what: str) -> str:
    return f"{n:,} {what}{'' if n == 1 else 's'}"


def says(d: Mapping) -> str:
    """The description in words."""
    lines = [
        f"{_count(len(d['attributes']), 'attribute')} to learn, {_count(d['arcs'], 'arc')} between them.",
        f"The learner can express {d['learnable']} of the {d['arcs']} arcs.",
        *(f"  Not {a['arc']}: {a['reason']}" for a in d["not_learnable"]),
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
