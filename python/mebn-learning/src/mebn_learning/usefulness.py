"""The measures of usefulness of the evaluation plan, version 1.2 (section 4; #1912).

Three numbers, as the plan's table of measures defines them, and the cost beside them:

* **decision quality** of a *decision query* (an attribute to predict, the state that matters, the attributes known):
  the entities of the test world are ranked by the probability of the state, the top of the budget is picked
  (:func:`budget`, :func:`pick`), and the report gives *precision at the budget*, *lift recovered* against the
  reference theory, and the log-loss of the same probabilities (:func:`decision_quality`). The *mechanical queries*
  come from the reference inside the language and the training worlds (:func:`mechanical_queries`);
* **repair effort**: the template-level structural Hamming distance between the learned theory and the reference
  inside the language (section 2.6), and *effort saved* (:func:`repair_effort`);
* **cost**: wall time and peak memory, as the run records give them (:func:`cost`).

The measures take the probabilities each system gives; they do not compute them. The probabilities of the learned
theory and of the reference come from the UnBBayes engine, those of ``ONE`` and of gradient boosting on the one-row
table from their own code: that is the harness of the demonstration (#1913). Every number here is descriptive: the
plan sets no bar for them (the bars come by a later amendment).

Isolation (the plan's section 2.6 and issue #1912): development seeds only, no confirmation seed and no sealed domain is
read, and no frozen command of 0.1.0 imports this module. See ``docs/usefulness.md``.
"""

from __future__ import annotations

import collections
import math
from collections.abc import Iterable, Mapping, Sequence
from dataclasses import dataclass, field

import numpy as np

#: Section 4: a query whose reference lifts the precision by less than this gives no lift recovered.
MIN_REFERENCE_LIFT = 0.05
#: Section 4: the budget is this share of the target's entities in the test world, rounded up ...
BUDGET_SHARE = 10  # per cent, kept as an integer so that the rounding up is exact
#: ... and at least this many entities.
BUDGET_MIN = 5


# --- decision quality --------------------------------------------------------------------------------------------


@dataclass(frozen=True)
class DecisionQuery:
    """A decision query: predict ``target``; the state that matters is ``state``; ``known`` are the attributes known.

    ``known`` is ``None`` for a mechanical query: every other column is known (Q1 of H7). A listed query names its
    known attributes and may leave others unknown. ``origin`` is ``"mechanical"`` or ``"listed"``.
    """

    target: str
    state: str
    known: tuple[str, ...] | None = None
    origin: str = "mechanical"


def budget(n_entities: int) -> int:
    """10% of the target's entities in the test world, rounded up, and at least 5 (never more than there are)."""
    if n_entities < 0:
        raise ValueError("a negative number of entities")
    k = max(-(-BUDGET_SHARE * n_entities // 100), BUDGET_MIN)
    return min(k, n_entities)


def pick(probabilities: Sequence[float], k: int, seed: int) -> np.ndarray:
    """The indices of the ``k`` entities with the highest probability; ties broken by an order drawn by ``seed``.

    The order is a permutation of the entities drawn once from ``seed``: among equal probabilities the entity that comes
    first in it is picked first. Equal means equal as floating-point numbers.
    """
    p = np.asarray(probabilities, dtype=float)
    if p.ndim != 1:
        raise ValueError("one probability per entity")
    if np.any(np.isnan(p)):
        raise ValueError("a probability is NaN")
    tie_order = np.empty(len(p), dtype=int)
    tie_order[np.random.default_rng(seed).permutation(len(p))] = np.arange(len(p))
    order = np.lexsort((tie_order, -p))  # the last key sorts first: highest probability, then the drawn order
    return order[:k]


def precision_at_budget(probabilities: Sequence[float], in_state: Sequence[bool], seed: int) -> float:
    """The share of the picked entities (:func:`pick` at :func:`budget`) whose value is the state."""
    truth = np.asarray(in_state, dtype=bool)
    if len(truth) != len(probabilities):
        raise ValueError("one truth value per probability")
    k = budget(len(truth))
    if k == 0:
        raise ValueError("no entity of the target in the test world")
    return float(truth[pick(probabilities, k, seed)].mean())


def log_loss(probabilities: Sequence[float], in_state: Sequence[bool]) -> float:
    """Minus the mean natural log of the probability given to what happened: ``p`` when in the state, ``1 - p`` when not.

    Not clipped: a probability of 0 for what happened gives infinity, and the report shows it.
    """
    p = np.asarray(probabilities, dtype=float)
    truth = np.asarray(in_state, dtype=bool)
    if len(p) != len(truth) or len(p) == 0:
        raise ValueError("one truth value per probability, and at least one")
    if np.any((p < 0) | (p > 1)):
        raise ValueError("a probability outside [0, 1]")
    q = np.where(truth, p, 1.0 - p)
    with np.errstate(divide="ignore"):
        return float(-np.mean(np.log(q)))


@dataclass
class SystemScore:
    """What one system gets on one decision query."""

    precision: float
    log_loss: float
    lift_recovered: float | None  # None when the query gives no lift (see ``DecisionResult.no_lift``)


@dataclass
class DecisionResult:
    query: DecisionQuery
    n_entities: int
    budget: int
    base_rate: float  # the share of the state among the target's entities in the test world
    reference_precision: float | None  # None: the engine could not compute the reference
    no_lift: str = ""  # why the query gives no lift ("" when it does)
    systems: dict[str, SystemScore] = field(default_factory=dict)


def decision_quality(
    query: DecisionQuery,
    in_state: Sequence[bool],
    probabilities: Mapping[str, Sequence[float]],
    reference: Sequence[float] | None,
    seed: int,
) -> DecisionResult:
    """Precision at the budget, lift recovered and log-loss of every system on one decision query.

    ``in_state`` says, for each entity of the target in the test world, whether its value is the state.
    ``probabilities`` maps a system's name (the learned theory, ``ONE``, gradient boosting) to the probability it gives
    the state, entity by entity in the same order; ``reference`` is the reference theory's, or ``None`` when the engine
    cannot compute it. The same ``seed`` breaks ties for every system.

    *Lift recovered* = (precision - base rate) / (reference precision - base rate). When the reference's difference is
    below :data:`MIN_REFERENCE_LIFT`, or the reference is ``None``, the query is listed (``no_lift``) and no system gets
    a lift. The reference is scored too, under the name ``"reference"``; its own lift is 1.
    """
    truth = np.asarray(in_state, dtype=bool)
    n = len(truth)
    k = budget(n)
    if k == 0:
        raise ValueError(f"{query.target}: no entity of the target in the test world")
    base = float(truth.mean())
    ref_precision = None if reference is None else precision_at_budget(reference, truth, seed)
    if ref_precision is None:
        no_lift = "the engine cannot compute the reference"
    elif ref_precision - base < MIN_REFERENCE_LIFT - 1e-12:  # exactly 0.05 is not below it, whatever the rounding
        no_lift = f"the reference lifts the precision by {ref_precision - base:.4f}, below {MIN_REFERENCE_LIFT}"
    else:
        no_lift = ""
    result = DecisionResult(query, n, k, base, ref_precision, no_lift)
    scored = dict(probabilities)
    if reference is not None:
        if "reference" in scored:
            raise ValueError('"reference" is the name of the reference theory\'s row')
        scored["reference"] = reference
    for name, probs in scored.items():
        if len(probs) != n:
            raise ValueError(f"{name}: {len(probs)} probabilities for {n} entities")
        precision = precision_at_budget(probs, truth, seed)
        lift = None if no_lift else (precision - base) / (ref_precision - base)
        result.systems[name] = SystemScore(precision, log_loss(probs, truth), lift)
    return result


# --- the theories compared: slots and gates --------------------------------------------------------------------


@dataclass(frozen=True)
class Slot:
    """A slot of a theory: ``child`` has the parent attribute ``attr`` reached through ``path``.

    ``path`` is the path's text as ``measure.slot_key`` writes it (``fk>`` forwards, ``<fk`` backwards; empty for the
    child's own entity). The aggregator is not part of a slot: the distance does not count it (section 4).
    """

    child: str
    path: str
    attr: str


@dataclass(frozen=True)
class Gate:
    """A gate of a theory: ``child`` is gated on the subclass ``sub``, or on its negation when ``positive`` is false."""

    child: str
    sub: str
    positive: bool = True


@dataclass
class Theory:
    """A theory as the distance sees it: its slots and its gates."""

    slots: frozenset[Slot]
    gates: frozenset[Gate] = frozenset()

    def __init__(self, slots: Iterable[Slot] = (), gates: Iterable[Gate] = ()):
        self.slots = frozenset(slots)
        self.gates = frozenset(gates)

    @property
    def size(self) -> int:
        """Its slots and gates: its distance from a theory without parents."""
        return len(self.slots) + len(self.gates)


def theory_from_families(families: Mapping[str, tuple[Iterable, object]]) -> Theory:
    """A :class:`Theory` from the learner's families: ``child -> (slots, gate)``.

    The slots are ``core.Slot`` or ``core.Feature`` objects (a feature's aggregator is dropped) and the gate a
    ``core.Gate`` or ``None``, as the learner gives them.
    """
    from .measure import slot_key

    slots, gates = [], []
    for child, (parents, gate) in families.items():
        for p in parents:
            s = getattr(p, "slot", p)
            path, _, attr = slot_key(s).rpartition(".")
            slots.append(Slot(child, path, attr))
        if gate is not None:
            gates.append(Gate(child, gate.sub, gate.positive))
    return Theory(slots, gates)


def _paired_distance(reference: frozenset, learned: frozenset, group) -> int:
    """Equal items cost nothing; then remaining items of the same group pair one to one, each pair one correction;
    every item left over is one addition or one removal. This pairing gives the smallest distance."""
    ref_left, learned_left = reference - learned, learned - reference
    r = collections.Counter(group(x) for x in ref_left)
    lr = collections.Counter(group(x) for x in learned_left)
    corrections = sum(min(r[g], lr[g]) for g in r)
    return len(ref_left) + len(learned_left) - corrections


@dataclass
class RepairEffort:
    distance: int  # the slots and gates to add, remove or correct
    slot_distance: int
    gate_distance: int
    reference_size: int  # the slots and gates of the reference inside the language
    effort_saved: float | None  # None when the reference has no slot and no gate
    unstated_arcs: int | None = None  # the hand-built model's arcs the language cannot state, counted beside


def repair_effort(learned: Theory, reference: Theory, unstated_arcs: int | None = None) -> RepairEffort:
    """The repair effort of the plan's section 4 between a learned theory and the reference inside the language.

    Slots pair one to one by the pairing that gives the smallest distance: equal slots first, then each remaining
    reference slot with a remaining learned slot of the same child and parent attribute (another path: one
    correction). A gate on the right child with another subclass or sign is one correction. Every other difference is
    one addition or one removal. *Effort saved* is 1 minus the distance over the reference's size; it is negative when
    the learned theory is further from the reference than a theory without parents. ``unstated_arcs`` (the
    hand-built model's arcs that are not stated, from the coverage of section 2.6) is carried beside it.
    """
    slots = _paired_distance(reference.slots, learned.slots, lambda s: (s.child, s.attr))
    gates = _paired_distance(reference.gates, learned.gates, lambda g: g.child)
    distance = slots + gates
    size = reference.size
    saved = None if size == 0 else 1.0 - distance / size
    return RepairEffort(distance, slots, gates, size, saved, unstated_arcs)


# --- the mechanical queries ------------------------------------------------------------------------------------


@dataclass(frozen=True)
class TrainingWorld:
    """What the choice of the state reads from a training world: its size, its seed and the count of each state."""

    size: int
    seed: int
    counts: Mapping[str, Mapping[str, int]]  # attribute -> state -> number of entities with it


def mechanical_queries(
    reference: Theory, schema: Sequence[tuple[str, Sequence[str]]], worlds: Sequence[TrainingWorld]
) -> list[DecisionQuery]:
    """The mechanical queries of a model or domain (section 4), in the schema's order.

    One per attribute of the reference inside the language that has a parent or a child there. Its state is the
    rarest that occurs in the largest training world (among several of that size, the one listed first; ties between
    states: the first in the schema); it is the same for every size and seed. Every other column is known.
    ``schema`` lists each attribute with its states in the schema's order; ``worlds`` are listed in the run record's
    order. Queries are fixed before learning: this reads the training worlds' counts, never a learned theory.
    """
    if not worlds:
        raise ValueError("no training world")
    used = {s.child for s in reference.slots} | {s.attr for s in reference.slots}
    largest = max(w.size for w in worlds)
    world = next(w for w in worlds if w.size == largest)
    queries = []
    for attr, states in schema:
        if attr not in used:
            continue
        counts = world.counts.get(attr, {})
        occurring = [(counts.get(s, 0), i, s) for i, s in enumerate(states) if counts.get(s, 0) > 0]
        if not occurring:
            raise ValueError(
                f"{attr}: no state occurs in the largest training world (size {largest}, seed {world.seed})"
            )
        queries.append(DecisionQuery(attr, min(occurring)[2]))
    return queries


# --- cost --------------------------------------------------------------------------------------------------------


@dataclass
class Cost:
    seconds: float  # the wall time of the runs, summed
    peak_memory_mb: float | None  # the largest peak of any run (None when no record gives one)
    runs: int


def cost(records: Iterable[Mapping]) -> Cost:
    """Wall time and peak memory as the run records give them (``seconds`` and ``peak_rss_mb``).

    The times add up and the peak is the largest of the runs. A record without ``seconds`` is refused: the cost would
    be too low without saying so. A record without ``peak_rss_mb`` leaves the peak to the others.
    """
    seconds, peaks, n = 0.0, [], 0
    for r in records:
        if "seconds" not in r:
            raise ValueError(f"a run record without seconds: {sorted(r)}")
        seconds += float(r["seconds"])
        if r.get("peak_rss_mb") is not None:
            peaks.append(float(r["peak_rss_mb"]))
        n += 1
    return Cost(seconds, max(peaks) if peaks else None, n)


def _fmt(x: float | None) -> str:
    if x is None:
        return "-"
    if math.isinf(x):
        return "inf"
    return f"{x:.3f}"


def render(results: Sequence[DecisionResult]) -> str:
    """One Markdown table of the decision queries: per query and system, precision, lift recovered and log-loss."""
    lines = [
        "| query | state | entities | budget | base rate | system | precision | lift recovered | log-loss |",
        "|---|---|---|---|---|---|---|---|---|",
    ]
    listed = []
    for r in results:
        for name, s in r.systems.items():
            lines.append(
                f"| {r.query.target} ({r.query.origin}) | {r.query.state} | {r.n_entities} | {r.budget} | "
                f"{r.base_rate:.3f} | {name} | {s.precision:.3f} | {_fmt(s.lift_recovered)} | {_fmt(s.log_loss)} |"
            )
        if r.no_lift:
            listed.append(f"- {r.query.target}: no lift, {r.no_lift}")
    if listed:
        lines += ["", "Queries that give no lift:", *listed]
    return "\n".join(lines) + "\n"
