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
import tempfile
from collections.abc import Callable, Iterable, Mapping
from pathlib import Path

from . import mtheory
from .core import describe_path
from .dataio import read_dataset, schema_from_dict
from .importer import CELLS_FILE, GROUPS_FILE, KEYS_FILE, MERGED_FILE
from .keys import key_part
from .near import CannotCut, Near, Node, Question, key_words, known_values
from .owndata import group_limits, group_names
from .progress import Cancelled, run_program

SCHEMA = "mebn-learning/answer/1"
LIST_SCHEMA = "mebn-learning/known/1"
TOO_BIG_TO_CHECK = "the network is too big for it"  # RoundTrip.whyUnchecked
TOO_LARGE = "TOO_LARGE"  # Main.notBuiltCode: the only reason to ask again with fewer rows

# the world and the question (attribute, entity) in, the record of ``query`` out
Engine = Callable[[dict, str, str], dict]


class NoAnswer(RuntimeError):
    """The question has no answer that can be trusted; the message says why."""


def engine(theory: Path, classpath: str | None = None, java: str | None = None, mode_as: str | None = None) -> Engine:
    """``query`` in its own JVM, with the check in logarithms always on."""

    def run(world: dict, attr: str, entity: str) -> dict:
        with tempfile.TemporaryDirectory() as tmp:
            findings, out = Path(tmp) / "findings.json", Path(tmp) / "answer.json"
            findings.write_text(json.dumps(world), encoding="utf-8")
            observe = [a for a, states in world["states"]["values"].items() if any(s is not None for s in states)]
            args = mtheory.query_args(theory, findings, [attr], [entity], out, observe, mode_as=mode_as)
            cmd = mtheory.java_command([*args, "--check", "always"], classpath, java)
            mtheory.find_java(java)
            done = run_program(cmd, capture_output=True, text=True)
            if done.returncode == 0:
                return json.loads(out.read_text(encoding="utf-8"))["queries"][0]
        lines = [x for x in done.stderr.splitlines() if x.strip() and not x.startswith("Picked up ")]
        said = next((x for x in lines if x.startswith("error: ")), lines[-1] if lines else f"exit {done.returncode}")
        said = said.removeprefix("error: ")
        if TOO_BIG_TO_CHECK in said:
            return {"built": False, "code": TOO_LARGE, "error": said}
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


class Keys:
    """The key that each row has in the user's own tables, from the data folder's ``keys.json``. Its numbers there needn't be
    the user's: a check of the data can leave rows out."""

    def __init__(self, data: Path, n: Mapping[str, int]):
        file = Path(data) / KEYS_FILE
        self.of: dict = json.loads(file.read_text(encoding="utf-8")) if file.is_file() else {}
        for t, k in self.of.items():
            if len(k["keys"]) != n.get(t):
                raise ValueError(f"{file} doesn't fit the tables beside it: import or check your data again")

    def key(self, etype: str, i: int) -> dict[str, str] | None:
        """The key of a row, per column; None when the table has none, or a part of it is empty."""
        if etype not in self.of or self.of[etype]["keys"][i] is None:
            return None
        return dict(zip(self.of[etype]["columns"], self.of[etype]["keys"][i], strict=True))

    def row(self, etype: str, cells: list[str]) -> int:
        """The number of the row with this key, compared as ``check-data`` compares keys."""
        if etype not in self.of:
            raise ValueError(
                f"{etype}'s keys aren't in the data folder (check-data writes them): give --row, the row's number from 0"
            )
        columns, keys = self.of[etype]["columns"], self.of[etype]["keys"]
        if len(cells) != len(columns):
            raise ValueError(f"the key of {etype} is {', '.join(columns)}: give --key once for each, in this order")
        wanted = [key_part(c) for c in cells]
        found = [i for i, k in enumerate(keys) if k == wanted]
        if len(found) == 1:
            return found[0]
        asked = key_words(dict(zip(columns, wanted, strict=True)))
        if found:
            raise ValueError(f"{len(found)} rows of {etype} have the key {asked}: give --row, the row's number from 0")
        raise ValueError(f"{etype} has no row with the key {asked}, or the check of the data left it out")


def ask(near: Near, asked: Node, known: Mapping[Node, int], run: Engine, max_rows: int | None = None) -> dict:
    """The answer to one question, with the numbers of the states and not their words. Raises :class:`NoAnswer`."""
    return _ask(near, asked, known, run, max_rows)[0]


def _ask(
    near: Near, asked: Node, known: Mapping[Node, int], run: Engine, max_rows: int | None = None
) -> tuple[dict, Question]:
    """The answer, and the question that it answers: a smaller one than was asked when rows were left out."""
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
        # (any other reason has ended in NoAnswer: fewer rows would only hide it)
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
    return _record(near, whole, question, answer), question


def _run(near: Near, question: Question, run: Engine) -> dict:
    """The engine's record; ``built`` is false only when the question was too large."""
    attr, i = question.asked
    answer = run(near.world(question), attr, near.name(near.type_of[attr], i))
    if not answer["built"] and answer.get("code") != TOO_LARGE:
        raise NoAnswer(f"no answer: {answer['error']}")
    return answer


def _row(near: Near, attr: str, i: int) -> dict:
    etype = near.type_of[attr]
    return {"node": attr, "entity": near.name(etype, i), "row": i, "key": near.key_of(etype, i)}


def _record(near: Near, whole: Question, question: Question, answer: dict) -> dict:
    left_out = len(whole.rows) - len(question.rows)
    return {
        "schema": SCHEMA,
        **_row(near, *question.asked),
        "states": answer["states"],
        "probabilities": answer["exact"],
        "calculation": "approximate" if left_out else "exact",
        "rows": {"used": len(question.rows), "left_out": left_out},
        "known": [{**_row(near, a, i), "state": s} for (a, i), s in sorted(question.known.items())],
        "warnings": [w for w in answer["warnings"] if not w.startswith("answered in double precision")],
        "context_failures": answer.get("context_failures", []),
    }


class Tables:
    """The data folder and the theory learned from it, with what the user calls every value."""

    def __init__(self, data: Path, theory: Path):
        schema, _order, skel, values = read_dataset(data)
        learned = json.loads(Path(theory).read_text(encoding="utf-8"))
        of = schema_from_dict(learned["schema"])[0]
        if (of.types, of.fks, of.attrs, of.subs) != (schema.types, schema.fks, schema.attrs, schema.subs):
            raise ValueError(f"{theory} was not learned from {data}: the tables, links or columns are not the same")
        self.schema, self.values, self.families = schema, values, learned["families"]
        self.near, self.keys = Near(schema, skel, learned), Keys(data, skel.n)
        self.near.key_of = self.keys.key

        def read(name: str) -> dict:
            file = Path(data) / name
            return json.loads(file.read_text(encoding="utf-8")) if file.is_file() else {}

        self.labels = read("labels.json")  # what each state is called in the tables; 'import' writes it
        self.groups, self.merged = read(GROUPS_FILE), read(MERGED_FILE)  # only check-data writes these three
        self.cells = read(CELLS_FILE)

    def column(self, name: str) -> str:
        """The attribute that ``name`` means, also in the spelling of the exported model."""
        by_name = {mtheory.identifier(a.name): a.name for a in self.schema.attrs}
        if mtheory.identifier(name) not in by_name:
            raise ValueError(f"the tables have no {name!r}: they have {', '.join(sorted(by_name.values()))}")
        return by_name[mtheory.identifier(name)]

    def asked(self, node: str, row: str | list[str]) -> Node:
        attr = self.column(node)
        etype = self.near.type_of[attr]
        if isinstance(row, list):
            return attr, self.keys.row(etype, row)
        return attr, row_number(row, etype, self.near.skel.n[etype])

    def known(self, observe: list[str] | None) -> dict[Node, int]:
        return known_values(self.schema, self.values, None if observe is None else [self.column(a) for a in observe])

    def changes(self, file: Path, asked: Node) -> dict[Node, int | None]:
        """``--known``: the values that the user left out (None) or changed, with the number of the state."""
        try:
            entries = json.loads(Path(file).read_text(encoding="utf-8"))
        except ValueError as e:
            raise ValueError(f"{file} isn't JSON: {e}") from None
        if not isinstance(entries, list) or not all(isinstance(e, dict) for e in entries):
            raise ValueError(f"{file} isn't a list of values, as docs/ask.md describes it")
        found: dict[Node, int | None] = {}
        for e in entries:
            if wrong := {"node", "row", "state_number"} ^ e.keys():
                raise ValueError(f"{file}: each value has node, row and state_number, and nothing else: {min(wrong)}")
            attr = self.column(str(e["node"]))
            i, state, rows = e["row"], e["state_number"], self.near.skel.n[self.near.type_of[attr]]
            if type(i) is not int or not 0 <= i < rows:
                raise ValueError(f"{file}: {attr} has no row {i!r}: give a number from 0 to {rows - 1}")
            if state is not None and (type(state) is not int or not 0 <= state < self.near.states[attr]):
                raise ValueError(
                    f"{file}: {attr} has no state {state!r}: give a number from 0 to {self.near.states[attr] - 1}"
                )
            if (attr, i) == asked:
                raise ValueError(f"{file}: {attr} of this row is what you ask about, so it can't be given")
            if (attr, i) in found:
                raise ValueError(f"{file}: {attr} of row {i} is there twice")
            found[attr, i] = state
        return found

    def names(self, attr: str) -> tuple[list, list[dict | None] | None]:
        """What the states of a column are called, state k first, or their numbers when nothing says it; and the limits of each
        when it has numbers in groups."""
        if attr not in self.labels:
            return list(range(self.near.states[attr])), None
        names = [str(x) for x in self.labels[attr]]
        if attr not in self.groups:
            return names, None
        # rounded, as in the report (#4392); a folder of an older version has the cuts only
        shown = self.groups[attr].get("limits", self.groups[attr]["cuts"])
        limits = group_limits(shown)
        names[: len(limits)] = group_names(shown, self.groups[attr].get("years", False))
        return names, [*limits, *[None] * (len(names) - len(limits))]  # the state "missing" has none

    def said(self, node: Node, state: int) -> dict:
        """One value in words, with the limits of its group."""
        names, limits = self.names(node[0])
        return {
            "state": names[state],
            "state_number": state,
            **({"limits": limits[state]} if limits and limits[state] else {}),
        }

    def in_tables(self, node: Node) -> dict:
        """What the tables have there: the state, and the cell itself where the state doesn't show it."""
        attr, i = node
        cell = {"cell": self.cells[attr][i]} if attr in self.cells else {}
        return {**self.said(node, int(self.values[attr][i])), **cell}

    def value(self, node: Node, known: Mapping[Node, int], changes: Mapping[Node, int | None]) -> dict:
        """A known value, or one that was left out: ``changed`` when it isn't the one in the tables."""
        mine = self.in_tables(node)
        state = known.get(node, mine["state_number"])
        if node in changes and state != mine["state_number"]:
            return {**_row(self.near, *node), **self.said(node, state), "changed": True, "in_tables": mine}
        return {**_row(self.near, *node), **mine}

    def other(self, attrs: Iterable[str]) -> dict:
        """For each of these columns with rare values in one state: its number, how many values there are, and their names."""
        found = {}
        for a in sorted(set(attrs) & self.merged.keys()):
            m = self.merged[a]
            found[a] = {"state_number": m["state"], "different": m["different"], "values": m["values"]}
        return found

    def cases(self, q: Question, top: int) -> list[dict] | None:
        """How many rows of the tables each number behind the answer was learned from, when the asked value is its most likely
        state. Values read from the same line of a table are one entry. ``cases`` is null when the line hangs on a value that
        isn't known. None for a theory without the counts."""
        near, lines = self.near, {}
        for node in near.read_from(q):
            place, says = near.line(node, {**q.known, q.asked: top})
            lines.setdefault((node[0], place), [says, 0])[1] += 1
        found = []
        for (attr, place), (says, count) in lines.items():
            rows = self.families[attr]["map"].get("rows")
            if rows is None:
                return None
            when = [
                {
                    "node": of,
                    "link": describe_path(self.schema, near.type_of[attr], path),
                    "is": how,
                    "state": None if state is None else self.names(of)[0][state],
                }
                for path, of, how, state in says
            ]
            learned = {"cases": None, "low": None} if place is None else {k: rows[place][k] for k in ("cases", "low")}
            found.append({"node": attr, "values": count, "when": when, **learned})
        return found


def ask_file(
    data: Path,
    theory: Path,
    node: str,
    row: str | list[str],
    out: Path,
    observe: list[str] | None = None,
    max_rows: int | None = None,
    classpath: str | None = None,
    java: str | None = None,
    changed: Path | None = None,
    before: bool = False,
) -> dict:
    """``mebn-learning ask``: writes the answer to ``out``, and nothing when there is none. ``row`` is the number (or entity
    name) of the row, or the list of the cells of its key. ``changed`` is the file of ``--known``. With ``before``, the file also
    has the answer when nothing is known but the links."""
    tables = Tables(data, theory)
    asked = tables.asked(node, row)
    changes = tables.changes(changed, asked) if changed else {}
    known = _with(tables.known(observe), changes)
    run = engine(theory, classpath, java, tables.near.mode_as)
    answer, q = _ask(tables.near, asked, known, run, max_rows)
    top = max(range(len(answer["probabilities"])), key=answer["probabilities"].__getitem__)
    names, limits = tables.names(asked[0])
    if asked[0] in tables.labels:
        answer["states"] = names
    if limits:
        answer["limits"] = limits
    answer["known"] = [tables.value(n, q.known, changes) for n in sorted(q.known)]
    answer["in_tables"] = tables.in_tables(asked)
    answer["other"] = tables.other([asked[0], *(a for a, _ in q.known)])
    answer["cases"] = tables.cases(q, top)
    if before:
        try:
            alone = ask(tables.near, asked, {}, run, max_rows)
            answer["before"] = {k: alone[k] for k in ("probabilities", "calculation", "rows")}
        except NoAnswer as e:  # the answer itself stands
            answer["before"] = {"no_answer": str(e)}
    _write(out, answer)
    return answer


def list_file(
    data: Path,
    theory: Path,
    node: str,
    row: str | list[str],
    out: Path,
    observe: list[str] | None = None,
    changed: Path | None = None,
) -> dict:
    """``mebn-learning ask --list``: writes what is known near the row, without asking and without Java. It has the values that the
    answer rests on (``used``), the others of the same rows, and what the user left out or changed. When a value is left out, others
    that it stood in front of can matter, so the list is made again with the same ``--known`` file."""
    tables = Tables(data, theory)
    asked = tables.asked(node, row)
    changes = tables.changes(changed, asked) if changed else {}
    known = _with(tables.known(observe), changes)
    near = tables.near
    q = near.question(asked, known)
    rows = {near.row(n) for n in (asked, *q.known)}
    beside = {(a.name, i) for a in tables.schema.attrs for etype, i in rows if a.etype == etype}
    nodes = sorted((q.known.keys() | changes.keys() | beside) - {asked})
    columns = {}
    for a in sorted({asked[0], *(a for a, _ in nodes)}):
        names, limits = tables.names(a)
        columns[a] = {"states": names, **({"limits": limits} if limits else {})}
    found = {
        "schema": LIST_SCHEMA,
        **_row(near, *asked),
        "in_tables": tables.in_tables(asked),
        "known": [{**tables.value(n, known, changes), "used": n in q.known, "left_out": n not in known} for n in nodes],
        "columns": columns,
        "other": tables.other(columns),
    }
    _write(out, found)
    return found


def _with(known: dict[Node, int], changes: Mapping[Node, int | None]) -> dict[Node, int]:
    """The known values after the user's changes: None takes one away."""
    return {n: s for n, s in {**known, **changes}.items() if s is not None}


def _write(out: Path, record: dict) -> None:
    try:
        Path(out).write_text(json.dumps(record, indent=1) + "\n", encoding="utf-8")
    except Cancelled:
        if Path(out).is_file():  # half an answer
            Path(out).unlink()
        raise


def _called(record: Mapping) -> str:
    """The asked value in words: its column, and its row by its own key when it's known."""
    return f"{record['node']} of {key_words(record['key']) if record['key'] else record['entity']}"


def list_line(found: Mapping) -> str:
    n = sum(k["used"] for k in found["known"])
    return f"{_called(found)}: the answer rests on {n} known value{'' if n == 1 else 's'}"


def line(answer: Mapping) -> str:
    """The answer in one line, with what may not be left unsaid."""
    ps = ", ".join(f"{s}: {p:.4f}" for s, p in zip(answer["states"], answer["probabilities"], strict=True))
    n = answer["rows"]["left_out"]
    how = (
        f"approximate: leaves out {n} linked row{'s' if n > 1 else ''}"
        if n
        else "calculated exactly from the learned model"
    )
    return f"{_called(answer)}: {ps} ({how})"
