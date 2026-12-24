"""One question about one row of the user's tables, answered by UnBBayes with a learned theory (#3015): ``mebn-learning ask``.

The question carries the links of the asked row and only the rows that can change the answer (``near.py``). An answer is
either *exact* (every such row is in it) or *approximate* (the question got too large, or a limit was given, and the rows
farthest away were left out, each only when nothing that stays depends on it; the count is beside it). Either way it comes
from the calculation in logarithms on UnBBayes' network (``query --check always``). When that can't run, or the question
stays too large, there is an error with the reason and no answer.

The answer file is ``docs/ask.md``. A new command: the evaluation and ``h5.py`` don't use it.
"""

from __future__ import annotations

import json
import re
import subprocess
import tempfile
from collections.abc import Callable, Mapping
from pathlib import Path

from . import mtheory
from .dataio import read_dataset, schema_from_dict
from .near import CannotCut, Near, Node, Question, known_values

SCHEMA = "mebn-learning/answer/1"
TOO_BIG_TO_CHECK = "the network is too big for it"  # RoundTrip.whyUnchecked

# the world and the question (attribute, entity) in, the record of ``query`` out
Engine = Callable[[dict, str, str], dict]


class NoAnswer(RuntimeError):
    """The question has no answer that can be trusted; the message says why."""


def engine(theory: Path, classpath: str | None = None, java: str | None = None) -> Engine:
    """``query`` in its own JVM, with the check in logarithms always on."""

    def run(world: dict, attr: str, entity: str) -> dict:
        with tempfile.TemporaryDirectory() as tmp:
            findings, out = Path(tmp) / "findings.json", Path(tmp) / "answer.json"
            findings.write_text(json.dumps(world), encoding="utf-8")
            observe = [a for a, states in world["states"]["values"].items() if any(s is not None for s in states)]
            args = mtheory.query_args(theory, findings, [attr], [entity], out, observe)
            cmd = mtheory.java_command([*args, "--check", "always"], classpath, java)
            mtheory.find_java(java)
            done = subprocess.run(cmd, capture_output=True, text=True, check=False)
            if done.returncode == 0:
                return json.loads(out.read_text(encoding="utf-8"))["queries"][0]
        lines = [x for x in done.stderr.splitlines() if x.strip() and not x.startswith("Picked up ")]
        said = next((x for x in lines if x.startswith("error: ")), lines[-1] if lines else f"exit {done.returncode}")
        said = said.removeprefix("error: ")
        if TOO_BIG_TO_CHECK in said:
            return {"built": False, "error": said}
        if "unknown option --check" in said:
            said = mtheory.OLD_JAVA_SIDE
        raise NoAnswer(said)

    return run


def row_number(text: str, etype: str, n: int) -> int:
    """The row that ``text`` names: its number, from 0, or its entity name (``Objectx194``)."""
    m = re.fullmatch(rf"(?:(?:{re.escape(etype)}|{re.escape(mtheory.identifier(etype))})x)?([0-9]+)", text)
    if m is None or int(m[1]) >= n:
        raise ValueError(f"{etype} has no row {text!r}: give a number from 0 to {n - 1}")
    return int(m[1])


def ask(near: Near, asked: Node, known: Mapping[Node, int], run: Engine, max_rows: int | None = None) -> dict:
    """The answer to one question, as ``docs/ask.md`` describes it. Raises :class:`NoAnswer`."""
    whole = near.question(asked, known)
    near.check_exact(whole)
    question = whole
    if max_rows is not None:
        try:
            question = near.cut(whole, max_rows)
        except CannotCut as e:
            why = f"{e}. Leaving one of them out would make the answer wrong"
            raise NoAnswer(f"no answer with at most {max_rows} rows: {why}") from None
    asked_with = question
    answer = _run(near, question, run)
    if not answer["built"]:
        # too large: the rows that must stay come first, since when they don't fit nothing does; then as many as fit
        fewest = near.fewest(asked_with)
        smallest = near.cut(asked_with, fewest)
        spare = len(asked_with.rows) - fewest
        last = _run(near, smallest, run) if spare else answer
        if not last["built"]:
            link = near.largest_link(smallest)
            raise NoAnswer(
                "no answer: the question is too large"
                + (f". {link}" if link else "")
                + f". UnBBayes said: {last['error']}"
            )
        while not answer["built"] and spare > 1:
            spare //= 2
            question = near.cut(asked_with, fewest + spare)
            answer = _run(near, question, run)
        if not answer["built"]:
            question, answer = smallest, last
    return _record(near, whole, question, answer)


def _run(near: Near, question: Question, run: Engine) -> dict:
    attr, i = question.asked
    return run(near.world(question), attr, near.name(near.type_of[attr], i))


def _record(near: Near, whole: Question, question: Question, answer: dict) -> dict:
    left_out = len(whole.rows) - len(question.rows)
    return {
        "schema": SCHEMA,
        "node": question.asked[0],
        "entity": near.name(near.type_of[question.asked[0]], question.asked[1]),
        "states": answer["states"],
        "probabilities": answer["exact"],
        "calculation": "approximate" if left_out else "exact",
        "rows": {"used": len(question.rows), "left_out": left_out},
        "known": [
            {"node": a, "entity": near.name(near.type_of[a], i), "state": s}
            for (a, i), s in sorted(question.used.items())
        ],
        "warnings": [w for w in answer["warnings"] if not w.startswith("answered in double precision")],
        "context_failures": answer.get("context_failures", []),
    }


def ask_file(
    data: Path,
    theory: Path,
    node: str,
    row: str,
    out: Path,
    observe: list[str] | None = None,
    max_rows: int | None = None,
    classpath: str | None = None,
    java: str | None = None,
) -> dict:
    """``mebn-learning ask``: writes the answer to ``out``, and nothing when there is none."""
    schema, _order, skel, values = read_dataset(data)
    learned = json.loads(Path(theory).read_text(encoding="utf-8"))
    of = schema_from_dict(learned["schema"])[0]
    if (of.types, of.fks, of.attrs, of.subs) != (schema.types, schema.fks, schema.attrs, schema.subs):
        raise ValueError(f"{theory} was not learned from {data}: the tables, links or columns are not the same")
    near = Near(schema, skel, learned)
    by_name = {mtheory.identifier(a.name): a.name for a in schema.attrs}
    unknown = [a for a in [node, *(observe or [])] if mtheory.identifier(a) not in by_name]
    if unknown:
        raise ValueError(f"the tables have no {unknown[0]!r}: they have {', '.join(sorted(by_name.values()))}")
    attr = by_name[mtheory.identifier(node)]
    etype = near.type_of[attr]
    known = known_values(schema, values, None if observe is None else [by_name[mtheory.identifier(a)] for a in observe])
    asked = attr, row_number(row, etype, skel.n[etype])
    answer = ask(near, asked, known, engine(theory, classpath, java), max_rows)
    labels = Path(data) / "labels.json"  # what each state is called in the tables; 'import' writes it
    if labels.is_file():
        _label(answer, json.loads(labels.read_text(encoding="utf-8")))
    Path(out).write_text(json.dumps(answer, indent=1) + "\n", encoding="utf-8")
    return answer


def _label(answer: dict, labels: Mapping[str, list]) -> None:
    """Puts the tables' own words for the states. The engine's record is in the learner's order, state k first."""
    if answer["node"] in labels:
        answer["states"] = [str(x) for x in labels[answer["node"]]]
    for k in answer["known"]:
        if k["node"] in labels:
            k["state"] = str(labels[k["node"]][k["state"]])


def line(answer: Mapping) -> str:
    """The answer in one line, with what may not be left unsaid."""
    ps = ", ".join(f"{s} {p:.4f}" for s, p in zip(answer["states"], answer["probabilities"], strict=True))
    n = answer["rows"]["left_out"]
    how = (
        f"approximate: leaves out {n} linked row{'s' if n > 1 else ''}"
        if n
        else "calculated exactly from the learned model"
    )
    return f"{answer['node']} of {answer['entity']}: {ps} ({how})"
