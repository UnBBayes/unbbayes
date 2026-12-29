#!/usr/bin/env python3
"""H2 of R1 (#2853, PREREGISTRATION-R1.md sections 2 and 7): how accuracy changes with the width a query needs.

One logistic mixed model per model under test (tiers are never pooled), on the T1 lines of every arm it ran:

    correct ~ arm * log(width) + (1 | network) + (1 | query)

- `no-tools`: its slope is negative (one-sided Wald test).
- `mcp`: accuracy on the hard questions (width 8 or more) minus accuracy on the easy ones (4 or less), as the model
  predicts it for those questions; its 90% CI must lie inside +-5 points (the same as two one-sided tests).
- H2c, added on 2026-12-24 before any model run: `mcp` loses less accuracy, in points, from easy to hard questions than
  `no-tools` does (one-sided, from the same fit). It never stands in for the equivalence test: H2 holds only if the two
  tests above are passed. It can be slightly too lenient, up to about 8% instead of 5%.

A test that is not passed is reported as "not shown", with its difference and interval: never as "no difference" or "a drop".

Two choices make this usable when an arm gets (almost) everything right, where plain maximum likelihood has no finite
slope and an interval of width zero:
- a weak normal prior on the coefficients (PRIOR_SD on the log-odds scale; the intercept has INTERCEPT_SD);
- a question asked several times counts as ONE observation, the share of its runs that were right. Repeats of the same
  question are no new questions, and counting them as such would narrow the interval for nothing.
The Research lead confirmed both on #2853; the report repeats the result with the wider prior WIDER_PRIOR_SD.

The model is fitted by the Laplace approximation, as lme4's glmer does; the intervals hold the two random-effect
variances at their estimates, as lme4's do. Needs numpy and scipy, which pgmpy (requirements-r1.txt) brings along.
"""
import collections
import json
import math
import os

import numpy as np
from scipy import optimize, special, stats

import arms
import models
import results
import runner

PRIOR_SD = 2.5
WIDER_PRIOR_SD = 5.0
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


def _hard_minus_easy(rows, model):
    """(hard minus easy accuracy, its gradient in beta); `rows` is {"hard": design rows, "easy": design rows}."""
    hard, gh = _mean_accuracy(rows["hard"], model)
    easy, ge = _mean_accuracy(rows["easy"], model)
    return hard - easy, gh - ge


def _interval(value, gradient, model, level=1 - 2 * ALPHA):
    """(value, low, high), by the delta method. The 90% interval belongs to one-sided tests at 5%."""
    half = stats.norm.ppf(0.5 + level / 2) * math.sqrt(float(gradient @ model.cov @ gradient))
    return value, value - half, value + half


# ---------------------------------------------------------------- from result lines

def one_model(lines):
    if len({l["model_id"] for l in lines}) > 1:
        raise results.PoolingError("the analysis is fitted for one model at a time")


def check_line(line):
    results.validate_line(line)
    if line.get("measured") is False:
        raise results.ResultError("a smoke line is not a result")


def closed(line):
    """Whether the line's model is a closed, paid one, whose three runs all count. The runner goes by the provider, and so does
    this; the tier doesn't say it: a small closed model isn't in the frontier tier."""
    if line["provider"] not in models.PROVIDERS:
        raise results.ResultError("unknown provider %r: is its model a closed one?" % line["provider"])
    return models.PROVIDERS[line["provider"]].paid


def all_in(lines, blocks=None, task="T1"):
    """The T1 lines (or those of T2 or T4, which have one block) of the questions this model answers, after checking that its last run is in: nobody looks at a part of a
    model's results. Every primary arm that asks a model must have a line for every run of the runner's schedule: three runs
    of each question for a closed model; for an open one, the run at temperature 0 and the two at 0.7 on a fifth of the
    questions. The questions are the first 210, or 420 for the models of models.T1_BLOCKS_OF. `blocks=1` leaves out the second
    block of a model whose second block was dropped for lack of time; the log says so."""
    one_model(lines)
    lines = [l for l in lines if l["task"] == task]
    if not lines:
        raise results.ResultError("no %s lines" % task)
    count = (blocks or models.T1_BLOCKS_OF.get(lines[0]["model_id"], 1)) if task == "T1" else 1
    in_blocks = [runner.item_ids(task, b) for b in range(1, count + 1)]
    due = {(seed, item) for ids in in_blocks for seed, _, item in runner.schedule(ids, closed(lines[0]))}
    there = {}
    for l in lines:
        there.setdefault(l["arm"], set()).add((l["seed"], l["item"]))
    for arm in sorted((set(runner.ARMS_OF[task]) - {"engine"}) | set(there)):
        missing = due - there.get(arm, set())
        if missing:
            raise results.ResultError("%s has no line yet for %d of its %d runs, on %d questions: no analysis before a model's last run"
                                      % (arm, len(missing), len(due), len({item for _, item in missing})))
    asked = {item for ids in in_blocks for item in ids}
    return [l for l in lines if l["item"] in asked]


def observations(lines, excluded_as_wrong=False):
    """One observation per arm and T1 question of one model: {(arm, item): {"share": right runs / runs, "line": a line}}.
    Of an open model only the run at temperature 0 (seed 1) counts: the others measure spread (section 4)."""
    one_model(lines)
    runs = {}
    for l in lines:
        check_line(l)
        if l["task"] != "T1" or (l["seed"] != 1 and not closed(l)):
            continue
        if l.get("excluded") and not excluded_as_wrong:
            continue
        runs.setdefault((l["arm"], l["item"]), []).append(l)
    return {k: {"share": sum(1 for l in v if l.get("correct") and not l.get("excluded")) / len(v), "line": v[0]}
            for k, v in runs.items()}


def _covariates(obs):
    """{item: [findings, log prompt length]}: the check that ties H2 to neither. The length is that of the no-tools prompt,
    which holds the whole network, in the model's own tokens; it stands for the network's size in every arm. A question has
    no length when its no-tools run was excluded, or when the server refused the prompt as too long without counting it."""
    out = {}
    for (arm, item), o in obs.items():
        if arm == "no-tools":
            tokens = o["line"].get("input_tokens")
            if tokens:
                out[item] = [o["line"]["findings"], math.log(tokens)]
    return out


def h2(lines, adjusted=False, excluded_as_wrong=False, prior_sd=PRIOR_SD):
    """H2 for one model. `adjusted` adds the number of findings and the length of the prompt. Returns the slope of every arm
    with its one-sided p for "falls"; for `mcp` the predicted difference, its 90% CI and whether it is within MARGIN; and for
    H2c how many points less `mcp` loses than `no-tools`. `accuracy` has the predicted levels of both arms: a model that is
    already bad on easy questions has little left to lose, and the report says so next to H2c."""
    return fitted(observations(lines, excluded_as_wrong), adjusted, prior_sd)


def fitted(obs, adjusted=False, prior_sd=PRIOR_SD):
    """h2() from the observations; power.py calls it with made-up ones."""
    arms = sorted({arm for arm, _ in obs}, key=lambda a: (a != "no-tools", a))
    missing = {"no-tools", "mcp"} - set(arms)
    if missing:
        raise results.ResultError("H2 needs the arms no-tools and mcp; missing: %s" % ", ".join(sorted(missing)))
    keys = sorted(obs)
    cover = _covariates(obs) if adjusted else {}
    without_length = {item for _, item in keys if adjusted and item not in cover}
    keys = [k for k in keys if k[1] not in without_length]      # left out of this check, in every arm, and counted
    if not keys:
        raise results.ResultError("no question has the length of its no-tools prompt")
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
    model = fit([obs[k]["share"] for k in keys], X, [[l["network"] for l in line], [k[1] for k in keys]], names, prior_sd)

    slopes = {}
    for a in arms:
        i = names.index("log width: " + a)
        se = math.sqrt(model.cov[i, i])
        slopes[a] = {"slope": float(model.beta[i]), "se": se, "p_falls": float(stats.norm.cdf(model.beta[i] / se))}
    level = [results.width_level(l) for l in line]
    rows = {"mcp": {}, "no-tools": {}}
    for arm in rows:
        for want in ("hard", "easy"):
            design = X[[k[0] == arm and v == want for k, v in zip(keys, level)]].copy()
            if not len(design):
                raise results.ResultError("no %s question for %s" % (want, arm))
            if adjusted:
                design[:, -2:] = 0.0                # at the average findings and length, so only the width differs
            rows[arm][want] = design
    drop, gradient = _hard_minus_easy(rows["mcp"], model)
    other_drop, other_gradient = _hard_minus_easy(rows["no-tools"], model)
    d, low, high = _interval(drop, gradient, model)
    c, c_low, c_high = _interval(drop - other_drop, gradient - other_gradient, model)
    return {"n": len(keys), "questions_without_length": len(without_length), "slopes": slopes,
            "network_sd": float(model.sd[0]), "query_sd": float(model.sd[1]),
            "accuracy": {arm: {want: _mean_accuracy(rows[arm][want], model)[0] for want in rows[arm]} for arm in rows},
            "no_tools_falls": slopes["no-tools"]["p_falls"] < ALPHA,
            "mcp_difference": d, "mcp_ci90": (low, high), "mcp_equivalent": low > -MARGIN and high < MARGIN,
            "h2c_difference": c, "h2c_ci90": (c_low, c_high), "h2c": c_low > 0,
            "mcp_questions": {want: len(rows["mcp"][want]) for want in rows["mcp"]}}


def by_treewidth(lines):
    """{(arm, network treewidth): [questions, mean accuracy]}, the levels as first registered; described, not tested."""
    cells = {}
    for (arm, _), o in observations(lines).items():
        cells.setdefault((arm, o["line"]["treewidth"]), []).append(o["share"])
    return {k: [len(v), sum(v) / len(v)] for k, v in sorted(cells.items())}


MAIN, FIT = "main", "networks that fit no-tools"
CEILING = 0.95


def ceiling(cells):
    """Whether `no-tools` is right at least 95% of the time at every treewidth: then H2 fails for a frontier model, and the
    paper reports a ceiling (section 2). `cells` comes from by_treewidth."""
    levels = [share for (arm, _), (_, share) in cells.items() if arm == "no-tools"]
    return bool(levels) and min(levels) >= CEILING


def computed(analysis, lines, options):
    """The analysis of these lines, or {"not_computed": the reason}."""
    try:
        return analysis(lines, **options)
    except results.ResultError as e:
        return {"not_computed": str(e)}


def judged(passed):
    """What a test shows, from {version: whether it is passed there}."""
    failed = [name for name, ok in passed.items() if not ok]
    return ("shown" if not failed else "not shown" if MAIN in failed
            else "shown in the main result, not shown with: " + ", ".join(failed))


def report(lines, blocks=None):
    """Everything the preregistration asks of H2 for one model: the main result, the same with each check and with the wider
    prior, and what each of the three tests shows. A test passed in the main result but not in a check names the check.
    A version that cannot be computed, for example because the networks that fit have no hard question, is
    {"not_computed": the reason}; it counts as not shown, and the other results stay.
    `h2_holds` needs the two registered parts, in the main result and on the networks that fit (section 7 and its log claim
    H2 only then), and no ceiling for a frontier model (`ceiling`). `no_tools_at_ceiling` says the same of a model in any tier
    and changes no verdict. The other checks are reported beside it, and so is H2c. All the
    model's questions must have their lines (all_in)."""
    lines = all_in(lines, blocks)
    asked = {MAIN: (lines, {}), FIT: (results.on_networks_that_fit(lines), {}),
             "findings and prompt length added": (lines, {"adjusted": True}),
             "networks of 50 and 100 nodes": ([l for l in lines if l.get("nodes", 0) >= 50], {}),
             "excluded runs as wrong": (lines, {"excluded_as_wrong": True}),
             "prior with a standard deviation of 5": (lines, {"prior_sd": WIDER_PRIOR_SD})}
    for l in lines:
        check_line(l)                       # a line that is no result stops the report; it is not a missing check
    one_model(lines)
    versions = {name: computed(h2, *args) for name, args in asked.items()}
    verdict = {test: judged({name: v.get(test, False) for name, v in versions.items()})
               for test in ("no_tools_falls", "mcp_equivalent", "h2c")}
    cells = by_treewidth(lines)
    near_perfect = ceiling(cells)
    at_ceiling = lines[0]["tier"] == "frontier" and near_perfect
    return {"versions": versions, "verdict": verdict, "by_treewidth": cells, "ceiling": at_ceiling,
            "no_tools_at_ceiling": near_perfect,
            "h2_holds": not at_ceiling and all(versions[v].get(test, False) for v in (MAIN, FIT)
                                               for test in ("no_tools_falls", "mcp_equivalent"))}
