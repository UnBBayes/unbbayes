"""R4 2B (#2603): bounded discretization on closed-form hybrid networks.

Pure Python, standard library only. Run: python3 -I bounded_bins.py OUT_DIR
Plan fixed before any run: UnBBayes issue #2603, comment 8004286558.
"""

from __future__ import annotations

import json
import math
import sys
from pathlib import Path

INF = math.inf
SQRT2 = math.sqrt(2.0)
SLACK = 1e-12
A_VALUES = (0.5, 2.0, 8.0)
B_VALUES = (0.0, 1.0)
K_VALUES = (4, 8, 16, 32, 64, 128)
T = 0.5
RANGE = 4.0
USABLE_WIDTH = 0.01
USABLE_MAX_K = 64


def Phi(x: float) -> float:
    if x == INF:
        return 1.0
    if x == -INF:
        return 0.0
    return 0.5 * math.erfc(-x / SQRT2)


def phi(x: float) -> float:
    if math.isinf(x):
        return 0.0
    return math.exp(-0.5 * x * x) / math.sqrt(2.0 * math.pi)


def Phi_inv(p: float) -> float:
    lo, hi = -40.0, 40.0
    for _ in range(200):
        mid = 0.5 * (lo + hi)
        if Phi(mid) < p:
            lo = mid
        else:
            hi = mid
    return 0.5 * (lo + hi)


def probit(u: float) -> float:
    return Phi(u)


def logistic(u: float) -> float:
    if u == INF:
        return 1.0
    if u == -INF:
        return 0.0
    if u >= 0:
        return 1.0 / (1.0 + math.exp(-u))
    e = math.exp(u)
    return e / (1.0 + e)


LINKS = {"probit": probit, "logistic": logistic}


# ---- Gauss-Legendre quadrature ------------------------------------------------------------------
def _gl_nodes(n: int) -> list[tuple[float, float]]:
    out = []
    for i in range(1, n + 1):
        x = math.cos(math.pi * (i - 0.25) / (n + 0.5))
        for _ in range(100):
            p0, p1 = 1.0, x
            for k in range(2, n + 1):
                p0, p1 = p1, ((2 * k - 1) * x * p1 - (k - 1) * p0) / k
            dp = n * (x * p1 - p0) / (x * x - 1.0)
            dx = p1 / dp
            x -= dx
            if abs(dx) < 1e-16:
                break
        out.append((x, 2.0 / ((1.0 - x * x) * dp * dp)))
    return out


GL = _gl_nodes(20)
CUT = 12.0  # phi mass beyond +-12 is below 1e-32


def integrate(f, lo: float, hi: float, panels: int) -> float:
    lo = max(lo, -CUT)
    hi = min(hi, CUT)
    if hi <= lo:
        return 0.0
    h = (hi - lo) / panels
    s = 0.0
    for p in range(panels):
        a = lo + p * h
        c, r = a + 0.5 * h, 0.5 * h
        for x, w in GL:
            s += w * r * f(c + r * x)
    return s


def integrate_err(f, lo: float, hi: float, panels: int = 64) -> tuple[float, float]:
    v1 = integrate(f, lo, hi, panels)
    v2 = integrate(f, lo, hi, 2 * panels)
    return v2, abs(v2 - v1)


# ---- bins ---------------------------------------------------------------------------------------
def edges_equal_width(k: int) -> list[float]:
    inner = [-RANGE + 2 * RANGE * i / k for i in range(k + 1)]
    return [-INF, *inner, INF]


def edges_equal_prob(k: int) -> list[float]:
    # k+2 bins of equal mass under N(0,1); the two outer ones are the open tails
    n = k + 2
    return [-INF, *[Phi_inv(i / n) for i in range(1, n)], INF]


def align(edges: list[float], t: float) -> list[float]:
    """Move the finite edge nearest t onto t."""
    e = list(edges)
    j = min(range(1, len(e) - 1), key=lambda i: abs(e[i] - t))
    e[j] = t
    return sorted(e)


def masses(edges: list[float]) -> list[float]:
    return [Phi(edges[i + 1]) - Phi(edges[i]) for i in range(len(edges) - 1)]


# ---- linear-fractional bounds -------------------------------------------------------------------
def ratio_bounds(P, lo, hi, in_set) -> tuple[float, float]:
    """Exact extremes of sum_{S} P r / sum_all P r over r_k in [lo_k, hi_k]."""
    a_lo = sum(P[k] * lo[k] for k in range(len(P)) if in_set[k])
    a_hi = sum(P[k] * hi[k] for k in range(len(P)) if in_set[k])
    b_lo = sum(P[k] * lo[k] for k in range(len(P)) if not in_set[k])
    b_hi = sum(P[k] * hi[k] for k in range(len(P)) if not in_set[k])
    mn = a_lo / (a_lo + b_hi) if a_lo + b_hi > 0 else 0.0
    mx = a_hi / (a_hi + b_lo) if a_hi + b_lo > 0 else 1.0
    return mn, mx


def weighted_mean_bounds(P, lo, hi, mu_lo, mu_hi) -> tuple[float, float]:
    """Extremes of sum P r mu / sum P r, r_k in [lo,hi], mu_k in [mu_lo, mu_hi] (finite)."""

    def extreme(mu, maximize):
        order = sorted(range(len(P)), key=lambda k: mu[k], reverse=maximize)
        best = None
        for split in range(len(P) + 1):
            top = set(order[:split])
            num = den = 0.0
            for k in range(len(P)):
                r = hi[k] if k in top else lo[k]
                num += P[k] * r * mu[k]
                den += P[k] * r
            if den <= 0:
                continue
            v = num / den
            if best is None or (v > best if maximize else v < best):
                best = v
        return best

    return extreme(mu_lo, False), extreme(mu_hi, True)


# ---- P1 / P2 ------------------------------------------------------------------------------------
def link_net(link: str, a: float, b: float, edges: list[float], t_aligned: bool) -> dict:
    g = LINKS[link]
    f = lambda x: phi(x) * g(a * x + b)  # noqa: E731
    pY, eY = integrate_err(f, -INF, INF)
    if link == "probit":
        exact = Phi(b / math.sqrt(1 + a * a))
        quad_check = abs(pY - exact)
        pY_ref = exact
    else:
        quad_check = None
        pY_ref = pY
    P = masses(edges)
    lo = [g(a * edges[k] + b) if not math.isinf(edges[k]) else 0.0 for k in range(len(P))]
    hi = [g(a * edges[k + 1] + b) if not math.isinf(edges[k + 1]) else 1.0 for k in range(len(P))]
    n = len(P)
    res = {"bins": n, "quad_err_pY": eY, "quad_check_vs_closed_form": quad_check}
    violations = []

    # P(Y=1)
    blo, bhi = sum(P[k] * lo[k] for k in range(n)), sum(P[k] * hi[k] for k in range(n))
    if not (blo - SLACK <= pY_ref <= bhi + SLACK):
        violations.append(("pY", pY_ref, blo, bhi))
    res["pY"] = {"true": pY_ref, "lo": blo, "hi": bhi, "width": bhi - blo}

    # P(X in bin | Y=1), worst bin
    worst = 0.0
    worst_err_rep = 0.0
    rep = []  # bin-mean representative estimate (no bound)
    for k in range(n):
        mk = (phi(edges[k]) - phi(edges[k + 1])) / P[k] if P[k] > 0 else 0.0
        rep.append(g(a * mk + b))
    rep_pY = sum(P[k] * rep[k] for k in range(n))
    for k in range(n):
        tv, _ = integrate_err(f, edges[k], edges[k + 1])
        tv /= pY
        mn, mx = ratio_bounds(P, lo, hi, [j == k for j in range(n)])
        if not (mn - SLACK <= tv <= mx + SLACK):
            violations.append(("bin", k, tv, mn, mx))
        worst = max(worst, mx - mn)
        worst_err_rep = max(worst_err_rep, abs(P[k] * rep[k] / rep_pY - tv))
    res["bin_given_Y"] = {"worst_width": worst, "rep_estimate_worst_err": worst_err_rep}
    res["pY"]["rep_estimate_err"] = abs(rep_pY - pY_ref)

    # P(X <= t | Y=1)
    tv, _ = integrate_err(f, -INF, T)
    tv /= pY
    if t_aligned:
        in_set = [edges[k + 1] <= T + 1e-15 for k in range(n)]
        mn, mx = ratio_bounds(P, lo, hi, in_set)
    else:
        below = [edges[k + 1] <= T for k in range(n)]
        strad = [edges[k] < T < edges[k + 1] for k in range(n)]
        mn, _ = ratio_bounds(P, lo, hi, below)
        _, mx = ratio_bounds(P, lo, hi, [below[k] or strad[k] for k in range(n)])
    if not (mn - SLACK <= tv <= mx + SLACK):
        violations.append(("cdf_t", tv, mn, mx))
    res["cdf_t_given_Y"] = {"true": tv, "lo": mn, "hi": mx, "width": mx - mn}

    # E[X | Y=1, X in [-4,4]] with within-bin extremes carried; tails excluded and their mass reported
    inner = [k for k in range(n) if not math.isinf(edges[k]) and not math.isinf(edges[k + 1])]
    if inner:
        Pi = [P[k] for k in inner]
        num, _ = integrate_err(lambda x: x * f(x), edges[inner[0]], edges[inner[-1] + 1])
        den, _ = integrate_err(f, edges[inner[0]], edges[inner[-1] + 1])
        tv = num / den
        mn, mx = weighted_mean_bounds(
            Pi, [lo[k] for k in inner], [hi[k] for k in inner], [edges[k] for k in inner], [edges[k + 1] for k in inner]
        )
        if not (mn - SLACK <= tv <= mx + SLACK):
            violations.append(("mean", tv, mn, mx))
        tail = 1.0 - den / pY
        res["mean_given_Y_in_range"] = {"true": tv, "lo": mn, "hi": mx, "width": mx - mn, "tail_mass_given_Y": tail}
    res["violations"] = violations
    return res


# ---- H1 threshold child -------------------------------------------------------------------------
def h1(edges: list[float]) -> dict:
    P = masses(edges)
    truth = 1.0 - Phi(T)
    lo = sum(P[k] for k in range(len(P)) if edges[k] >= T)
    hi = sum(P[k] for k in range(len(P)) if edges[k + 1] > T)
    ok = lo - SLACK <= truth <= hi + SLACK
    return {"true": truth, "lo": lo, "hi": hi, "width": hi - lo, "sound": ok}


# ---- H2 discrete parent, numeric evidence rounded to its bin ------------------------------------
H2_DELTA = 1.0
H2_X0 = (0.3, 1.7, 3.1)


def h2(edges: list[float]) -> dict:
    out = {}
    for x0 in H2_X0:
        truth = logistic(H2_DELTA * x0 - H2_DELTA**2 / 2)
        k = next(i for i in range(len(edges) - 1) if edges[i] <= x0 < edges[i + 1])
        u, v = edges[k], edges[k + 1]
        p1 = Phi(v - H2_DELTA) - Phi(u - H2_DELTA)
        p0 = Phi(v) - Phi(u)
        bin_answer = p1 / (p1 + p0)
        post = lambda x: logistic(H2_DELTA * x - H2_DELTA**2 / 2)  # noqa: E731
        lo = post(u) if not math.isinf(u) else 0.0
        hi = post(v) if not math.isinf(v) else 1.0
        out[str(x0)] = {
            "true": truth,
            "bin_answer": bin_answer,
            "bin_answer_err": abs(bin_answer - truth),
            "lo": lo,
            "hi": hi,
            "width": hi - lo,
            "sound": lo - SLACK <= truth <= hi + SLACK,
        }
    return out


# ---- H3 linear-Gaussian child: the scout's |b| w / 2 --------------------------------------------
H3_S = 1.0
H3_Z = (1.0, 3.0)


def h3(c: float, k: int) -> dict:
    edges = edges_equal_width(k)
    w = 2 * RANGE / k
    P = masses(edges)
    worst_mean = 0.0
    for i in range(1, len(edges) - 2):  # interior bins only: the tails have no midpoint
        u, v = edges[i], edges[i + 1]
        m = 0.5 * (u + v)
        cond_mean = (phi(u) - phi(v)) / P[i]
        worst_mean = max(worst_mean, abs(c * (m - cond_mean)))
    reps = []
    for i in range(len(P)):
        u, v = edges[i], edges[i + 1]
        if math.isinf(u) or math.isinf(v):
            reps.append((phi(u) - phi(v)) / P[i])  # tails: conditional mean (no midpoint exists)
        else:
            reps.append(0.5 * (u + v))
    probs = {}
    for z in H3_Z:
        truth = 1.0 - Phi(z / math.sqrt(c * c + H3_S**2))
        approx = sum(P[i] * (1.0 - Phi((z - c * reps[i]) / H3_S)) for i in range(len(P)))
        probs[str(z)] = {"true": truth, "midpoint": approx, "err": abs(approx - truth)}
    return {
        "w": w,
        "scout_bound": abs(c) * w / 2,
        "worst_child_mean_err": worst_mean,
        "mean_bound_holds": worst_mean <= abs(c) * w / 2 + SLACK,
        "prob": probs,
    }


def main(out: Path) -> None:
    out.mkdir(parents=True, exist_ok=True)
    results = {"plan": "UnBBayes #2603 comment 8004286558", "link": [], "h1": [], "h2": [], "h3": []}
    for link in LINKS:
        for scheme, mk in (("equal-width", edges_equal_width), ("equal-prob", edges_equal_prob)):
            for aligned in (True, False):
                for a in A_VALUES:
                    for b in B_VALUES:
                        for k in K_VALUES:
                            e = mk(k)
                            e = align(e, T) if aligned else e
                            r = link_net(link, a, b, e, aligned)
                            r.update({"link": link, "scheme": scheme, "t_aligned": aligned, "a": a, "b": b, "K": k})
                            results["link"].append(r)
    for scheme, mk in (("equal-width", edges_equal_width), ("equal-prob", edges_equal_prob)):
        for aligned in (True, False):
            for k in K_VALUES:
                e = mk(k)
                e = align(e, T) if aligned else e
                results["h1"].append({"scheme": scheme, "t_aligned": aligned, "K": k, **h1(e)})
                results["h2"].append({"scheme": scheme, "K": k, "t_aligned": aligned, "x0": h2(e)})
    for c in A_VALUES:
        for k in K_VALUES:
            results["h3"].append({"c": c, "K": k, **h3(c, k)})
    (out / "results.json").write_text(json.dumps(results, indent=1))
    nviol = sum(len(r["violations"]) for r in results["link"])
    nviol += sum(not r["sound"] for r in results["h1"])
    nviol += sum(not v["sound"] for r in results["h2"] for v in r["x0"].values())
    print(f"runs: {len(results['link'])} link, {len(results['h1'])} h1, {len(results['h3'])} h3; violations: {nviol}")


if __name__ == "__main__":
    main(Path(sys.argv[1]))
