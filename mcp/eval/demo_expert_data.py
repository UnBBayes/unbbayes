#!/usr/bin/env python3
"""Worked example (#1010): an expert's network plus a small CSV, through the MCP tools. No model is involved.

    python3 mcp/eval/demo_expert_data.py --server ~/Applications/unbbayes-mcp     # with an unzipped download, 1.4.0 or later
    python3 mcp/eval/demo_expert_data.py                                          # with the server built in this checkout
    python3 mcp/eval/demo_expert_data.py --write-files                            # makes the two files the pages offer again

The deliveries are made up: TRUE_TABLES below draws them, so the right answers are known. The expert (expert.net) has the
right arcs and wrong numbers. Three ways to answer the same QUESTIONS are compared with the right answers:

  * the expert's network as it is;
  * a network learned from the data alone (learn_network, which is told the order of the causes);
  * the expert's arcs, with the numbers learned by fit_cpts, where the expert's numbers count as PRIOR_WEIGHT cases per row.

Each size of data is drawn REPEATS times and the errors are averaged, because one small sample can be lucky. A last row
has an expert who forgot an arc: more data doesn't repair that.

The script exits with 1 if UnBBayes's right answers differ from adding up every combination here, if the data and the
expert together aren't better than each alone while there is little data, or if a call or a number on the English or the
Portuguese page differs from what it just computed. CI runs it after the server's tests, so the pages can't drift from the
tools. Needs Java 17 or later and the UnBBayes Learning plug-in, which the downloads include. In a checkout, build the server
first and name the plug-in's jar in UNBBAYES_LEARNING_JAR (tools/release/mcp/fetch-learning.sh downloads it).
"""
import argparse
import itertools
import json
import os
import random
import re
import shutil
import sys
import tempfile

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, HERE)
import run_eval                                             # noqa: E402  (the small MCP client)

DOCS = os.path.join(run_eval.REPO, "docs")
FILES = os.path.join(DOCS, "assets", "mcp-tutorial", "expert-data")
PAGES = [os.path.join(DOCS, *p) for p in (("tutorials", "mcp-expert-data.md"), ("pt", "tutorial-mcp-especialista-dados.md"))]
CSV, EXPERT = "deliveries.csv", "expert.net"

# Every variable is no or yes. A table lists P(yes) for its parents' values in the order no-no, no-yes, yes-no, yes-yes.
PARENTS = {"Storm": [], "DriverShort": [], "RouteDelayed": ["Storm", "DriverShort"], "WrongAddress": [],
           "ParcelLate": ["RouteDelayed", "WrongAddress"], "Complaint": ["ParcelLate"]}
TRUE_TABLES = {"Storm": [.10], "DriverShort": [.15], "RouteDelayed": [.05, .40, .60, .85], "WrongAddress": [.04],
               "ParcelLate": [.03, .80, .55, .95], "Complaint": [.02, .35]}
EXPERT_TABLES = {"Storm": [.20], "DriverShort": [.10], "RouteDelayed": [.10, .30, .40, .70], "WrongAddress": [.10],
                 "ParcelLate": [.05, .60, .70, .90], "Complaint": [.05, .20]}
# The expert who forgot that a missing driver delays the route.
FORGOT_PARENTS = dict(PARENTS, RouteDelayed=["Storm"])
FORGOT_TABLES = dict(EXPERT_TABLES, RouteDelayed=[.10, .40])

QUESTIONS = [("ParcelLate", ["Storm"]), ("ParcelLate", ["DriverShort"]), ("ParcelLate", ["Storm", "DriverShort"]),
             ("Storm", ["ParcelLate"]), ("WrongAddress", ["ParcelLate"]), ("WrongAddress", ["ParcelLate", "Storm"]),
             ("ParcelLate", ["Complaint"]), ("Complaint", ["Storm"])]       # P(first = yes | the others = yes)
PAGE_QUESTION = 5                                           # the one that the pages ask
PRIOR_WEIGHT = 10                                           # as in the evaluation (run_eval.HYBRID_PRIOR_WEIGHT)
SIZES, REPEATS = (50, 100, 300, 1000, 5000), 20
LITTLE = 300                                                # up to here, both together must beat each alone
CSV_ROWS, CSV_SEED = 100, 1
CALLS = [("open_network", {"path": EXPERT}), ("load_data", {"path": CSV, "name": "deliveries"}),
         ("fit_cpts", {"data": "deliveries", "prior_weight": PRIOR_WEIGHT}),
         ("query", {"targets": ["WrongAddress"], "evidence": {"ParcelLate": "yes", "Storm": "yes"}})]


def draw(count, seed):
    """`count` made-up deliveries, each {variable: "no" or "yes"}, from TRUE_TABLES. The same seed gives the same ones."""
    rng, rows = random.Random(seed), []
    for _ in range(count):
        row = {}
        for name, parents in PARENTS.items():               # causes come first in PARENTS
            line = sum(2 ** i for i, p in enumerate(reversed(parents)) if row[p] == "yes")
            row[name] = "yes" if rng.random() < TRUE_TABLES[name][line] else "no"
        rows.append(row)
    return rows


def csv_text(rows):
    return "".join(",".join(line) + "\n" for line in [list(PARENTS)] + [[r[n] for n in PARENTS] for r in rows])


def by_hand(target, given):
    """The right answer without UnBBayes: adds up all 64 combinations of the six variables."""
    names, both, evidence = list(PARENTS), 0.0, 0.0
    for values in itertools.product((0, 1), repeat=len(names)):
        case, p = dict(zip(names, values)), 1.0
        for name, parents in PARENTS.items():
            yes = TRUE_TABLES[name][sum(2 ** i for i, q in enumerate(reversed(parents)) if case[q])]
            p *= yes if case[name] else 1 - yes
        if all(case[g] for g in given):
            evidence += p
            both += p if case[target] else 0
    return both / evidence


def spec(parents_of, tables):
    """The nodes for create_network."""
    nodes = []
    for name, parents in parents_of.items():
        rows = []
        for values, yes in zip(itertools.product(("no", "yes"), repeat=len(parents)), tables[name]):
            row = {"probabilities": [round(1 - yes, 6), yes]}
            if parents:
                row["given"] = dict(zip(parents, values))
            rows.append(row)
        nodes.append({"name": name, "states": ["no", "yes"], "parents": parents, "cpt": rows})
    return nodes


class Tools:
    """The MCP tools this example needs, on one running server that sees only `root`."""

    def __init__(self, root, server=None):
        self.root = root
        if server:                                          # a download finds the Learning plug-in in its own lib folder
            run_eval.JAR = os.path.join(server, "unbbayes-mcp.jar")
        try:
            self.mcp = run_eval.Mcp(root, learning=not server)
            names = {t["name"] for t in self.mcp.tools()}
        except (ValueError, KeyError, OSError):                 # no answer: java or the server's jar isn't there
            names = set()
        if not {"load_data", "learn_network", "fit_cpts"} <= names:
            raise SystemExit("No server that can learn from data at %s. Is unbbayes-mcp.jar in that folder, and is it 1.4.0 or "
                             "later?" % run_eval.JAR)

    def call(self, tool, arguments):
        result = self.mcp.call(tool, arguments)
        if not result["ok"]:
            raise RuntimeError("%s %s: %s" % (tool, json.dumps(arguments)[:200], result["error"]))
        return result["data"]

    def chance(self, target, given):
        """P(target = yes | given = yes) in the network open now."""
        posterior = self.call("query", {"targets": [target], "evidence": {g: "yes" for g in given}})["posteriors"][0]
        return posterior["probabilities"][posterior["states"].index("yes")]

    def answers(self):
        return [self.chance(*q) for q in QUESTIONS]

    def load(self, rows):
        with open(os.path.join(self.root, "sample.csv"), "w", newline="\n") as f:
            f.write(csv_text(rows))
        self.call("load_data", {"path": "sample.csv"})

    def data_alone(self, rows):
        """Learns arcs and numbers from the rows. A column with one value can't be learned from, so the answers that need
        it are None."""
        varied = [n for n in PARENTS if len({r[n] for r in rows}) == 2]
        self.call("new_network", {"name": "learned"})
        self.call("load_data", {"columns": varied, "rows": [[r[n] for n in varied] for r in rows]})
        self.call("learn_network", {"order": varied})
        return [self.chance(t, g) if set([t] + g) <= set(varied) else None for t, g in QUESTIONS]

    def together(self, rows, parents_of=PARENTS, tables=EXPERT_TABLES):
        """The arcs of the given expert, with numbers from the rows and from the expert."""
        self.call("create_network", {"name": "expert", "nodes": spec(parents_of, tables)})
        self.load(rows)
        self.call("fit_cpts", {"prior_weight": PRIOR_WEIGHT})
        return self.answers()


def off(draws, right):
    """The mean distance from the right answers, in percentage points, over all draws and the questions that got an answer.
    Leaving out the others favours data alone, the only way that leaves questions open."""
    gaps = [abs(a - r) for answers in draws for a, r in zip(answers, right) if a is not None]
    return 100 * sum(gaps) / len(gaps)


def table(tools, right):
    """({size: (expert, data alone, both)}, {size: questions without an answer from data alone}, the forgetful expert's error)."""
    tools.call("create_network", {"name": "expert", "nodes": spec(PARENTS, EXPERT_TABLES)})
    expert = off([tools.answers()], right)
    lines, unanswered = {}, {}
    for size in SIZES:
        samples = [draw(size, "%d-%d" % (size, seed)) for seed in range(REPEATS)]
        data = [tools.data_alone(rows) for rows in samples]
        lines[size] = (expert, off(data, right), off([tools.together(rows) for rows in samples], right))
        unanswered[size] = sum(answers.count(None) for answers in data)
    return lines, unanswered, off([tools.together(rows, FORGOT_PARENTS, FORGOT_TABLES) for rows in samples], right)


def on_the_files(tools):
    """The page's question on the two files: the expert's answer, data alone's, and both's by the page's calls."""
    for name in (CSV, EXPERT):
        shutil.copy(os.path.join(FILES, name), tools.root)
    question = QUESTIONS[PAGE_QUESTION]
    tools.call("open_network", {"path": EXPERT})
    expert = tools.chance(*question)
    data = tools.data_alone(draw(CSV_ROWS, CSV_SEED))[PAGE_QUESTION]
    for tool, arguments in CALLS:
        result = tools.call(tool, arguments)
    posterior = result["posteriors"][0]
    return expert, data, posterior["probabilities"][posterior["states"].index("yes")]


def numbers(line):
    """The numbers of a Markdown table row, in English (1,000 and 9.4%) or Portuguese (1.000 and 9,4%) notation."""
    found = []
    for cell in line.strip().strip("|").split("|"):
        m = re.search(r"\d[\d.,]*", cell)
        if m:
            text = m.group().rstrip(".,")
            found.append(float(re.sub(r"[.,](?=\d{3}\b)", "", text).replace(",", ".")))
    return found


def page_faults(text, expected):
    """What differs between a page and `expected`, the rows of numbers its tables must have, in order."""
    faults = []
    calls = [(t, json.loads(a)) for t, a in re.findall(r"(?m)^\[tool\] (\w+) (\{.*\})$", text)]
    if calls != CALLS:
        faults.append("its calls are not the ones that were run")
    rows = [numbers(l) for l in text.splitlines() if l.startswith("|") and "<!-- checked -->" in l]
    if len(rows) != len(expected):
        return faults + ["it has %d checked rows, not %d" % (len(rows), len(expected))]
    for shown, right in zip(rows, expected):
        if len(shown) != len(right) or any(abs(s - r) > 0.0501 for s, r in zip(shown, right)):
            faults.append("a row says %s, but the tools say %s" % (shown, [round(r, 1) for r in right]))
    return faults


def main():
    ap = argparse.ArgumentParser(description=__doc__.split("\n")[0])
    ap.add_argument("--server", help="the folder of an unzipped download that has unbbayes-mcp.jar")
    ap.add_argument("--write-files", action="store_true", help="write the CSV and the expert's network for the pages")
    args = ap.parse_args()
    faults = []
    with tempfile.TemporaryDirectory() as root:
        tools = Tools(root, args.server and os.path.expanduser(args.server))
        try:
            if args.write_files:
                os.makedirs(FILES, exist_ok=True)
                with open(os.path.join(FILES, CSV), "w", newline="\n") as f:
                    f.write(csv_text(draw(CSV_ROWS, CSV_SEED)))
                tools.call("create_network", {"name": "Deliveries", "nodes": spec(PARENTS, EXPERT_TABLES)})
                tools.call("save_network", {"path": EXPERT})
                shutil.copy(os.path.join(root, EXPERT), FILES)
            with open(os.path.join(FILES, CSV)) as f:
                if f.read() != csv_text(draw(CSV_ROWS, CSV_SEED)):
                    faults.append("%s is not the one this script draws; run it with --write-files" % CSV)

            tools.call("create_network", {"name": "truth", "nodes": spec(PARENTS, TRUE_TABLES)})
            right = tools.answers()
            if any(abs(a - by_hand(*q)) > 1e-5 for a, q in zip(right, QUESTIONS)):
                faults.append("UnBBayes's right answers differ from adding up every combination")
            three = on_the_files(tools)
            lines, unanswered, forgot = table(tools, right)
        finally:
            tools.mcp.close()

    print("P(WrongAddress = yes | ParcelLate = yes, Storm = yes), with the page's %d deliveries\n" % CSV_ROWS)
    for name, p in zip(("right answer", "expert alone", "data alone", "both"), (right[PAGE_QUESTION],) + three):
        print("| %s | %.1f%% |" % (name, 100 * p))
    print("\nMean error over %d questions, in points; every size is the mean of %d draws\n" % (len(QUESTIONS), REPEATS))
    print("| deliveries | expert alone | data alone | both |\n|---:|---:|---:|---:|")
    for size, row in lines.items():
        print("| %d | %.1f | %.1f | %.1f |" % ((size,) + row))
        if size <= LITTLE and row[2] >= min(row[:2]):
            faults.append("with %d deliveries, both together are not better than each alone" % size)
    print("\nWith an arc forgotten and %d deliveries, both: %.1f" % (SIZES[-1], forgot))
    print("Questions that data alone could not answer, of %d: %s" % (REPEATS * len(QUESTIONS), unanswered))
    if forgot <= 2 * lines[SIZES[-1]][2]:
        faults.append("the forgotten arc no longer makes a clear difference")

    expected = [[100 * p] for p in (right[PAGE_QUESTION],) + three] + [[size] + list(row) for size, row in lines.items()] + [[lines[SIZES[-1]][2]], [forgot]]
    for page in PAGES:
        with open(page, encoding="utf-8") as f:
            faults += ["%s: %s" % (os.path.relpath(page, run_eval.REPO), fault) for fault in page_faults(f.read(), expected)]
    print("\n" + ("All checks passed." if not faults else "FAILED:\n" + "\n".join("- " + f for f in faults)))
    return 1 if faults else 0


if __name__ == "__main__":
    sys.exit(main())
