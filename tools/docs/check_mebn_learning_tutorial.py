#!/usr/bin/env python3
"""Follow the MEBN Learning tutorial without a window, and check every result it shows (#2721).

It runs the page's own ``sh`` blocks, in order and in one shell, from an empty folder: the clone of the release's tag,
``setup-java``, the run and the two questions. Then it reads the numbers off the English and the Portuguese page and
compares each with the files that run wrote. A number that differs is named, with the page's value and the run's.

    python3 tools/docs/check_mebn_learning_tutorial.py [--work DIR]

It needs git, uv, Java and the network, and takes about a minute. The nightly job is mebn-learning-tutorial.yml.
"""

from __future__ import annotations

import argparse
import json
import os
import re
import subprocess
import sys
import tempfile
from pathlib import Path

REPO = Path(__file__).resolve().parents[2]
PAGES = {
    "en": REPO / "docs" / "tutorials" / "mebn-learning-headless.md",
    "pt": REPO / "docs" / "pt" / "mebn-learning-sem-janela.md",
}
RUN = "vi-run"
# What the pages call each status of an arc in report.json.
STATUS = {
    "en": {"in both": "in_both", "another path": "other_path", "missing": "missing", "added": "added"},
    "pt": {"nos dois": "in_both", "outro caminho": "other_path", "faltando": "missing", "a mais": "added"},
}
BLOCK = re.compile(r"^```(\S*)([^\n]*)\n(.*?)^```$", re.MULTILINE | re.DOTALL)
NUMBER = r"\d+(?:\.\d+)?"


# --- the page ------------------------------------------------------------------------------------------------------


def blocks(page: str) -> list[tuple[str, str | None]]:
    """The page's ``sh`` blocks in order, each with the output the page shows right after it, if any."""
    out: list[tuple[str, str | None]] = []
    for language, title, body in BLOCK.findall(page):
        if language == "sh":
            out.append((body, None))
        elif language == "text" and "Output" in title and out:
            out[-1] = (out[-1][0], body)
    return out


def section(page: str, number: int) -> str:
    m = re.search(rf"^## {number}\. .*?(?=^## |\Z)", page, re.MULTILINE | re.DOTALL)
    return m.group() if m else ""


def tables(text: str) -> list[list[list[str]]]:
    """The rows of each Markdown table, without its heading."""
    found = re.findall(r"(?:^\|.*\|\n)+", text, re.MULTILINE)
    return [[[c.strip() for c in row.strip("|").split("|")] for row in t.splitlines()[2:]] for t in found]


# --- comparing -----------------------------------------------------------------------------------------------------


def agrees(shown: str, value: float) -> bool:
    """Whether ``value``, rounded to as many decimals as the page shows, is what the page shows. The engine's numbers
    are single precision, so one that lies on the edge between two roundings may go either way."""
    decimals = len(shown.partition(".")[2])
    return abs(float(shown) - value) <= 0.5 * 10**-decimals + 1e-6


class Check:
    """Collects what differs on one page, and counts what was compared, so that a check of nothing is seen."""

    def __init__(self, name: str):
        self.name, self.compared, self.problems = name, 0, []

    def same(self, what: str, shown, run) -> None:
        self.compared += 1
        if shown != run:
            self.problems.append(f"{self.name}: {what}: the page shows {shown}, the run gives {run}")

    def numbers(self, what: str, shown: list[str], run: list[float]) -> None:
        self.compared += 1
        if len(shown) != len(run) or not all(map(agrees, shown, run)):
            got = ", ".join(f"{v:.6g}" for v in run)
            self.problems.append(f"{self.name}: {what}: the page shows {', '.join(shown) or 'nothing'}, the run gives {got}")


def check_page(name: str, language: str, page: str, printed: list[str], run: Path) -> Check:
    """Compare everything the page shows with ``printed``, what each block wrote to standard output, and the run folder."""
    c = Check(name)
    for k, ((_, shown), got) in enumerate(zip(blocks(page), printed), 1):
        if shown is not None:
            c.same(f"the output of command block {k}", shown.strip(), got.strip())

    if language == "pt":  # a decimal comma
        page = re.sub(r"(?<=\d),(?=\d)", ".", page)
    record = json.loads((run / "run.json").read_text(encoding="utf-8"))
    report = json.loads((run / "report.json").read_text(encoding="utf-8"))

    sample = next((r[1] for t in tables(section(page, 2)) for r in t if r[0] == "sample"), "")
    c.same(
        "step 2, the ground nodes and how many were drawn",
        re.findall(r"\d+", sample),
        [str(record["sample"][k]) for k in ("ground_nodes", "sampled_nodes")],
    )

    three = section(page, 3)
    found = tables(three)
    c.same("step 3, the number of tables", len(found), 3)
    if len(found) == 3:
        _structure(c, language, found[0], report["structure"])
        _parameters(c, found[1], report["parameters"])
        _questions(c, found[2], report["queries"])
    effort = re.search(r"^.*(?:repair effort|esforço de reparo).*$", three, re.MULTILINE)
    c.same(
        "step 3, the repair effort",
        re.findall(r"\d+", effort.group()) if effort else [],
        [str(report["structure"]["repair_effort"][k]) for k in ("distance", "reference_size")],
    )

    percent = re.findall(rf"({NUMBER}) %", section(page, 4))
    terrain, weather = (_probabilities(run / f) for f in ("terrain.json", "terrain-weather.json"))
    c.numbers("step 4, terrain.json in %", percent[:3], [100 * p for p in terrain])
    # the text gives Road, then the one number that OffRoad and VeryRough share
    c.numbers("step 4, terrain-weather.json in %", percent[3:], [100 * weather[1], 100 * weather[0]])
    c.numbers("step 4, terrain-weather.json in %, VeryRough", percent[4:], [100 * weather[2]])
    return c


def _structure(c: Check, language: str, rows: list[list[str]], structure: dict) -> None:
    shown = {(child, parent): STATUS[language].get(s.partition(" (")[0], s) for child, parent, s in rows}
    run = {(a["child"], a["parent"]): a["status"] for a in structure["arcs"]}
    for child, parent in sorted(shown.keys() | run.keys()):
        c.same(f"step 3, the arc {parent} -> {child}", shown.get((child, parent)), run.get((child, parent)))
    # an arc by another path also shows the steps of both paths: "(2 steps in the learned MTheory, 1 in the original)"
    steps = {(child, parent): re.findall(r"\d+", s) for child, parent, s in rows}
    for a in structure["arcs"]:
        if a["status"] == "other_path":
            both = [a["learned_path"].removeprefix("steps:"), a["path"].removeprefix("steps:")]
            c.same(f"step 3, the steps of {a['parent']} -> {a['child']}", steps.get((a["child"], a["parent"])), both)


def _parameters(c: Check, rows: list[list[str]], parameters: dict) -> None:
    run = {k: p for k, p in parameters.items() if p.get("tv_mean") is not None}
    c.same("step 3, the attributes with a distance", sorted(r[0] for r in rows), sorted(run))
    for name, nodes, tv in rows:
        if name in run:
            c.same(f"step 3, ground nodes of {name}", nodes, str(run[name]["ground_nodes"]))
            c.numbers(f"step 3, mean TV of {name}", [tv], [run[name]["tv_mean"]])


def _questions(c: Check, rows: list[list[str]], queries: dict) -> None:
    run = {f"{q['question']['node']}({', '.join(q['question']['arguments'])})": q for q in queries.values()}
    c.same("step 3, the questions", sorted(r[0].partition(":")[0] for r in rows), sorted(run))
    for question, original, learned, tv in rows:
        name, _, states = question.partition(":")
        if name not in run:
            continue
        q = run[name]
        if states:
            c.same(f"step 3, the states of {name}", states.strip().split(", "), q["original"].get("states"))
        for side, shown in (("original", original), ("learned", learned)):
            if "error" in q[side]:
                c.same(f"step 3, the {side} answer of {name}", shown, q[side]["error"]["code"])
            else:
                c.numbers(f"step 3, the {side} answer of {name}", re.findall(NUMBER, shown), q[side]["marginals"])
        if "tv" in q:
            c.numbers(f"step 3, TV of {name}", re.findall(NUMBER, tv), [q["tv"]])
        else:
            c.same(f"step 3, TV of {name}", tv, "-")


def _probabilities(answer: Path) -> list[float]:
    return json.loads(answer.read_text(encoding="utf-8"))["queries"][0]["probabilities"]


# --- following the page --------------------------------------------------------------------------------------------


def follow(commands: list[str], work: Path) -> tuple[list[str], Path]:
    """Run the blocks in one shell, in ``work/reader``, stopping at the first command that fails. What each block
    wrote to standard output, and the run folder."""
    reader, notes = work / "reader", work / "notes"
    reader.mkdir()
    notes.mkdir()
    lines = ["set -euo pipefail"]
    for k, body in enumerate(commands):
        lines += [f'exec > "$NOTES/{k}.txt"', body]
    lines.append('pwd > "$NOTES/folder.txt"')
    script = work / "page.sh"
    script.write_text("\n".join(lines) + "\n", encoding="utf-8")
    done = subprocess.run(["bash", str(script)], cwd=reader, env={**os.environ, "NOTES": str(notes)}, check=False)
    if done.returncode != 0:
        last = max((int(p.stem) for p in notes.glob("*.txt") if p.stem.isdigit()), default=0)
        raise SystemExit(f"command block {last + 1} of the page failed (exit {done.returncode}):\n{commands[last]}")
    printed = [(notes / f"{k}.txt").read_text(encoding="utf-8") for k in range(len(commands))]
    return printed, Path((notes / "folder.txt").read_text(encoding="utf-8").strip()) / RUN


def main(argv: list[str] | None = None) -> int:
    p = argparse.ArgumentParser(description="Follow the MEBN Learning tutorial and check every result it shows.")
    p.add_argument("--work", type=Path, help="an empty folder to work in, kept afterwards (default: a temporary one)")
    args = p.parse_args(argv)
    pages = {language: path.read_text(encoding="utf-8") for language, path in PAGES.items()}
    commands = {language: [body for body, _ in blocks(page)] for language, page in pages.items()}
    if not commands["en"] or commands["en"] != commands["pt"]:
        print("the English and the Portuguese page don't have the same commands", file=sys.stderr)
        return 1
    with tempfile.TemporaryDirectory() as tmp:
        work = args.work or Path(tmp)
        work.mkdir(parents=True, exist_ok=True)
        printed, run = follow(commands["en"], work.resolve())
        checks = [check_page(PAGES[k].name, k, page, printed, run) for k, page in pages.items()]
    for c in checks:
        print(f"{c.name}: {c.compared} results compared, {len(c.problems)} differ")
    problems = [x for c in checks for x in c.problems]
    print("\n".join(problems), file=sys.stderr, end="\n" if problems else "")
    return 1 if problems else 0


if __name__ == "__main__":
    raise SystemExit(main())
