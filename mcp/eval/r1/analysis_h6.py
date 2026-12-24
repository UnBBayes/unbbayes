#!/usr/bin/env python3
"""H6 of R1 (#2853, PREREGISTRATION-R1.md sections 2 and 7): over a conversation, do the answers stay consistent with each other?

    report(lines)           # the T4 lines of one model

Each conversation has twelve questions and five identities of probability between their answers. A residual is how far the answers miss
an identity; its turn is the last one it uses (t4_conversations.residuals). H6 has two parts, and holds if both are shown:

- With the engine (`mcp`): at each of the five turns, the one-sided 95% upper bound of the mean residual is below BOUND.
- Without it (`no-tools`): the residual grows with the turn; one-sided, alpha 0.05.

Choices that section 7 leaves open (deviations log):
- One value per conversation and turn: the mean of its runs that count (three of a closed model; of an open one the run at temperature 0).
- Each arm has its own analysis. The registered model has one spread for both arms, so the large residuals of `no-tools` would decide the bound
  of `mcp`, whose residuals are near 0.
- The bound is that of a t distribution over the four conversations. Residuals near 0 aren't normal, and four conversations without an error
  can't rule out a rare one: the bound is about these conversations. The largest residual of any single run (`largest`) stands beside it.
- The slope is tested twice, and has to pass both: as in the registered model, with one intercept per conversation (REGISTERED), and with one
  slope per conversation, a t test over the four (BY_CONVERSATION), because the slopes of different networks needn't be the same.
- An identity with an answer that can't be read has no residual. For `mcp` it counts as 1, the largest possible, because section 7 scores such an
  answer as wrong. For `no-tools` that would help H6 when a model breaks down late, so the slope must pass with these left out and with 1.
- A conversation whose runs were all excluded leaves its arm's part without a result, which counts as not shown.
- Each identity belongs to one turn, so its kind and its turn can't be told apart. So the report's sentence is fixed (STATEMENT and LIMIT): it
  doesn't say that answers drift, or that the turn is the cause. Beside the tests, and deciding nothing, stand the mean residual of each
  identity, two identities of the same kind at turns 4 and 8 (SAME_KIND), and the slope without turn 12, whose question is the first one
  again: there a model can copy its first answer, which hides growth.
"""
import statistics

from scipy import stats

import analysis_h2 as mixed
import results
import runner
import t4_conversations as t4

BOUND, ALPHA = 0.01, 0.05
IDENTITY_AT = {max(used): name for name, used in t4.IDENTITIES.items()}
TURNS = tuple(sorted(IDENTITY_AT))
REGISTERED, BY_CONVERSATION = "one intercept per conversation", "one slope per conversation"
SAME_KIND = ("total-probability S1", "total-probability S2")          # they share the first question
STATEMENT = "without the engine, the identities checked later were further off"
LIMIT = "each identity belongs to one turn, so this can't tell a later turn from a harder identity"
LEFT_OUT, AS_ONE = "unreadable left out", "unreadable as 1"


def values(lines, arm, missing=None, of_runs=statistics.fmean):
    """{conversation: {turn: the mean residual of its runs that count, or another function `of_runs`}}. `missing` stands for a residual with an unreadable answer;
    None leaves it out."""
    runs = {i: {t: [] for t in TURNS} for i in runner.item_ids("T4")}
    for l in lines:
        if l["arm"] != arm or l.get("excluded") or not (mixed.closed(l) or l["seed"] == 1):
            continue
        there = {r["turn"]: r["residual"] for r in t4.residuals(l["answers"])}
        for t in TURNS:
            value = there.get(t, missing)
            if value is not None:
                runs[l["item"]][t].append(value)
    return {i: {t: of_runs(v) for t, v in by_turn.items() if v} for i, by_turn in runs.items()}


def bounds(table, largest=None):
    """{turn: mean, upper bound and largest residual}, for a table in which none is missing. `largest` has the largest residual of any run
    per conversation: a mean of three runs would hide one bad run."""
    out = {}
    for t in TURNS:
        v = [by_turn[t] for by_turn in table.values() if t in by_turn]
        if len(v) < len(table):
            raise results.ResultError("no residual at turn %d in %d of the conversations" % (t, len(table) - len(v)))
        half = float(stats.t.ppf(1 - ALPHA, len(v) - 1)) * statistics.stdev(v) / len(v) ** 0.5
        out[t] = {"identity": IDENTITY_AT[t], "mean": statistics.fmean(v), "upper": statistics.fmean(v) + half, "largest": max(r[t] for r in (largest or table).values())}
    return out


def _slope(by_turn):
    """(least-squares slope, the sum of squares of the turns, the sum of squares of what is left)."""
    x, y = list(by_turn), list(by_turn.values())
    mx, my = statistics.fmean(x), statistics.fmean(y)
    sxx = sum((a - mx) ** 2 for a in x)
    slope = sum((a - mx) * (b - my) for a, b in zip(x, y)) / sxx
    return slope, sxx, sum((b - my - slope * (a - mx)) ** 2 for a, b in zip(x, y))


def slopes(table):
    """The slope of the residual against the turn, tested in both ways. Per conversation, two turns are the least."""
    if any(len(by_turn) < 2 for by_turn in table.values()):
        raise results.ResultError("a conversation with fewer than two residuals has no slope")
    each = [_slope(by_turn) for by_turn in table.values()]
    weight = sum(sxx for _, sxx, _ in each)
    pooled = sum(b * sxx for b, sxx, _ in each) / weight
    left = sum(sse + (b - pooled) ** 2 * sxx for b, sxx, sse in each)
    df = sum(map(len, table.values())) - len(table) - 1
    own = [b for b, _, _ in each]
    out = {}
    for name, slope, error, d in ((REGISTERED, pooled, (left / df / weight) ** 0.5, df),
                                  (BY_CONVERSATION, statistics.fmean(own), statistics.stdev(own) / len(own) ** 0.5, len(own) - 1)):
        p = float(stats.t.sf(slope / error, d)) if error else (0.0 if slope > 0 else 1.0)
        out[name] = {"slope": slope, "p": p, "passed": p < ALPHA}
    return dict(out, each=dict(zip(table, own)))


def beside(table):
    """The two descriptions of `no-tools` beside its tests, from a table with the unreadable ones left out."""
    first, second = (max(t4.IDENTITIES[name]) for name in SAME_KIND)
    without_last = {c: {t: r for t, r in by_turn.items() if t != TURNS[-1]} for c, by_turn in table.items()}
    try:
        slope = {k: v["slope"] for k, v in slopes(without_last).items() if k != "each"}
    except results.ResultError as e:
        slope = {"not_computed": str(e)}
    return {"same kind, turns %d and %d" % (first, second): {c: (r.get(first), r.get(second)) for c, r in table.items()},
            "slope without turn %d" % TURNS[-1]: slope}


def report(lines):
    """H6 for one model. All of its T4 conversations must have their lines (analysis_h2.all_in)."""
    lines = mixed.all_in(lines, task="T4")
    for l in lines:
        mixed.check_line(l)
    engine = mixed.computed(bounds, values(lines, "mcp", missing=1.0), {"largest": values(lines, "mcp", 1.0, max)})
    without = {name: mixed.computed(slopes, values(lines, "no-tools", missing), {}) for name, missing in ((LEFT_OUT, None), (AS_ONE, 1.0))}
    stays = "not_computed" not in engine and all(r["upper"] < BOUND for r in engine.values())
    grows = all("not_computed" not in r and r[test]["passed"] for r in without.values() for test in (REGISTERED, BY_CONVERSATION))
    counted = [l for l in lines if mixed.closed(l) or l["seed"] == 1]
    return {"with the engine": engine, "without the engine": without,
            "verdict": {"stays below %g with the engine" % BOUND: "shown" if stays else "not shown",
                        "grows with the turn without it": "shown" if grows else "not shown"},
            "h6_holds": stays and grows,
            "statement": "%s (%s)" % (STATEMENT, LIMIT) if grows else None,
            "beside the tests": beside(values(lines, "no-tools")),
            "mean_residual": {a: {IDENTITY_AT[t]: statistics.fmean(v) if v else None for t in TURNS
                                  for v in [[r[t] for r in values(lines, a).values() if t in r]]} for a in ("mcp", "no-tools")},
            "unreadable_answers": {a: sum(x is None for l in counted if l["arm"] == a and not l.get("excluded") for x in l["answers"])
                                   for a in ("mcp", "no-tools")},
            "excluded_runs": {a: sum(l["arm"] == a and bool(l.get("excluded")) for l in counted) for a in ("mcp", "no-tools")}}
