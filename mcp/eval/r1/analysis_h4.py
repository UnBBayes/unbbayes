#!/usr/bin/env python3
"""H4 of R1 (#2853, PREREGISTRATION-R1.md sections 2, 6 and 7): are most errors of `mcp` on T2 mapping errors?

    report(lines, human)    # the T2 lines of one model, each wrong one of `mcp` with its judge_class;
                            # human: {(item, seed): class}, the second coder's labels on the sample

The share of `mapping` among `mcp`'s errors on T2, with a 95% Wilson interval. H4 is shown if the interval is above one half.

- One case is one question, not one run: three wrong runs of a question are not three independent errors. Its class is the one
  that more than half of its wrong runs have; without one it is MIXED, which counts as not mapping. Of an open model only the run at
  temperature 0 counts.
- The judge's label counts for every case, so that one coder has labelled all of them the same way. The human reads a sample
  only: the result is repeated with the human's label where there is one (HUMAN), and Cohen's kappa is reported. H4 is
  "not shown" if kappa is below MIN_KAPPA or the human read none of these runs. The sample is drawn from every wrong answer, so it also has runs at temperature 0.7
  of open models: they are left out here, and counted.
- With fewer than MIN_CASES errors the interval can't be above one half even if all of them are mapping errors. Then the report
  says "too few errors", with the counts; with none, "no errors". Neither is evidence against H4.
"""
from scipy import stats

import analysis_h2 as mixed
import results

MIXED = "mixed"
MAIN, HUMAN = mixed.MAIN, "the human's labels where there are any"
MIN_CASES = 4
MIN_KAPPA = 0.6
NO_HUMAN, NO_AGREEMENT = "not shown: no label of the human", "not shown: the judge and the human agree too little"


def wilson(k, n, level=0.95):
    """The Wilson score interval of k in n."""
    z = float(stats.norm.ppf(0.5 + level / 2))
    centre, half = (k + z * z / 2) / (n + z * z), z / (n + z * z) * (k * (n - k) / n + z * z / 4) ** 0.5
    return max(0.0, centre - half), min(1.0, centre + half)


def wrong_runs(lines):
    """The wrong runs of `mcp` that count, each with the judge's label."""
    wrong = [l for l in lines if l["arm"] == "mcp" and not l.get("excluded") and not l["correct"]
             and (mixed.closed(l) or l["seed"] == 1)]
    unlabelled = sum("judge_class" not in l for l in wrong)
    if unlabelled:
        raise results.ResultError("%d wrong runs of mcp have no label of the judge" % unlabelled)
    return wrong


def h4(wrong, human=None):
    """The cases and the interval, from the wrong runs. `human` replaces the judge's label where it has one."""
    labels = {}
    for l in wrong:
        labels.setdefault(l["item"], []).append((human or {}).get((l["item"], l["seed"]), l["judge_class"]))
    cases = {i: next((c for c in set(ls) if ls.count(c) * 2 > len(ls)), MIXED) for i, ls in labels.items()}
    counts = {c: list(cases.values()).count(c) for c in results.TAXONOMY + (MIXED,)}
    n, k = len(cases), counts["mapping"]
    out = {"errors": n, "classes": counts, "mapping": k, "share": k / n if n else None, "wilson95": wilson(k, n) if n else None}
    return dict(out, passed=bool(n) and out["wilson95"][0] > 0.5)


def report(lines, human=None):
    """H4 for one model. All of its T2 questions must have their lines (analysis_h2.all_in)."""
    lines = mixed.all_in(lines, task="T2")
    for l in lines:
        mixed.check_line(l)
    wrong, human = wrong_runs(lines), human or {}
    by_run = {(l["item"], l["seed"]): l["judge_class"] for l in wrong}
    readable = {(l["item"], l["seed"]) for l in lines if l["arm"] == "mcp" and not l.get("excluded") and not l["correct"]}
    strange = [k for k, c in human.items() if k not in readable or c not in results.TAXONOMY]
    if strange:
        raise results.ResultError("labels of the human for no wrong run of mcp, or not in the taxonomy: %s" % strange[:3])
    read = sorted(set(human) & set(by_run))
    versions = {MAIN: h4(wrong), **({HUMAN: h4(wrong, human)} if read else {})}
    n = versions[MAIN]["errors"]
    kappa = results.cohens_kappa([by_run[k] for k in read], [human[k] for k in read]) if read else None
    return {"versions": versions, "wrong_runs": len(wrong), "read_by_the_human": len(read),
            "read_but_not_counted": len(human) - len(read),
            "kappa": kappa,
            "verdict": "no errors" if not n else "too few errors" if n < MIN_CASES
            else NO_HUMAN if kappa is None else NO_AGREEMENT if kappa < MIN_KAPPA
            else mixed.judged({v: r["passed"] for v, r in versions.items()})}
