"""Generating relational data with a planted structure (the generator behind ``mebn-learning generate``).

The configurations of the evaluation plan (G-main, G-large, G-shift, G-out) arrive with issue #1716; this
module is the pilot generator behind a seeded entry point: one seed gives one schema, one planted theory
and one data set, identically on every machine that has the same numpy.
"""
from __future__ import annotations

from dataclasses import dataclass
from pathlib import Path

import numpy as np

from .core import Schema, Skeleton, Theory, random_schema, random_skeleton, random_theory, sample
from .dataio import write_dataset


@dataclass
class Generated:
    """A generated data set with its ground truth."""

    schema: Schema
    theory: Theory
    skeleton: Skeleton
    values: dict[str, np.ndarray]


def generate(seed: int, n_types: int = 3, extra_fks: int = 1, root_entities: int = 100,
             p_gate: float = 0.0, fanout: int = 3) -> Generated:
    """Generate a schema, a planted theory and a data set from ``seed``.

    Entity type ``T{i}`` has ``root_entities * fanout**i`` entities, so deeper types have more entities
    (more related instances per root entity). ``p_gate`` is the chance that a family with parents gets a
    gating context on a subclass.
    """
    if n_types < 2:
        raise ValueError("n_types must be at least 2")
    if root_entities < 1 or fanout < 1:
        raise ValueError("root_entities and fanout must be positive")
    rng = np.random.default_rng(seed)
    schema = random_schema(rng, n_types=n_types, extra_fks=extra_fks)
    theory = random_theory(rng, schema, p_gate=p_gate)
    sizes = {t: root_entities * fanout ** i for i, t in enumerate(schema.types)}
    skel = random_skeleton(rng, schema, sizes)
    values = sample(rng, theory, skel)
    return Generated(schema, theory, skel, values)


def generate_to_folder(folder: str | Path, seed: int, **kwargs) -> Generated:
    """:func:`generate`, then write the data and ``truth.json`` to ``folder``."""
    g = generate(seed, **kwargs)
    write_dataset(folder, g.schema, g.theory.order, g.skeleton, g.values, g.theory)
    return g
