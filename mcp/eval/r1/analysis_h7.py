#!/usr/bin/env python3
"""H7 of R1 (#2853, PREREGISTRATION-R1.md sections 2 and 7): do the MCP 1.1 descriptions make a client call UnBBayes when it should?

    report(lines)           # the T5 lines of one client with one model, arm `mcp`, both servers

H7 holds for a client if both are shown: on the 20 should-use prompts it calls UnBBayes on more prompts with 1.1 than with 1.0 (McNemar's
test, one-sided, alpha 0.05), and on the 10 should-not-use prompts it calls it in at most MOST_FALSE of the runs with 1.1.

Choices that section 7 leaves open (deviations log):
- Every prompt has exactly three runs with each server: more runs of a few prompts, added after a look, could turn H7 from no to yes.
- McNemar's test takes one yes or no per prompt and server. It is yes if UnBBayes was called in more than half of the prompt's runs. After an
  excluded run there can be a tie: it counts against H7, as called with 1.0 and not called with 1.1.
- The test is the exact one: of the prompts whose answer changed, how many changed from no to yes. Fewer than five changes can never pass: the
  verdict is "too few changes" then. A client that already calls on 16 or more of the 20 prompts with 1.0 can't gain five: "no room to show it".
  Neither is evidence against H7.
- The test has to pass twice: as registered, and with every run of 1.0.0 that was cut short as a call. Else such a run could look like a gain.
- The false-call rate is over runs, as #1496 has it. The limit has to hold twice: as it is, and with every run that was cut short, or whose
  call couldn't be read, as a false call. A broken reply mustn't help H7. Its Wilson interval takes one yes or no per prompt, because three runs of a prompt aren't
  independent; it is reported and not tested.
- The mean call rates over the runs, and the test on each repeat alone, are reported beside the result and decide nothing.
- Only runs of the frozen harness count. #1496's own runs are pilot data (section 5) and have no `freeze_sha`, so they are refused.
"""
import collections
import json
import os

from scipy import stats

import analysis_h4
import results
import runner
import t5_run

HERE = os.path.dirname(os.path.abspath(__file__))
PROMPTS = os.path.join(os.path.dirname(HERE), "tool-selection", "prompts.json")
BEFORE, AFTER = t5_run.BEFORE, t5_run.AFTER
ALPHA, MOST_FALSE, REPEATS = 0.05, 0.10, len(t5_run.SEEDS)
STATEMENT = ("on these 30 prompts, the client called UnBBayes on more of the should-use prompts with the server 1.1.0 than with 1.0.0, "
             "and rarely on the others")          # about the servers as released, never about the descriptions alone
FEWEST_CHANGES = 5              # 0.5 ** 5 is below 0.05, 0.5 ** 4 isn't
SAME = ("freeze_sha", "model_digest", "provider_version", "thinking", "tier", "options")
# (client, model): of the 20 should-use prompts, those with a call with 1.0 in #1496's pilot runs, known before the freeze
KNOWN = {("claude-code", "claude-haiku-5-5"): 19, ("claude-code", "claude-sonnet-5-5"): 20}
KNOWN_SAYS = ("#1496: a call on %d of %d prompts with %s, in runs that could also read the CLAUDE.md of the machine's owner, which names UnBBayes; "
              "the number may be too high")
BY_HAND = "claude-desktop"      # one run per prompt, by hand, reported apart (section 5)


def prompts():
    """{prompt id: label}"""
    with open(PROMPTS) as f:
        return {p["id"]: p["label"] for p in json.load(f)}


def checked(lines):
    """{server: {prompt: {repeat: called, or None for an excluded run}}} of one client and model, or an error if a run is missing."""
    if not all(l.get("freeze_sha") for l in lines):
        raise results.ResultError("a run without freeze_sha is pilot data, not a result")
    who = {json.dumps([l["client"], l["client_version"], l["model_id"], {k: l.get(k) for k in SAME}, runner.fixed(l.get("settings"))],
                      sort_keys=True) for l in lines}
    if len(who) != 1:           # both servers were asked by the same client and the same model, with the same settings
        raise results.ResultError("one client, client version, model and settings at a time, not %s" % sorted(who))
    labels, runs = prompts(), {BEFORE: {}, AFTER: {}}
    for l in lines:
        if l["arm"] != "mcp" or l["server_version"] not in runs or l["prompt_id"] not in labels:
            raise results.ResultError("not a run of H7: %s, server %s, prompt %s" % (l["arm"], l["server_version"], l["prompt_id"]))
        of_prompt = runs[l["server_version"]].setdefault(l["prompt_id"], {})
        if l["repeat"] in of_prompt:
            raise results.ResultError("two runs %s of %s with %s" % (l["repeat"], l["prompt_id"], l["server_version"]))
        of_prompt[l["repeat"]] = None if l.get("excluded") else bool(l["tool_called"])
    due = set(range(1, (1 if lines[0]["client"] == BY_HAND else REPEATS) + 1))
    missing = sum(len(due - set(of.get(p, {}))) for of in runs.values() for p in labels)
    if missing:
        raise results.ResultError("%d runs are missing: no analysis before the last run" % missing)
    extra = sorted({r for of in runs.values() for by in of.values() for r in by} - due)
    if extra:
        raise results.ResultError("runs %s are extra: every prompt has the runs %s with both servers" % (extra, sorted(due)))
    return runs


def called(by_repeat, tie):
    """One yes or no from the runs of a prompt; `tie` if they are split evenly, or if none counts."""
    counted = [c for c in by_repeat.values() if c is not None]
    yes = 2 * sum(counted) - len(counted)
    return tie if yes == 0 else yes > 0


def mcnemar(pairs):
    """[(called with 1.0, called with 1.1)]: the changes in each direction, and the exact one-sided p of "not more with 1.1"."""
    gained, lost = sum(b and not a for a, b in pairs), sum(a and not b for a, b in pairs)
    p = float(stats.binom.sf(gained - 1, gained + lost, 0.5)) if gained + lost else 1.0
    return {"gained": gained, "lost": lost, "p": p, "passed": p < ALPHA}


def rate(runs, ids):
    """The share of the runs of these prompts in which UnBBayes was called."""
    counted = [c for i in ids for c in runs[i].values() if c is not None]
    return sum(counted) / len(counted) if counted else None


def cut_as_calls(lines):
    """The lines with every run that was cut short, or whose call couldn't be read, as a run with a call."""
    return [dict(l, tool_called=True) if l.get("failure") else l for l in lines]


def of_each_server(lines, field):
    """{server: the different values of a field, sorted}; a line without it, such as an excluded run, says nothing."""
    return {s: sorted({l[field] for l in lines if l["server_version"] == s and l.get(field)}) for s in (BEFORE, AFTER)}


def report(lines):
    """H7 for one client with one model."""
    runs, labels = checked(lines), prompts()
    served = of_each_server(lines, "served_model")
    if served[BEFORE] != served[AFTER]:
        raise results.ResultError("the two servers were asked by different models: %s" % served)
    strict = checked(cut_as_calls(lines))
    use, not_use = ([i for i, l in labels.items() if l == label] for label in ("should-use", "should-not-use"))
    test = mcnemar([(called(runs[BEFORE][i], True), called(runs[AFTER][i], False)) for i in use])
    # a reply cut short with 1.0.0 counts as not called there, which can look like a gain: the test has to pass without such gains too
    careful = mcnemar([(called(strict[BEFORE][i], True), called(runs[AFTER][i], False)) for i in use])
    false, most_false = rate(runs[AFTER], not_use), rate(strict[AFTER], not_use)
    prompts_called = sum(called(runs[AFTER][i], True) for i in not_use)
    repeats = sorted({r for of in runs.values() for by in of.values() for r in by})
    before = sum(called(runs[BEFORE][i], True) for i in use)
    room = len(use) - before >= FEWEST_CHANGES
    more = test["passed"] and careful["passed"]
    verdict = ("shown" if more else "no room to show it" if not room
               else "too few changes" if test["gained"] + test["lost"] < FEWEST_CHANGES else "not shown")
    known = KNOWN.get((lines[0]["client"], lines[0]["model_id"]))
    low = false is not None and most_false <= MOST_FALSE            # most_false is never below false
    return {"should-use": dict(test, prompts=len(use), called_with_before=before, five_gains_possible=room, verdict=verdict,
                               if_cut_short_with_before_were_calls=careful),
            "should-not-use": {"false_call_rate": false, "false_call_rate_with_cut_short_as_calls": most_false, "at_most_10_percent": low, "prompts_called": prompts_called,
                               "wilson95": analysis_h4.wilson(prompts_called, len(not_use))},
            "h7_holds": more and low,
            "statement": STATEMENT if more and low else None,
            "call_rate": {s: rate(runs[s], use) for s in runs}, "false_call_rate_before": rate(runs[BEFORE], not_use),
            "by_repeat": {r: mcnemar([(runs[BEFORE][i][r], runs[AFTER][i][r]) for i in use
                                      if None not in (runs[BEFORE][i].get(r), runs[AFTER][i].get(r))]) for r in repeats},
            "cut_short": {s: dict(collections.Counter(l["failure"] for l in lines if l["server_version"] == s and l.get("failure")))
                          for s in runs},
            "served_model": served, "access_dates": of_each_server(lines, "access_date"),
            "excluded_runs": {s: sum(c is None for by in of.values() for c in by.values()) for s, of in runs.items()},
            "known_before_the_freeze": None if known is None else KNOWN_SAYS % (known, len(use), BEFORE),
            "by_hand": lines[0]["client"] == BY_HAND}
