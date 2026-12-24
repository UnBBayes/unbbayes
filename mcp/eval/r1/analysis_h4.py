#!/usr/bin/env python3
"""H4 of R1 (#2853, PREREGISTRATION-R1.md sections 2, 6 and 7): are most errors of `mcp` on T2 mapping errors?

<<<<<<< HEAD
    to_read(lines)              # which of `mcp`'s wrong runs the human reads
    report(lines, human)        # the T2 lines of one model, each wrong one of `mcp` with its judge_class (judge.with_labels);
                                # human: {(item, seed): class}, the second coder's labels on the sample
    verdicts({model: report})   # H4 for each model: the judge is checked over all models together
=======
    report(lines, human)    # the T2 lines of one model, each wrong one of `mcp` with its judge_class;
                            # human: {(item, seed): class}, the second coder's labels on the sample
>>>>>>> origin/main

The share of `mapping` among `mcp`'s errors on T2, with a 95% Wilson interval. H4 is shown if the interval is above one half.

- One case is one question, not one run: three wrong runs of a question are not three independent errors. Its class is the one
  that more than half of its wrong runs have; without one it is MIXED, which counts as not mapping. Of an open model only the run at
  temperature 0 counts.
<<<<<<< HEAD
- The judge's label counts for every case, so that one coder has labelled all of them the same way. The result is repeated with the
  human's label where there is one (HUMAN).
- The human reads one wrong run of each of READ questions per model, or SHARE of them if that is more, or all if there are fewer. They
  are drawn with a fixed seed from the runs that count, and the human doesn't see the judge's label. Other runs that the human read
  for the taxonomy are left out here, and counted.
- H4 is "not shown", whatever the interval says: for every model if the human read fewer than READ_IN_ALL runs over all models, or if
  the two agree on "mapping or not" in less than AGREE of them; and for a model if less than half of the runs that the human read
  are `mapping` by the human's own label. The first two judge the judge, which is the same for every model; the last stops a judge
  that says `mapping` too often. Cohen's kappa over all classes is reported and decides nothing: it is low for a good judge too
  when nearly all errors are of one class.
- A reply of the judge that can't be read (NO_VERDICT) counts as not mapping, and as a disagreement with the human.
- With fewer than MIN_CASES errors the interval can't be above one half even if all of them are mapping errors. Then the report
  says "too few errors", with the counts; with none, "no errors". Neither is evidence against H4.
"""
import math
import random

=======
- The judge's label counts for every case, so that one coder has labelled all of them the same way. The human reads a sample
  only: the result is repeated with the human's label where there is one (HUMAN), and Cohen's kappa is reported. H4 is
  "not shown" if kappa is below MIN_KAPPA or the human read none of these runs. The sample is drawn from every wrong answer, so it also has runs at temperature 0.7
  of open models: they are left out here, and counted.
- With fewer than MIN_CASES errors the interval can't be above one half even if all of them are mapping errors. Then the report
  says "too few errors", with the counts; with none, "no errors". Neither is evidence against H4.
"""
>>>>>>> origin/main
from scipy import stats

import analysis_h2 as mixed
import results

<<<<<<< HEAD
MIXED, NO_VERDICT = "mixed", "no verdict"
MAIN, HUMAN = mixed.MAIN, "the human's labels where there are any"
MIN_CASES = 4
READ, SHARE, READ_IN_ALL = 10, results.HUMAN_SHARE, 20
AGREE, HALF = 0.8, 0.5
HUMAN_SEED = 20261224
TOO_FEW_READ = "not shown: the human read too few runs over all models"
NO_AGREEMENT = "not shown: the judge and the human agree too little on mapping or not"
NOT_MAPPING = "not shown: less than half of what the human read are mapping errors"
=======
MIXED = "mixed"
MAIN, HUMAN = mixed.MAIN, "the human's labels where there are any"
MIN_CASES = 4
MIN_KAPPA = 0.6
NO_HUMAN, NO_AGREEMENT = "not shown: no label of the human", "not shown: the judge and the human agree too little"
>>>>>>> origin/main


def wilson(k, n, level=0.95):
    """The Wilson score interval of k in n."""
    z = float(stats.norm.ppf(0.5 + level / 2))
    centre, half = (k + z * z / 2) / (n + z * z), z / (n + z * z) * (k * (n - k) / n + z * z / 4) ** 0.5
    return max(0.0, centre - half), min(1.0, centre + half)


def wrong_runs(lines):
<<<<<<< HEAD
    """The wrong runs of `mcp` that count."""
    wrong = [l for l in lines if l["arm"] == "mcp" and not l.get("excluded") and not l["correct"]
             and (mixed.closed(l) or l["seed"] == 1)]
    return wrong


def judged_as(line):
    """The judge's class of a run, NO_VERDICT if its reply couldn't be read, or None if it wasn't asked (judge.py)."""
    return line.get("judge_class") or (NO_VERDICT if "judge_reason" in line else None)


def to_read(lines, seed=HUMAN_SEED):
    """The (item, seed) of the runs that the human reads for H4, from the T2 lines of one model. The judge's labels play no part."""
    by_item = {}
    for l in wrong_runs(lines):
        by_item.setdefault(l["item"], []).append(l["seed"])
    rng = random.Random("%s %s" % (seed, lines[0]["model_id"]))
    chosen = rng.sample(sorted(by_item), min(len(by_item), max(READ, math.ceil(SHARE * len(by_item)))))
    return sorted((i, rng.choice(sorted(by_item[i]))) for i in chosen)


=======
    """The wrong runs of `mcp` that count, each with the judge's label."""
    wrong = [l for l in lines if l["arm"] == "mcp" and not l.get("excluded") and not l["correct"]
             and (mixed.closed(l) or l["seed"] == 1)]
    unlabelled = sum("judge_class" not in l for l in wrong)
    if unlabelled:
        raise results.ResultError("%d wrong runs of mcp have no label of the judge" % unlabelled)
    return wrong


>>>>>>> origin/main
def h4(wrong, human=None):
    """The cases and the interval, from the wrong runs. `human` replaces the judge's label where it has one."""
    labels = {}
    for l in wrong:
<<<<<<< HEAD
        labels.setdefault(l["item"], []).append((human or {}).get((l["item"], l["seed"]), judged_as(l)))
    cases = {i: next((c for c in set(ls) if ls.count(c) * 2 > len(ls)), MIXED) for i, ls in labels.items()}
    counts = {c: list(cases.values()).count(c) for c in results.TAXONOMY + (MIXED, NO_VERDICT)}
=======
        labels.setdefault(l["item"], []).append((human or {}).get((l["item"], l["seed"]), l["judge_class"]))
    cases = {i: next((c for c in set(ls) if ls.count(c) * 2 > len(ls)), MIXED) for i, ls in labels.items()}
    counts = {c: list(cases.values()).count(c) for c in results.TAXONOMY + (MIXED,)}
>>>>>>> origin/main
    n, k = len(cases), counts["mapping"]
    out = {"errors": n, "classes": counts, "mapping": k, "share": k / n if n else None, "wilson95": wilson(k, n) if n else None}
    return dict(out, passed=bool(n) and out["wilson95"][0] > 0.5)


def report(lines, human=None):
<<<<<<< HEAD
    """H4 for one model, without the verdict, which needs all models. All of its T2 questions must have their lines
    (analysis_h2.all_in), and every run of to_read the human's label."""
=======
    """H4 for one model. All of its T2 questions must have their lines (analysis_h2.all_in)."""
>>>>>>> origin/main
    lines = mixed.all_in(lines, task="T2")
    for l in lines:
        mixed.check_line(l)
    wrong, human = wrong_runs(lines), human or {}
<<<<<<< HEAD
    unlabelled = sum(judged_as(l) is None for l in wrong)
    if unlabelled:
        raise results.ResultError("%d wrong runs of mcp have no label of the judge" % unlabelled)
=======
    by_run = {(l["item"], l["seed"]): l["judge_class"] for l in wrong}
>>>>>>> origin/main
    readable = {(l["item"], l["seed"]) for l in lines if l["arm"] == "mcp" and not l.get("excluded") and not l["correct"]}
    strange = [k for k, c in human.items() if k not in readable or c not in results.TAXONOMY]
    if strange:
        raise results.ResultError("labels of the human for no wrong run of mcp, or not in the taxonomy: %s" % strange[:3])
<<<<<<< HEAD
    read = to_read(lines) if wrong else []
    missing = [k for k in read if k not in human]
    if missing:
        raise results.ResultError("the human has not read %d of the %d runs" % (len(missing), len(read)))
    by_run = {(l["item"], l["seed"]): judged_as(l) for l in wrong}
    pairs = [(by_run[k], human[k]) for k in read]
    versions = {MAIN: h4(wrong), HUMAN: h4(wrong, {k: human[k] for k in read})}
    return {"versions": versions, "wrong_runs": len(wrong), "read_by_the_human": len(read),
            "read_but_not_counted": len(human) - len(read), "pairs": pairs,
            "agreed_on_mapping_or_not": sum(j != NO_VERDICT and (j == "mapping") == (h == "mapping") for j, h in pairs),
            "mapping_by_the_human": sum(h == "mapping" for _, h in pairs),
            "kappa": results.cohens_kappa(*zip(*pairs)) if pairs else None}


def verdicts(reports):
    """{"judge": the check of the judge over all models, "models": {model: verdict}}."""
    pairs = [p for r in reports.values() for p in r["pairs"]]
    agreed = sum(r["agreed_on_mapping_or_not"] for r in reports.values())
    judge = {"read": len(pairs), "agreed": agreed, "share": agreed / len(pairs) if pairs else None,
             "kappa": results.cohens_kappa(*zip(*pairs)) if pairs else None}
    out = {}
    for model, r in reports.items():
        n, read = r["versions"][MAIN]["errors"], r["read_by_the_human"]
        out[model] = ("no errors" if not n else "too few errors" if n < MIN_CASES
                      else TOO_FEW_READ if len(pairs) < READ_IN_ALL else NO_AGREEMENT if judge["share"] < AGREE
                      else NOT_MAPPING if r["mapping_by_the_human"] < HALF * read
                      else mixed.judged({v: x["passed"] for v, x in r["versions"].items()}))
    return {"judge": judge, "models": out}
=======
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
>>>>>>> origin/main
