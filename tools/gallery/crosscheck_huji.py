#!/usr/bin/env python3
# Copyright (C) 2026 UnBBayes contributors. Licensed under the GNU LGPL v3 (see LICENSE.txt).
"""Cross-check bnlearn's copies of a network against the HUJI repository's original files (issue #1894).

bnlearn's networks were converted from the HUJI Bayesian network repository (Gal Elidan,
https://www.cs.huji.ac.il/w~galel/Repository/), except Child (not in HUJI) and Sachs (re-learned
from Sachs et al., 2005). Before the gallery bundles bnlearn's copies, this checks that they carry
the same tables as the originals:

- the same variables, with the same number of states each (state *names* may differ: bnlearn
  sometimes fixed spelling, so names are compared and reported, not required to match);
- the same parents, as a set;
- every probability within ``--tol`` (default 1e-6) of the original, for every parent
  combination. Parent combinations are matched by the parents' state *positions*, so a renamed
  state doesn't hide a difference, and a reordered parent list is handled.

Usage (standard library only; reads local files, downloads nothing):

    python3 -I tools/gallery/crosscheck_huji.py bnlearn/win95pts.net huji/win95pts.net

It prints one line per difference and a summary, and exits 1 if any table differs beyond the
tolerance or the structure differs. State-name differences alone don't fail the check.

Formats: bnlearn's files are Hugin ``.net`` (``node``/``potential`` blocks). HUJI's are the older
Lisp-style ``.net`` (``(var ...)`` and ``(parents X (P...) table)``), in two variants: names may
be quoted with a leading ``'``, and a table is either a flat list (no parents) or one row per
parent combination, ``((p1 p2) q1 q2 ...)``.
"""
import argparse
import itertools
import re
import sys


# ---------------------------------------------------------------- Hugin .net (bnlearn)

def parse_hugin(text):
    """{var: {"states": [...], "parents": [...], "cpt": {parent-state-index tuple: [probs]}}}.

    Hugin lists a potential's data with the first parent varying slowest and the child's states
    innermost, so the flat numbers are read off in that order.
    """
    nets = {}
    for m in re.finditer(r'node\s+(\S+)\s*\{(.*?)\}', text, re.S):
        states = re.findall(r'"([^"]*)"', re.search(r'states\s*=\s*\((.*?)\)\s*;', m.group(2), re.S).group(1))
        nets[m.group(1)] = {"states": states, "parents": [], "cpt": {}}
    for m in re.finditer(r'potential\s*\(\s*(\S+)\s*(?:\|\s*([^)]*))?\)\s*\{(.*?)\}', text, re.S):
        var, parents = m.group(1), (m.group(2) or "").split()
        data = re.search(r'data\s*=(.*?);', m.group(3), re.S).group(1)
        nums = [float(x) for x in re.findall(r'[-+]?\d*\.?\d+(?:[eE][-+]?\d+)?', data)]
        node = nets[var]
        node["parents"] = parents
        k = len(node["states"])
        combos = list(itertools.product(*[range(len(nets[p]["states"])) for p in parents]))
        if len(nums) != k * len(combos):
            raise ValueError("%s: %d numbers, expected %d" % (var, len(nums), k * len(combos)))
        for i, combo in enumerate(combos):
            node["cpt"][combo] = nums[i * k:(i + 1) * k]
    return nets


# ---------------------------------------------------------------- Lisp-style .net (HUJI)

def _tokens(text):
    for t in re.findall(r"\(|\)|[^\s()]+", text):
        yield t


def _read(tokens):
    """Nested lists from a token stream; a leading quote (') is dropped from atoms and lists."""
    out = []
    for t in tokens:
        if t == "(":
            out.append(_read(tokens))
        elif t == ")":
            return out
        elif t == "'":
            continue
        else:
            out.append(t.lstrip("'"))
    return out


def _num(s):
    try:
        return float(s)
    except ValueError:
        return None


def parse_lisp(text):
    """The same structure as :func:`parse_hugin`, from HUJI's Lisp-style file."""
    # A quote before a list, as in '(a b), comes through as a "'" glued to "(": split it off.
    forms = _read(_tokens(text.replace("'(", "(")))
    nets, tables = {}, []
    for f in forms:
        if not f or not isinstance(f, list):
            continue
        if f[0] == "var":
            nets[f[1]] = {"states": [s for s in f[2]], "parents": [], "cpt": {}}
        elif f[0] == "parents":
            tables.append(f)
    for f in tables:
        var, parents, table = f[1], list(f[2]), f[3]
        node = nets[var]
        node["parents"] = parents
        k = len(node["states"])
        if all(not isinstance(x, list) for x in table):
            nums = [_num(x) for x in table]
            combos = list(itertools.product(*[range(len(nets[p]["states"])) for p in parents]))
            for i, combo in enumerate(combos):
                node["cpt"][combo] = nums[i * k:(i + 1) * k]
        else:
            for row in table:
                key = row[0] if isinstance(row[0], list) else [row[0]]
                combo = tuple(nets[p]["states"].index(s) for p, s in zip(parents, key))
                node["cpt"][combo] = [_num(x) for x in row[1:]]
    return nets


# ---------------------------------------------------------------- comparison

def compare(ours, orig, tol):
    """(failures, notes): lists of one-line strings. failures make the check fail; notes don't."""
    fail, note = [], []
    if set(ours) != set(orig):
        fail.append("variables differ: only in bnlearn %s, only in HUJI %s"
                    % (sorted(set(ours) - set(orig)), sorted(set(orig) - set(ours))))
    worst = 0.0
    for v in sorted(set(ours) & set(orig)):
        a, b = ours[v], orig[v]
        if len(a["states"]) != len(b["states"]):
            fail.append("%s: %d states, HUJI has %d" % (v, len(a["states"]), len(b["states"])))
            continue
        if a["states"] != b["states"]:
            note.append("%s: state names %s, HUJI %s" % (v, a["states"], b["states"]))
        if set(a["parents"]) != set(b["parents"]):
            fail.append("%s: parents %s, HUJI %s" % (v, a["parents"], b["parents"]))
            continue
        # Re-key HUJI's rows into bnlearn's parent order.
        order = [b["parents"].index(p) for p in a["parents"]]
        for combo, probs in a["cpt"].items():
            theirs = b["cpt"].get(tuple(combo[order.index(i)] for i in range(len(order))))
            if theirs is None or None in theirs or len(theirs) != len(probs):
                fail.append("%s %s: no matching HUJI row" % (v, combo))
                continue
            d = max(abs(x - y) for x, y in zip(probs, theirs))
            worst = max(worst, d)
            if d > tol:
                fail.append("%s %s: max difference %.3g (bnlearn %s, HUJI %s)" % (v, combo, d, probs, theirs))
    note.append("largest table difference: %.3g (tolerance %g)" % (worst, tol))
    return fail, note


def main(argv=None):
    ap = argparse.ArgumentParser(description=__doc__.split("\n\n")[0])
    ap.add_argument("bnlearn", help="bnlearn's Hugin .net file (unpacked)")
    ap.add_argument("huji", help="HUJI's Lisp-style .net file")
    ap.add_argument("--tol", type=float, default=1e-6)
    a = ap.parse_args(argv)
    with open(a.bnlearn, encoding="utf-8", errors="replace") as f:
        ours = parse_hugin(f.read())
    with open(a.huji, encoding="utf-8", errors="replace") as f:
        orig = parse_lisp(f.read())
    fail, note = compare(ours, orig, a.tol)
    for line in fail:
        print("DIFF  " + line)
    for line in note:
        print("NOTE  " + line)
    print("%s: %d variables, %s" % (a.bnlearn, len(ours), "SAME TABLES" if not fail else "%d differences" % len(fail)))
    return 1 if fail else 0


if __name__ == "__main__":
    sys.exit(main())
