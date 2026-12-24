#!/usr/bin/env python3
"""H1 of R1 (#2853, PREREGISTRATION-R1.md sections 2 and 7): is `mcp` as accurate as code with pgmpy, and better than no tools?

One logistic mixed model per model under test (tiers are never pooled), on the T1 lines of its primary arms:

    correct ~ arm + (1 | network) + (1 | query)

- `mcp` against `pgmpy-code`: non-inferiority. The one-sided 95% bound of the difference in accuracy is above -3 points.
- `mcp` against `no-tools`: superiority. The difference is above 0.
- Holm's correction over these two tests, within each model.

The accuracies are the ones the model predicts, averaged over new networks and questions. The estimation, its weak prior and
the rule that a question asked three times counts once are those of analysis_h2.py. Because this model gives a network one
effect that all arms share, both tests are also reported on the differences by network (`by_network`). The prior is on the differences from
`no-tools`, the reference arm. A test that is not passed is "not shown": never "worse" or "no difference".
"""
import numpy as np
from scipy import stats

import analysis_h2 as mixed
import results

MARGIN = 0.03
ALPHA = 0.05
ARMS = ("no-tools", "mcp", "pgmpy-code", "problog")         # the reference first; secondary arms are exploratory
MAIN, FIT = mixed.MAIN, mixed.FIT
TESTS = ("not_worse_than_code", "better_than_no_tools")
BY_NETWORK = "by network"


def holm(p_values, alpha=ALPHA):
    """{test: whether it is passed} by Holm's step-down procedure."""
    passed, going = {}, True
    for i, (test, p) in enumerate(sorted(p_values.items(), key=lambda x: x[1])):
        going = going and p <= alpha / (len(p_values) - i)
        passed[test] = going
    return passed


def compare(model, first, second, margin=0.0):
    """Accuracy of arm `first` minus that of `second` (rows of the design): the difference, its one-sided 95% lower bound,
    and the p-value of "it is not above -margin"."""
    a, ga = mixed._mean_accuracy(first[None, :], model)
    b, gb = mixed._mean_accuracy(second[None, :], model)
    d, low, _ = mixed._interval(a - b, ga - gb, model)      # the 90% interval's lower end is the one-sided 95% bound
    se = (d - low) / stats.norm.ppf(1 - ALPHA)
    return {"difference": d, "lower95": low, "p": float(stats.norm.sf((d + margin) / se))}


def h1(lines, excluded_as_wrong=False, prior_sd=mixed.PRIOR_SD):
    """H1 for one model: the accuracy of each arm, the two comparisons, and which are passed after Holm's correction."""
    return fitted({k: o for k, o in mixed.observations(lines, excluded_as_wrong).items() if k[0] in ARMS}, prior_sd)


def fitted(obs, prior_sd=mixed.PRIOR_SD):
    """h1() from the observations; power.py calls it with made-up ones."""
    arms = [a for a in ARMS if any(k[0] == a for k in obs)]
    missing = set(ARMS[:3]) - set(arms)
    if missing:
        raise results.ResultError("H1 needs the arms no-tools, mcp and pgmpy-code; missing: %s" % ", ".join(sorted(missing)))
    keys = sorted(obs)
    row = {a: np.array([1.0] + [float(a == other) for other in arms[1:]]) for a in arms}
    model = mixed.fit([obs[k]["share"] for k in keys], np.array([row[k[0]] for k in keys]),
                      [[obs[k]["line"]["network"] for k in keys], [k[1] for k in keys]], ["intercept"] + arms[1:], prior_sd)
    code = compare(model, row["mcp"], row["pgmpy-code"], MARGIN)
    none = compare(model, row["mcp"], row["no-tools"])
    counts = {a: [obs[k]["share"] for k in keys if k[0] == a] for a in arms}
    return {"n": {a: len(v) for a, v in counts.items()}, "observed": {a: sum(v) / len(v) for a, v in counts.items()},
            "accuracy": {a: mixed._mean_accuracy(row[a][None, :], model)[0] for a in arms},
            "network_sd": float(model.sd[0]), "query_sd": float(model.sd[1]),
            "against_code": code, "against_no_tools": none,
            "passed": holm({"not_worse_than_code": code["p"], "better_than_no_tools": none["p"]})}


def network_test(differences, margin=0.0):
    """One-sided t test of "the mean difference is not above -margin", one difference per network. The keys are compare()'s.
    Without any spread there is no t: the test is then passed when the difference is above -margin."""
    d, n = np.asarray(differences, dtype=float), len(differences)
    mean = float(d.mean())
    if np.ptp(d) < 1e-12:
        return {"difference": mean, "lower95": mean, "p": 0.0 if mean > -margin + 1e-12 else 1.0}
    se = float(d.std(ddof=1)) / np.sqrt(n)
    return {"difference": mean, "lower95": float(mean - stats.t.ppf(1 - ALPHA, n - 1) * se),
            "p": float(stats.t.sf((mean + margin) / se, n - 1))}


def by_network(lines):
    """The two tests on the networks instead of the questions: an arm's mean accuracy over its questions of a network, and
    the difference between two arms there. The ten questions of a network where only `mcp` fails are then one piece of
    evidence, not ten. A network counts if both arms have a result there."""
    shares = {}
    for (arm, _), o in mixed.observations(lines).items():
        shares.setdefault(arm, {}).setdefault(o["line"]["network"], []).append(o["share"])
    means = {arm: {net: sum(s) / len(s) for net, s in nets.items()} for arm, nets in shares.items()}
    tested = {}
    for test, other, margin in (("not_worse_than_code", "pgmpy-code", MARGIN), ("better_than_no_tools", "no-tools", 0.0)):
        mcp, second = means.get("mcp", {}), means.get(other, {})
        both = sorted(set(mcp) & set(second))
        if len(both) < 2:
            raise results.ResultError("a test by network needs two networks with results of both mcp and %s" % other)
        tested[test] = dict(network_test([mcp[net] - second[net] for net in both], margin), networks=len(both))
    return {"n": {arm: sum(map(len, nets.values())) for arm, nets in shares.items()},
            "against_code": tested["not_worse_than_code"], "against_no_tools": tested["better_than_no_tools"],
            "passed": holm({test: t["p"] for test, t in tested.items()})}


def report(lines, unanswered=None, blocks=None):
    """H1 for one model: the main result, the same with each check, and what each test shows. `unanswered` is
    {arm: [T1 item ids]} from reference.json: the questions a correct program of that arm cannot answer within the limits.

    Both tests are also computed without the questions that a correct pgmpy program cannot answer, taken out of every arm, so
    that the arms stay paired. What another engine, such as ProbLog, cannot answer says nothing about `mcp` or `pgmpy-code`:
    it is only taken out of that engine's own accuracy (`own_limits`).

    The main test can pass too easily when `mcp` fails on whole networks where the other arm doesn't, so both tests are also
    reported by network (by_network).

    The claim against `no-tools` also needs the networks that fit its prompt; the other checks are reported beside the
    result. A version that cannot be computed is {"not_computed": the reason} and counts as not shown. All the model's
    questions must have their lines (analysis_h2.all_in)."""
    lines, unanswered = mixed.all_in(lines, blocks), unanswered or {}
    asked = {MAIN: (lines, {}), FIT: (results.on_networks_that_fit(lines), {}),
             "excluded runs as wrong": (lines, {"excluded_as_wrong": True}),
             "prior with a standard deviation of 5": (lines, {"prior_sd": mixed.WIDER_PRIOR_SD})}
    out = set(unanswered.get("pgmpy-code", ()))
    if out:
        asked["without questions a correct pgmpy program cannot answer"] = ([l for l in lines if l["item"] not in out], {})
    for l in lines:
        mixed.check_line(l)                 # a line that is no result stops the report; it is not a missing check
    versions = {name: mixed.computed(h1, *args) for name, args in asked.items()}
    versions[BY_NETWORK] = mixed.computed(by_network, lines, {})
    passed = {name: v.get("passed", dict.fromkeys(TESTS, False)) for name, v in versions.items()}
    shares = {}
    for (arm, _), o in mixed.observations(results.without_engine_limits(lines, unanswered)).items():
        if unanswered.get(arm):
            shares.setdefault(arm, []).append(o["share"])
    return {"versions": versions, "verdict": {test: mixed.judged({n: p[test] for n, p in passed.items()}) for test in TESTS},
            "own_limits": {arm: {"n": len(s), "observed": sum(s) / len(s)} for arm, s in shares.items()},
            "h1_holds": all(passed[MAIN].values()) and passed[FIT]["better_than_no_tools"]}
