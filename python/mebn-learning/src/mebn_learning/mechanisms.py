"""G-out: mechanisms outside the model class, applied one at a time to a planted theory.

Five mechanisms (evaluation plan, section 2.1):

* ``noisy-or``: one template is a noisy-or over the *count* of related instances in one state. Its
  probability depends on a count, which the learner's vocabulary (VALUE, ANY, MODE) cannot express.
* ``hidden``: a hidden binary attribute of the parent entity drives one attribute of the parent type and one
  of the child type; the hidden attribute is not written to the data.
* ``gaussian-bins``: one template is a discretisation, into its states by terciles, of a latent Gaussian
  that depends on the mean of the related instances' states.
* ``rewire``: a share of relation ends is rewired at random *after* sampling, so the data's relations
  differ from the ones the values were generated with.
* ``missing``: a share of attribute values is replaced by an extra state, "missing", completely at random.

``noisy-or``, ``hidden`` and ``gaussian-bins`` replace the family of the templates they name (the
``truth.json`` entry of such a template is a placeholder; the mechanism describes the real one);
``rewire`` and ``missing`` change only what is observed.
"""

from __future__ import annotations

from dataclasses import dataclass, field

import numpy as np

from . import noisy_or
from .configs import GeneratorConfig
from .core import FK, Attr, Family, Grounder, Schema, Skeleton, Slot, Step, Theory, _table


class CannotAttach(ValueError):
    """The mechanism cannot be attached to this world (for example a Gaussian latent with no variance)."""


@dataclass
class Mechanism:
    """A chosen G-out mechanism with its parameters (JSON-ready) and the templates it replaces."""

    kind: str
    params: dict = field(default_factory=dict)
    replaced: tuple[str, ...] = ()  # templates whose family is overridden when sampling

    def to_dict(self) -> dict:
        return {"kind": self.kind, "replaced": list(self.replaced), **self.params}


def _candidates(rng: np.random.Generator, theory: Theory) -> list[tuple[str, FK, str]]:
    """Every (child template, relation, parent-side template) with a direct backward slot, shuffled.

    The slot reaches, from an entity of the relation's target type, the entities that point at it; the
    template at the other end must come earlier in the order so that it is already sampled.
    """
    schema, pos = theory.schema, {n: i for i, n in enumerate(theory.order)}
    out = []
    for a in schema.attrs:
        for f in schema.fks:
            if f.dst != a.etype:
                continue
            out += [(a.name, f, x.name) for x in schema.attrs if x.etype == f.src and pos[x.name] < pos[a.name]]
    return [out[int(i)] for i in rng.permutation(len(out))]


def choose_mechanism(rng: np.random.Generator, cfg: GeneratorConfig, theory: Theory) -> Mechanism | None:
    """Pick the templates and parameters of ``cfg.mechanism`` from the theory; ``None`` when there is none.

    Raises ``ValueError`` when the theory has no template the mechanism can attach to (try another seed).
    """
    schema = theory.schema
    kind = cfg.mechanism
    if kind in ("", "rewire", "missing"):
        return Mechanism(kind, {"rate": cfg.rewire_rate if kind == "rewire" else cfg.missing_rate}) if kind else None
    if kind in ("noisy-or", "gaussian-bins"):
        used = {f.slot.attr for fam in theory.families.values() for f in fam.features}
        for child, f, x in _candidates(rng, theory):
            # the Gaussian version needs three states, so it may only change a template nothing depends on
            if kind == "gaussian-bins" and child in used and schema.attr(child).r != 3:
                continue
            slot = {"path": [{"fk": f.name, "fwd": False}], "attr": x}
            if kind == "gaussian-bins" and schema.attr(child).r != 3:
                # nothing depends on this template, so its number of states can become three
                i = next(k for k, a in enumerate(schema.attrs) if a.name == child)
                schema.attrs[i] = Attr(child, schema.attrs[i].etype, 3)
            if kind == "noisy-or":
                r = schema.attr(child).r
                weights = rng.dirichlet(np.ones(r - 1)).round(9).tolist()  # split of the mass off the "on" state
                params = {
                    "child": child,
                    "slot": slot,
                    "on_state": int(rng.integers(schema.attr(x).r)),
                    "leak": cfg.noisy_or_leak,
                    "q": round(float(rng.uniform(*cfg.noisy_or_q)), 9),
                    "off_weights": weights,
                }
                return Mechanism(kind, params, (child,))
            # beta is drawn once per theory; mean and sd of the related states' mean index and the cut points are
            # fixed by the first (training) world and reused in every test world
            params = {
                "child": child,
                "slot": slot,
                "noise": cfg.gaussian_noise,
                "beta": round(float(rng.uniform(*cfg.gaussian_beta)), 9),
                "mean": None,
                "sd": None,
                "cutpoints": None,
            }
            return Mechanism(kind, params, (child,))
        raise ValueError(f"no template can take the {kind} mechanism in this theory; try another seed")
    if kind == "hidden":
        for f in [schema.fks[int(i)] for i in rng.permutation(len(schema.fks))]:
            parent = [a.name for a in schema.attrs if a.etype == f.dst]
            child = [a.name for a in schema.attrs if a.etype == f.src]
            if parent and child:
                z, y = parent[int(rng.integers(len(parent)))], child[int(rng.integers(len(child)))]
                tz = _table(rng, 2, schema.attr(z).r, 0.3, concentration=cfg.dirichlet_concentration).round(9).tolist()
                ty = _table(rng, 2, schema.attr(y).r, 0.3, concentration=cfg.dirichlet_concentration).round(9).tolist()
                params = {
                    "relation": f.name,
                    "drives": [z, y],  # the two templates the hidden attribute drives
                    "parent_template": z,
                    "child_template": y,
                    "prior": cfg.hidden_prior,
                    "parent_table": tz,
                    "child_table": ty,
                }
                return Mechanism(kind, params, (z, y))
        raise ValueError("no relation to hang a hidden attribute on; try another seed")
    raise ValueError(f"unknown mechanism '{kind}'")


def placeholder_theory(theory: Theory, mech: Mechanism | None) -> Theory:
    """A copy of the theory whose replaced families are uniform placeholders (no parents, no gate)."""
    if mech is None or not mech.replaced:
        return theory
    fams = dict(theory.families)
    for name in mech.replaced:
        r = theory.schema.attr(name).r
        fams[name] = Family(name, [], None, np.full((1, r), 1.0 / r).round(9), None)
    return Theory(theory.schema, list(theory.order), fams)


def _sample_rows(rng: np.random.Generator, probs: np.ndarray, r: int) -> np.ndarray:
    """Draw one state per row of ``probs`` by inverse cdf."""
    u = rng.random(len(probs))
    return (probs.cumsum(axis=1) < u[:, None]).sum(axis=1).clip(max=r - 1)


def sample_world(
    rng: np.random.Generator, theory: Theory, skel: Skeleton, mech: Mechanism | None
) -> dict[str, np.ndarray]:
    """Ancestral sampling like ``core.sample``, with the mechanism's templates overridden.

    The ``gaussian-bins`` cut points are fixed the first time a world is sampled (terciles of the latent
    Gaussian there) and reused by every later world, so a shifted test set uses the same mechanism.
    """
    from .core import config_index

    schema = theory.schema
    g = Grounder(schema, skel)
    values: dict[str, np.ndarray] = {}
    hidden = None
    if mech is not None and mech.kind == "hidden":
        f = schema.fk(mech.params["relation"])
        hidden = (rng.random(skel.n[f.dst]) < mech.params["prior"]).astype(np.int64)
    for name in theory.order:
        a = schema.attr(name)
        n = skel.n[a.etype]
        if mech is not None and name in mech.replaced:
            values[name] = _sample_replaced(rng, mech, g, a, n, values, hidden, schema, skel)
            continue
        fam = theory.families[name]
        cols, cards = zip(*[g.column(a.etype, f, values) for f in fam.features]) if fam.features else ((), ())
        cfg, _ = config_index(list(cols), list(cards), n)
        probs = fam.table[cfg]
        if fam.gate is not None:
            probs = np.where(g.gate_mask(fam.gate, a.etype)[:, None], probs, fam.default[None, :])
        values[name] = _sample_rows(rng, probs, a.r)
    return values


def _sample_replaced(rng, mech, g, a: Attr, n, values, hidden, schema: Schema, skel: Skeleton) -> np.ndarray:
    p = mech.params
    if mech.kind == "hidden":
        f = schema.fk(p["relation"])
        if a.name == p["parent_template"]:
            probs = np.array(p["parent_table"])[hidden]
        else:  # the child template: its row follows the hidden attribute of the entity it points at
            probs = np.array(p["child_table"])[hidden[skel.fk[f.name]]]
        return _sample_rows(rng, probs, a.r)
    slot = Slot((Step(p["slot"]["path"][0]["fk"], False),), p["slot"]["attr"])
    if mech.kind == "noisy-or":
        count = g.counts(a.etype, slot, values)[:, p["on_state"]]
        # state 1 is the "on" state; the rest of the mass follows off_weights
        probs = noisy_or.probabilities(count, p["leak"], p["q"], p["off_weights"], a.r, 1)
        return _sample_rows(rng, probs, a.r)
    # gaussian-bins: latent U = beta * z + noise, z = the mean state index of the related instances (0 when none)
    # standardised with the training world's mean and sd, cut into a.r bins at the training world's terciles
    c = g.counts(a.etype, slot, values)
    related = c.sum(axis=1)
    mean = (c * np.arange(c.shape[1])).sum(axis=1) / np.maximum(related, 1)
    if p["sd"] is None:
        sd = float(mean.std())
        if sd <= 1e-12:
            raise CannotAttach("gaussian-bins cannot attach: the related states' mean index has zero variance")
        p["mean"], p["sd"] = round(float(mean.mean()), 9), round(sd, 9)
    z = (mean - p["mean"]) / p["sd"]
    u = p["beta"] * z + p["noise"] * rng.standard_normal(n)
    if p["cutpoints"] is None:
        p["cutpoints"] = [round(float(x), 9) for x in np.quantile(u, [k / a.r for k in range(1, a.r)])]
    return np.searchsorted(np.array(p["cutpoints"]), u, side="right").astype(np.int64)


def observe(
    rng: np.random.Generator, schema: Schema, skel: Skeleton, values: dict[str, np.ndarray], mech: Mechanism | None
) -> tuple[Schema, Skeleton, dict[str, np.ndarray]]:
    """What the learner sees: the world after ``rewire`` or ``missing`` (other mechanisms: unchanged).

    ``missing`` adds one state (index = old number of states) to every attribute, so the returned schema
    has ``r + 1`` states per attribute.
    """
    if mech is None or mech.kind not in ("rewire", "missing"):
        return schema, skel, values
    rate = mech.params["rate"]
    if mech.kind == "rewire":
        fk = {}
        for f in schema.fks:
            col = skel.fk[f.name].copy()
            hit = rng.random(len(col)) < rate
            col[hit] = rng.integers(0, skel.n[f.dst], size=int(hit.sum()))
            fk[f.name] = col
        return schema, Skeleton(dict(skel.n), fk, dict(skel.sub)), values
    new_attrs = [Attr(a.name, a.etype, a.r + 1) for a in schema.attrs]
    obs = Schema(list(schema.types), list(schema.fks), new_attrs, {t: list(s) for t, s in schema.subs.items()})
    out = {}
    for a in schema.attrs:
        col = values[a.name].copy()
        col[rng.random(len(col)) < rate] = a.r
        out[a.name] = col
    return obs, skel, out
