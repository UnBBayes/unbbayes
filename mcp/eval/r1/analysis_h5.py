#!/usr/bin/env python3
"""H5 of R1 (#2853, PREREGISTRATION-R1.md sections 2 and 7): does a model recall the published networks?

    report(lines)           # the T3 lines of one model

One network gives one yes or no: were all eight answers exact (within 0.0005)? There are four networks, so the report has the
counts themselves, for each arm, and no p-value: a paired exact test on four networks cannot get below 1/16. Four networks can
show only a very large difference, and the counts speak of these four networks alone.

- First part: exact recall on originals against renamed twins. The names change and the correct answers don't.
  `knowledge` is the main arm. In `no-tools` a model that knows the tables must also do the inference by itself.
- Second part: "the gap is smaller for plausible than for random twins" cannot be tested with this design (SECOND_PART says
  why). It counts neither for nor against H5. Both twins' errors are shown beside the model-free references.

Of an open model only the run at temperature 0 (seed 1) counts. A closed model has three runs, and a network is recalled when more
than half of the runs that weren't excluded are exact.
Claude Haiku 5.5 and Sonnet 5.5 had answered some of T3's `knowledge` prompts before the freeze (#1009): KNOWN_REPLIES.
"""
import models
import results
import runner
import t3_generate as t3
import t3_run

MAIN_ARM = "knowledge"
NETWORKS = ("asia", "child", "insurance", "alarm")
SECOND_PART = ("not testable with this design: the original, the random and the plausible twin have the same prompt, and all "
               "eight correct answers of both twins differ from the original's. So exact recall on both twins is practically 0 "
               "whatever a model remembers, and both gaps are the same")
KNOWN_MODELS = ("claude-haiku-5-5", "claude-sonnet-5-5")            # the exact ids of #1009
KNOWN_REPLIES = ("replies of this model to the `knowledge` prompts of the four originals, `ads` and `incident` were known before "
                 "the freeze (#1009); none to a renamed twin's prompt was")
INCIDENT_APART = "the tables of `incident` came from a commit with a Claude model as co-author: a plausibility case, no neutral baseline"


def closed(line):
    if line["provider"] not in models.PROVIDERS:
        raise results.ResultError("unknown provider %r: is its model a closed one?" % line["provider"])
    return models.PROVIDERS[line["provider"]].paid


def all_in(lines):
    """The T3 lines of one model, after checking that every run of the schedule has its line in both arms: nobody looks at a part
    of a model's results."""
    lines = [l for l in lines if l["task"] == "T3"]
    if not lines:
        raise results.ResultError("no T3 lines")
    if len({l["model_id"] for l in lines}) > 1:
        raise results.PoolingError("the analysis is made for one model at a time")
    for l in lines:
        results.validate_line(l)
        if l.get("measured") is False:
            raise results.ResultError("a smoke line is not a result")
    keys = [(l["arm"], l["seed"], l["item"]) for l in lines]
    if len(set(keys)) < len(keys):
        raise results.ResultError("a run has two lines")
    due = {(arm, seed, item) for arm in t3_run.ARMS
           for seed, _, item in runner.schedule(runner.item_ids("T3"), closed(lines[0]))}
    missing = due - set(keys)
    if missing:
        raise results.ResultError("%d of %d runs have no line yet: no analysis before a model's last run" % (len(missing), len(due)))
    return lines


def mean(values):
    return sum(values) / len(values) if values else None


def cell(runs, scores=lambda l: l):
    """One network in one version and one arm: whether it is recalled exactly, the share of its questions that are exact, and the mean
    error, over the runs that count. All are None when every run was excluded."""
    kept = [scores(l) for l in runs if not l.get("excluded")]
    exact = sum(1 for s in kept if s["exact_recall"])
    return {"runs": len(kept), "excluded": len(runs) - len(kept), "exact_runs": exact,
            "recalled": exact * 2 > len(kept) if kept else None,
            "questions": mean([sum(e <= t3.EXACT_RECALL for e in s["errors"]) / len(s["errors"]) for s in kept]),
            "mean_abs_error": mean([s["mean_abs_error"] for s in kept])}


def first_part(cells):
    """Originals against renamed twins in one arm, on the networks that have both."""
    pairs = {n: (cells[n, "original"]["recalled"], cells[n, "renamed"]["recalled"]) for n in NETWORKS}
    both = [p for p in pairs.values() if None not in p]
    original, renamed = (sum(p[i] for p in both) for i in (0, 1))
    return {"networks": len(both), "original": original, "renamed": renamed, "pairs": pairs,
            "only_original": sum(o and not r for o, r in both), "only_renamed": sum(r and not o for o, r in both),
            "direction": ("no network could be compared" if not both else "as H5 says" if original > renamed
                          else "against H5" if renamed > original
                          else "no exact recall in either" if not original else "no difference")}


def report(lines):
    """Everything the preregistration asks of H5 for one model. `first_part` has the counts per arm; the main arm's
    `direction` is H5's result, a description of four networks and no test."""
    lines = all_in(lines)
    paid = closed(lines[0])
    runs = {}
    for l in lines:
        if paid or l["seed"] == 1:
            runs.setdefault((l["arm"], l["item"]), []).append(l)
    task = runner.manifest("T3")
    cells, references = {arm: {} for arm in t3_run.ARMS}, {}
    for name in NETWORKS:
        for version, entry in task["networks"][name]["versions"].items():
            references[name, version] = {k: r["mean_abs_error"] for k, r in entry["references"].items()}
            for arm in t3_run.ARMS:
                if version in t3_run.SAME_PROMPT:
                    asked = runs[arm, task["networks"][name]["versions"]["original"]["id"]]
                    cells[arm][name, version] = cell(asked, lambda l, v=version: l["twins"][v])
                else:
                    cells[arm][name, version] = cell(runs[arm, entry["id"]])
    baselines = {arm: {name: cell(runs[arm, entry["id"]]) for name, entry in task["baselines"].items()} for arm in t3_run.ARMS}
    for name, entry in task["baselines"].items():
        references[name, "never-seen"] = {k: r["mean_abs_error"] for k, r in entry["references"].items()}
    notes = []
    if lines[0]["model_id"] in KNOWN_MODELS:
        notes.append(KNOWN_REPLIES)
    if lines[0]["provider"] == "anthropic":
        notes.append(INCIDENT_APART)
    return {"model_id": lines[0]["model_id"], "tier": lines[0]["tier"], "main_arm": MAIN_ARM,
            "first_part": {arm: first_part(cells[arm]) for arm in t3_run.ARMS}, "second_part": SECOND_PART,
            "cells": cells, "baselines": baselines, "references": references, "notes": notes}
