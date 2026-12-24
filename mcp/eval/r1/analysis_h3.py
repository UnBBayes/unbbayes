#!/usr/bin/env python3
"""H3 of R1 (#2853, PREREGISTRATION-R1.md sections 2 and 7): does `mcp` need fewer output tokens and less time than code?

    report(lines)           # the T1 lines of one model

Four paired Wilcoxon signed-rank tests per model, one-sided: output tokens and wall time, `mcp` against `pgmpy-code` and against
`problog`, on the T1 questions, with Holm's correction over the four. H3 holds if all four are passed in the main result, by network,
on the questions that both arms got right, and with the timeouts of `mcp` against it, and `mcp`'s median difference is below zero in
each (NEEDED).

- One value per question and arm: the median of its runs that weren't excluded (a closed model has three; of an open model only
  the run at temperature 0 counts, as in H1 and H2). A question without such a run in one of the two arms leaves that pair, and is counted.
- A failed run, or a reply cut off at a limit, counts with the tokens and the time it used: the user paid for them. A failure can also be
  cheap, hence the version with the questions that both arms got right in every run (BOTH_RIGHT).
- A timeout or an outage is an excluded run (section 7) and has no time and no tokens. The slowest runs of `mcp` would drop out, so in
  one version (AGAINST_MCP) every question where a run of `mcp` was excluded for time counts as if `mcp` had lost it by the most, whatever
  the other arm did. So does one where an attempt of `mcp` failed for time and the second one worked: the user waited for both. The other
  versions keep the attempt that worked. So do the other arms in every version, which favours them: it can hide a true H3. An outage isn't the arm's fault and stays left out. So does a question where only the other arm ran out of time,
  although `mcp` was faster there: that makes H3 harder to pass.
- Questions about one network are not independent, and the test per question then finds a difference too often: without a real one, in
  up to 19% of simulated studies instead of 5%. So one version has one value per network, the median of its differences (BY_NETWORK).
- The test weighs how large a difference is. It can be passed with large savings on fewer than half of the questions, so the report gives
  the share of questions where `mcp` is lower, and a verdict says when the median difference isn't below zero.
- "More input tokens" has no test in section 7. The report gives the difference and calls it no more than that.
"""
import math
import re
import statistics

from scipy import stats

import analysis_h1
import analysis_h2 as mixed
import results

MEASURES = {"output tokens": "output_tokens", "wall time": "seconds"}
OTHERS = ("pgmpy-code", "problog")
TESTS = tuple((m, o) for m in MEASURES for o in OTHERS)
MAIN, BY_NETWORK = mixed.MAIN, analysis_h1.BY_NETWORK
BOTH_RIGHT, AGAINST_MCP = "questions both arms got right", "timeouts of mcp against it"
NEEDED = (MAIN, BY_NETWORK, BOTH_RIGHT, AGAINST_MCP)
NOT_TYPICAL = "; on the typical question mcp isn't lower"


def counting(lines):
    """The runs that count: all of a closed model, and of an open one the run at temperature 0."""
    return [l for l in lines if mixed.closed(l) or l["seed"] == 1]


def values(lines, field):
    """{arm: {item: (network, the median over the runs that weren't excluded, whether all of them were right)}}."""
    runs = {}
    for l in counting(lines):
        if not l.get("excluded"):
            runs.setdefault((l["arm"], l["item"]), []).append(l)
    out = {}
    for (arm, item), ls in runs.items():
        out.setdefault(arm, {})[item] = (ls[0]["network"], statistics.median(l[field] for l in ls), all(l["correct"] for l in ls))
    return out


def pairs(lines, field, other, both_right=False):
    """{item: (network, mcp's value, the other arm's value)}, for the questions that both arms have."""
    v = values(lines, field)
    mcp, second = v.get("mcp", {}), v.get(other, {})
    return {i: (mcp[i][0], mcp[i][1], second[i][1]) for i in sorted(set(mcp) & set(second))
            if not both_right or (mcp[i][2] and second[i][2])}


def described(differences):
    """The median of `mcp` minus the other arm, and the share of the differences where `mcp` is lower."""
    if not differences:
        raise results.ResultError("no question that both arms have")
    return {"n": len(differences), "median_difference": statistics.median(differences),
            "mcp_lower": sum(d < 0 for d in differences) / len(differences)}


def signed_rank(differences):
    """One-sided p of "mcp isn't lower". Equal pairs say nothing and are left out; with nothing else there is no evidence. An
    infinite difference gets the largest rank."""
    d = [x for x in differences if x]
    if not d:
        return 1.0
    largest = max([abs(x) for x in d if math.isfinite(x)], default=0) + 1
    return float(stats.wilcoxon([x if math.isfinite(x) else largest for x in d], alternative="less").pvalue)


def for_time(reason):
    """Whether a run was excluded because it, or the MCP server, took too long. Any other reason is an outage."""
    return bool(re.search(r"time(d )?out|did not answer", reason, re.I))


def too_slow(line):
    """Whether any attempt of this run failed for time, also if a later one worked (the runner's `failed_attempts`)."""
    return any(map(for_time, [line.get("excluded") or ""] + [f["reason"] for f in line.get("failed_attempts", ())]))


def h3(lines, both_right=False, by_network=False, against_mcp=False):
    """The four tests on these lines."""
    lost = {l["item"] for l in counting(lines) if l["arm"] == "mcp" and too_slow(l)} if against_mcp else set()
    tests = {}
    for measure, other in TESTS:
        paired = pairs(lines, MEASURES[measure], other, both_right)
        differences = [m - o for i, (_, m, o) in paired.items() if i not in lost] + [math.inf] * len(lost)
        if by_network:
            nets = {}
            for (net, _, _), d in zip(paired.values(), differences):
                nets.setdefault(net, []).append(d)
            differences = [statistics.median(d) for d in nets.values()]
        tests[measure, other] = dict(described(differences), p=signed_rank(differences))
    return {"tests": tests, "passed": analysis_h1.holm({test: t["p"] for test, t in tests.items()})}


def excluded(lines, arm):
    """How many runs of an arm were excluded, and how many of them for time: a slow run that is taken out makes its arm look faster."""
    reasons = [l["excluded"] for l in counting(lines) if l["arm"] == arm and l.get("excluded")]
    return {"runs": len(reasons), "for time": sum(map(for_time, reasons))}


def repeated(lines, arm):
    """The runs of an arm that needed a second attempt, those that failed for time, and the seconds of the failed attempts. Runs that
    were excluded in the end are among them."""
    runs = [l["failed_attempts"] for l in counting(lines) if l["arm"] == arm and l.get("failed_attempts")]
    return {"runs": len(runs), "for time": sum(any(for_time(f["reason"]) for f in r) for r in runs),
            "seconds lost": sum(f["seconds"] for r in runs for f in r)}


def typical(version, test):
    """Whether `mcp` is lower on the typical question of this version: its median difference is below zero."""
    return "tests" in version and version["tests"][test]["median_difference"] < 0


def report(lines, blocks=None):
    """H3 for one model: the main result, the versions beside it, what each test shows, the excluded runs of each arm, and the
    input tokens as a description. All the model's questions must have their lines (analysis_h2.all_in)."""
    lines = mixed.all_in(lines, blocks)
    for l in lines:
        mixed.check_line(l)
    versions = {name: mixed.computed(h3, lines, options) for name, options in (
        (MAIN, {}), (BOTH_RIGHT, {"both_right": True}), (AGAINST_MCP, {"against_mcp": True}), (BY_NETWORK, {"by_network": True}))}
    passed = {v: r.get("passed", dict.fromkeys(TESTS, False)) for v, r in versions.items()}
    verdict = {t: mixed.judged({v: p[t] for v, p in passed.items()})
               + (NOT_TYPICAL if passed[MAIN][t] and not typical(versions[MAIN], t) else "") for t in TESTS}
    asked = {l["item"] for l in lines}
    return {"versions": versions, "verdict": verdict,
            "h3_holds": all(passed[v][t] and typical(versions[v], t) for v in NEEDED for t in TESTS),
            "excluded_runs": {a: excluded(lines, a) for a in ("mcp",) + OTHERS},
            "second_attempts": {a: repeated(lines, a) for a in ("mcp",) + OTHERS},
            "questions_without_a_pair": {o: len(asked) - len(pairs(lines, "seconds", o)) for o in OTHERS},
            "input_tokens": {o: described([m - s for _, m, s in pairs(lines, "input_tokens", o).values()]) for o in OTHERS}}
