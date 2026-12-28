"""Core of the proof of concept: a small typed first-order Bayesian language, a generator of
random theories with ground truth, the relational Bayesian-Dirichlet score, and the learner
with an elicited structure prior whose trust is learned from the data.

The language is a finite fragment of MEBN (see problem-formulation.md, section 2, of the research notes):

* entity types, each with a finite set of entities;
* functional relations ("foreign keys") between types, fully observed: the *skeleton*;
* optional subclasses of a type, fully observed, used as gating context conditions;
* random-variable templates ``X(e)`` with one argument and a finite state space;
* a *slot* of a child template ``Y(e)`` is a relational path from the type of ``e`` to the type
  of a parent template ``X`` (the binding context of an MFrag input node);
* an *aggregator* turns the multiset of parent values reached through the path into one
  finite-valued summary (the "influence counts" of an LPD script: ``any``, mode, value);
* an LPD is a table over the joint summaries, tied across all groundings;
* a *gating context* ``psi(e)`` switches between that table and a default distribution.

Research code: written for clarity and for checking the derivations, not for speed or reuse.
"""

from __future__ import annotations

import itertools
import math
from collections.abc import Iterable
from dataclasses import dataclass, field

import numpy as np
from scipy import sparse
from scipy.special import gammaln, logsumexp

from .counting import Scorer

# --------------------------------------------------------------------------------------
# Language
# --------------------------------------------------------------------------------------


@dataclass(frozen=True)
class FK:
    """A functional relation ``name: src -> dst`` (every ``src`` entity has exactly one ``dst``)."""

    name: str
    src: str
    dst: str


@dataclass(frozen=True)
class Attr:
    """A random-variable template ``name(e)`` for ``e`` of type ``etype`` with ``r`` states."""

    name: str
    etype: str
    r: int


@dataclass(frozen=True)
class Step:
    """One step of a relational path: follow ``fk`` forwards (to one entity) or backwards (to many)."""

    fk: str
    fwd: bool


Path = tuple  # tuple[Step, ...]


@dataclass(frozen=True)
class Slot:
    """A candidate parent of a child template: the template ``attr`` reached through ``path``."""

    path: Path
    attr: str


@dataclass(frozen=True)
class Feature:
    """A slot with an aggregator. ``agg`` is ("VALUE",), ("ANY", v) or ("MODE",)."""

    slot: Slot
    agg: tuple


@dataclass(frozen=True)
class Gate:
    """A gating context ``IsA(e, sub)`` (or its negation) on the child's own entity."""

    sub: str
    positive: bool = True


@dataclass
class Schema:
    types: list[str]
    fks: list[FK]
    attrs: list[Attr]
    subs: dict[str, list[str]] = field(default_factory=dict)  # type -> subclass names

    def attr(self, name: str) -> Attr:
        return next(a for a in self.attrs if a.name == name)

    def fk(self, name: str) -> FK:
        return next(f for f in self.fks if f.name == name)


@dataclass
class Skeleton:
    """The observed relational structure: entity counts, relation tuples and subclass membership."""

    n: dict[str, int]
    fk: dict[str, np.ndarray]  # fk name -> array over src entities of dst indices
    sub: dict[str, np.ndarray] = field(default_factory=dict)  # subclass name -> bool array


@dataclass
class Family:
    """The true local model of one child template."""

    child: str
    features: list[Feature]
    gate: Gate | None
    table: np.ndarray  # (q, r) rows = joint summary configurations
    default: np.ndarray | None  # (r,) used when the gate fails


@dataclass
class Theory:
    schema: Schema
    order: list[str]  # a topological order of the templates
    families: dict[str, Family]


# --------------------------------------------------------------------------------------
# Paths, slots and aggregates
# --------------------------------------------------------------------------------------


def path_end(schema: Schema, start: str, path: Path) -> str:
    t = start
    for s in path:
        f = schema.fk(s.fk)
        t = f.dst if s.fwd else f.src
    return t


def is_single_valued(path: Path) -> bool:
    return all(s.fwd for s in path)


def enumerate_paths(schema: Schema, start: str, max_len: int) -> list[Path]:
    """All relational paths from ``start`` of length 0..max_len.

    A backward step followed by the forward step over the same relation returns to where it
    came from, so it is skipped. (Forward then backward is kept: it reaches the siblings.)
    """
    out: list[Path] = [()]
    frontier = [((), start)]
    for _ in range(max_len):
        nxt = []
        for path, t in frontier:
            for f in schema.fks:
                if f.src == t:
                    nxt.append((path + (Step(f.name, True),), f.dst))
                if f.dst == t:
                    nxt.append((path + (Step(f.name, False),), f.src))
        # drop "backward f then forward f"
        nxt = [(p, t) for p, t in nxt if not (len(p) >= 2 and (not p[-2].fwd) and p[-1].fwd and p[-2].fk == p[-1].fk)]
        out.extend(p for p, _ in nxt)
        frontier = nxt
    return out


def candidate_slots(schema: Schema, child: str, max_len: int, allowed: set[str] | None = None) -> list[Slot]:
    """Every type-valid slot of ``child``: a path of length <= max_len and a template at its end."""
    c = schema.attr(child)
    slots = []
    for path in enumerate_paths(schema, c.etype, max_len):
        end = path_end(schema, c.etype, path)
        for a in schema.attrs:
            if a.etype != end or a.name == child:
                continue
            if allowed is not None and a.name not in allowed:
                continue
            slots.append(Slot(path, a.name))
    return slots


def variants(
    schema: Schema,
    slot: Slot,
    aggregators: frozenset[str] | None = None,
    mode_slots: frozenset[Slot] | None = None,
) -> list[Feature]:
    """The aggregators that apply to a slot, limited to ``aggregators`` (a subset of VALUE, ANY, MODE) when given.

    ``None`` is the learner as registered: every aggregator that applies. A slot can be left with none (a many-valued
    slot when only VALUE is allowed); callers drop such slots. ``mode_slots`` are the slots where MODE may be used (see
    ``mode.py``), or None for all.
    """
    if is_single_valued(slot.path):
        out = [Feature(slot, ("VALUE",))]
    else:
        r = schema.attr(slot.attr).r
        out = [Feature(slot, ("ANY", v)) for v in range(r)]
        if mode_slots is None or slot in mode_slots:
            out.append(Feature(slot, ("MODE",)))
    return out if aggregators is None else [f for f in out if f.agg[0] in aggregators]


def feature_states(schema: Schema, f: Feature) -> int:
    """How many states the column of a feature has."""
    if f.agg[0] == "ANY":
        return 2
    return schema.attr(f.slot.attr).r + (f.agg[0] == "MODE")  # one more for no parent instance at all


def _without_diagonal(m: sparse.csr_matrix) -> sparse.csr_matrix:
    """``m`` with its diagonal removed, staying in CSR (no list-of-lists copy of every entry)."""
    c = m.tocoo()
    keep = c.row != c.col
    return sparse.csr_matrix((c.data[keep], (c.row[keep], c.col[keep])), shape=m.shape)


class Grounder:
    """Computes path matrices and aggregate columns on one skeleton, with caching."""

    def __init__(self, schema: Schema, skel: Skeleton):
        self.schema, self.skel = schema, skel
        self._pm: dict = {}

    def path_matrix(self, start: str, path: Path) -> sparse.csr_matrix:
        key = (start, path)
        if key in self._pm:
            return self._pm[key]
        n0 = self.skel.n[start]
        m = sparse.identity(n0, dtype=np.int32, format="csr")
        t = start
        for s in path:
            f = self.schema.fk(s.fk)
            dst_idx = self.skel.fk[f.name]
            ns, nd = self.skel.n[f.src], self.skel.n[f.dst]
            step = sparse.csr_matrix((np.ones(ns, dtype=np.int32), (np.arange(ns), dst_idx)), shape=(ns, nd))
            if s.fwd:
                m = m @ step
                t = f.dst
            else:
                m = m @ step.T.tocsr()
                t = f.src
            m.data[:] = 1  # set semantics: an entity is reached or it is not
        if path and t == start:
            m = _without_diagonal(m)
        self._pm[key] = m
        return m

    def counts(self, child_type: str, slot: Slot, values: dict[str, np.ndarray]) -> np.ndarray:
        """Influence counts: for each child entity, how many reached parents are in each state."""
        a = self.schema.attr(slot.attr)
        onehot = np.zeros((self.skel.n[a.etype], a.r), dtype=np.int32)
        onehot[np.arange(self.skel.n[a.etype]), values[slot.attr]] = 1
        p = slot.path
        if len(p) == 2 and p[0].fwd and not p[1].fwd:
            return self._up_down_counts(child_type, p, a.etype, onehot)
        return np.asarray(self.path_matrix(child_type, p) @ onehot)

    def _up_down_counts(self, start: str, path: Path, end: str, onehot: np.ndarray) -> np.ndarray:
        """Counts of a path that goes up a foreign key and comes down another, without forming the pairs.

        A foreign key gives each entity one target, so no instance is reached twice and the result equals
        ``path_matrix @ onehot``: the up step applied to the down step applied to the states. At fan-in 12 the pair
        matrix of such a path has hundreds of millions of entries; the counts have one row per entity.
        """
        up, down = self.schema.fk(path[0].fk), self.schema.fk(path[1].fk)
        up_idx, down_idx = self.skel.fk[up.name], self.skel.fk[down.name]
        if (up_idx < 0).any() or (down_idx < 0).any():  # numpy would wrap -1 to the last row; the matrix route raised
            raise ValueError("a foreign key index is negative")
        by_target = np.zeros((self.skel.n[up.dst], onehot.shape[1]), dtype=np.int32)
        np.add.at(by_target, down_idx, onehot)  # states of the instances that point at each target
        c = by_target[up_idx]
        if end == start:  # an entity does not count itself, when it reaches itself
            own = up_idx == down_idx
            c[own] -= onehot[own]
        return c

    def column(self, child_type: str, feat: Feature, values: dict[str, np.ndarray]) -> tuple[np.ndarray, int]:
        """The aggregate column of a feature and its number of states."""
        a = self.schema.attr(feat.slot.attr)
        c = self.counts(child_type, feat.slot, values)
        kind = feat.agg[0]
        if kind == "VALUE":
            return c.argmax(axis=1), a.r
        if kind == "ANY":
            return (c[:, feat.agg[1]] > 0).astype(np.int64), 2
        if kind == "MODE":
            col = c.argmax(axis=1)
            col[c.sum(axis=1) == 0] = a.r  # no parent instance at all
            return col, a.r + 1
        raise ValueError(kind)

    def gate_mask(self, gate: Gate | None, child_type: str) -> np.ndarray:
        if gate is None:
            return np.ones(self.skel.n[child_type], dtype=bool)
        m = self.skel.sub[gate.sub]
        return m if gate.positive else ~m


def config_index(cols: list[np.ndarray], cards: list[int], n: int) -> tuple[np.ndarray, int]:
    cfg = np.zeros(n, dtype=np.int64)
    q = 1
    for col, card in zip(cols, cards):
        cfg = cfg * card + col
        q *= card
    return cfg, q


# --------------------------------------------------------------------------------------
# Generator
# --------------------------------------------------------------------------------------


def random_schema(
    rng: np.random.Generator,
    n_types: int = 3,
    extra_fks: int = 1,
    attrs_per_type: tuple[int, int] = (2, 3),
    with_subs: bool = True,
) -> Schema:
    types = [f"T{i}" for i in range(n_types)]
    fks = []
    for i in range(1, n_types):  # a spanning tree: later types point at earlier ones
        j = int(rng.integers(0, i))
        fks.append(FK(f"f{len(fks)}", types[i], types[j]))
    for _ in range(extra_fks):
        i, j = rng.choice(n_types, size=2, replace=False)
        fks.append(FK(f"f{len(fks)}", types[max(i, j)], types[min(i, j)]))
    attrs = []
    for t in types:
        for _ in range(int(rng.integers(attrs_per_type[0], attrs_per_type[1] + 1))):
            attrs.append(Attr(f"A{len(attrs)}", t, int(rng.choice([2, 2, 3]))))
    subs = {t: [f"{t}_s"] for t in types} if with_subs else {}
    return Schema(types, fks, attrs, subs)


def random_skeleton(rng: np.random.Generator, schema: Schema, sizes: dict[str, int], p_sub: float = 0.5) -> Skeleton:
    fk = {f.name: rng.integers(0, sizes[f.dst], size=sizes[f.src]) for f in schema.fks}
    sub = {s: rng.random(sizes[t]) < p_sub for t, ss in schema.subs.items() for s in ss}
    return Skeleton(dict(sizes), fk, sub)


def _table(
    rng: np.random.Generator, q: int, r: int, min_tv: float, tries: int = 200, concentration: float = 0.6
) -> np.ndarray:
    """Random LPD rows (symmetric Dirichlet(``concentration``)) that differ by at least ``min_tv`` total variation."""
    best, best_gap = None, -1.0
    for _ in range(tries):
        t = rng.dirichlet(np.full(r, concentration), size=q)
        t = (t + 0.04) / (1.0 + 0.04 * r)  # keep every probability away from 0
        gap = min((0.5 * np.abs(t[i] - t[j]).sum() for i in range(q) for j in range(i)), default=1.0)
        if gap > best_gap:
            best, best_gap = t, gap
        if gap >= min_tv:
            break
    return best


def random_theory(
    rng: np.random.Generator,
    schema: Schema,
    max_len: int = 2,
    max_parents: int = 2,
    p_gate: float = 0.0,
    min_tv: float = 0.15,
    concentration: float = 0.6,
) -> Theory:
    order = [a.name for a in schema.attrs]
    rng.shuffle(order)
    families = {}
    for i, name in enumerate(order):
        a = schema.attr(name)
        slots = candidate_slots(schema, name, max_len, allowed=set(order[:i]))
        k = min(len(slots), int(rng.choice(np.arange(max_parents + 1), p=_parent_probs(max_parents))))
        feats: list[Feature] = []
        if k:
            for j in rng.choice(len(slots), size=k, replace=False):
                vs = variants(schema, slots[j])
                feats.append(vs[int(rng.integers(len(vs)))])
        cards = [_card(schema, f) for f in feats]
        q = int(np.prod(cards)) if cards else 1
        gate = None
        default = None
        if feats and schema.subs.get(a.etype) and rng.random() < p_gate:
            gate = Gate(schema.subs[a.etype][0], bool(rng.random() < 0.7))
            default = _table(rng, 1, a.r, 0.0, concentration=concentration)[0]
        families[name] = Family(
            name, feats, gate, _table(rng, q, a.r, min_tv if q <= 12 else 0.0, concentration=concentration), default
        )
    return Theory(schema, order, families)


def _parent_probs(max_parents: int) -> np.ndarray:
    p = np.array([0.2, 0.4, 0.4, 0.2][: max_parents + 1], dtype=float)
    return p / p.sum()


def _card(schema: Schema, f: Feature) -> int:
    r = schema.attr(f.slot.attr).r
    return {"VALUE": r, "ANY": 2, "MODE": r + 1}[f.agg[0]]


def sample(rng: np.random.Generator, theory: Theory, skel: Skeleton) -> dict[str, np.ndarray]:
    """Ancestral sampling of every ground random variable, template by template."""
    g = Grounder(theory.schema, skel)
    values: dict[str, np.ndarray] = {}
    for name in theory.order:
        a = theory.schema.attr(name)
        fam = theory.families[name]
        n = skel.n[a.etype]
        cols, cards = zip(*[g.column(a.etype, f, values) for f in fam.features]) if fam.features else ((), ())
        cfg, _ = config_index(list(cols), list(cards), n)
        probs = fam.table[cfg]
        if fam.gate is not None:
            mask = g.gate_mask(fam.gate, a.etype)
            probs = np.where(mask[:, None], probs, fam.default[None, :])
        u = rng.random(n)
        values[name] = (probs.cumsum(axis=1) < u[:, None]).sum(axis=1).clip(max=a.r - 1)
    return values


# --------------------------------------------------------------------------------------
# The relational Bayesian-Dirichlet score (problem-formulation.md of the research notes, Theorem 1)
# --------------------------------------------------------------------------------------


#: The priors over table cells (evaluation plan 1.7, section 3.1). ``BDeu1``: BDeu with equivalent sample size ``alpha``
#: (1), spread over the whole table, the learner's default and A0's prior. ``CELL1``: ``alpha`` (1) imaginary case in every
#: cell of the table, a Dirichlet of the K2 kind, in the family score and in the fitted table (#2002, #2466).
PRIOR_BDEU1 = "BDeu1"
PRIOR_CELL1 = "CELL1"
PRIORS = (PRIOR_BDEU1, PRIOR_CELL1)


def prior_kwargs(prior: str) -> dict:
    """The keyword arguments that pass ``prior`` on to a learner call: none for the default, so that a default call is
    the call made before the option existed (#2479)."""
    return {} if check_prior(prior) == PRIOR_BDEU1 else {"prior": prior}


def check_prior(prior: str) -> str:
    """The name of a prior over table cells, checked: one of :data:`PRIORS`."""
    if prior not in PRIORS:
        raise ValueError(f"prior must be one of {', '.join(PRIORS)}, got {prior!r}")
    return prior


def _cell_alpha(alpha: float, q_tot: int, r: int, prior: str) -> float:
    """The imaginary cases in each cell of a table of ``q_tot`` rows and ``r`` states under ``prior``."""
    return alpha / (q_tot * r) if check_prior(prior) == PRIOR_BDEU1 else alpha


def log_ml(
    y: np.ndarray,
    r: int,
    cols: list[np.ndarray],
    cards: list[int],
    alpha: float = 1.0,
    mask: np.ndarray | None = None,
    prior: str = PRIOR_BDEU1,
) -> float:
    """Log marginal likelihood of one family with a BDeu prior of equivalent sample size ``alpha``, or with ``alpha``
    imaginary cases per cell when ``prior`` is ``CELL1``.

    ``mask`` marks the groundings whose gating context holds; the others share one default row.
    """
    n = len(y)
    cfg, q = config_index(cols, cards, n)
    q_tot = q
    if mask is not None:
        cfg = np.where(mask, cfg, q)
        q_tot = q + 1
    counts = np.bincount(cfg * r + y, minlength=q_tot * r).reshape(q_tot, r).astype(float)
    a = _cell_alpha(alpha, q_tot, r, prior)
    nj = counts.sum(axis=1)
    return float((gammaln(a * r) - gammaln(a * r + nj)).sum() + (gammaln(a + counts) - gammaln(a)).sum())


def fitted_table(y, r, cols, cards, alpha=1.0, mask=None, prior: str = PRIOR_BDEU1) -> np.ndarray:
    """Posterior-mean LPD rows under ``prior`` (the last row is the default distribution when ``mask`` is given)."""
    n = len(y)
    cfg, q = config_index(cols, cards, n)
    q_tot = q
    if mask is not None:
        cfg = np.where(mask, cfg, q)
        q_tot = q + 1
    counts = np.bincount(cfg * r + y, minlength=q_tot * r).reshape(q_tot, r).astype(float)
    a = _cell_alpha(alpha, q_tot, r, prior)
    return (counts + a) / (counts.sum(axis=1, keepdims=True) + a * r)


# --------------------------------------------------------------------------------------
# Family posterior: exact enumeration of parent sets
# --------------------------------------------------------------------------------------


@dataclass
class FamilyScores:
    """All candidate parent sets of one child with their log marginal likelihoods."""

    child: str
    slots: list[Slot]
    sets: list[tuple]  # each: tuple of (slot index, Feature)
    gates: list[Gate | None]  # the gate of each set
    logml: np.ndarray
    member: np.ndarray  # (n_sets, n_slots) bool
    n_var: np.ndarray  # per slot, how many aggregator variants it has
    gate_id: np.ndarray  # per set, index into gate_list
    gate_list: list[Gate | None]


def score_family(
    schema: Schema,
    g: Grounder,
    values: dict[str, np.ndarray],
    child: str,
    slots: list[Slot],
    max_parents: int = 2,
    alpha: float = 1.0,
    gates: list[Gate | None] | None = None,
    aggregators: frozenset[str] | None = None,
    prior: str = PRIOR_BDEU1,
    mode_slots: frozenset[Slot] | None = None,
) -> FamilyScores:
    """Score every parent set of ``child`` with at most ``max_parents`` parents, without a gate and with each gate."""
    a = schema.attr(child)
    feats = [variants(schema, s, aggregators, mode_slots) for s in slots]
    gate_list = [None] + [x for x in (gates or []) if x is not None]  # index 0 = no gate
    # one column at a time: the scorer keeps a smaller copy
    columns = ((g.column(a.etype, f, values) for f in fs) for fs in feats) if max_parents else ()
    scorer = family_scorer(schema, values, child, columns, alpha, prior)

    sizes = np.array([len(f) for f in feats], dtype=np.int64)
    sets, member, gate_id = every_set(feats, len(gate_list), max_parents)

    # Where the scores go. A candidate's number is its place when all slots are put one after the other.
    logml = np.empty(len(sets))
    logml[0] = scorer.none()
    end = np.cumsum(sizes)
    first = end - sizes  # the number of each slot's first candidate
    after = sizes * (sizes.sum() - end)  # how many pairs start in a slot; the second one is in a later slot
    before = np.concatenate([[0], np.cumsum(after)])  # how many start in the slots before it
    place = np.arange(len(scorer.slot)) - first[scorer.slot]  # of each candidate in its slot
    at = 1
    for gate in gate_list if max_parents and slots else []:
        mask = None if gate is None else g.gate_mask(gate, a.etype)
        logml[at : at + len(place)] = scorer.ones(mask)
        at += len(place)
        for k in range(2, min(max_parents, len(slots)) + 1):
            for combo in itertools.combinations(range(len(slots) - 2), k - 2):  # all but the last two parents
                here = combo[-1] + 1 if combo else 0
                ways = math.prod(sizes[list(combo)].tolist())
                for n, others in enumerate(itertools.product(*[range(first[i], end[i]) for i in combo])):
                    for x, y, scores in scorer.pairs(others, first[here], mask):
                        i, j = scorer.slot[x], scorer.slot[y]
                        start = at + ways * (before[i] - before[here] + sizes[i] * (first[j] - end[i]))
                        logml[start + (n * sizes[i] + place[x]) * sizes[j] + place[y]] = scores
                at += ways * int(before[-1] - before[here])
    assert at == len(sets)
    return FamilyScores(child, slots, sets, [gate_list[i] for i in gate_id], logml, member, sizes, gate_id, gate_list)


def every_set(feats: list[list[Feature]], gates: int, max_parents: int) -> tuple[list[tuple], np.ndarray, np.ndarray]:
    """Every parent set, which slots it uses and the number of its gate (of ``gates``; 0 is no gate).

    The order: no gate first, then each gate; small sets first; the last slot and its aggregators move fastest. Of sets that
    tie, the learner takes the first. A gate without parents is the same model as no gate, so it isn't there.
    """
    entries = [[(i, f) for f in fs] for i, fs in enumerate(feats)]
    sizes = np.array([len(fs) for fs in feats], dtype=np.int64)
    sets: list[tuple] = []
    parts = []  # for each size, the slots of each set
    for k in range(1, min(max_parents, len(feats)) + 1):
        for combo in itertools.combinations(entries, k):
            sets.extend(itertools.product(*combo))
        flat = itertools.chain.from_iterable(itertools.combinations(range(len(feats)), k))
        slots = np.fromiter(flat, dtype=np.int64, count=k * math.comb(len(feats), k)).reshape(-1, k)
        parts.append(np.repeat(slots, sizes[slots].prod(axis=1), axis=0))
    each = len(sets)
    member = np.zeros((1 + gates * each, len(feats)), dtype=bool)
    start = 1
    for slots in parts:
        member[np.arange(start, start + len(slots))[:, None], slots] = True
        start += len(slots)
    for gate in range(1, gates):
        member[1 + gate * each : 1 + (gate + 1) * each] = member[1 : 1 + each]
    gate_id = np.zeros(len(member), dtype=np.int64)
    gate_id[1:] = np.repeat(np.arange(gates), each)
    return [()] + sets * gates, member, gate_id


def family_scorer(
    schema: Schema,
    values: dict[str, np.ndarray],
    child: str,
    columns: Iterable[Iterable[tuple[np.ndarray, int]]],
    alpha: float = 1.0,
    prior: str = PRIOR_BDEU1,
) -> Scorer:
    """What scores the parent sets of ``child``. ``columns`` gives, for each slot, each feature's column and number of states.

    ``estimate.py`` times the same object, so that it times what learning will do.
    """
    r = schema.attr(child).r
    return Scorer(values[child], r, columns, lambda rows: _cell_alpha(alpha, rows, r, prior))


def log_prior(fs: FamilyScores, logit: np.ndarray, gate_logodds: float = -1.0) -> np.ndarray:
    """Normalised log prior over the enumerated sets from per-slot inclusion log-odds.

    A set that uses a slot pays the log-odds of that slot, split evenly over its aggregator
    variants; a set with a gate pays ``gate_logodds``, split evenly over the candidate gates.

    The products here and in :func:`posterior` are ``einsum``, not ``@``: ``@`` goes to the system's library, which on an
    Intel Mac splits it over threads, and the last digits then depend on how many there are, so on ``--jobs`` (#3978).
    ``einsum`` adds in one fixed order. It also changes the table to numbers a few rows at a time, not a whole copy.
    """
    odds = logit - np.log(fs.n_var)
    lp = np.einsum("ij,j->i", fs.member, odds)
    n_gates = max(1, len(fs.gate_list) - 1)
    lp = lp + np.where(fs.gate_id > 0, gate_logodds - math.log(n_gates), 0.0)
    return lp - logsumexp(lp)


def posterior(fs: FamilyScores, logit: np.ndarray, gate_logodds: float = -1.0):
    lp = log_prior(fs, logit, gate_logodds) + fs.logml
    evidence = logsumexp(lp)
    w = np.exp(lp - evidence)
    # posterior inclusion probability of each slot
    pip = np.einsum("i,ij->j", w, fs.member)
    return w, pip, float(evidence)


# --------------------------------------------------------------------------------------
# Elicited prior with learned trust (approach.md, Method A)
# --------------------------------------------------------------------------------------


def slot_logits(pi: np.ndarray, base: float, lam_pos: float, lam_neg: float) -> np.ndarray:
    """Tempered inclusion log-odds: base sparsity plus the elicited logit scaled by the trust.

    ``pi`` holds the elicited probabilities (0.5 = no opinion). Assertions (pi > 0.5) are scaled
    by ``lam_pos`` and denials (pi < 0.5) by ``lam_neg``.
    """
    ell = np.log(pi) - np.log1p(-pi)
    return base + lam_pos * np.maximum(ell, 0.0) + lam_neg * np.minimum(ell, 0.0)


def learn_trust(
    families: list[FamilyScores],
    pis: list[np.ndarray],
    bases: list[float],
    grid: np.ndarray | None = None,
    rate: float = 0.5,
    symmetric: bool = False,
):
    """Type-II maximum a posteriori estimate of the trust (lam_pos, lam_neg).

    Maximises the sum over child templates of the log evidence, plus an exponential hyperprior
    with the given rate on each trust (so that agreement on a small sample cannot send the trust
    to infinity). Returns the estimate and the grid of objective values.
    """
    grid = np.linspace(0.0, 3.0, 13) if grid is None else grid
    best, best_val, surface = (0.0, 0.0), -np.inf, {}
    pairs = [(l, l) for l in grid] if symmetric else [(lp, ln) for lp in grid for ln in grid]
    for lp_, ln_ in pairs:
        val = -rate * (lp_ + ln_) if not symmetric else -rate * lp_
        for fs, pi, b in zip(families, pis, bases):
            val += posterior(fs, slot_logits(pi, b, lp_, ln_))[2]
        surface[(float(lp_), float(ln_))] = val
        if val > best_val:
            best, best_val = (float(lp_), float(ln_)), val
    return best, surface


# --------------------------------------------------------------------------------------
# Evaluation helpers
# --------------------------------------------------------------------------------------


def prf(pred: set, true: set) -> tuple[float, float, float, int, int, int]:
    tp, fp, fn = len(pred & true), len(pred - true), len(true - pred)
    p = tp / (tp + fp) if tp + fp else 1.0
    r = tp / (tp + fn) if tp + fn else 1.0
    f = 2 * p * r / (p + r) if p + r else 0.0
    return p, r, f, tp, fp, fn


def describe_path(schema: Schema, start: str, path: Path) -> str:
    if not path:
        return "same entity"
    return " . ".join(("" if s.fwd else "~") + s.fk for s in path)
