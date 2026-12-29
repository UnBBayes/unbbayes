"""The same question to the original model and the learned one, in the folder of a finished ``e2e`` run (#3024):
``mebn-learning ask-both``.

It is part (c) of the comparison report for one question of the user's: the same call to both models, the same check in
logarithms and the same distance (``compare.queries``). It is asked twice: with only the links known, as in the report, and
again with the values that the run drew near the asked one. Those are the values of the asked thing and of what is linked to it
directly. Neither model has a say in that choice, so it favours neither.

The answer file is described in ``docs/ask-both.md``.
"""

from __future__ import annotations

import json
from collections.abc import Mapping
from dataclasses import replace
from pathlib import Path

from . import compare
from .progress import Cancelled

SCHEMA = "mebn-learning/ask-both/1"


def near_by(run: compare.Run, node: str, entity: str) -> list[dict]:
    """The findings of the second question: what the run drew for ``entity`` and for everything that one link joins to it,
    without the asked value itself. Only attributes that the learned model has too, or it couldn't be told. A relation that is
    false joins nothing: ``queries.json`` has those as well."""
    entities = run.mapping["entities"]
    things = {entity}
    for link in run.links or ():
        if link["state"] == "false":
            continue
        joined = [x for x in (*link["arguments"], link["state"]) if x in entities]
        if entity in joined:
            things.update(joined)
    learned = {m["resident"] for m in run.mapping["attributes"].values()}
    found = {}
    for c in run.conditionals:
        if len(c["arguments"]) == 1 and c["arguments"][0] in things and c["resident"] in learned:
            found[c["resident"], c["arguments"][0]] = c["state"]
    found.pop((node, entity), None)
    return [{"node": n, "arguments": [e], "state": s} for (n, e), s in sorted(found.items())]


def check(run: compare.Run, node: str, entity: str) -> None:
    """A question that one of the models can't be asked is refused before Java starts, in words that name what is wrong."""
    if run.links is None:
        raise compare.InputError(
            f"{run.folder / 'queries.json'}: this run is from mebn-learning 0.2.0, which didn't keep the links. "
            "Run e2e again to ask it"
        )
    type_of = {m["resident"]: attr.split(".", 1)[0] for attr, m in run.mapping["attributes"].items()}
    if node not in type_of:
        raise compare.InputError(f"the learned model has no {node}. It has: {', '.join(sorted(type_of))}")
    row = run.mapping["entities"].get(entity)
    if row is None:
        raise compare.InputError(f"the population has no {entity}")
    if row[0] != type_of[node]:
        raise compare.InputError(f"{node} is a column of {type_of[node]}, and {entity} is one of {row[0]}")
    if any(link["node"] == node and link["arguments"] == [entity] for link in run.links):
        raise compare.InputError(
            f"the population gives {node} of {entity}, so the original model would only repeat it. Ask about a value that was drawn"
        )


def _side_by_side(run: compare.Run, node: str, row: Mapping) -> dict:
    """The two answers in the original's states and their order, or for each model why it has none."""
    errors = {k: row[k]["error"] for k in ("original", "learned") if "error" in row[k]}
    if errors:
        return {"error": errors}
    if "tv" not in row:
        return {"error": {"learned": {"code": "STATE_MISMATCH", "message": "the two models have different states"}}}
    learned = compare.in_original_names(run, node, row["learned"])
    states = row["original"]["states"]
    left = {k: row[k]["left_out"] for k in ("original", "learned") if "left_out" in row[k]}
    return {
        "states": states,
        "original": row["original"]["marginals"],
        "learned": [learned[s] for s in states],
        "tv": row["tv"],
        **({"left_out": left} if left else {}),
    }


def _population(run: compare.Run) -> dict[str, list[str]]:
    """The entities that the report's questions were asked with; a run without questions has them in its mapping."""
    if run.queries:
        return run.queries[0]["entities"]
    types: dict[str, list[str]] = {}
    for name, (etype, _row) in run.mapping["entities"].items():
        types.setdefault(etype, []).append(name)
    return types


def ask(run: compare.Run, node: str, entity: str, runner: compare.Runner) -> dict:
    values = near_by(run, node, entity)
    question = {"node": node, "arguments": [entity]}
    whole = {"entities": _population(run), "question": question}
    asked = [{"id": "links", "findings": [], **whole}]
    if values:
        asked.append({"id": "values", "findings": values, **whole})
    rows = compare.queries(replace(run, queries=asked), runner)
    return {
        "schema": SCHEMA,
        "question": question,
        "links_known": _side_by_side(run, node, rows["links"]),
        "values": values,
        "values_known": _side_by_side(run, node, rows["values"]) if values else None,
    }


def ask_file(
    run_dir: Path,
    node: str,
    entity: str,
    out: Path,
    classpath: str | None = None,
    java: str | None = None,
    max_cells: int | None = None,
    timeout_ms: int | None = None,
    runner: compare.Runner | None = None,
) -> dict:
    """Writes the answers to ``out``. A model that can't answer is an entry with the reason, and not an error of the command."""
    try:
        run = compare.read_run(Path(run_dir))
        check(run, node, entity)
        if not Path(out).absolute().parent.is_dir():  # before both models have answered
            raise compare.InputError(f"{Path(out).absolute().parent}: no such folder")
        answers = ask(run, node, entity, runner or compare.headless_runner(classpath, java, max_cells, timeout_ms))
    except compare.InputError as e:
        raise ValueError(str(e)) from None
    try:
        Path(out).write_text(json.dumps(answers, indent=1) + "\n", encoding="utf-8")
    except Cancelled:
        Path(out).unlink(missing_ok=True)  # half an answer
        raise
    return answers


def line(answers: Mapping) -> str:
    """The result in one line."""
    q = answers["question"]

    def apart(a: Mapping) -> str:
        if "error" in a:
            return "no answer from " + " and ".join(f"the {k} model ({e['message']})" for k, e in a["error"].items())
        left = "; ".join(f"the {k} model: {said}" for k, said in a.get("left_out", {}).items())
        return f"{100 * a['tv']:.1f}% apart" + (f" ({left})" if left else "")

    said = f"{q['node']} of {q['arguments'][0]}: {apart(answers['links_known'])} with only the links known"
    n = len(answers["values"])
    return said + (f", {apart(answers['values_known'])} with {n} value{'s' if n > 1 else ''} known" if n else "")
