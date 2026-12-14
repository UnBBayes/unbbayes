"""The generator configurations of the evaluation plan (section 2.1): G-main, G-large, G-shift and G-out.

A :class:`GeneratorConfig` holds every setting; :func:`preset` returns the configuration a name stands for
and lets a caller override single settings. ``docs/generator.md`` explains each setting.
"""

from __future__ import annotations

from dataclasses import dataclass, fields, replace

# The mechanisms of G-out (outside the model class), one at a time.
MECHANISMS = ("noisy-or", "hidden", "gaussian-bins", "rewire", "missing")


@dataclass(frozen=True)
class GeneratorConfig:
    """Every setting of the generator. Defaults are those of G-main."""

    # --- schema
    n_types: int = 4  # entity types T0..T{n-1}
    relations: tuple[int, int] = (4, 5)  # number of relations, drawn uniformly in this inclusive range
    attrs_per_type: tuple[int, int] = (3, 4)  # attribute templates per type, inclusive range
    states: tuple[int, int] = (2, 4)  # states per attribute, drawn uniformly in this inclusive range
    # --- theory
    max_len: int = 2  # longest relational path of a parent slot
    max_parents: int = 2  # most parents (features) per template
    p_gated_theories: float = 0.5  # share of theories that have gating contexts at all
    p_gate: float = 0.4  # in a gated theory: chance that a family with parents has a gate
    min_tv: float = 0.15  # least total-variation distance between rows of a probability table
    dirichlet_concentration: float = 0.6  # every table row is drawn from a symmetric Dirichlet with this concentration
    # --- data
    root_entities: int = 100  # entities of T0
    fan_in: int = 3  # entities of T{i+1} per entity of T{i} (the training fan-in)
    subclass_probability: float = 0.5  # chance that an entity belongs to its type's subclass (what gates test)
    test_root_entities: int = 150  # entities of T0 in each shifted test set
    test_fan_ins: tuple[int, ...] = ()  # fan-ins of extra test sets drawn from the same theory (G-shift)
    # --- outside the model class (G-out); "" means none
    mechanism: str = ""
    noisy_or_leak: float = 0.05
    noisy_or_q: tuple[float, float] = (0.15, 0.40)  # per-instance activation, drawn uniformly in this range
    hidden_prior: float = 0.4  # P(hidden attribute = 1)
    gaussian_noise: float = 1.0  # standard deviation of the latent Gaussian's noise
    gaussian_beta: tuple[float, float] = (0.8, 1.5)  # slope of the latent on the standardised mean, drawn per theory
    rewire_rate: float = 0.05  # share of relation ends rewired after sampling
    missing_rate: float = 0.10  # share of attribute values replaced by the missing state

    def validate(self) -> None:
        """Raise ``ValueError`` naming the setting when one is out of range."""

        def need(ok: bool, msg: str) -> None:
            if not ok:
                raise ValueError(msg)

        need(self.n_types >= 2, "n_types must be at least 2")
        need(
            self.relations[0] <= self.relations[1] and self.relations[0] >= 1,
            "relations must be a range lo <= hi, lo >= 1",
        )
        need(1 <= self.attrs_per_type[0] <= self.attrs_per_type[1], "attrs_per_type must be a range 1 <= lo <= hi")
        need(2 <= self.states[0] <= self.states[1], "states must be a range 2 <= lo <= hi")
        need(self.max_len >= 1 and self.max_parents >= 0, "max_len must be >= 1 and max_parents >= 0")
        need(self.max_parents <= 3, "max_parents above 3 is not supported")
        need(0.0 <= self.p_gated_theories <= 1.0 and 0.0 <= self.p_gate <= 1.0, "gate probabilities must be in [0, 1]")
        need(
            self.root_entities >= 1 and self.fan_in >= 1 and self.test_root_entities >= 1,
            "entity counts must be positive",
        )
        need(all(f >= 1 for f in self.test_fan_ins), "test_fan_ins must be positive")
        need(self.mechanism in ("",) + MECHANISMS, f"mechanism must be one of {MECHANISMS}")
        need(0.0 <= self.rewire_rate <= 1.0 and 0.0 <= self.missing_rate <= 1.0, "rates must be in [0, 1]")
        need(
            0.0 <= self.noisy_or_leak < 1.0 and 0.0 < self.noisy_or_q[0] <= self.noisy_or_q[1] < 1.0,
            "bad noisy-or settings",
        )
        need(0.0 < self.gaussian_beta[0] <= self.gaussian_beta[1], "gaussian_beta must be a range 0 < lo <= hi")
        need(self.dirichlet_concentration > 0.0, "dirichlet_concentration must be positive")
        need(0.0 <= self.subclass_probability <= 1.0, "subclass_probability must be in [0, 1]")
        need(0.0 < self.hidden_prior < 1.0 and self.gaussian_noise > 0.0, "bad hidden or gaussian settings")


PRESET_NAMES = ("G-main", "G-large", "G-shift", "G-out")


def preset(name: str, **overrides) -> GeneratorConfig:
    """The configuration of a named set, with single settings overridden by keyword.

    The names are the sets of section 2.1 of the evaluation plan.
    """
    base = GeneratorConfig()
    if name == "G-main":
        cfg = base
    elif name == "G-large":
        cfg = replace(base, max_parents=3, max_len=3)
    elif name == "G-shift":
        # no gates; trained at fan-in 3 with 200 root entities; tested at fan-in 1, 3, 6 and 12
        cfg = replace(base, p_gated_theories=0.0, root_entities=200, test_fan_ins=(1, 3, 6, 12))
    elif name == "G-out":
        cfg = replace(base, root_entities=200, mechanism="noisy-or")
    else:
        raise ValueError(f"unknown configuration '{name}'; choose one of {PRESET_NAMES}")
    known = {f.name for f in fields(GeneratorConfig)}
    bad = set(overrides) - known
    if bad:
        raise ValueError(f"unknown settings: {sorted(bad)}")
    cfg = replace(cfg, **overrides)
    cfg.validate()
    return cfg
