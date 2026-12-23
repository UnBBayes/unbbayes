"""The gradient-boosting baseline of the learn-back demonstration (#2567), as amendment 3 of its run record fixes it
(``docs/l-back/run-record.md``, section 13).

It needs the optional extra ``boosting`` (scikit-learn); this module imports without it. For each decision query it fits
``HistGradientBoostingClassifier`` on the training world's one-row table (:func:`table`), chooses one of ten settings on
one fold (:func:`choose`), and gives each test instance the probability that the target is in the query's state.

:func:`boost_world` adds the baseline to a world that is already measured. It runs no engine: the base rate, the
reference's precision and the queries without a lift are those stored in ``measures.json``, after checking that they are
of this test world. The scores go to a file of their own, ``measures.boosting.json``; ``measures.json`` is not changed.
"""

from __future__ import annotations

import json
import math
from collections.abc import Mapping, Sequence
from importlib import metadata
from pathlib import Path

import numpy as np

from . import lback_dq, usefulness

NAME = "boosting"
MEASURES = "measures.boosting.json"
#: Amendment 3, item 6: nothing is fitted when the training rows hold one class only.
NOT_ANSWERED_ONE_CLASS = "not answered (one class in training)"
#: Item 5: the library's defaults first, then learning rate ascending, then leaves ascending: the order ties go by.
CANDIDATES: tuple[dict, ...] = (
    {},
    *(
        {"learning_rate": rate, "max_leaf_nodes": leaves, "max_iter": 200}
        for rate in (0.03, 0.1, 0.3)
        for leaves in (2, 4, 8)
    ),
)
TIE = 1e-12
MIN_FOLD = 10
#: One thread: sums over several threads can differ in the last bits, and a run must give the same numbers again.
THREADS = 1


NEEDS_EXTRA = (
    "the gradient-boosting baseline needs the optional extra 'boosting' (scikit-learn): uv sync --extra boosting"
)


class BoostingExtraError(RuntimeError):
    """The optional extra ``boosting`` is not installed."""


def _classifier(settings: Mapping, seed: int, categorical: Sequence[bool]):
    try:
        from sklearn.ensemble import HistGradientBoostingClassifier
    except ImportError:
        raise BoostingExtraError(NEEDS_EXTRA) from None
    return HistGradientBoostingClassifier(
        **settings, early_stopping=False, random_state=seed, categorical_features=np.array(categorical, dtype=bool)
    )


def table(worlds: lback_dq.OneRowWorlds, etype: str, slots: Sequence) -> tuple[np.ndarray, list[str], list[bool]]:
    """The one-row table of amendment 3, item 4, for every imported row of ``etype``: ``(X, names, categorical)``.

    A slot that reaches one instance gives its state's code, NaN when there is none. A slot that reaches many gives the
    number of related instances, the share of each state among them and the code of the most frequent state (ties to the
    first state of the schema); with none, the count is 0 and the others are NaN."""
    from .core import is_single_valued

    cols, names, categorical = [], [], []

    def add(name: str, col: np.ndarray, cat: bool) -> None:
        cols.append(col)
        names.append(name)
        categorical.append(cat)

    for s in slots:
        c = worlds.grounder.counts(etype, s, worlds.values)
        n = c.sum(axis=1)
        state = np.where(n > 0, c.argmax(axis=1), np.nan)  # argmax takes the first of the most frequent
        if is_single_valued(s.path):
            add(f"{s}", state, True)
            continue
        add(f"count {s}", n.astype(float), False)
        for v, label in enumerate(worlds.labels[s.attr]):
            add(f"share of {label} {s}", np.where(n > 0, c[:, v] / np.maximum(n, 1), np.nan), False)
        add(f"mode {s}", state, True)
    if not cols:  # nothing is known: a constant column, so the library itself gives the training share
        add(
            "constant",
            np.zeros(len(worlds.values[next(a.name for a in worlds.schema.attrs if a.etype == etype)])),
            False,
        )
    return np.column_stack(cols), names, categorical


def choose(x: np.ndarray, y: np.ndarray, categorical: Sequence[bool], seed: int, target_index: int) -> dict:
    """Amendment 3, item 5: the setting with the lowest log-loss on one fifth of the training rows, or the defaults when
    the fold cannot choose. Returns ``{"chosen", "reason", "fold_rows", "losses"}``: the candidate's place in
    :data:`CANDIDATES`, why nothing was selected ("" when a candidate was), and each candidate's log-loss."""
    n = len(y)
    held = np.zeros(n, dtype=bool)
    held[np.random.default_rng([seed, target_index]).permutation(n)[: n // 5]] = True
    out: dict = {"chosen": 0, "reason": "", "fold_rows": int(held.sum()), "losses": []}
    if held.sum() < MIN_FOLD:
        out["reason"] = f"defaults without selection: the fold has {held.sum()} rows, fewer than {MIN_FOLD}"
        return out
    for part, name in ((y[held], "the fold"), (y[~held], "the rows that fit")):
        if len(np.unique(part)) < 2:
            out["reason"] = f"defaults without selection: one class only in {name}"
            return out
    for settings in CANDIDATES:
        model = _classifier(settings, seed, categorical).fit(x[~held], y[~held])
        out["losses"].append(usefulness.log_loss(model.predict_proba(x[held])[:, 1], y[held]))
    best = 0
    for i, loss in enumerate(out["losses"]):
        if loss < out["losses"][best] - TIE:
            best = i
    out["chosen"] = best
    return out


def boosting_system(train: Path, test_data: Path, work: Path, seed: int, population: Mapping):
    """``fn(query, targets, target_index) -> (probabilities or None, record)``. ``None``: not answered, the record's
    ``not_answered`` says why."""
    worlds = lback_dq.OneRowWorlds.read(train, test_data, work, population)

    def fn(q: usefulness.DecisionQuery, targets: list, target_index: int) -> tuple[list[float] | None, dict]:
        a, tr, te, slots = worlds.of(q, targets)
        labels = worlds.labels[a.name]
        # the test world's target column is not read here: only the training rows' states
        states = worlds.values[a.name][tr]
        y = states == labels.index(q.state) if q.state in labels else np.zeros(len(tr), dtype=bool)
        record: dict = {"train_rows": len(tr), "train_rows_in_state": int(y.sum()), "slots": [str(s) for s in slots]}
        if y.all() or not y.any():
            return None, record | {"not_answered": NOT_ANSWERED_ONE_CLASS}
        try:
            from threadpoolctl import threadpool_limits
        except ImportError:
            raise BoostingExtraError(NEEDS_EXTRA) from None
        x, names, categorical = table(worlds, a.etype, slots)
        with threadpool_limits(limits=THREADS):
            picked = choose(x[tr], y, categorical, seed, target_index)
            model = _classifier(CANDIDATES[picked["chosen"]], seed, categorical).fit(x[tr], y)
            p = model.predict_proba(x[te])[:, 1]
        record |= {"features": len(names), "selection": picked, "settings": CANDIDATES[picked["chosen"]]}
        return [float(v) for v in p], record

    return fn


def environment() -> dict:
    """What the baseline ran on: the interpreter and the ``uv.lock`` (amendment 3, items 2 and 8), the libraries'
    versions and the number of threads."""
    from .lback_run import environment as base

    try:
        versions = {name: metadata.version(name) for name in ("scikit-learn", "numpy", "scipy")}
    except metadata.PackageNotFoundError as e:
        raise BoostingExtraError(
            f"the optional extra 'boosting' is not installed ({e}): uv sync --extra boosting"
        ) from None
    return base() | {"versions": versions, "threads": THREADS}


def boost_world(folder: Path, fixed: Mapping, work: Path) -> dict:
    """The baseline on one measured world, every fixed query; writes :data:`MEASURES` in ``folder``."""
    from .lback_run import evaluation_source, queries_of

    stored = json.loads((folder / "measures.json").read_text(encoding="utf-8"))
    pop = json.loads((folder / "test.population.json").read_text(encoding="utf-8"))
    run = json.loads((folder / "train" / "run.json").read_text(encoding="utf-8"))
    seed = run["lback"]["seeds"]["test"]
    test_data = folder / "test" / "data"
    queries = queries_of(fixed)
    if len(queries) != len(stored["decision_quality"]):
        raise ValueError(f"{folder}: {len(stored['decision_quality'])} measured queries, {len(queries)} fixed ones")
    world = lback_dq.read_world(test_data, pop)
    fn = boosting_system(folder / "train", test_data, work, seed, pop)
    rows = []
    for i, (q, d) in enumerate(zip(queries, stored["decision_quality"])):
        if any(d["query"][k] != getattr(q, k) for k in ("target", "state", "origin")):
            raise ValueError(f"{folder}: measured query {i} is {d['query']}, not {q}")
        targets = list(world.values.get(q.target, {}))
        row: dict = {"query": d["query"], "score": None, "log_loss_detail": None, "not_answered": ""}
        rows.append(row)
        if not targets:
            continue
        truth = [world.values[q.target][t] == q.state for t in targets]
        r = d["result"]
        if r["n_entities"] != len(truth) or not math.isclose(r["base_rate"], sum(truth) / len(truth)):
            raise ValueError(f"{folder}: the stored measures of {q.target} are not of this test world")
        p, record = fn(q, targets, i)
        row["fit"] = record
        if p is None:
            row["not_answered"] = record["not_answered"]
            continue
        precision = usefulness.precision_at_budget(p, truth, seed)
        lift = None
        if not r["no_lift"]:
            lift = (precision - r["base_rate"]) / (r["reference_precision"] - r["base_rate"])
        row["score"] = {"precision": precision, "log_loss": usefulness.log_loss(p, truth), "lift_recovered": lift}
        row["log_loss_detail"] = lback_dq.log_loss_detail(p, truth)
    out = {
        "evaluation": evaluation_source() | {"amendment": 3},
        "environment": environment(),
        "seed": seed,
        "queries": rows,
    }
    (folder / MEASURES).write_text(json.dumps(out, indent=2) + "\n", encoding="utf-8")
    return out


def merged(measures: dict, boosting: Mapping) -> dict:
    """``measures`` (a world's ``measures.json``) with the baseline as one more system, for the report."""
    out = json.loads(json.dumps(measures))
    for d, b in zip(out["decision_quality"], boosting["queries"], strict=True):
        if d["query"] != b["query"]:
            raise ValueError(f"the baseline's query {b['query']} is not the measured one, {d['query']}")
        if b["score"] is not None:
            d["result"]["systems"][NAME] = b["score"]
            d["log_loss_detail"][NAME] = b["log_loss_detail"]
        elif b["not_answered"]:
            d["not_answered"][NAME] = b["not_answered"]
    return out
