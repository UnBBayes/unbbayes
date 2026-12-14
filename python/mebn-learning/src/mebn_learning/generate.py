"""Generating relational data with a planted structure (the generator behind ``mebn-learning generate``).

One seed and one :class:`~mebn_learning.configs.GeneratorConfig` give one schema, one planted theory and one
data set, identically on every machine with the same numpy: the tables of the planted theory are rounded to
nine decimals before sampling, so a last-bit difference of a platform's math library cannot move a draw.
For G-shift, further test sets are drawn from the *same* theory at other fan-ins; for G-out the chosen
mechanism is applied (see ``mechanisms``). ``docs/generator.md`` explains every setting.
"""

from __future__ import annotations

import json
from dataclasses import asdict, dataclass, field
from pathlib import Path

import numpy as np

from .configs import GeneratorConfig, preset
from .core import FK, Attr, Schema, Skeleton, Theory, random_skeleton, random_theory
from .dataio import write_dataset
from .mechanisms import Mechanism, choose_mechanism, observe, placeholder_theory, sample_world


@dataclass
class Generated:
    """One generated data set (what the learner sees) with its ground truth.

    ``schema``, ``skeleton`` and ``values`` are the observed data. ``planted_*`` are the world the values
    were drawn in; they differ from the observed ones only under the ``rewire`` and ``missing`` mechanisms.
    """

    schema: Schema
    theory: Theory
    skeleton: Skeleton
    values: dict[str, np.ndarray]
    mechanism: Mechanism | None = None
    planted_skeleton: Skeleton | None = None
    planted_values: dict[str, np.ndarray] | None = None
    stats: dict | None = None  # realised related instances per relation (see :func:`world_stats`)


@dataclass
class GeneratedSet:
    """The training data set and the shifted test sets (keyed by fan-in) drawn from one theory."""

    config: GeneratorConfig
    seed: int
    train: Generated
    tests: dict[int, Generated] = field(default_factory=dict)


def _random_schema(rng: np.random.Generator, cfg: GeneratorConfig) -> Schema:
    """Entity types, a spanning tree of relations plus extra ones, attributes and one subclass per type."""
    types = [f"T{i}" for i in range(cfg.n_types)]
    fks = []
    for i in range(1, cfg.n_types):  # a spanning tree: later types point at earlier ones
        fks.append(FK(f"f{len(fks)}", types[i], types[int(rng.integers(0, i))]))
    n_rel = int(rng.integers(cfg.relations[0], cfg.relations[1] + 1))
    for _ in range(max(0, n_rel - len(fks))):
        i, j = rng.choice(cfg.n_types, size=2, replace=False)
        fks.append(FK(f"f{len(fks)}", types[max(i, j)], types[min(i, j)]))
    attrs = []
    for t in types:
        for _ in range(int(rng.integers(cfg.attrs_per_type[0], cfg.attrs_per_type[1] + 1))):
            attrs.append(Attr(f"A{len(attrs)}", t, int(rng.integers(cfg.states[0], cfg.states[1] + 1))))
    return Schema(types, fks, attrs, {t: [f"{t}_s"] for t in types})


def _sizes(schema: Schema, root: int, fan_in: int) -> dict[str, int]:
    return {t: root * fan_in**i for i, t in enumerate(schema.types)}


def world_stats(schema: Schema, skel: Skeleton) -> dict:
    """The realised number of related instances per relation in one world, as the learner sees it.

    For each relation (a function from its source type to its target type) the entities of the target type are
    the groundings of its backward slot: ``mean_related`` is the mean number of source entities that point at one
    target entity, with the ``min``, the ``max`` and the ``share_zero`` of targets that none points at. The
    planted fan-in is only the expected value of ``mean_related`` for the tree relations; extra relations and
    rewiring move it, which is why it is measured.
    """
    out = {}
    for f in schema.fks:
        per_target = np.bincount(skel.fk[f.name], minlength=skel.n[f.dst])
        out[f.name] = {
            "source": f.src,
            "target": f.dst,
            "mean_related": round(float(per_target.mean()), 9),
            "min": int(per_target.min()),
            "max": int(per_target.max()),
            "share_zero": round(float((per_target == 0).mean()), 9),
        }
    return out


def _round_tables(theory: Theory) -> None:
    """Round every probability table to nine decimals (platform-independent sampling)."""
    for fam in theory.families.values():
        fam.table = np.round(fam.table, 9)
        if fam.default is not None:
            fam.default = np.round(fam.default, 9)


def _world(
    rng: np.random.Generator, theory: Theory, mech: Mechanism | None, root: int, fan_in: int, p_sub: float = 0.5
) -> Generated:
    skel = random_skeleton(rng, theory.schema, _sizes(theory.schema, root, fan_in), p_sub)
    values = sample_world(rng, theory, skel, mech)
    schema, obs_skel, obs_values = observe(rng, theory.schema, skel, values, mech)
    return Generated(schema, theory, obs_skel, obs_values, mech, skel, values, world_stats(schema, obs_skel))


def generate_config(seed: int, cfg: GeneratorConfig) -> GeneratedSet:
    """Generate the data set of ``cfg`` from ``seed`` (plus the shifted test sets of ``cfg.test_fan_ins``)."""
    cfg.validate()
    rng = np.random.default_rng(seed)
    schema = _random_schema(rng, cfg)
    gated = rng.random() < cfg.p_gated_theories
    theory = random_theory(
        rng,
        schema,
        max_len=cfg.max_len,
        max_parents=cfg.max_parents,
        p_gate=cfg.p_gate if gated else 0.0,
        min_tv=cfg.min_tv,
        concentration=cfg.dirichlet_concentration,
    )
    _round_tables(theory)
    mech = choose_mechanism(rng, cfg, theory)
    theory = placeholder_theory(theory, mech)
    train = _world(rng, theory, mech, cfg.root_entities, cfg.fan_in, cfg.subclass_probability)
    tests = {
        k: _world(rng, theory, mech, cfg.test_root_entities, k, cfg.subclass_probability)
        for k in sorted(set(cfg.test_fan_ins))
    }
    return GeneratedSet(cfg, seed, train, tests)


def _write(folder: Path, g: Generated) -> None:
    extra = {} if g.mechanism is None else {"mechanism": g.mechanism.to_dict()}
    write_dataset(folder, g.schema, g.theory.order, g.skeleton, g.values, g.theory, extra)
    if g.stats is not None:
        (Path(folder) / "stats.json").write_text(json.dumps(g.stats, indent=2) + "\n")


def generate_to_folder(folder: str | Path, seed: int, cfg: GeneratorConfig | None = None) -> GeneratedSet:
    """:func:`generate_config`, then write the folder.

    The training data goes to ``folder`` itself (``schema.json``, ``<Type>.csv``, ``truth.json``) and each
    shifted test set to ``folder/test-fan-in-<k>/``; ``config.json`` records the seed and every setting.
    """
    cfg = cfg or preset("G-main")
    out = Path(folder)
    gs = generate_config(seed, cfg)
    _write(out, gs.train)
    for k, g in gs.tests.items():
        _write(out / f"test-fan-in-{k}", g)
    meta = {"seed": seed, "config": asdict(cfg)}
    (out / "config.json").write_text(json.dumps(meta, indent=2) + "\n")
    return gs
