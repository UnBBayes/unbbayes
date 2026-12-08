#!/usr/bin/env python3
"""pgmpy baselines for the UnBBayes learning benchmark (issue #828).

Reads the training files listed in WORK/data/manifest.csv (written by
`LearningBenchmark sample`), learns a structure from each with pgmpy, and writes
one result file per run under WORK/external/pgmpy/, in the format that
unbbayes.learning.bench.ExternalResults reads. The Java side scores every
structure, so the metrics are computed the same way for all learners.

Learners:
  pgmpy HC (BIC)                   HillClimbSearch, scoring "bic-d", pgmpy's
                                   defaults otherwise (tabu list of 100, no
                                   in-degree limit)
  pgmpy PC-stable (chi2 0.01)      PC, variant "stable", chi-square test,
                                   significance 0.01, max 5 conditioning
                                   variables; the PDAG is returned as is
                                   (undirected edges as two opposite arcs)

Runs that already have a result file are skipped, so an interrupted run
continues. Usage:  python baselines_pgmpy.py WORK [--timeout SECONDS]
"""

import argparse
import csv
import multiprocessing as mp
import os
import sys
import time
import warnings

HC = "pgmpy HC (BIC)"
PC = "pgmpy PC-stable (chi2 0.01)"


def learn(learner, path):
    """Returns (seconds, arcs [(from, to)]) of `learner` on the CSV at `path`; only the search is timed."""
    warnings.filterwarnings("ignore")
    import pandas as pd
    from pgmpy.estimators import PC as PCEstimator, HillClimbSearch

    # keep_default_na=False: state names such as "None" (Child, Insurance) are states, not missing values
    data = pd.read_csv(path, dtype=str, keep_default_na=False, na_filter=False).astype("category")
    start = time.perf_counter()
    if learner == HC:
        dag = HillClimbSearch(data).estimate(scoring_method="bic-d", show_progress=False)
        return time.perf_counter() - start, [tuple(e) for e in dag.edges()]
    pdag = PCEstimator(data).estimate(variant="stable", ci_test="chi_square", significance_level=0.01,
                                      return_type="pdag", show_progress=False, n_jobs=1)
    seconds = time.perf_counter() - start
    arcs = [tuple(e) for e in pdag.directed_edges]
    for a, b in pdag.undirected_edges:
        arcs += [(a, b), (b, a)]
    return seconds, arcs


def worker(learner, path, queue):
    try:
        seconds, arcs = learn(learner, path)
        queue.put(("ok", seconds, arcs, ""))
    except Exception as e:  # reported in the results, not raised
        queue.put(("error", float("nan"), [], repr(e).replace("\n", " ")))


def run_one(learner, path, timeout):
    queue = mp.Queue()
    process = mp.Process(target=worker, args=(learner, path, queue))
    process.start()
    process.join(timeout)
    if process.is_alive():
        process.terminate()
        process.join()
        return "timeout", float(timeout), [], "over %d s" % timeout
    return queue.get()


def main():
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.add_argument("work")
    parser.add_argument("--timeout", type=int, default=600, help="seconds per run (default 600)")
    parser.add_argument("--learners", default="hc,pc", help="comma-separated: hc, pc")
    args = parser.parse_args()

    learners = {"hc": HC, "pc": PC}
    chosen = [learners[k.strip()] for k in args.learners.split(",") if k.strip()]
    out_dir = os.path.join(args.work, "external", "pgmpy")
    os.makedirs(out_dir, exist_ok=True)
    with open(os.path.join(args.work, "data", "manifest.csv"), newline="") as f:
        runs = list(csv.DictReader(f))
    timed_out = set()  # (learner, network): skip larger samples after a time-out
    for run in runs:
        for learner in chosen:
            key = "hc" if learner == HC else "pc"
            target = os.path.join(out_dir, "%s_%s_n%s_s%s.txt" % (key, run["network"], run["size"], run["seed"]))
            if os.path.exists(target):
                continue
            if (learner, run["network"]) in timed_out:
                status, seconds, arcs, message = "skipped", float("nan"), [], "an earlier sample timed out"
            else:
                status, seconds, arcs, message = run_one(learner, os.path.join(args.work, run["file"]), args.timeout)
                if status == "timeout":
                    timed_out.add((learner, run["network"]))
            with open(target, "w") as out:
                out.write("learner=%s\nnetwork=%s\nsize=%s\nseed=%s\nstatus=%s\n" % (
                    learner, run["network"], run["size"], run["seed"], status))
                if seconds == seconds:  # not NaN
                    out.write("seconds=%.4f\n" % seconds)
                if message:
                    out.write("message=%s\n" % message)
                for a, b in arcs:
                    out.write("arc=%s,%s\n" % (a, b))
            print("%s %s n=%s seed=%s: %s (%d arcs)" % (learner, run["network"], run["size"], run["seed"], status,
                                                       len(arcs)), file=sys.stderr, flush=True)


if __name__ == "__main__":
    main()
