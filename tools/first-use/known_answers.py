#!/usr/bin/env python3
"""Known-answer checks for the first-use run (#1850).

The first-use run (first-use.sh) installs each plug-in the way a user does and runs one tutorial scenario on it.
That shows the plug-in installs, starts and gets through its tutorial, not that it gives the right answer. This
script reads what a scenario printed (capture.sh's SCENARIO_LOG) and compares it with the values pinned in
expected.txt, the same way for every plug-in. A wrong answer exits 1, so the run fails.

Scenario lines it understands:
    edge <origin> -> <destination> [(dashed)] [(undirected)]     learned arcs (LearningTutorial)
    marginals <when>: <node> <state>=<percent>% ...              node probabilities (LearningTutorial)
    ssbn <node> <state>=<percent>                                 SSBN probabilities (Prowl2Tutorial)

expected.txt: one check per line, '#' starts a comment, fields separated by spaces:
    <row> edge <origin>-><destination>
    <row> value <key> <expected percent> <tolerance in percentage points>
where <key> is  <when>|<node>|<state>  for marginals (spaces in <when> written as _) or  ssbn|<node>|<state>.

Usage: known_answers.py <expected.txt> <row> <scenario log>
"""
import re
import sys

EDGE = re.compile(r"^edge (\S+) -> (\S+)")
MARGINALS = re.compile(r"^marginals (.+?): (\S+) (.*)$")
STATE = re.compile(r"(\S+)=(-?[0-9.]+)%?")
SSBN = re.compile(r"^ssbn (\S+) (\S+)=(-?[0-9.]+)$")


def parse(lines):
    """Returns (edges, values): a set of 'a->b' and a dict key -> percent, from a scenario's output."""
    edges, values = set(), {}
    for line in lines:
        line = line.rstrip("\n")
        m = EDGE.match(line)
        if m:
            edges.add("%s->%s" % (m.group(1), m.group(2)))
            continue
        m = SSBN.match(line)
        if m:
            values["ssbn|%s|%s" % (m.group(1), m.group(2))] = float(m.group(3))
            continue
        m = MARGINALS.match(line)
        if m:
            when = m.group(1).replace(" ", "_")
            for state, pct in STATE.findall(m.group(3)):
                values["%s|%s|%s" % (when, m.group(2), state)] = float(pct)
    return edges, values


def check(expected_lines, row, log_lines):
    """Returns (checked, failures): how many expected lines of this row were compared, and one message per miss."""
    edges, values = parse(log_lines)
    checked, failures = 0, []
    for raw in expected_lines:
        line = raw.split("#", 1)[0].strip()
        if not line:
            continue
        f = line.split()
        if f[0] != row:
            continue
        checked += 1
        if f[1] == "edge":
            if f[2] not in edges:
                failures.append("%s: expected arc %s, learned %s" % (row, f[2], sorted(edges)))
        elif f[1] == "value":
            key, want, tol = f[2], float(f[3]), float(f[4])
            got = values.get(key)
            if got is None:
                failures.append("%s: no value printed for %s" % (row, key))
            elif abs(got - want) > tol:
                failures.append("%s: %s is %.2f, expected %.2f +/- %.2f" % (row, key, got, want, tol))
        else:
            failures.append("%s: unknown check kind %r" % (row, f[1]))
    return checked, failures


def main(argv):
    if len(argv) != 4:
        print(__doc__)
        return 2
    with open(argv[1]) as f:
        expected = f.readlines()
    with open(argv[3]) as f:
        log = f.readlines()
    checked, failures = check(expected, argv[2], log)
    if checked == 0:
        print("%s: KNOWN-ANSWER FAIL: no expected values for this row in %s" % (argv[2], argv[1]))
        return 1
    for message in failures:
        print("KNOWN-ANSWER FAIL: " + message)
    if failures:
        return 1
    print("%s: known answers OK (%d checks)" % (argv[2], checked))
    return 0


if __name__ == "__main__":
    sys.exit(main(sys.argv))
