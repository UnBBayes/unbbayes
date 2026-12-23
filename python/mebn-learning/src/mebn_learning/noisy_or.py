"""A noisy-or over a count as a candidate local distribution, scored by BIC.

A table over the aggregators VALUE, ANY and MODE cannot say "each related instance in state v independently turns
the child on": its input is a summary, and the summary's distribution moves with the number of related instances
(pilot Experiment 6; hypothesis H6, part C). The noisy-or has two parameters whatever the number of instances::

    P(child = on | c) = 1 - (1 - leak) * (1 - q) ** c

where ``c`` is the number of related instances (through one many-valued slot) in parent state ``v``. The rest of the
probability, ``1 - P(on)``, is split over the child's other states by fixed weights (their share among the rows where
the child is not on, with a half-count added to each so that no state gets probability zero).

``best_candidate`` tries every many-valued slot, every parent state ``v`` and every child state ``on``, and compares the
best noisy-or by BIC with the tables the learner could use instead: no parents, a table over one aggregator of the same
slot, and the learner's own most probable table. It is chosen only if its BIC is higher than all of them.
"""

from __future__ import annotations

import copy
import hashlib
import math
from collections import OrderedDict

import numpy as np
from scipy.special import expit

from .core import Grounder, Schema, Slot, config_index, is_single_valued, variants

LEAK_Q_BOUNDS = (0.001, 0.999)  # both parameters stay inside, so that no outcome gets probability zero


def probabilities(count: np.ndarray, leak: float, q: float, weights: list[float], r: int, on: int) -> np.ndarray:
    """Rows of P(child | count): ``on`` gets the noisy-or, the other states share the rest by ``weights``."""
    p1 = 1.0 - (1.0 - leak) * (1.0 - q) ** np.asarray(count)
    probs = np.empty((len(p1), r))
    probs[:, on] = p1
    for k, w in zip([s for s in range(r) if s != on], weights, strict=True):
        probs[:, k] = (1.0 - p1) * w
    return probs


def log_probabilities(count: np.ndarray, leak: float, q: float, weights: list[float], r: int, on: int) -> np.ndarray:
    """Rows of log P(child | count), computed without the subtraction from 1 (ruling R21).

    ``1 - (1 - leak) * (1 - q) ** c`` rounds to exactly 1.0 for a large count (q = 0.999 with c = 6), which gives every other
    state probability 0 and the held-out log-loss minus infinity, although the exact value is finite. Here another state has
    ``log1p(-leak) + c * log1p(-q) + log(weight)`` and the ``on`` state ``log(-expm1(log1p(-leak) + c * log1p(-q)))``.
    """
    c = np.asarray(count, dtype=float)
    log_off = math.log1p(-leak) + c * math.log1p(-q)  # log of 1 - P(on)
    out = np.empty((len(c), r))
    with np.errstate(
        divide="ignore"
    ):  # leak = 0 and no related instance: P(on) = 0 and its log is -inf, as it should be
        out[:, on] = np.log(-np.expm1(log_off))
    for k, w in zip([s for s in range(r) if s != on], weights, strict=True):
        out[:, k] = log_off + math.log(w)
    return out


def _clip8(t) -> float:
    """``t`` clipped to [-8, 8], as ``float(np.clip(t, -8.0, 8.0))`` gives it, without NumPy's per-call overhead on a scalar.

    The clip binds (Nelder-Mead walks past 8 when q goes to its upper bound), so it is kept; only its form changes. ``min`` and
    ``max`` on floats are exact, and a NaN passes through as with ``np.clip`` (``tests/test_noisy_or.py`` checks both on the edges).
    """
    t = float(t)
    if math.isnan(t):  # np.clip returns a NaN unchanged
        return t
    return min(max(t, -8.0), 8.0)


def _nan_last(f: float) -> tuple[bool, float]:
    """The sort key of ``np.argsort`` on floats: NaN last, the others ascending; equal values keep their order."""
    return (math.isnan(f), f)


class _TooManyCalls(Exception):
    pass


# Adapted from SciPy's `scipy.optimize._optimize._minimize_neldermead` (SciPy 1.17), Copyright (c) 2001-2002 Enthought,
# Inc. 2003, SciPy Developers. BSD-3-Clause; see THIRD_PARTY_NOTICES.
def _nelder_mead2(func, x0) -> tuple[list[float], float]:
    """``scipy.optimize.minimize(func, x0, method="Nelder-Mead")`` for two parameters, step for step, in Python floats (#2680).

    The noisy-or fit calls the optimiser tens of thousands of times on a two-parameter function that takes microseconds,
    so SciPy's per-step NumPy work on 3-by-2 arrays was most of the fit's time. This is the same algorithm with SciPy's
    defaults (SciPy 1.17 and 1.18 alike): the same initial simplex (5% steps, 0.00025 for a zero), coefficients (reflection
    1, expansion 2, contraction 0.5, shrink 0.5), the same order of the floating-point operations, ties kept in order as
    ``np.argsort`` keeps them, at most 400 calls and 400 iterations, and stopping when both the simplex and its values are
    within 1e-4. So it returns the same bits as SciPy: ``tests/test_noisy_or.py`` compares the two on random and real
    likelihoods, and the golden records stay byte for byte. Returns the best point and its value.

    The same bits hold for functions that return no NaN (``nll`` cannot): Python's ``min`` and ``max`` with a NaN depend
    on the order of their arguments, where NumPy's propagate it, so with a NaN value the stopping test could differ.
    """
    n = 2
    rho, chi, psi, sigma = 1, 2, 0.5, 0.5
    xatol = fatol = 1e-4
    maxfun = maxiter = n * 200
    start = [float(v) for v in x0]
    sim = [list(start)]
    for k in range(n):
        y = list(start)
        y[k] = (1 + 0.05) * y[k] if y[k] != 0 else 0.00025
        sim.append(y)
    calls = 0

    def f(x):
        nonlocal calls
        if calls >= maxfun:
            raise _TooManyCalls
        calls += 1
        return func(x)

    fsim = [math.inf] * (n + 1)
    try:
        for k in range(n + 1):
            fsim[k] = f(sim[k])
    except _TooManyCalls:
        pass

    def ordered():
        idx = sorted(range(n + 1), key=lambda i: _nan_last(fsim[i]))
        return [sim[i] for i in idx], [fsim[i] for i in idx]

    sim, fsim = ordered()
    iterations = 1
    while calls < maxfun and iterations < maxiter:
        try:
            s0 = sim[0]
            if (
                max(abs(sim[j][k] - s0[k]) for j in (1, 2) for k in (0, 1)) <= xatol
                and max(abs(fsim[0] - fsim[j]) for j in (1, 2)) <= fatol
            ):
                break
            last = sim[-1]
            xbar = [(sim[0][k] + sim[1][k]) / n for k in (0, 1)]
            xr = [(1 + rho) * xbar[k] - rho * last[k] for k in (0, 1)]
            fxr = f(xr)
            doshrink = False
            if fxr < fsim[0]:
                xe = [(1 + rho * chi) * xbar[k] - rho * chi * last[k] for k in (0, 1)]
                fxe = f(xe)
                if fxe < fxr:
                    sim[-1], fsim[-1] = xe, fxe
                else:
                    sim[-1], fsim[-1] = xr, fxr
            elif fxr < fsim[-2]:
                sim[-1], fsim[-1] = xr, fxr
            else:
                if fxr < fsim[-1]:
                    xc = [(1 + psi * rho) * xbar[k] - psi * rho * last[k] for k in (0, 1)]
                    fxc = f(xc)
                    if fxc <= fxr:
                        sim[-1], fsim[-1] = xc, fxc
                    else:
                        doshrink = True
                else:
                    xcc = [(1 - psi) * xbar[k] + psi * last[k] for k in (0, 1)]
                    fxcc = f(xcc)
                    if fxcc < fsim[-1]:
                        sim[-1], fsim[-1] = xcc, fxcc
                    else:
                        doshrink = True
                if doshrink:
                    for j in (1, 2):
                        sim[j] = [sim[0][k] + sigma * (sim[j][k] - sim[0][k]) for k in (0, 1)]
                        fsim[j] = f(sim[j])
            iterations += 1
        except _TooManyCalls:
            pass
        sim, fsim = ordered()
    return sim[0], min(fsim, key=_nan_last)


def _unpack(theta) -> tuple[float, float]:
    lo, hi = LEAK_Q_BOUNDS
    leak, q = (lo + (hi - lo) * float(expit(_clip8(t))) for t in theta)
    return leak, q


#: Results of :func:`fit` by the exact input (#2651, a CI speed-up): the learner refits the same family many times (53% of the
#: calls in the golden-record and confirmation tests repeat an earlier input). ``fit`` is a pure function, so a repeat gets a deep
#: copy of the first result, the same numbers. The cache lives in one process (workers of a parallel run each have their own) and
#: keeps at most :data:`_FIT_CACHE_SIZE` entries, oldest out first; neither changes a result.
_FIT_CACHE: OrderedDict[tuple, dict] = OrderedDict()
_FIT_CACHE_SIZE = 4096


def _array_key(a: np.ndarray) -> tuple:
    """An array's dtype, shape and the SHA-256 of its bytes (in C order): equal keys mean equal arrays, bit for bit."""
    a = np.ascontiguousarray(a)
    return (a.dtype.str, a.shape, hashlib.sha256(a.tobytes()).digest())


def fit(y: np.ndarray, r: int, count: np.ndarray, on: int) -> dict:
    """Maximum-likelihood noisy-or for child values ``y`` given related-instance counts ``count``.

    Results are cached by the exact input (see :data:`_FIT_CACHE`); every call returns its own copy.
    """
    key = (int(r), int(on), _array_key(np.asarray(y)), _array_key(np.asarray(count)))
    hit = _FIT_CACHE.get(key)
    if hit is None:
        hit = _fit(y, r, count, on)
        _FIT_CACHE[key] = hit
        if len(_FIT_CACHE) > _FIT_CACHE_SIZE:
            _FIT_CACHE.popitem(last=False)
    else:
        _FIT_CACHE.move_to_end(key)
    return copy.deepcopy(hit)


def _fit(y: np.ndarray, r: int, count: np.ndarray, on: int) -> dict:
    """The fit itself, uncached.

    The likelihood separates: (leak, q) from whether the child is on, the weights from the rows where it is not.
    Rows with the same count are pooled, so the fit costs the same on 100 rows or 100 thousand.
    """
    is_on = y == on
    cs, inv = np.unique(count, return_inverse=True)
    n_c = np.bincount(inv, minlength=len(cs)).astype(float)
    on_c = np.bincount(inv, weights=is_on.astype(float), minlength=len(cs))

    off_c = n_c - on_c
    lo, hi = LEAK_Q_BOUNDS
    span = hi - lo

    def nll(theta) -> float:
        # the same operations as before #2680, in the same order (so the same bits); only the per-call overhead is gone:
        # _unpack inlined, np.clip as maximum then minimum (equal, NaN included), and the off counts computed once
        leak = lo + span * float(expit(_clip8(theta[0])))
        q = lo + span * float(expit(_clip8(theta[1])))
        p1 = np.minimum(np.maximum(1.0 - (1.0 - leak) * (1.0 - q) ** cs, 1e-12), 1.0 - 1e-12)
        return -float(np.add.reduce(on_c * np.log(p1) + off_c * np.log1p(-p1)))

    starts = ([-2.0, -1.0], [-3.0, 0.0], [0.0, -2.0])
    best = min((_nelder_mead2(nll, s) for s in starts), key=lambda o: o[1])
    leak, q = _unpack(best[0])
    others = [s for s in range(r) if s != on]
    share = np.array([(y == s).sum() + 0.5 for s in others], dtype=float)
    weights = (share / share.sum()).tolist()
    probs = probabilities(count, leak, q, weights, r, on)
    loglik = float(np.log(probs[np.arange(len(y)), y]).sum())
    n_par = 2 + (r - 2)  # leak, q, and the free weights over the other states
    return {"leak": leak, "q": q, "weights": weights, "loglik": loglik, "n_params": n_par}


def upper_bound(y: np.ndarray, r: int, count: np.ndarray, on: int) -> float:
    """The BIC no noisy-or on this count and on-state can exceed (a pruning test; it never changes the result).

    The Bernoulli part of the likelihood cannot beat a free probability per distinct count, and the weights part is the
    same for every noisy-or with this on-state, so the bound is that saturated likelihood with the noisy-or's penalty.
    """
    is_on = y == on
    cs, inv = np.unique(count, return_inverse=True)
    n_c = np.bincount(inv, minlength=len(cs)).astype(float)
    on_c = np.bincount(inv, weights=is_on.astype(float), minlength=len(cs))
    with np.errstate(divide="ignore", invalid="ignore"):
        bern = float(
            np.where(on_c > 0, on_c * np.log(on_c / n_c), 0.0).sum()
            + np.where(n_c - on_c > 0, (n_c - on_c) * np.log((n_c - on_c) / n_c), 0.0).sum()
        )
    others = [s for s in range(r) if s != on]
    share = np.array([(y == s).sum() + 0.5 for s in others], dtype=float)
    w = share / share.sum()
    off = np.array([(y == s).sum() for s in others], dtype=float)
    weights_ll = float((off * np.log(w)).sum())
    return bic(bern + weights_ll, 2 + (r - 2), len(y))


def bic(loglik: float, n_params: int, n: int) -> float:
    """BIC as a score to maximise: log-likelihood minus half the parameters times log n."""
    return loglik - 0.5 * n_params * math.log(max(n, 1))


def bic_table(y: np.ndarray, r: int, cols: list[np.ndarray], cards: list[int]) -> float:
    """BIC of the maximum-likelihood table over the given columns (every row of the table counts as parameters)."""
    cfg, q = config_index(cols, cards, len(y))
    counts = np.bincount(cfg * r + y, minlength=q * r).reshape(q, r).astype(float)
    totals = counts.sum(axis=1, keepdims=True)
    with np.errstate(divide="ignore", invalid="ignore"):
        loglik = float(np.where(counts > 0, counts * np.log(counts / totals), 0.0).sum())
    return bic(loglik, q * (r - 1), len(y))


#: The margin of the evaluation plan v1.0 (H6 part C): the noisy-or replaces the best table of a family only if its BIC
#: exceeds that table's by at least this many nats (a Bayes factor of about 150).
REGISTERED_MARGIN = 5.0


def best_candidate(
    schema: Schema,
    g: Grounder,
    values: dict[str, np.ndarray],
    child: str,
    slots: list[Slot],
    map_bic: float | None = None,
    margin: float = 0.0,
    aggregators: frozenset[str] | None = None,
) -> dict | None:
    """The best noisy-or candidate of ``child`` and whether BIC prefers it to every table; ``None`` if no slot is many-valued.

    ``map_bic`` is the BIC of the learner's own table for the child (``None``: compare with the tables of the slots only).
    The result holds the fit, the slot, both states, ``bic``, ``table_bic`` (the best table, the learner's own included),
    ``bic_gain`` (their difference), and ``table_bic_slots`` / ``bic_gain_slots`` (the same without the learner's own table); ``chosen`` is true when the gain is at least ``margin`` nats of BIC (default 0: plain BIC; the plan's
    registered margin is :data:`REGISTERED_MARGIN`).
    """
    a = schema.attr(child)
    y = values[child]
    many = [s for s in slots if not is_single_valued(s.path)]
    if not many:
        return None
    table_bic = bic_table(y, a.r, [], [])
    best: dict | None = None
    for slot in many:
        counts = g.counts(a.etype, slot, values)
        for f in variants(schema, slot, aggregators):
            col, card = g.column(a.etype, f, values)
            table_bic = max(table_bic, bic_table(y, a.r, [col], [card]))
        for v in range(counts.shape[1]):
            for on in range(a.r):
                if best is not None and upper_bound(y, a.r, counts[:, v], on) <= best["bic"]:
                    continue
                fit_ = fit(y, a.r, counts[:, v], on)
                score = bic(fit_["loglik"], fit_["n_params"], len(y))
                if best is None or score > best["bic"]:
                    best = {**fit_, "slot": slot, "parent_state": v, "on_state": on, "bic": score}
    assert best is not None
    # the best table with no parent or one many-valued parent (Experiment 6, check 3), and then with the learner's own
    best["table_bic_slots"] = table_bic
    best["bic_gain_slots"] = best["bic"] - table_bic
    if map_bic is not None:
        table_bic = max(table_bic, map_bic)
    best["table_bic"] = table_bic
    best["bic_gain"] = best["bic"] - table_bic
    best["chosen"] = bool(best["bic_gain"] >= margin)
    return best
