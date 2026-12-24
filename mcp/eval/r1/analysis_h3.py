#!/usr/bin/env python3
"""H3 of R1 (#2853, PREREGISTRATION-R1.md sections 2 and 7): does `mcp` need fewer output tokens and less time than code?

    report(lines)           # the T1 lines of one model

Four paired Wilcoxon signed-rank tests per model, one-sided: output tokens and wall time, `mcp` against `pgmpy-code` and against
`problog`, on the T1 questions, with Holm's correction over the four. H3 holds if all four are passed.

- One value per question and arm: the median of its runs that weren't excluded (a closed model has three; of an open model only
  the run at temperature 0 counts, as in H1 and H2). A question without such a run in one of the two arms leaves that pair, and is counted.
- A failed or cut-off run counts with the tokens and the time it used: the user paid for them. A failure can also be cheap, so
  the tests are repeated on the questions that both arms got right in every run (BOTH_RIGHT).
- Ten questions about one network are not independent, so the tests are repeated with one value per network, the median of its
  differences (BY_NETWORK).
- "More input tokens" has no test in section 7. The report gives the difference and calls it no more than that.
"""
import statistics

from scipy import stats

import analysis_h1
import analysis_h2 as mixed
import results

MEASURES = {"output tokens": "output_tokens", "wall time": "seconds"}
OTHERS = ("pgmpy-code", "problog")
MAIN, BOTH_RIGHT, BY_NETWORK = mixed.MAIN, "questions both arms got right", analysis_h1.BY_NETWORK


def values(lines, field):
    """{arm: {item: (network, the median over the runs that count, whether all of them were right)}}."""
    runs = {}
    for l in lines:
        if not l.get("excluded") and (mixed.closed(l) or l["seed"] == 1):
            runs.setdefault((l["arm"], l["item"]), []).append(l)
    out = {}
    for (arm, item), ls in runs.items():
        out.setdefault(arm, {})[item] = (ls[0]["network"], statistics.median(l[field] for l in ls), all(l["correct"] for l in ls))
    return out


def pairs(lines, field, other, both_right=False):
    """[(network, mcp's value, the other arm's value)], one per question that both arms have."""
    v = values(lines, field)
    mcp, second = v.get("mcp", {}), v.get(other, {})
    return [(mcp[i][0], mcp[i][1], second[i][1]) for i in sorted(set(mcp) & set(second))
            if not both_right or (mcp[i][2] and second[i][2])]


def described(paired):
    """The median difference, `mcp` minus the other arm, and the median of `mcp`'s value as a share of the other's."""
    if not paired:
        raise results.ResultError("no question that both arms have")
    shares = [m / o for _, m, o in paired if o > 0]
    return {"n": len(paired), "median_difference": statistics.median(m - o for _, m, o in paired),
            "median_ratio": statistics.median(shares) if shares else None}


def signed_rank(differences):
    """One-sided p of "mcp isn't lower". Equal pairs say nothing and are left out; with nothing else there is no evidence."""
    d = [x for x in differences if x]
    return float(stats.wilcoxon(d, alternative="less").pvalue) if d else 1.0


def h3(lines, both_right=False, by_network=False):
    """The four tests on these lines."""
    tests = {}
    for measure, field in MEASURES.items():
        for other in OTHERS:
            paired = pairs(lines, field, other, both_right)
            out = described(paired)
            differences = [m - o for _, m, o in paired]
            if by_network:
                nets = {}
                for (net, _, _), d in zip(paired, differences):
                    nets.setdefault(net, []).append(d)
                differences = [statistics.median(d) for d in nets.values()]
                out = {"networks": len(differences), "median_difference": statistics.median(differences)}
            tests[measure, other] = dict(out, p=signed_rank(differences))
    passed = analysis_h1.holm({test: t["p"] for test, t in tests.items()})
    return {"tests": tests, "passed": passed}


def report(lines, blocks=None):
    """H3 for one model: the main result, the two versions beside it, what each test shows, and the input tokens as a
    description. All the model's questions must have their lines (analysis_h2.all_in)."""
    lines = mixed.all_in(lines, blocks)
    for l in lines:
        mixed.check_line(l)
    versions = {MAIN: mixed.computed(h3, lines, {}), BOTH_RIGHT: mixed.computed(h3, lines, {"both_right": True}),
                BY_NETWORK: mixed.computed(h3, lines, {"by_network": True})}
    names = [(m, o) for m in MEASURES for o in OTHERS]
    passed = {v: r.get("passed", dict.fromkeys(names, False)) for v, r in versions.items()}
    asked = {l["item"] for l in lines}
    return {"versions": versions, "verdict": {t: mixed.judged({v: p[t] for v, p in passed.items()}) for t in names},
            "h3_holds": all(passed[MAIN].values()),
            "questions_without_a_pair": {o: len(asked) - len(pairs(lines, "seconds", o)) for o in OTHERS},
            "input_tokens": {o: described(pairs(lines, "input_tokens", o)) for o in OTHERS}}
