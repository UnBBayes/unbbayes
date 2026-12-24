#!/usr/bin/env python3
"""H2 of R1 (#2853, PREREGISTRATION-R1.md sections 2 and 7): how accuracy changes with the width a query needs.

One logistic mixed model per model under test (tiers are never pooled), on the T1 lines of every arm it ran:

    correct ~ arm * log(width) + (1 | network) + (1 | query)

- `no-tools`: its slope is negative (one-sided Wald test).
- `mcp`: accuracy on the hard questions (width 8 or more) minus accuracy on the easy ones (4 or less), as the model
  predicts it for those questions; its 90% CI must lie inside +-5 points (the same as two one-sided tests).

Two choices make this usable when an arm gets (almost) everything right, where plain maximum likelihood has no finite
slope and an interval of width zero:
- a weak normal prior on the coefficients (PRIOR_SD on the log-odds scale; the intercept has INTERCEPT_SD);
- a question asked several times counts as ONE observation, the share of its runs that were right. Repeats of the same
  question are no new questions, and counting them as such would narrow the interval for nothing.

The model is fitted by the Laplace approximation, as lme4's glmer does; the intervals hold the two random-effect
variances at their estimates, as lme4's do. Needs numpy and scipy, which pgmpy (requirements-r1.txt) brings along.
"""
import collections
import math

import numpy as np
from scipy import optimize, special, stats

import results

PRIOR_SD = 2.5
INTERCEPT_SD = 10.0
MARGIN = 0.05
ALPHA = 0.05
MIN_LOG_SD, MAX_LOG_SD = math.log(0.01), math.log(10.0)

Fit = collections.namedtuple("Fit", "beta cov sd names")


def _laplace(theta, y, X, Z_groups, prior, start):
    """(minus the penalized log-likelihood, beta, its covariance, the joint mode) for random-effect log-sds `theta`.
    beta and the random effects are found together by Newton's method; the random effects are then integrated out."""
    p = X.shape[1]
    sizes = [g.max() + 1 for g in Z_groups]
    precision = np.concatenate([prior] + [np.full(n, math.exp(-2 * t)) for n, t in zip(sizes, theta)])
    offsets = np.cumsum([p] + sizes[:-1])
    A = np.zeros((len(y), p + sum(sizes)))
    A[:, :p] = X
    for g, o in zip(Z_groups, offsets):
        A[np.arange(len(y)), o + g] = 1.0

    def objective(u):
        eta = A @ u
        return np.sum(np.logaddexp(0, eta) - y * eta) + 0.5 * np.sum(precision * u * u)

    u = start.copy()
    value = objective(u)
    for _ in range(100):
        mu = special.expit(A @ u)
        gradient = A.T @ (mu - y) + precision * u
        H = (A.T * (mu * (1 - mu))) @ A
        H[np.diag_indices_from(H)] += precision
        step = np.linalg.solve(H, gradient)
        scale = 1.0
        while objective(u - scale * step) > value + 1e-12 and scale > 1e-8:
            scale /= 2
        u = u - scale * step
        new = objective(u)
        if value - new < 1e-10:
            value = new
            break
        value = new
    mu = special.expit(A @ u)
    H = (A.T * (mu * (1 - mu))) @ A
    H[np.diag_indices_from(H)] += precision
    logdet = 2 * np.sum(np.log(np.diag(np.linalg.cholesky(H[p:, p:]))))
    log_prior = sum(n * t for n, t in zip(sizes, theta))
    return value + log_prior + 0.5 * logdet, u[:p], np.linalg.inv(H)[:p, :p], u


def fit(y, X, groups, names, prior_sd=PRIOR_SD):
    """The mixed model of the module's docstring. `groups` are lists of labels, one per random intercept. Column 0 of X is
    the intercept."""
    y, X = np.asarray(y, float), np.asarray(X, float)
    codes = [np.unique(np.asarray(g), return_inverse=True)[1] for g in groups]
    prior = np.full(X.shape[1], prior_sd ** -2.0)
    prior[0] = INTERCEPT_SD ** -2.0
    state = {"u": np.zeros(X.shape[1] + sum(c.max() + 1 for c in codes))}

    def deviance(theta):
        value, _, _, u = _laplace(theta, y, X, codes, prior, state["u"])
        state["u"] = u
        return value

    best = optimize.minimize(deviance, [math.log(0.5)] * len(codes), method="L-BFGS-B",
                             bounds=[(MIN_LOG_SD, MAX_LOG_SD)] * len(codes), options={"eps": 1e-3})
    _, beta, cov, _ = _laplace(best.x, y, X, codes, prior, state["u"])
    return Fit(beta, cov, np.exp(best.x), list(names))


_NODES, _WEIGHTS = np.polynomial.hermite_e.hermegauss(21)
_WEIGHTS = _WEIGHTS / _WEIGHTS.sum()


def _mean_accuracy(rows, model):
    """(accuracy averaged over new networks and queries, its gradient in beta) for the design rows `rows`."""
    sd = math.sqrt(float(np.sum(model.sd ** 2)))
    mu = special.expit((rows @ model.beta)[:, None] + sd * _NODES[None, :])
    return float(np.mean(mu @ _WEIGHTS)), ((mu * (1 - mu)) @ _WEIGHTS) @ rows / len(rows)


def difference(hard_rows, easy_rows, model, level=1 - 2 * ALPHA):
    """(hard minus easy accuracy, low, high), with a delta-method interval."""
    hard, gh = _mean_accuracy(hard_rows, model)
    easy, ge = _mean_accuracy(easy_rows, model)
    g = gh - ge
    half = stats.norm.ppf(0.5 + level / 2) * math.sqrt(float(g @ model.cov @ g))
    return hard - easy, hard - easy - half, hard - easy + half


# ---------------------------------------------------------------- from result lines

def observations(lines, excluded_as_wrong=False):
    """One observation per arm and T1 question of one model: {(arm, item): {"share": right runs / runs, "line": a line}}.
    Of an open model only the run at temperature 0 (seed 1) counts: the others measure spread (section 4)."""
    if len({l["model_id"] for l in lines}) > 1:
        raise results.PoolingError("H2 is fitted for one model at a time")
    runs = {}
    for l in lines:
        results.validate_line(l)
        if l.get("measured") is False:
            raise results.ResultError("a smoke line is not a result")
        if l["task"] != "T1" or (l["tier"] != "frontier" and l["seed"] != 1):
            continue
        if l.get("excluded") and not excluded_as_wrong:
            continue
        runs.setdefault((l["arm"], l["item"]), []).append(l)
    return {k: {"share": sum(1 for l in v if l.get("correct") and not l.get("excluded")) / len(v), "line": v[0]}
            for k, v in runs.items()}


def _covariates(obs):
    """{item: [findings, log prompt length]}: the check that ties H2 to neither. The length is that of the no-tools prompt,
    which holds the whole network, in the model's own tokens; it stands for the network's size in every arm."""
    out = {}
    for (arm, item), o in obs.items():
        if arm == "no-tools":
            tokens = o["line"].get("input_tokens")
            if not tokens:
                raise results.ResultError("no input_tokens on the no-tools line of %s" % item)
            out[item] = [o["line"]["findings"], math.log(tokens)]
    return out


def h2(lines, adjusted=False, excluded_as_wrong=False):
    """H2 for one model. `adjusted` adds the number of findings and the length of the prompt. Returns the slope of every arm
    with its one-sided p for "falls", and for `mcp` the predicted difference, its 90% CI and whether it is within MARGIN."""
    obs = observations(lines, excluded_as_wrong)
    arms = sorted({arm for arm, _ in obs}, key=lambda a: (a != "no-tools", a))
    missing = {"no-tools", "mcp"} - set(arms)
    if missing:
        raise results.ResultError("H2 needs the arms no-tools and mcp; missing: %s" % ", ".join(sorted(missing)))
    keys = sorted(obs)
    cover = _covariates(obs) if adjusted else {}
    if adjusted:
        keys = [k for k in keys if k[1] in cover]       # a question whose no-tools run was excluded has no length
    line = [obs[k]["line"] for k in keys]
    log_width = np.log([l["query_width"] for l in line])
    centre = log_width.mean()
    in_arm = np.array([[k[0] == a for a in arms] for k in keys], float)
    X = np.column_stack([np.ones(len(keys)), in_arm[:, 1:], in_arm * (log_width - centre)[:, None]])
    names = ["intercept"] + arms[1:] + ["log width: " + a for a in arms]
    if adjusted:
        extra = np.array([cover[k[1]] for k in keys], float)
        spread = extra.std(axis=0)
        X = np.column_stack([X, (extra - extra.mean(axis=0)) / np.where(spread > 0, spread, 1.0)])
        names += ["findings", "log prompt length"]
    model = fit([obs[k]["share"] for k in keys], X, [[l["network"] for l in line], [k[1] for k in keys]], names)

    slopes = {}
    for a in arms:
        i = names.index("log width: " + a)
        se = math.sqrt(model.cov[i, i])
        slopes[a] = {"slope": float(model.beta[i]), "se": se, "p_falls": float(stats.norm.cdf(model.beta[i] / se))}
    level = [results.width_level(l) for l in line]
    rows = {}
    for want in ("hard", "easy"):
        rows[want] = X[[k[0] == "mcp" and v == want for k, v in zip(keys, level)]].copy()
        if not len(rows[want]):
            raise results.ResultError("no %s question for mcp" % want)
        if adjusted:
            rows[want][:, -2:] = 0.0                    # at the average findings and length, so only the width differs
    d, low, high = difference(rows["hard"], rows["easy"], model)
    return {"n": len(keys), "slopes": slopes, "network_sd": float(model.sd[0]), "query_sd": float(model.sd[1]),
            "no_tools_falls": slopes["no-tools"]["p_falls"] < ALPHA,
            "mcp_difference": d, "mcp_ci90": (low, high), "mcp_equivalent": low > -MARGIN and high < MARGIN,
            "mcp_questions": {want: len(rows[want]) for want in rows}}


def by_treewidth(lines):
    """{(arm, network treewidth): [questions, mean accuracy]}, the levels as first registered; described, not tested."""
    cells = {}
    for (arm, _), o in observations(lines).items():
        cells.setdefault((arm, o["line"]["treewidth"]), []).append(o["share"])
    return {k: [len(v), sum(v) / len(v)] for k, v in sorted(cells.items())}


def report(lines):
    """Everything the preregistration asks of H2 for one model: the main result, the same with each check, and whether each
    half of H2 holds everywhere. A half that holds in the main result only is reported as such."""
    versions = {"main": h2(lines), "findings and prompt length added": h2(lines, adjusted=True),
                "networks of 50 and 100 nodes": h2([l for l in lines if l.get("nodes", 0) >= 50]),
                "networks that fit no-tools": h2(results.on_networks_that_fit(lines)),
                "excluded runs as wrong": h2(lines, excluded_as_wrong=True)}
    verdict = {}
    for half in ("no_tools_falls", "mcp_equivalent"):
        holds = [name for name, v in versions.items() if v[half]]
        verdict[half] = ("not shown" if "main" not in holds else "holds" if len(holds) == len(versions)
                         else "holds only without: " + ", ".join(n for n in versions if n not in holds))
    return {"versions": versions, "verdict": verdict, "by_treewidth": by_treewidth(lines)}
