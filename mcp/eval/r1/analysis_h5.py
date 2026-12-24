#!/usr/bin/env python3
"""H5 of R1 (#2853, #3748, PREREGISTRATION-R1.md sections 2 and 7): which published networks does a model recall?

    report(lines)           # the T3 lines of one model

These are counts, not a test. One network gives one yes or no, all eight answers exact (within 0.0005) or not, and there are four
networks: a paired exact test cannot get below 1/16. So the report never says that H5 holds or fails, and what it may say was
fixed before any run (`statement`):

    originals recalled      what the report may say
    none                    there was no exact recall to compare; nothing about new names
    one                     what happened on that network, by name; nothing about the others
    two or more             how many of those were also recalled under new names, by name; about these networks only

- An original that was not recalled says nothing about the names: it is "no recall to compare", not "no difference".
- A renamed twin recalled without its original is shown by name, with no conclusion from it.
- `knowledge` is the main arm. In `no-tools` a model that knows the tables must also do the inference by itself.
- The second part of H5, plausible against random twins, cannot be tested with this design (SECOND_PART says why). Both twins'
  errors are shown beside the model-free references.

Of an open model the run at temperature 0 (seed 1) decides. A closed model has three runs: a network is recalled when more than
half of the runs that weren't excluded are exact, and with fewer than two such runs it is not decided.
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
ONE_REPLY = ("the original, the random and the plausible twin have the same prompt: it was asked once, the reply was scored on all "
             "three, and it counts as one reply")
KNOWN_MODELS = ("claude-haiku-5-5", "claude-sonnet-5-5")            # the exact ids of #1009
KNOWN_REPLIES = ("replies of this model to the originals and to `ads` and `incident` were known before the freeze (#1009); replies "
                 "to renamed or anonymized twins were not")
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


def cell(runs, needed, scores=lambda l: l):
    """One network in one version and one arm: `recalled` (None: not decided, with fewer than `needed` runs that weren't
    excluded), and beside it the exact answers out of eight and the mean error of each such run."""
    kept = [scores(l) for l in runs if not l.get("excluded")]
    exact = sum(1 for s in kept if s["exact_recall"])
    return {"runs": len(kept), "excluded": len(runs) - len(kept), "exact_runs": exact,
            "recalled": exact * 2 > len(kept) if len(kept) >= needed else None,
            "exact_answers": [sum(e <= t3.EXACT_RECALL for e in s["errors"]) for s in kept],
            "mean_abs_error": [s["mean_abs_error"] for s in kept]}


def named(networks):
    return ", ".join(n.capitalize() for n in networks)


def compared(cells, twin):
    """The originals against one kind of twin, in one arm: the networks by name, and the sentence that the report may use."""
    state = {n: (cells[n, "original"]["recalled"], cells[n, twin]["recalled"]) for n in NETWORKS}

    def where(original, other):
        return [n for n in NETWORKS if state[n] == (original, other)]
    out = {"both": where(True, True), "original_only": where(True, False), "twin_not_decided": where(True, None),
           "no_recall_to_compare": [n for n in NETWORKS if state[n][0] is False],
           "original_not_decided": [n for n in NETWORKS if state[n][0] is None],
           "twin_without_original": [n for n in NETWORKS if state[n][1] and not state[n][0]]}
    out["statement"] = statement(out, twin)
    return out


def statement(c, twin):
    """The table of the module's docstring in words. Only recalled originals are compared."""
    recalled = [n for n in NETWORKS if n in c["both"] + c["original_only"] + c["twin_not_decided"]]
    if not recalled:
        return "No original was recalled exactly, so there was no exact recall to compare."
    if len(recalled) == 1:
        how = "was also recalled" if c["both"] else "was not recalled" if c["original_only"] else "is not decided"
        return ("%s was recalled exactly; its %s twin %s. This is one network, and says nothing about the others."
                % (named(recalled), twin, how))
    text = "%d originals were recalled exactly (%s). " % (len(recalled), named(recalled))
    text += "Also recalled as %s twins: %d%s" % (twin, len(c["both"]),
                                                            " (%s)" % named(c["both"]) if c["both"] else "")
    if c["twin_not_decided"]:
        text += "; not decided: %s" % named(c["twin_not_decided"])
    return text + ". This is about these networks only."


def report(lines):
    """What R1 reports of H5 for one model; see the module's docstring. Nothing here is a verdict."""
    lines = all_in(lines)
    paid = closed(lines[0])
    needed = 2 if paid else 1
    runs = {}
    for l in lines:
        if paid or l["seed"] == 1:
            runs.setdefault((l["arm"], l["item"]), []).append(l)
    task = runner.manifest("T3")
    cells, references = {arm: {} for arm in t3_run.ARMS}, {}
    for name in NETWORKS:
        versions = task["networks"][name]["versions"]
        for version, entry in versions.items():
            references[name, version] = {k: r["mean_abs_error"] for k, r in entry["references"].items()}
            for arm in t3_run.ARMS:
                if version in t3_run.SAME_PROMPT:
                    cells[arm][name, version] = cell(runs[arm, versions["original"]["id"]], needed, lambda l, v=version: l["twins"][v])
                else:
                    cells[arm][name, version] = cell(runs[arm, entry["id"]], needed)
    for name, entry in task["baselines"].items():
        references[name, "never-seen"] = {k: r["mean_abs_error"] for k, r in entry["references"].items()}
        for arm in t3_run.ARMS:
            cells[arm][name, "never-seen"] = cell(runs[arm, entry["id"]], needed)
    notes = [ONE_REPLY]
    if lines[0]["model_id"] in KNOWN_MODELS:
        notes.append(KNOWN_REPLIES)
    if lines[0]["provider"] == "anthropic":
        notes.append(INCIDENT_APART)
    recalled = {arm: {v: [n for n in NETWORKS if cells[arm][n, v]["recalled"]] for v in t3.SAME_ANSWERS} for arm in t3_run.ARMS}
    return {"model_id": lines[0]["model_id"], "tier": lines[0]["tier"], "main_arm": MAIN_ARM, "recalled": recalled,
            "renamed": {arm: compared(cells[arm], "renamed") for arm in t3_run.ARMS},
            "anonymized": {arm: compared(cells[arm], "anonymized") for arm in t3_run.ARMS},
            "second_part": SECOND_PART, "cells": cells, "references": references, "notes": notes}
