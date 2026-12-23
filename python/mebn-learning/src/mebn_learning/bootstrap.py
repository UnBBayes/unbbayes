"""Cluster bootstrap and verdicts of the evaluation plan (section 1, rules 4 to 6).

The unit that generalises is the cluster (for generated data: the random theory). Paired differences are computed
on the same data sets; the bootstrap resamples whole clusters, with 10,000 resamples and 95% percentile intervals.
A verdict follows rule 5: *supported* when the interval lies on the claimed side of the threshold, *refuted* when the
"refuted if" condition holds, *inconclusive* otherwise. Each test also keeps the share of resamples on the wrong side
of its threshold, which the study report needs for Holm's correction (rule 6); the intervals here are uncorrected.
"""

from __future__ import annotations

from collections.abc import Callable
from dataclasses import dataclass

import numpy as np

RESAMPLES = 10_000


@dataclass
class Interval:
    """The statistic on the original clusters, its 95% percentile interval and the resamples behind it."""

    point: float
    lo: float
    hi: float
    draws: np.ndarray

    def wrong_count(self, threshold: float, claim: str, inclusive: bool = False) -> int:
        """Number k of resamples that are not on the claimed side of ``threshold`` (the exact count for Holm).

        ``inclusive`` says that the rule supports the claim at the threshold itself (``lo >= t`` or ``hi <= t``), so a
        resample landing exactly on it is on the claimed side; otherwise it counts as not (``lo > t`` or ``hi < t``).
        """
        if claim == "above":
            return int((self.draws < threshold).sum() if inclusive else (self.draws <= threshold).sum())
        if claim == "below":
            return int((self.draws > threshold).sum() if inclusive else (self.draws >= threshold).sum())
        raise ValueError(claim)

    def wrong_side(self, threshold: float, claim: str, inclusive: bool = False) -> float:
        """Share of resamples that are not on the claimed side of ``threshold`` (``claim`` is "above" or "below")."""
        if claim not in ("above", "below"):
            raise ValueError(claim)
        return self.wrong_count(threshold, claim, inclusive) / len(self.draws) if len(self.draws) else float("nan")


def cluster_bootstrap(
    data: np.ndarray, stat: Callable[[np.ndarray], np.ndarray], seed: int, resamples: int = RESAMPLES, chunk: int = 500
) -> Interval:
    """Percentile bootstrap over the rows (clusters) of ``data``.

    ``stat`` maps an array of shape (B, n, k) (B resampled copies of the n clusters) to B values; it is also called
    on the original data as shape (1, n, k). With no cluster the interval is NaN.
    """
    data = np.asarray(data, dtype=float)
    if data.ndim == 1:
        data = data[:, None]
    n = len(data)
    if n == 0:
        nan = float("nan")
        return Interval(nan, nan, nan, np.full(1, nan))
    rng = np.random.default_rng(seed)
    point = float(stat(data[None])[0])
    parts = []
    for start in range(0, resamples, chunk):
        b = min(chunk, resamples - start)
        idx = rng.integers(0, n, size=(b, n))
        parts.append(stat(data[idx]))
    draws = np.concatenate(parts)
    lo, hi = np.percentile(draws, [2.5, 97.5])
    return Interval(point, float(lo), float(hi), draws)


def mean_stat(x: np.ndarray) -> np.ndarray:
    """Mean over clusters of the first column."""
    return x[..., 0].mean(axis=1)


def ratio_stat(x: np.ndarray) -> np.ndarray:
    """Columns: hits, count. The pooled rate (sum of hits over sum of counts) over the resampled clusters."""
    s = x.sum(axis=1)
    with np.errstate(divide="ignore", invalid="ignore"):
        return np.where(s[:, 1] > 0, s[:, 0] / s[:, 1], np.nan)


def micro_f1(tp: np.ndarray, fp: np.ndarray, fn: np.ndarray) -> np.ndarray:
    """Micro-averaged F1 from summed counts, 0 when nothing is predicted and nothing is true."""
    with np.errstate(divide="ignore", invalid="ignore"):
        p = np.where(tp + fp > 0, tp / (tp + fp), 0.0)
        r = np.where(tp + fn > 0, tp / (tp + fn), 0.0)
        return np.where(p + r > 0, 2 * p * r / (p + r), 0.0)


def f1_difference_stat(x: np.ndarray) -> np.ndarray:
    """Columns: tp, fp, fn of method A, then tp, fp, fn of method B. Micro F1 of A minus micro F1 of B."""
    s = x.sum(axis=1)
    return micro_f1(s[:, 0], s[:, 1], s[:, 2]) - micro_f1(s[:, 3], s[:, 4], s[:, 5])


def f1_stat(x: np.ndarray) -> np.ndarray:
    """Columns: tp, fp, fn. Micro F1 over the resampled clusters."""
    s = x.sum(axis=1)
    return micro_f1(s[:, 0], s[:, 1], s[:, 2])


def rule5(supported: bool, refuted: bool) -> str:
    """The outcome of rule 5. A test that is both supported and refuted cannot happen; refuted wins if it does."""
    if refuted:
        return "refuted"
    return "supported" if supported else "inconclusive"


def combine(verdicts: list[str]) -> str:
    """A hypothesis part with several tests: supported if all are, refuted if any is, inconclusive otherwise."""
    if any(v == "refuted" for v in verdicts):
        return "refuted"
    return "supported" if verdicts and all(v == "supported" for v in verdicts) else "inconclusive"
