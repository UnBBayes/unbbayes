#!/usr/bin/env python3
"""The gate before any run (commit D). Run with:  python3 -I harness/validate.py

1. every item's reference script, through the matching harness, against references/tables.json (1e-6 per cell, PROTOCOL §10);
2. the two worked examples of prompts/examples.md, through both harnesses, against tables computed here by
   hand from the numbers in their descriptions;
3. broken scripts through both harnesses: each must give ok=false with a diagnostic;
4. harness/validation.json: the result per item and language, the counts, the commit and the source hashes.

Exit status 0 only if every check passes (a reference script that fails in the real compiler is recorded
as a finding, not hidden: it makes the exit status 1 but the file is still written).
"""
import hashlib
import importlib.util
import itertools
import json
import os
import re
import struct
import subprocess
import sys
import tempfile

HERE = os.path.dirname(os.path.abspath(__file__))
BASE = os.path.dirname(HERE)
TOL = 1e-6  # PROTOCOL §10, deviation 1: today's compiler stores 32-bit floats
sys.dont_write_bytecode = True


def load(path):
    with open(path, encoding="utf-8") as f:
        return json.load(f)


def load_module(name, path):
    spec = importlib.util.spec_from_file_location(name, path)
    mod = importlib.util.module_from_spec(spec)
    spec.loader.exec_module(mod)
    return mod


STRUCT = load_module("make_items_structured", os.path.join(HERE, "make_items_structured.py"))


# ---------------------------------------------------------------- running the harnesses

def run_today(inputs):
    """harness/today/run.sh on a JSON array of inputs; returns the array of answers."""
    with tempfile.TemporaryDirectory() as d:
        p = os.path.join(d, "in.json")
        with open(p, "w", encoding="utf-8") as f:
            json.dump(inputs, f)
        r = subprocess.run(["sh", os.path.join(HERE, "today", "run.sh"), p], capture_output=True, text=True)
    if r.returncode != 0 or not r.stdout.strip():
        raise RuntimeError("today harness failed (exit %s): %s" % (r.returncode, r.stderr[-2000:]))
    return json.loads(r.stdout.strip().splitlines()[-1])


def run_lpd2(inputs):
    with tempfile.TemporaryDirectory() as d:
        p = os.path.join(d, "in.json")
        with open(p, "w", encoding="utf-8") as f:
            json.dump(inputs, f)
        r = subprocess.run([sys.executable, "-I", os.path.join(HERE, "lpd2", "lpd2.py"), p],
                           capture_output=True, text=True)
    if r.returncode != 0 or not r.stdout.strip():
        raise RuntimeError("lpd2 harness failed (exit %s): %s" % (r.returncode, r.stderr[-2000:]))
    return json.loads(r.stdout)


RUNNERS = {"today": run_today, "lpd2": run_lpd2}


# ---------------------------------------------------------------- comparing tables

def float32(x):
    return struct.unpack(">f", struct.pack(">f", x))[0]


def ulps(a, b):
    """Distance between the float32 values nearest to a and b, in float32 steps (both non-negative)."""
    ia = struct.unpack(">i", struct.pack(">f", float32(a)))[0]
    ib = struct.unpack(">i", struct.pack(">f", float32(b)))[0]
    return abs(ia - ib)


def compare(answer, rows, states):
    """Returns (status, max_abs_diff, detail)."""
    if not answer.get("ok"):
        return "error", None, "stage %s: %s" % (answer.get("stage"), answer.get("diagnostics"))
    got = answer["rows"]
    if len(got) != len(rows):
        return "mismatch", None, "%d rows, expected %d" % (len(got), len(rows))
    worst = 0.0
    where = None
    worst_ulps = 0
    for k, (g, e) in enumerate(zip(got, rows)):
        if g["parents"] != e["parents"]:
            return "mismatch", None, "row %d: parents %s, expected %s" % (k, g["parents"], e["parents"])
        for s in states:
            d = abs(g["dist"][s] - e["dist"][s])
            worst_ulps = max(worst_ulps, ulps(g["dist"][s], e["dist"][s]))
            if d > worst:
                worst, where = d, (k, s)
    status = "match" if worst <= TOL else "mismatch"
    compare.last_ulps = worst_ulps
    return status, worst, (None if status == "match" else "row %d state %s differs by %.3g" % (where[0], where[1], worst))


def mk_input(structured, script):
    d = dict(structured)
    d["script"] = script
    return d


# ---------------------------------------------------------------- 1. reference scripts

def check_references():
    structured = load(os.path.join(HERE, "items_structured.json"))
    # the structured file must be exactly what the script derives from the items
    items = load(os.path.join(BASE, "items", "descriptions.json"))
    fresh = {it["id"]: STRUCT.parse_context(it["context"]) for it in items}
    if fresh != structured:
        raise RuntimeError("items_structured.json is not what make_items_structured.py derives; rerun it")
    tables = load(os.path.join(BASE, "references", "tables.json"))
    scripts = {"today": load(os.path.join(BASE, "references", "scripts_today.json")),
               "lpd2": load(os.path.join(BASE, "references", "scripts_lpd2.json"))}
    result = {"today": {}, "lpd2": {}}
    for lang in ("today", "lpd2"):
        todo = [i for i in structured if scripts[lang].get(i) is not None]
        for i in structured:
            if scripts[lang].get(i) is None:
                result[lang][i] = {"status": "skipped", "reason": "no reference script in this language"}
        answers = RUNNERS[lang]([mk_input(structured[i], scripts[lang][i]) for i in todo])
        for i, a in zip(todo, answers):
            # the structure the harness was given must agree with the table's own header
            t = tables[i]
            assert [v for v in t["child_states"]] == structured[i]["child"]["states"], i
            assert t["n_rows"] == len(t["rows"]), i
            status, worst, detail = compare(a, t["rows"], t["child_states"])
            entry = {"status": status, "max_abs_diff": worst, "rows": len(t["rows"])}
            if worst is not None:
                entry["max_float32_ulps"] = compare.last_ulps
            if detail:
                entry["detail"] = detail
            if not a.get("ok"):
                entry["stage"] = a.get("stage")
                entry["diagnostics"] = a.get("diagnostics")
            if a.get("ok") and a.get("extra_states"):
                entry["extra_states"] = a["extra_states"]
                entry["extra_state_max_mass"] = a["extra_state_max_mass"]
            result[lang][i] = entry
    return result


# ---------------------------------------------------------------- 2. worked examples

def parse_examples():
    text = open(os.path.join(BASE, "prompts", "examples.md"), encoding="utf-8").read()
    out = []
    for block in re.split(r"\n## Example ", text)[1:]:
        ctx = re.search(r"Context:\n(.*?)\n\nDescription:", block, re.S).group(1)
        fences = re.findall(r"```\n(.*?)```", block, re.S)
        # fences: today's script, LPD 2 script (the headings name them)
        assert len(fences) == 2, "expected two scripts per example"
        assert block.index("Today's script") < block.index("LPD 2 (draft 0)")
        out.append({"context": ctx, "today": fences[0], "lpd2": fences[1]})
    assert len(out) == 2
    return out


def by_hand():
    """The tables the two example descriptions state, computed from their numbers."""
    # Example 1: BridgeClosed(Bridge1); HighWind(Station1), HighWind(Station2), states true, false.
    # "closed with probability 0.7 if at least one wind station reports high wind ... 0.05 if none".
    ex1 = []
    for w1, w2 in itertools.product(["true", "false"], repeat=2):
        p = 0.7 if "true" in (w1, w2) else 0.05
        ex1.append({"parents": [w1, w2], "dist": {"true": p, "false": 1 - p}})
    # Example 2: LibraryBusy(Library1), states Quiet, Busy; Reserved(Room1..3).
    # ">= 2 reserved: Busy 0.8; exactly one: 0.3; none: 0.1".
    ex2 = []
    for r in itertools.product(["true", "false"], repeat=3):
        n = r.count("true")
        b = 0.8 if n >= 2 else (0.3 if n == 1 else 0.1)
        ex2.append({"parents": list(r), "dist": {"Quiet": 1 - b, "Busy": b}})
    return [(ex1, ["true", "false"]), (ex2, ["Quiet", "Busy"])]


def check_examples():
    exs = parse_examples()
    hand = by_hand()
    result = {"today": [], "lpd2": []}
    for lang in ("today", "lpd2"):
        inputs = []
        for e in exs:
            s = STRUCT.parse_context(e["context"])
            inputs.append(mk_input(s, e[lang]))
        answers = RUNNERS[lang](inputs)
        for k, (a, (rows, states)) in enumerate(zip(answers, hand)):
            status, worst, detail = compare(a, rows, states)
            entry = {"example": k + 1, "status": status, "max_abs_diff": worst}
            if detail:
                entry["detail"] = detail
            result[lang].append(entry)
    return result


# ---------------------------------------------------------------- 3. broken scripts

BROKEN = {
    # item r6-01: child SepsisRisk (Low, Elevated, High), parent LabAbnormal(t) over three tests
    "today": [
        ("missing else branch",
         "if any t have ( LabAbnormal = true ) [ Low = 0.1, Elevated = 0.3, High = 0.6 ]"),
        ("unknown parent in the condition",
         "if any t have ( LabNormal = true ) [ Low = 0.1, Elevated = 0.3, High = 0.6 ]\n"
         "else [ Low = 0.9, Elevated = 0.08, High = 0.02 ]"),
        ("unclosed bracket",
         "if any t have ( LabAbnormal = true ) [ Low = 0.1, Elevated = 0.3, High = 0.6\n"
         "else [ Low = 0.9, Elevated = 0.08, High = 0.02 ]"),
        ("probabilities that do not add up",
         "if any t have ( LabAbnormal = true ) [ Low = 0.1, Elevated = 0.3, High = 0.5 ]\n"
         "else [ Low = 0.9, Elevated = 0.08, High = 0.02 ]"),
        ("two operators in one expression",
         "if any t have ( LabAbnormal = true ) [ Low = 0.1 + 0.2 + 0.3, Elevated = 0.3, High = 0.1 ]\n"
         "else [ Low = 0.9, Elevated = 0.08, High = 0.02 ]"),
    ],
    "lpd2": [
        ("missing otherwise",
         "case\n  any { t in Test where LabAbnormal(t) = true } -> { Low: 0.1, Elevated: 0.3, High: 0.6 }",
         "parse"),
        ("unknown state",
         "case\n  any { t in Test where LabAbnormal(t) = true } -> { Low: 0.1, Elevated: 0.3, Severe: 0.6 }\n"
         "  otherwise -> { Low: 0.9, Elevated: 0.08, High: 0.02 }", "compile"),
        ("table that does not sum to 1",
         "case\n  any { t in Test where LabAbnormal(t) = true } -> { Low: 0.1, Elevated: 0.3, High: 0.5 }\n"
         "  otherwise -> { Low: 0.9, Elevated: 0.08, High: 0.02 }", "compile"),
        ("unknown parent",
         "case\n  any { t in Test where LabNormal(t) = true } -> { Low: 0.1, Elevated: 0.3, High: 0.6 }\n"
         "  otherwise -> { Low: 0.9, Elevated: 0.08, High: 0.02 }", "compile"),
        ("bad character",
         "case\n  any { t in Test where LabAbnormal(t) == true } -> { Low: 0.1, Elevated: 0.3, High: 0.6 }\n"
         "  otherwise -> { Low: 0.9, Elevated: 0.08, High: 0.02 }", "parse"),
        ("min over an empty range at run time",
         "case\n  min { LabAbnormal(t) for t in Test where LabAbnormal(t) = true and LabAbnormal(t) = false } >= true"
         " -> { Low: 1 }\n  otherwise -> { Low: 0.9, Elevated: 0.08, High: 0.02 }", "eval"),
    ],
}


def check_broken():
    structured = load(os.path.join(HERE, "items_structured.json"))["r6-01"]
    result = {"today": [], "lpd2": []}
    for lang in ("today", "lpd2"):
        cases = BROKEN[lang]
        answers = RUNNERS[lang]([mk_input(structured, c[1]) for c in cases])
        for c, a in zip(cases, answers):
            ok = (a.get("ok") is False and bool(a.get("diagnostics")) and a.get("stage") in ("parse", "compile", "eval"))
            want = c[2] if len(c) > 2 else None
            if want and a.get("stage") != want:
                ok = False
            result[lang].append({"case": c[0], "passed": ok, "stage": a.get("stage"),
                                 "diagnostics": a.get("diagnostics"), "expected_stage": want})
    return result


# ---------------------------------------------------------------- 4. the report

def git(*args):
    r = subprocess.run(["git", "-C", BASE] + list(args), capture_output=True, text=True)
    return r.stdout.strip()


def source_hashes():
    out = {}
    for rel in ["lpd2/lpd2.py", "today/src/R6Today.java", "today/run.sh", "today/build.sh", "validate.py",
                "make_items_structured.py", "make_input.py", "items_structured.json"]:
        with open(os.path.join(HERE, rel), "rb") as f:
            out[rel] = hashlib.sha256(f.read()).hexdigest()
    return out


def main():
    refs = check_references()
    exs = check_examples()
    broken = check_broken()
    counts = {}
    for lang in ("today", "lpd2"):
        r = refs[lang]
        counts[lang] = {
            "reference_scripts": sum(1 for v in r.values() if v["status"] != "skipped"),
            "match_tol": sum(1 for v in r.values() if v["status"] == "match"),
            "mismatch": sum(1 for v in r.values() if v["status"] == "mismatch"),
            "match_float32_exact": sum(1 for v in r.values() if v.get("max_float32_ulps") == 0),
            "mismatch_all_within_1e-7": all(v["max_abs_diff"] <= 1e-7 for v in r.values() if v["status"] == "mismatch"),
            "max_abs_diff_over_items": max([v["max_abs_diff"] for v in r.values() if v.get("max_abs_diff") is not None] or [0]),
            "max_float32_ulps_over_items": max([v.get("max_float32_ulps", 0) for v in r.values()] or [0]),
            "compiler_error": sum(1 for v in r.values() if v["status"] == "error"),
            "skipped": sum(1 for v in r.values() if v["status"] == "skipped"),
            "examples_pass": sum(1 for e in exs[lang] if e["status"] == "match"),
            "examples": len(exs[lang]),
            "broken_rejected": sum(1 for b in broken[lang] if b["passed"]),
            "broken": len(broken[lang]),
        }
    report = {
        "tolerance_per_cell": TOL,
        "base_commit": git("rev-parse", "HEAD"),
        "tree_dirty_at_run": bool(git("status", "--porcelain", "--", "mcp/eval/r6-lpd-authoring/harness")),
        "source_sha256": source_hashes(),
        "counts": counts,
        "references": refs,
        "examples": exs,
        "broken_scripts": broken,
    }
    with open(os.path.join(HERE, "validation.json"), "w", encoding="utf-8") as f:
        json.dump(report, f, indent=1)
        f.write("\n")
    all_pass = True
    for lang, c in counts.items():
        print("%-6s references %d/%d match at %.0e (mismatch %d, error %d, skipped %d); examples %d/%d; broken rejected %d/%d" % (
            lang, c["match_tol"], c["reference_scripts"], TOL, c["mismatch"], c["compiler_error"], c["skipped"],
            c["examples_pass"], c["examples"], c["broken_rejected"], c["broken"]))
        all_pass &= (c["match_tol"] == c["reference_scripts"] and c["examples_pass"] == c["examples"]
                     and c["broken_rejected"] == c["broken"])
    print("ALL CHECKS PASS" if all_pass else "SOME CHECKS FAILED (see validation.json)")
    return 0 if all_pass else 1


if __name__ == "__main__":
    sys.exit(main())
