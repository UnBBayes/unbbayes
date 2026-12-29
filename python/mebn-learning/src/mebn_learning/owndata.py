"""``mebn-learning check-data``: a user's own tables in; every problem listed at once, the choices applied, and the
learner's data folder out (#3009, pipeline change 2 of docs/design/mebn-learning-0.3.md).

The evaluation's import (``importer.py``) drops a whole relation for one empty key and stops at the first key without a
row. That is right for a registered evaluation, where nobody is there to ask, and it doesn't change. Here somebody is
there to ask, so nothing is dropped or refused before everything has been listed:

==================  =====================================================  =============================================
problem             what it is                                             choices (the first is the default)
==================  =====================================================  =============================================
``empty-key``       a link's cell is empty                                 ``leave-rows-out``, ``drop-link``
``unmatched-key``   a link names a row that isn't there                    ``leave-rows-out``, ``drop-link``
``empty-value``     a column to learn has empty cells                      ``learn-missing``, ``leave-column-out``
``empty-row-key``   a row's own key is empty                               ``leave-rows-out``
``no-key``          no key is stated, or it doesn't tell the rows apart    ``choose-key`` with ``key`` (and ``links``), or
                                                                           ``leave-table-out`` (no default)
==================  =====================================================  =============================================

``leave-rows-out`` also leaves out the rows that point at a left-out row, and counts them. ``drop-link`` keeps every row
and doesn't use the link at all, whichever of its two problems it was chosen for.

The run folder gets ``check.json`` (everything above, for the window), ``choices.json`` (the choices in force, in the
form this command reads back), ``left-out.csv`` (each row left out, and why), ``import-report.md`` and, only when nothing
is left to decide, ``data/`` (what ``mebn-learning learn`` reads). The user's files are only read.

Keys are compared as text, with spaces around them removed; ``5`` and ``5.0`` are the same key, because a program that
met an empty cell often writes whole numbers that way. ``007`` and ``7`` are different keys.

A key can have several columns, on both sides of a link; one empty part makes the whole key empty. For a table that states
neither a key nor a link, ``keys.py`` proposes them, and nothing is learned until the user confirms them (#3010).

When nothing is left to decide, ``check.json`` also says how each column will be treated, and why (``columns``, #3029):
category, number, date or left out, with the groups of a number and the values that become *other*. It is read off the
data the learner gets, never worked out a second time.
"""

from __future__ import annotations

import csv
import hashlib
import io
import json
import math
import re
import sqlite3
from collections import Counter
from collections.abc import Iterable, Sequence
from dataclasses import dataclass, field
from decimal import ROUND_CEILING, ROUND_FLOOR, Decimal
from itertools import pairwise
from pathlib import Path

import numpy as np

from . import bytime
from .core import candidate_slots
from .dataio import write_dataset
from .importer import (
    CELLS_FILE,
    GROUPS_FILE,
    KEYS_FILE,
    MERGED_FILE,
    WARNINGS_FILE,
    render_import_report,
    skipped_relations,
)
from .keys import Key, as_numbers, blank, closest_key, key_part, propose_key, propose_links, row_keys
from .relational import (
    _DATE,
    _KINDS,
    OWN,
    ForeignKey,
    Loaded,
    RawDatabase,
    RawTable,
    Reading,
    Rules,
    _classify,
    _encode_categorical,
    _encode_numeric,
    _is_missing,
    _label,
    _table_order,
    _to_float,
    are_years,
    load_sqlite,
    preprocess,
    sha256_file,
)

CHECK_FILE = "check.json"
CHOICES_FILE = "choices.json"
LEFT_OUT_FILE = "left-out.csv"
REPORT_FILE = "import-report.md"
DATA_FOLDER = "data"

EMPTY_KEY, UNMATCHED_KEY, EMPTY_VALUE = "empty-key", "unmatched-key", "empty-value"
EMPTY_ROW_KEY, NO_KEY = "empty-row-key", "no-key"
LEAVE_ROWS_OUT, DROP_LINK = "leave-rows-out", "drop-link"
LEARN_MISSING, LEAVE_COLUMN_OUT = "learn-missing", "leave-column-out"
CHOOSE_KEY, LEAVE_TABLE_OUT = "choose-key", "leave-table-out"

#: The choices for each problem. The first is the default, except for ``no-key``, which only the user can settle.
CHOICES = {
    EMPTY_KEY: (LEAVE_ROWS_OUT, DROP_LINK),
    UNMATCHED_KEY: (LEAVE_ROWS_OUT, DROP_LINK),
    EMPTY_VALUE: (LEARN_MISSING, LEAVE_COLUMN_OUT),
    EMPTY_ROW_KEY: (LEAVE_ROWS_OUT,),
    NO_KEY: (CHOOSE_KEY, LEAVE_TABLE_OUT),
}
STATED, PROPOSED, USER = "stated", "proposed", "user"  # where a key or a link comes from
TO_DECIDE = "to-decide"  # an entry of choices.json for the user to fill in
CATEGORY, NUMBER, DATE, LEAVE_OUT = TREATMENTS = ("category", "number", "date", "leave-out")  # *Treat as* in Columns
TABLE_CELLS = 2**20 / 3  # the largest table that the exporter lets UnBBayes build, over the 3 states of a hub's count
MAX_LINKS = 2  # the learner reads columns up to this many links away (its max_len)
LARGE_POINTS = 20  # a difference of this many percentage points or more, on any state, is large (#3009)
MERGED_LISTED = 100  # how many of the values in "other" are named, the most frequent first; all are counted
FIRST_ROWS, FIRST_CELL = (
    5,
    60,
)  # what check.json shows of a table: its first rows, each cell cut to this many characters
EXAMPLES = 5  # how many different unmatched keys, or spellings of an empty key, a problem names


class DataCheckError(ValueError):
    """The request itself is wrong: a choice that doesn't exist, or a run folder that isn't one (exit 2)."""


class NotOurFolder(DataCheckError):
    """The run folder has files this command didn't write, or it is the user's own folder (exit 3)."""


@dataclass
class Source:
    """The user's tables as read, and every file that couldn't be."""

    name: str
    db: RawDatabase
    keys_from: str  # "database.json", "sqlite" or "none"
    not_read: list[dict] = field(default_factory=list)  # {file, line, reason}
    not_listed: list[str] = field(default_factory=list)  # CSV files that database.json doesn't name


# --------------------------------------------------------------------------------------
# Reading: every file is tried, and every failure is listed
# --------------------------------------------------------------------------------------


class Reason(str):
    """Why, in words, and the same as a code with its values: a window that speaks another language has words of its own."""

    why: dict

    def __new__(cls, text: str, code: str, **values) -> Reason:  # noqa: PYI034 (Self is Python 3.11, and one class is enough)
        said = super().__new__(cls, text)
        said.why = {"code": code, **values}
        return said

    def __reduce__(self) -> tuple:  # a report that has one can be copied
        return _again, (str(self), self.why)


def _again(text: str, why: dict) -> Reason:
    return Reason(text, **why)


def _why(reason: str | None) -> dict:
    """The field ``why`` beside a ``reason`` that has a code; most have none."""
    return {"why": reason.why} if isinstance(reason, Reason) else {}


NO_KEY_YET = Reason("not checked: one of its tables has no key yet", "no-key-yet")
ONLY_PROPOSED = Reason("it is only proposed; name it in the table's links to use it", "only-proposed")


class _Unreadable(Exception):
    def __init__(self, reason: str, line: int | None = None):
        super().__init__(reason)
        self.reason, self.line = reason, line


def _decode(raw: bytes) -> str:
    """UTF-8 text, with or without the mark that Excel puts first; the error names the line."""
    try:
        return raw.decode("utf-8-sig")
    except UnicodeDecodeError as e:
        # e.object, not raw: the codec has taken the mark off, and counts from there
        line = e.object[: e.start].count(b"\n") + 1
        raise _Unreadable(
            Reason("it has a character that isn't UTF-8; save the file as CSV UTF-8", "not-utf-8"), line
        ) from None


def _parse_csv(text: str) -> tuple[list[str], dict[str, list]]:
    """The header and the columns. Blank lines are skipped; any other line must have a cell for each column."""
    reader = csv.reader(io.StringIO(text, newline=""), strict=True)
    header: list[str] | None = None
    data: dict[str, list] = {}
    start = 1  # the line a row starts on: a quoted cell can hold line breaks
    try:
        for row in reader:
            if header is None and row:
                header = [c.strip() for c in row]
                if len(header) == 1 and re.search(r"[;\t]", header[0]):
                    raise _Unreadable(
                        Reason("its cells aren't separated by commas; save it with commas", "no-commas"), start
                    )
                if "" in header:
                    n = header.index("") + 1
                    raise _Unreadable(Reason(f"column {n} has no name", "no-name", column=n), start)
                twice = [c for c, k in Counter(header).items() if k > 1]
                if twice:
                    raise _Unreadable(Reason(f"two columns are called '{twice[0]}'", "same-name", name=twice[0]), start)
                data = {c: [] for c in header}
            elif row:
                if len(row) != len(header):
                    text = f"the line has {len(row)} cells and the header has {len(header)}"
                    raise _Unreadable(Reason(text, "cells", cells=len(row), header=len(header)), start)
                for c, v in zip(header, row, strict=True):
                    data[c].append(v)
            start = reader.line_num + 1
    except csv.Error as e:
        raise _Unreadable(Reason(f"it isn't valid CSV: {e}", "not-csv", said=str(e)), start) from None
    if header is None:
        raise _Unreadable(Reason("the file is empty", "empty-file"))
    return header, data


def _name_problem(name: str) -> str | None:
    """Why a table's name can't be a file name here, or None: it names the file read and the one written."""
    if not name.strip() or name in (".", "..") or re.search(r'[/\\:*?"<>|\x00-\x1f]', name):
        return Reason("the table's name can't be used as a file name", "file-name")
    return None


def _read_spec(path: Path) -> tuple[dict, bytes]:
    raw = path.read_bytes()
    try:
        spec = json.loads(_decode(raw))
    except json.JSONDecodeError as e:
        raise _Unreadable(f"it isn't valid JSON: {e.msg}", e.lineno) from None
    except RecursionError:
        raise _Unreadable("it isn't valid JSON: too many nested levels") from None
    if not isinstance(spec, dict) or not isinstance(spec.get("tables"), dict):
        raise _Unreadable("it has no 'tables'")
    for t, tspec in spec["tables"].items():
        if not isinstance(tspec, dict):
            raise _Unreadable(f"table {t} isn't an object")
        if not _names(tspec.get("primary_key", [])):
            raise _Unreadable(f"table {t}: 'primary_key' isn't a list of column names")
        if not isinstance(tspec.get("columns", {}), dict):
            raise _Unreadable(f"table {t}: 'columns' isn't an object")
    links = spec.get("foreign_keys", [])
    if not isinstance(links, list):
        raise _Unreadable("'foreign_keys' isn't a list")
    for i, f in enumerate(links, start=1):
        ok = isinstance(f, dict) and isinstance(f.get("table"), str) and isinstance(f.get("references"), str)
        if not ok or not f.get("columns") or not _names(f["columns"]) or not _names(f.get("ref_columns", [])):
            raise _Unreadable(f"foreign key {i} needs 'table', 'columns' and 'references'")
    if spec.get("order") is not None and not _names(spec["order"]):
        raise _Unreadable("'order' isn't a list of column names")
    return spec, raw


def _names(v) -> bool:
    return isinstance(v, list) and all(isinstance(x, str) for x in v)


def _read_folder(src: Path, reading: Reading | None = None) -> Source:
    spec_path = src / "database.json"
    files = sorted(p.name for p in src.iterdir() if p.is_file() and p.suffix.lower() == ".csv")
    db = RawDatabase(src.resolve().name, {}, [])
    out = Source(db.name, db, "none")

    def bad(file: str, e: _Unreadable) -> None:
        out.not_read.append({"file": file, "line": e.line, "reason": e.reason, **_why(e.reason)})

    spec: dict = {"tables": {Path(f).stem: {} for f in files}}
    file_of = {Path(f).stem: f for f in files}
    if spec_path.exists():
        out.keys_from = "database.json"
        try:
            spec, raw = _read_spec(spec_path)
            db.inputs["database.json"] = hashlib.sha256(raw).hexdigest()
        except _Unreadable as e:
            bad("database.json", e)  # the tables are still read, so that their own problems are listed too
        except OSError as e:
            bad("database.json", _Unreadable(e.strerror or "it can't be opened"))
    elif not files:
        bad(db.name, _Unreadable(Reason("there are no CSV files in this folder", "no-csv")))
    for number, (t, tspec) in enumerate(spec["tables"].items(), start=1):
        if reading:
            reading(t, number, len(spec["tables"]))
        file = file_of.get(t, f"{t}.csv")
        try:
            if why := _name_problem(t):
                raise _Unreadable(why)
            if not (src / file).is_file():
                raise _Unreadable(Reason("the file isn't there", "no-file"))
            raw = (src / file).read_bytes()
            header, data = _parse_csv(_decode(raw))
        except _Unreadable as e:
            bad(file, e)
            continue
        except OSError as e:
            bad(file, _Unreadable(e.strerror or "it can't be opened"))
            continue
        db.inputs[file] = hashlib.sha256(raw).hexdigest()
        pk, kinds = list(tspec.get("primary_key", [])), dict(tspec.get("columns", {}))
        for c in [*pk, *kinds]:
            if c not in data:
                bad("database.json", _Unreadable(f"table {t} has no column '{c}'"))
        for c, k in kinds.items():
            if k not in _KINDS:
                bad("database.json", _Unreadable(f"table {t}: column '{c}' can't be '{k}'; use {', '.join(_KINDS)}"))
            elif k == "numeric" and c in data:
                text = next((v for v in data[c] if not _is_missing(v) and _to_float(v) is None), None)
                if text is not None:
                    why = f"table {t}: column '{c}' is declared numeric, and '{text.strip()}' isn't a number"
                    bad("database.json", _Unreadable(why))
        db.tables[t] = RawTable(t, header, data, pk, kinds)
    if out.keys_from == "database.json" and "database.json" in db.inputs:
        used = {file_of.get(t, f"{t}.csv") for t in spec["tables"]}
        out.not_listed = [f for f in files if f not in used]
        if isinstance(spec.get("name"), str):
            db.name = spec["name"]
        db.order = spec.get("order")
        for f in spec.get("foreign_keys", []):
            fk = ForeignKey(f["table"], tuple(f["columns"]), f["references"], tuple(f.get("ref_columns", ())))
            for t, cols in ((fk.table, fk.columns), (fk.references, fk.ref_columns)):
                if t not in spec["tables"]:
                    bad("database.json", _Unreadable(f"the link {fk.table} to {fk.references} names no table '{t}'"))
                for c in cols:
                    if t in db.tables and c not in db.tables[t].data:
                        bad("database.json", _Unreadable(f"table {t} has no column '{c}'"))
            db.foreign_keys.append(fk)
    return out


def _read_sqlite(path: Path, reading: Reading | None = None) -> Source:
    out = Source(path.stem, RawDatabase(path.stem, {}, []), "sqlite")

    def bad(reason: str) -> None:
        out.not_read.append({"file": path.name, "line": None, "reason": reason, **_why(reason)})

    try:
        db = load_sqlite(path, reading)
        db.inputs[path.name] = sha256_file(path)
    except (sqlite3.Error, OSError) as e:
        bad(f"it can't be read as a SQLite database: {e}")
        return out
    out.db = db
    if not db.tables:
        bad(Reason("there are no tables in this file", "no-tables"))
    for t in db.tables:
        if why := _name_problem(t):
            bad(f"table '{t}': {why}")
    # SQLite finds a table or a column whatever its case, so a declaration may be spelled another way
    tables = {t.casefold(): t for t in db.tables}

    def column(t: str, c: str) -> str:
        return {x.casefold(): x for x in db.tables[t].columns}.get(c.casefold(), c) if t in db.tables else c

    fixed = []
    for f in db.foreign_keys:
        target = tables.get(f.references.casefold(), f.references)
        fk = ForeignKey(
            f.table,
            tuple(column(f.table, c) for c in f.columns),
            target,
            tuple(column(target, c) for c in f.ref_columns),
        )
        if target not in db.tables:
            bad(f"the link {f.table} to {f.references} names no table '{f.references}'")
        elif gone := [c for c in fk.ref_columns if c not in db.tables[target].data]:
            bad(f"table {target} has no column '{gone[0]}'")
        fixed.append(fk)
    db.foreign_keys = fixed
    return out


def read_source(source: str | Path, reading: Reading | None = None) -> Source:
    """Read a folder of CSV files (with ``database.json`` or without) or a SQLite file; failures are listed, not raised.
    ``reading`` hears of each table before it is read."""
    p = Path(source)
    if p.is_dir():
        return _read_folder(p, reading)
    if p.is_file() and p.suffix.lower() in (".sqlite", ".sqlite3", ".db"):
        return _read_sqlite(p, reading)
    reason = (
        "expected a folder of CSV files or a SQLite file (.sqlite, .sqlite3, .db)" if p.exists() else "it isn't there"
    )
    out = Source(p.name, RawDatabase(p.name, {}, []), "none")
    out.not_read.append({"file": p.name, "line": None, "reason": reason})
    return out


# --------------------------------------------------------------------------------------
# Choices
# --------------------------------------------------------------------------------------


def _problem_id(p: dict) -> tuple:
    return p["problem"], p["table"], tuple(p.get("columns") or ()), p.get("references")


class Choices(list):
    """The user's choices for the problems, and what they decided in *Columns*: how columns are treated, and their order."""

    def __init__(
        self,
        problems=(),
        treat: dict[tuple[str, str], str] | None = None,
        order: list[str] | None = None,
        arcs=(),
        order_v: int | None = None,
    ):
        super().__init__(problems)
        self.treat, self.order = treat or {}, order
        self.arcs: list[dict] = list(arcs)  # about the learned model, so check-data only passes them on
        self.order_v = order_v  # ORDER_V: the user saw the columns of keys in it. Only the window reads it

    def of(self, problems) -> Choices:
        """The same decisions about columns and arcs, with other ``problems``."""
        return Choices(problems, self.treat, self.order, self.arcs, self.order_v)


ORDER_V = 2  # "order_v" of an order that was made where the columns of keys are listed too (#3315)
ARC_CHOICES = ("remove", "use")  # heldout.ArcChoice


def read_choices(path: str | Path) -> Choices:
    """Read a choices file: ``{"v": 1, "choices": [{problem, table, columns, references, choice, key}]}``.

    A ``choose-key`` can also give the table's ``links``, each with ``columns``, ``references`` and, if they aren't the other
    table's key, ``ref_columns``. ``columns`` names the link or the column, ``references`` the table a link points at, and ``key`` the columns chosen
    with ``choose-key``. A choice that the problem doesn't offer is an error. One marked ``"by": "default"`` or
    ``"by": "proposed"`` is ignored: that is how ``choices.json`` records what nobody chose, so a run folder's own file can be given back.

    Two more, if the user decided them: ``"columns": [{table, column, treat}]``, where ``treat`` is one of :data:`TREATMENTS` and a column
    that isn't there has its usual one, and ``"order"``, the columns to learn as ``table.column``, a column only after those it can depend on.
    ``"order_v": 2`` beside it says that the user saw the columns of keys in that order. It is kept for the window, and changes nothing here.
    And ``"arcs": [{child, parent, links, choice}]``, for ``learn-data``: ``remove`` an arc, or ``use`` one of several equal paths.
    An arc can have its ``same_rows`` from the report: the paths that were equal when the user decided.
    """
    try:
        d = json.loads(Path(path).read_text(encoding="utf-8"))
    except OSError as e:
        raise DataCheckError(f"{Path(path).name}: the choices can't be read: {e.strerror}") from None
    except ValueError as e:
        raise DataCheckError(f"{Path(path).name}: not valid JSON: {e}") from None
    if not isinstance(d, dict) or d.get("v") != 1 or not isinstance(d.get("choices"), list):
        raise DataCheckError(f'{Path(path).name}: expected {{"v": 1, "choices": [...]}}')
    where, treat = Path(path).name, {}
    columns = d.get("columns") or []
    if not isinstance(columns, list):
        raise DataCheckError(f"{where}: 'columns' isn't a list")
    for i, c in enumerate(columns, start=1):
        if not isinstance(c, dict) or not all(isinstance(c.get(k), str) for k in ("table", "column", "treat")):
            raise DataCheckError(f"{where}: column {i} needs 'table', 'column' and 'treat'")
        at = c["table"], c["column"]
        if c["treat"] not in TREATMENTS:
            raise DataCheckError(f"{where}: {'.'.join(at)}: 'treat' is one of {', '.join(TREATMENTS)}")
        if at in treat:
            raise DataCheckError(f"{where}: {'.'.join(at)} is there twice")
        treat[at] = c["treat"]
    order = d.get("order")
    if order is not None and (not _names(order) or len(set(order)) < len(order)):
        raise DataCheckError(f"{where}: 'order' isn't a list of different columns")
    order_v = d.get("order_v")
    if order_v is not None and (type(order_v) is not int or order_v != ORDER_V):
        raise DataCheckError(f"{where}: 'order_v' can only be {ORDER_V}")
    arcs = d.get("arcs") or []
    if not isinstance(arcs, list):
        raise DataCheckError(f"{where}: 'arcs' isn't a list")
    for i, a in enumerate(arcs, start=1):
        if (
            not isinstance(a, dict)
            or not all(isinstance(a.get(k), str) for k in ("child", "parent"))
            or not _names(a.get("links"))
        ):
            raise DataCheckError(f"{where}: arc {i} needs 'child', 'parent' and 'links', as in the run's report.json")
        if a.get("choice") not in ARC_CHOICES:
            raise DataCheckError(f"{where}: arc {i}: 'choice' is one of {', '.join(ARC_CHOICES)}")
        same = a.get("same_rows")
        if same is not None and not (isinstance(same, list) and all(_names(x) for x in same)):
            raise DataCheckError(f"{where}: arc {i}: 'same_rows' isn't a list of paths, as in the run's report.json")
    keys = "child", "parent", "links", "choice", "same_rows"
    arcs = [{k: a[k] for k in keys if a.get(k) is not None} for a in arcs]
    return Choices(check_choices(d["choices"], where), treat, order, arcs, order_v)


def _are_links(v) -> bool:
    return isinstance(v, list) and all(
        isinstance(k, dict)
        and _names(k.get("columns"))
        and k["columns"]
        and isinstance(k.get("references"), str)
        and _names(k.get("ref_columns") or [])
        for k in v
    )


def check_choices(choices: list[dict], where: str = "choices") -> list[dict]:
    """The choices the user made, checked: each names a problem, a table and one of the problem's choices, once."""
    out: dict[tuple, dict] = {}
    for i, c in enumerate(choices, start=1):
        at = f"{where}: choice {i}"
        if not isinstance(c, dict) or c.get("problem") not in CHOICES or not isinstance(c.get("table"), str):
            raise DataCheckError(f"{at}: needs 'table' and a 'problem' out of {', '.join(CHOICES)}")
        if not _names(c.get("columns") or []):
            raise DataCheckError(f"{at}: 'columns' isn't a list of column names")
        if c.get("by") in ("default", PROPOSED) or (c.get("by") == TO_DECIDE and not c.get("key")):
            continue
        if c.get("choice") not in CHOICES[c["problem"]]:
            raise DataCheckError(f"{at}: {c['problem']} offers {', '.join(CHOICES[c['problem']])}")
        if c["choice"] == CHOOSE_KEY and (
            not c.get("key") or not _names(c["key"]) or len(set(c["key"])) < len(c["key"])
        ):
            raise DataCheckError(f"{at}: {CHOOSE_KEY} needs 'key', a list of different column names")
        if "links" in c and c["choice"] == CHOOSE_KEY and not _are_links(c["links"]):
            raise DataCheckError(f"{at}: 'links' needs a list of links, each with 'columns' and 'references'")
        if _problem_id(c) in out:
            raise DataCheckError(f"{at}: this problem already has a choice")
        out[_problem_id(c)] = c
    return list(out.values())


# --------------------------------------------------------------------------------------
# Finding the problems, and applying the choices
# --------------------------------------------------------------------------------------


ColumnOf = tuple[str, str]  # table, column


def _name(at: Iterable[str]) -> str:
    return ".".join(at)


def _at(at: ColumnOf) -> dict:
    return dict(zip(("table", "column"), at, strict=True))


@dataclass
class _Link:
    fk: ForeignKey
    name: str
    by: str  # STATED in the source, PROPOSED from the names, or by the USER
    unused: str | None = None  # why the link isn't used, or None
    there: tuple[str, ...] = ()  # the columns it points at
    target: np.ndarray | None = None  # row pointed at, -1 where there is none
    words: tuple[set[str], ...] = ()  # for each column, the words for "missing" that are a value in the other table
    problems: list[dict] = field(default_factory=list)

    def cells(self, db: RawDatabase, i: int) -> list:
        """The cells of row ``i`` that make the link's key."""
        return [db.tables[self.fk.table].data[c][i] for c in self.fk.columns]

    def empty(self, cells) -> list[int]:
        """Which of the key's cells are empty. NA isn't, where the other table has it in that column: it can be a country."""
        return [
            i
            for i, (v, words) in enumerate(zip(cells, self.words, strict=True))
            if blank(v) or (_is_missing(v) and key_part(v) not in words)
        ]


@dataclass(frozen=True)
class _Part:
    """A column of a key or a link of several columns that the user can choose to learn (#3315)."""

    of: str  # "key", or "link" for one that isn't used
    points_here: tuple[ColumnOf, ...] = ()  # the columns that point at it through used links, directly or not
    same_values: tuple[
        ColumnOf, ...
    ] = ()  # columns of other tables that one of those points at too: only one of them is learned


@dataclass
class Check:
    """What :func:`check_data` found and did. ``loaded`` is None when something is left to decide."""

    source: Source
    report: dict
    choices: Choices
    left_out: list[dict]  # {table, row, key, reason}: row counts from 1, without the header
    loaded: Loaded | None
    db: RawDatabase | None = None  # with ``loaded``: the rows and tables that are kept, as they were read
    links: dict[str, np.ndarray | str] = field(default_factory=dict)  # and each link's rows, or why it isn't used


def _columns(k: int) -> str:
    return "1 column" if k == 1 else f"{k} columns"


def _words(key: Key) -> str:
    return " + ".join(key)


def _link_json(f: ForeignKey) -> dict:
    return {"columns": list(f.columns), "references": f.references, "ref_columns": list(f.ref_columns)}


def _rows(k: int) -> str:
    return f"{k:,} row" + ("" if k == 1 else "s")


def _share(p: int, whole: int) -> float:
    return round(100 * p / whole, 1)


class _Checker:
    def __init__(self, source: Source, choices: list[dict]):
        self.source, self.db = source, source.db
        self.asked = {_problem_id(c): c for c in choices}
        self.treat, self.order = getattr(choices, "treat", {}), getattr(choices, "order", None)
        self.used: set[tuple] = set()
        self.problems: list[dict] = []
        self.blocked: list[str] = []  # why the data can't be learned yet
        self.key: dict[str, list[str]] = {}  # table -> its key, once settled, or as proposed
        self.key_by: dict[str, str] = {}  # table -> STATED, PROPOSED or USER
        self.fks: list[tuple[ForeignKey, str]] = []  # the links to check, and where each comes from
        self.changed: list[dict] = []  # the user's keys for tables that had no problem with theirs
        self.keys: dict[str, list[Key | None]] = {}
        self.later: set[tuple[str, str]] = set()  # the columns of links that are proposed once their table has a key
        self.no_table: set[str] = set()  # tables the user leaves out
        self.out: dict[str, np.ndarray] = {}  # table -> mask of the rows left out
        self.why: dict[str, dict[int, str]] = {t: {} for t in self.db.tables}
        self.through: dict[str, Counter] = {t: Counter() for t in self.db.tables}
        self.parts: dict[ColumnOf, _Part] = {}  # the columns of keys and links that can be learned
        self.ends: dict[ColumnOf, list[ColumnOf]] = {}  # a column of a used link -> where its values can be learned

    def problem(self, kind: str, table: str, columns, rows: int, **more) -> dict:
        """Record a problem with the choice in force: the user's, or the default (none for ``no-key``)."""
        p = {"problem": kind, "table": table, "columns": list(columns), **more, "rows": rows}
        p["of"] = self.db.tables[table].n
        p["choices"] = list(CHOICES[kind])
        asked = self.asked.get(_problem_id(p))
        if asked:
            self.used.add(_problem_id(p))
            p["choice"], p["by"] = asked["choice"], "user"
            p |= {k: asked[k] for k in ("key", "links") if k in asked and asked["choice"] == CHOOSE_KEY}
        else:
            p["choice"], p["by"] = (None, None) if kind == NO_KEY else (CHOICES[kind][0], "default")
        self.problems.append(p)
        return p

    # --- what names a row

    def _repeats(self, t: RawTable, key: list[str]) -> tuple[list[Key | None], int]:
        """The keys of the rows, and how many rows share theirs with another row."""
        keys = row_keys(t, key)
        counts = Counter(k for k in keys if k is not None)
        return keys, sum(k for k in counts.values() if k > 1)

    def table_keys(self) -> None:
        """Settle each table's key: the user's, else the stated one if it tells the rows apart, else a proposed one, which
        is used to go on looking for problems but has to be confirmed. Then the links, from the same places."""
        links: dict[str, list[ForeignKey]] = {}  # the user's own
        to_confirm: dict[str, dict] = {}
        for name, t in self.db.tables.items():
            asked = self.asked.get((NO_KEY, name, (), None))
            key, reason, repeats, by = list(t.primary_key), "no key is stated", t.n, STATED
            if key:
                _, repeats = self._repeats(t, key)
                reason = f"the key {' + '.join(key)} is the same in {_rows(repeats)}"
            if not key or repeats:
                unique = [c for c in t.columns if not self._repeats(t, [c])[1] and not any(map(blank, t.data[c]))]
                p = self.problem(NO_KEY, name, [], repeats, reason=reason, unique_columns=unique if t.n else [])
                if p["choice"] is None:
                    if not key and (proposed := propose_key(t, self.db.tables)):
                        p["proposed"] = {"key": proposed}
                        to_confirm[name] = p
                        self._settle(name, proposed, PROPOSED)
                        reason += f" ({' + '.join(proposed)} is proposed)"
                    elif close := closest_key(t, self.db.tables):
                        p["closest"] = close
                    self.blocked.append(f"{name}: {reason}; choose its key columns or leave the table out")
                    continue
            elif asked:
                p = asked
                self.used.add(_problem_id(asked))
                self.changed.append(asked)
            if asked:
                if asked["choice"] == LEAVE_TABLE_OUT:
                    self.no_table.add(name)
                    continue
                key, by = list(asked["key"]), USER
                if gone := [c for c in key if c not in t.data]:
                    raise DataCheckError(f"table {name} has no column '{gone[0]}' to use as its key")
                _, repeats = self._repeats(t, key)
                if p is asked and repeats:
                    self.changed.remove(asked)
                    reason = f"the key {' + '.join(key)} is the same in {_rows(repeats)}"
                    p = self.problem(NO_KEY, name, [], repeats, reason=reason, unique_columns=[])
                if p is not asked:
                    p["repeats"] = repeats
                if "links" in asked:
                    links[name] = [self._users_link(name, k) for k in asked["links"]]
                if repeats:
                    self.blocked.append(f"{name}: the key {' + '.join(key)} is the same in {_rows(repeats)}")
                    continue
            self._settle(name, key, by)
        self._gather_links(links, to_confirm)

    def _settle(self, name: str, key: list[str], by: str) -> None:
        t = self.db.tables[name]
        self.key[name], self.key_by[name], self.keys[name] = key, by, row_keys(t, key)
        self.out[name] = np.zeros(t.n, dtype=bool)
        if empty := [i for i, k in enumerate(self.keys[name]) if k is None]:
            self.problem(EMPTY_ROW_KEY, name, key, len(empty))
            self._leave(name, empty, Reason(f"its key {' + '.join(key)} is empty", "empty-key", columns=list(key)))

    def _users_link(self, table: str, k: dict) -> ForeignKey:
        fk = ForeignKey(table, tuple(k["columns"]), k["references"], tuple(k.get("ref_columns") or ()))
        if fk.references not in self.db.tables:
            raise DataCheckError(f"the link of {table} names no table '{fk.references}'")
        for t, columns in ((table, fk.columns), (fk.references, fk.ref_columns)):
            if gone := [c for c in columns if c not in self.db.tables[t].data]:
                raise DataCheckError(f"table {t} has no column '{gone[0]}' for the link {table} to {fk.references}")
        return fk

    def _gather_links(self, users: dict[str, list[ForeignKey]], to_confirm: dict[str, dict]) -> None:
        """The links of each table: the user's, else the stated ones. A table that states neither its key nor a link gets
        proposed ones, for the user to confirm with the key. When no table states a link, as in many SQLite files, they all
        get proposed ones, so that the user hears that the tables aren't connected; without a choice they aren't used."""
        stated: dict[str, list[ForeignKey]] = {}
        for f in self.db.foreign_keys:
            stated.setdefault(f.table, []).append(f)
        proposes = {
            n for n, t in self.db.tables.items() if not (n in users or stated.get(n) or (t.primary_key and stated))
        }
        waiting = {n for n, t in self.db.tables.items() if n not in self.key and n not in self.no_table and t.n}
        for p in self.problems:
            if p["problem"] == NO_KEY and p["table"] in waiting:
                others = self.db.tables.keys() - self.no_table - {p["table"]}
                p["links_later"] = bool(others) and (p["table"] in proposes or bool(others & proposes))
        for name, t in self.db.tables.items():
            if name in users:
                self.fks += [(f, USER) for f in users[name]]
            elif name not in proposes:
                self.fks += [(f, STATED) for f in stated.get(name, [])]
            elif name in self.key:  # confirmed without links: they are still listed, and not used
                proposed = propose_links(t, self.db.tables, self.key)
                self.fks += [(f, PROPOSED) for f in proposed]
                if name in to_confirm:
                    to_confirm[name]["proposed"]["links"] = [_link_json(f) for f in proposed]
            elif name in waiting:
                self.later |= {(name, c) for f in propose_links(t, self.db.tables, self.key) for c in f.columns}
        self.fks += [(f, STATED) for t, fs in stated.items() if t not in self.db.tables for f in fs]

    def _leave(self, table: str, rows, reason: str, through: str | None = None) -> int:
        """Leave rows out, each with the first reason found for it; how many were new."""
        new = [i for i in rows if not self.out[table][i]]
        for i in new:
            self.out[table][i] = True
            self.why[table][i] = reason
        if through and new:
            self.through[table][through] += len(new)
        return len(new)

    # --- where its links go

    def links(self) -> list[_Link]:
        found: list[_Link] = []
        seen: set[str] = set()
        for f, by in self.fks:
            if f.table not in self.db.tables or f.table in self.no_table:
                continue
            link = _Link(f, f"{f.table}.{'+'.join(f.columns)}", by)
            found.append(link)
            there = f.ref_columns or tuple(self.key.get(f.references, ()))
            link.there = there
            if f.references in self.no_table:
                link.unused = Reason(f"table {f.references} is left out", LEAVE_TABLE_OUT, table=f.references)
            elif f.references not in self.db.tables:
                link.unused = Reason(f"table {f.references} couldn't be read", "table-not-read", table=f.references)
            elif f.table not in self.key or f.references not in self.key:
                link.unused = NO_KEY_YET
            elif len(f.columns) != len(there):
                text = f"it has {_columns(len(f.columns))}, and the key {' + '.join(there)} has {len(there)}"
                link.unused = Reason(text, "other-key", columns=len(f.columns), key=list(there))
            elif by == PROPOSED and self.key_by[f.table] != PROPOSED:
                link.unused = ONLY_PROPOSED
            elif link.name in seen:
                link.unused = Reason("the same column already has a link", "same-column")
            else:
                seen.add(link.name)
                self._match(link)
        return found

    def _match(self, link: _Link) -> None:
        f = link.fk
        there = list(link.there)
        if there == self.key[f.references]:
            named = self.keys[f.references]
        else:
            named, repeats = self._repeats(self.db.tables[f.references], there)
            if repeats:
                text = f"{f.references}.{' + '.join(there)} is the same in {_rows(repeats)}, so it doesn't name one row"
                link.unused = Reason(text, "key-repeats", table=f.references, columns=there, rows=repeats)
                return
        row_of = {k: i for i, k in enumerate(named) if k is not None}
        link.words = tuple({k[i] for k in row_of if _is_missing(k[i])} for i in range(len(there)))
        keys = row_keys(self.db.tables[f.table], f.columns)
        link.target = np.full(len(keys), -1, dtype=np.int64)
        empty: Counter = Counter()
        unmatched: Counter = Counter()
        for i, key in enumerate(keys):
            if key is not None and key in row_of:  # before the words for "missing": NA can be a country
                link.target[i] = row_of[key]
            elif key is None:
                empty[""] += 1
            elif parts := link.empty(key):  # one empty part makes the whole key empty
                empty[key[parts[0]]] += 1
            else:
                unmatched[key] += 1
        where = {"references": f.references}

        def examples(c: Counter) -> list[dict]:
            return [{"value": v, "rows": k} for v, k in sorted(c.items(), key=lambda x: (-x[1], x[0]))[:EXAMPLES]]

        if empty:
            n = sum(empty.values())
            link.problems.append(self.problem(EMPTY_KEY, f.table, f.columns, n, **where, written_as=examples(empty)))
        if unmatched:
            n = sum(unmatched.values())
            words = Counter({_words(k): n for k, n in unmatched.items()})
            more = {"different": len(unmatched), "examples": examples(words)}
            numbers = {as_numbers(k): k for k in reversed(row_of)}  # the first row that has the number
            near = [(k, numbers[x]) for k in unmatched if (x := as_numbers(k)) in numbers]
            if near:  # nothing is matched this way: it says that two files may write one key in two ways
                more["as_numbers"] = {
                    "rows": sum(unmatched[k] for k, _ in near),
                    "value": _words(near[0][0]),
                    "key": _words(near[0][1]),
                }
            link.problems.append(self.problem(UNMATCHED_KEY, f.table, f.columns, n, **where, **more))
        if any(p["choice"] == DROP_LINK for p in link.problems):
            link.unused = Reason("you chose to keep the rows and not use this link", DROP_LINK)

    def leave_rows_out(self, links: list[_Link]) -> None:
        """First the rows with a problem of their own, then the rows that point at a left-out row, until none is left."""
        inuse = [k for k in links if k.unused is None]
        for k in inuse:
            for i in np.flatnonzero(k.target < 0).tolist():
                cells = k.cells(self.db, i)
                empty = [k.fk.columns[j] for j in k.empty(cells)]
                if empty:
                    reason = Reason(f"{' + '.join(empty)} is empty", "empty", columns=empty)
                else:
                    named, to, columns = _words(tuple(map(key_part, cells))), k.fk.references, list(k.fk.columns)
                    text = f"{' + '.join(columns)} names {named}, which isn't in {to}"
                    reason = Reason(text, "not-there", columns=columns, value=named, table=to)
                self._leave(k.fk.table, [i], reason)
        again = True
        while again:
            again = False
            for k in inuse:
                goes = (k.target >= 0) & ~self.out[k.fk.table]
                goes[goes] = self.out[k.fk.references][k.target[goes]]
                text = f"it belongs to a row of {k.fk.references} that is left out"
                reason = Reason(text, "belongs", table=k.fk.references)
                again |= self._leave(k.fk.table, np.flatnonzero(goes).tolist(), reason, k.fk.references) > 0

    # --- the columns of keys and links that can be learned (#3315)

    def find_parts(self, links: list[_Link]) -> None:
        """Which columns of a key or a link of **several** columns can be learned, and where.

        The two columns of a used link have the same values, so they are learned once: in the table that the link points at, and
        in the last one when that points on. In a circle of tables, that is the first one in the file. A column that is a key or a link
        by itself only names a row, and one of a link that waits for the user isn't known yet, so neither can be learned."""
        tables = list(self.db.tables)
        stated = [*self.db.foreign_keys, *(f for f, _ in self.fks)]
        fixed = {(f.table, f.columns[0]) for f in stated if len(f.columns) == 1} | self.later
        fixed |= {(t, key[0]) for t, key in self.key.items() if len(key) == 1}
        fixed |= {(k.fk.table, c) for k in links if _waits(k) or k.unused == NO_KEY_YET for c in k.fk.columns}
        to: dict[ColumnOf, set[ColumnOf]] = {}
        used: set[ColumnOf] = set()
        for k in links:
            if k.unused is None:
                for c, there in zip(k.fk.columns, k.there, strict=True):
                    a, b = (k.fk.table, c), (k.fk.references, there)
                    used.add(a)
                    if a != b:
                        to.setdefault(a, set()).add(b)

        def reached(a: ColumnOf) -> set[ColumnOf]:
            found, left = set(), [a]
            while left:
                new = to.get(left.pop(), set()) - found
                found |= new
                left += new
            return found

        def place(a: ColumnOf) -> tuple[int, int]:
            return tables.index(a[0]), self.db.tables[a[0]].columns.index(a[1])

        def ends(a: ColumnOf) -> list[ColumnOf]:
            found = set()
            for b in reached(a) | {a}:
                on = reached(b)
                if all(b in reached(x) for x in on):  # nothing further: the last one, or a circle
                    found.add(min(on | {b}, key=place))
            return sorted(found, key=place)

        last = {a: ends(a) for a in to}
        listed = {}
        for t in tables:
            if t in self.no_table:
                continue
            for c in self.db.tables[t].columns:
                at = t, c
                if c not in self.identifiers(t) or at in fixed or last.get(at, [at]) != [at]:
                    continue
                if c in self.key.get(t, self.db.tables[t].primary_key):
                    listed[at] = "key"
                elif at not in used:
                    listed[at] = "link"
        for a, found in last.items():
            can = [b for b in found if b != a and (b in listed or b[1] not in self.identifiers(b[0]))]
            if can and a not in listed:  # also a column that is a link by itself, beside the larger one
                self.ends[a] = can
        for at, of in listed.items():
            here = sorted((a for a, found in self.ends.items() if at in found), key=place)
            same = {b for a in here for b in self.ends[a] if b[0] != at[0]}
            self.parts[at] = _Part(of, tuple(here), tuple(sorted(same, key=place)))

    def learned_parts(self, t: str) -> frozenset[str]:
        """The columns of the keys and links of ``t`` that the user chose to learn."""
        return frozenset(c for tt, c in self.parts if tt == t and self.treat.get((t, c)) in (NUMBER, CATEGORY))

    def one_of_the_same(self, dropped: set[ColumnOf]) -> None:
        """Refuse to learn the same values in two tables: the support would be split between them. Two columns that aren't part of a key
        or a link are both learned, as always."""
        if not any(self.learned_parts(t) for t in self.db.tables):
            return
        learned = {(t, c) for t in self.db.tables if t not in self.no_table for c in self.learnable(t)} - dropped
        learned -= {at for at, treat in self.treat.items() if treat == LEAVE_OUT}
        for a, found in self.ends.items():
            both = [b for b in found if b in learned]
            if len({t for t, _ in both}) > 1 and any(b in self.parts for b in both):
                raise DataCheckError(
                    f"choices: {_listed([_name(b) for b in both])} have the same values, because {_name(a)} finds a row in "
                    f"{'both' if len(both) == 2 else 'each'}. Learn only one of them"
                )

    # --- the other columns

    def identifiers(self, t: str) -> set[str]:
        ids = set(self.key.get(t, self.db.tables[t].primary_key))
        for f in [*self.db.foreign_keys, *(f for f, _ in self.fks)]:  # also a proposed link, or the user's own
            if f.table == t:
                ids.update(f.columns)
        return ids | {c for table, c in self.later if table == t}

    def check_columns(self) -> None:
        """What the user decided in *Columns* must fit the tables. Once the keys are known, because a key isn't learned."""
        there = {f"{t}.{c}" for t, raw in self.db.tables.items() for c in raw.columns}
        for name in self.order or ():
            if name not in there:
                raise DataCheckError(f"choices: 'order' names {name}, and there is no such column")
        for (t, c), treat in self.treat.items():
            name = f"{t}.{c}"
            if name not in there:
                raise DataCheckError(f"choices: there is no column {name}")
            if t in self.no_table or treat == LEAVE_OUT:
                continue
            if c in self.identifiers(t) and (t, c) not in self.parts:
                if (t, c) in self.ends:
                    there = self.ends[t, c]
                    raise DataCheckError(
                        f"choices: {name} finds the row in {_listed(list(dict.fromkeys(x for x, _ in there)))}, so it is learned as "
                        f"{' or '.join(map(_name, there))}. Name {'that one' if len(there) == 1 else 'one of those'}"
                    )
                raise DataCheckError(f"choices: {name} is part of a key or a link, so it can't be learned")
            cells = [v for v in self.db.tables[t].data[c] if not _is_missing(v)]
            fits = {NUMBER: lambda v: _to_float(v) is not None, DATE: lambda v: bool(_DATE.match(str(v).strip()))}
            odd = next((v for v in cells if not fits[treat](v)), None) if treat in fits else None
            if odd is not None:
                raise DataCheckError(f"choices: {name} can't be a {treat}: '{str(odd).strip()}' isn't one")

    def learnable(self, t: str) -> dict[str, str]:
        """The columns that would be learned, judged on all the rows: column -> ``numeric`` or ``categorical``.

        On all the rows, so that the list of problems stays the same whatever is chosen."""
        raw, ids = self.db.tables[t], self.identifiers(t) - self.learned_parts(t)
        # A column that the user leaves out keeps its problem in the list, and one that they learn gets it
        kinds = {
            c: _classify(t, c, raw.data[c], raw.kinds.get(c), OWN)[0]
            if self.treat.get((t, c), LEAVE_OUT) == LEAVE_OUT
            else _KIND_OF[self.treat[t, c]]
            for c in raw.columns
            if c not in ids
        }
        return {c: k for c, k in kinds.items() if k in ("numeric", "categorical")}

    def empty_values(self) -> set[tuple[str, str]]:
        """List the columns with empty cells; returns those the user leaves out."""
        dropped = set()
        for t, raw in self.db.tables.items():
            if t in self.no_table:
                continue
            for c in self.learnable(t):
                written = Counter("" if blank(v) else str(v).strip() for v in raw.data[c] if _is_missing(v))
                if (t, c) in self.parts and self.parts[t, c].of == "key":
                    written.pop("", None)  # a row with an empty key is left out already
                if not written:
                    continue
                spelled = [{"value": v, "rows": k} for v, k in sorted(written.items(), key=lambda x: (-x[1], x[0]))]
                p = self.problem(EMPTY_VALUE, t, [c], sum(written.values()), written_as=spelled[:EXAMPLES])
                if p["choice"] == LEAVE_COLUMN_OUT:
                    dropped.add((t, c))
                elif self.treat.get((t, c)) == LEAVE_OUT:
                    p["treat"] = LEAVE_OUT  # whatever the choice for its empty cells
        return dropped

    def who_is_left_out(self) -> list[dict]:
        """For each table with rows left out: every column's shares among those rows and among the rows kept, the column
        where they differ most first. The difference is the largest over the states, in percentage points."""
        found = []
        for t, mask in self.out.items():
            a, b = int(mask.sum()), int((~mask).sum())
            if not a or not b:
                continue
            columns = []
            for c, kind in self.learnable(t).items():
                cells = self.db.tables[t].data[c]
                encode = _encode_numeric if kind == "numeric" else _encode_categorical
                empty = any(map(_is_missing, cells))
                state, labels, more = encode(cells, ~mask, OWN)  # groups and frequent values as the learner has them
                merged = kind == "categorical" and bool(more)
                outs = np.bincount(state[mask], minlength=len(labels)).tolist()
                kept = np.bincount(state[~mask], minlength=len(labels)).tolist()
                gap = max(abs(x * b - y * a) for x, y in zip(outs, kept, strict=True))  # whole numbers: 20 is 20
                states = [
                    {"state": s, "is": i, "left_out": _share(x, a), "kept": _share(y, b)}
                    for s, i, x, y in zip(labels, _kinds(labels, kind, empty, merged), outs, kept, strict=True)
                ]
                large = 100 * gap >= LARGE_POINTS * a * b
                columns.append((gap, {"column": c, "points": _share(gap, a * b), "large": large, "states": states}))
            columns.sort(key=lambda x: -x[0])  # stable: on a tie, the first in the file
            found.append({"table": t, "left_out": a, "kept": b, "columns": [c for _, c in columns]})
        return found


def _load(
    ch: _Checker, links: list[_Link], dropped: set[tuple[str, str]]
) -> tuple[Loaded, list[dict], RawDatabase, dict[str, np.ndarray | str]]:
    """The kept rows and tables in the learner's data model, by the evaluation's rules for columns (``OWN``); and how each column
    is treated, in the order to start with. Then what :func:`preprocess` got, to learn from fewer rows."""
    names = [t for t in ch.db.tables if t not in ch.no_table]
    tables, new_row, users = {}, {}, set()
    for t in names:
        raw, keep = ch.db.tables[t], np.flatnonzero(~ch.out[t]).tolist()
        # Every key column is an identifier, also one whose link points at a table that is left out
        ids = [c for c in raw.columns if c in ch.identifiers(t) - ch.learned_parts(t)]
        kinds, data = dict(raw.kinds), {c: [v[i] for i in keep] for c, v in raw.data.items()}
        for (tt, c), treat in ch.treat.items():
            # The usual treatment isn't a choice: the column keeps its reason, and each round of the test judges it again
            if tt != t or c in ids or treat == _TREAT.get(_classify(t, c, data[c], kinds.get(c), OWN)[0], LEAVE_OUT):
                continue
            if treat != LEAVE_OUT and len({"" if _is_missing(v) else _label(v) for v in data[c]}) < 2:
                raise DataCheckError(f"choices: {t}.{c} has only one value, so it can only be left out")
            kinds[c] = _KIND_OF[treat]
            users.add((t, c))
        kinds |= {c: "drop" for tt, c in dropped if tt == t}
        tables[t] = RawTable(t, raw.columns, data, ids, kinds, ch.learned_parts(t))
        new_row[t] = np.cumsum(~ch.out[t]) - 1
    # One link a column: a used one wins over one that isn't, whatever their order in the file
    named: dict[str, _Link] = {}
    for k in sorted((k for k in links if k.fk.references in tables), key=lambda k: k.unused is not None):
        named.setdefault(k.name, k)
    fks = [k.fk for k in links if named.get(k.name) is k]
    given = {name: k.unused or new_row[k.fk.references][k.target[~ch.out[k.fk.table]]] for name, k in named.items()}
    db = RawDatabase(ch.db.name, tables, fks)
    ld = preprocess(db, OWN, links=given)
    ld.keys = {t: (ch.key[t], [ch.keys[t][i] for i in np.flatnonzero(~ch.out[t])]) for t in names if ch.key.get(t)}
    for n in ld.notes:
        if (n["table"], n["column"]) in dropped:
            n["reason"] = "it has empty values, and you chose not to learn it"
    for k in links:
        if k.fk.references not in tables:
            ld.notes.append(
                {
                    "table": k.fk.table,
                    "column": "+".join(k.fk.columns),
                    "action": "relation skipped",
                    "reason": k.unused,
                }
            )
    # The evaluation sorts tables by name when no link decides; the user expects the order of their own file. A part of a key is known
    # before the rest of its row, so it comes first: at the end it could explain nothing (#3315)
    in_file = [
        (t, c)
        for t in _table_order(db, by_name=False)
        for c in sorted(tables[t].columns, key=lambda c, t=t: (t, c) not in ch.parts)
    ]
    order = ch.order or ch.db.order
    if order and not ch.order:
        order = _with_parts(order, [at for at in in_file if at in ch.parts and _name(at) in ld.values], in_file)
    if order:
        # A choice can take a column away from the user's list; it can't add one
        gone = [a for a in ld.order if a not in order]
        if gone:
            raise DataCheckError(
                f"{'choices' if ch.order else 'database.json'}: 'order' doesn't list {', '.join(gone)}"
            )
        ld.order = [a for a in order if a in ld.values]
    else:
        ld.order = [a for a in map(_name, in_file) if a in ld.values]
    facts = column_facts(ld, db, dropped, users, in_file)
    for f in facts:
        # A link to a table that is left out was given to ``preprocess`` as a key, to keep it an identifier
        if f["reason"] == "key" and f["column"] not in ch.key.get(f["table"], ch.db.tables[f["table"]].primary_key):
            f["reason"] = "link"
    _say_parts(ch, ld, db, facts)
    return ld, facts, db, given


def _with_parts(order: list[str], parts: list[ColumnOf], in_file: list[ColumnOf]) -> list[str]:
    """An order that was written for the tables, with the ``parts`` that it doesn't name: each before the other columns of its table."""
    order, place = list(order), {_name(at): i for i, at in enumerate(in_file)}
    missing = [at for at in parts if _name(at) not in order]
    for at in missing:
        new = {_name(x) for x in missing}
        mine = [i for i, a in enumerate(order) if a not in new and a in place and in_file[place[a]][0] == at[0]]
        later = [i for i, a in enumerate(order) if place.get(a, -1) > place[_name(at)]]
        order.insert((mine or later or [len(order)])[0], _name(at))
    return order


def _say_parts(ch: _Checker, ld: Loaded, db: RawDatabase, facts: list[dict]) -> None:
    """Add to the facts what the user can do about a column of a key or a link (#3315): its usual treatment if they learn it, or the
    column that is learned in its place. The notes for the import report say the same."""
    said, can = {}, set()
    for f in facts:
        at = f["table"], f["column"]
        if part := ch.parts.get(at):
            cells = db.tables[at[0]].data[at[1]]
            kind, _, why = _classify(*at, cells, ch.db.tables[at[0]].kinds.get(at[1]), OWN)
            if kind == "numeric" and len(_encode_numeric(cells, np.ones(len(cells), dtype=bool), OWN)[2]) < 1:
                kind, why = "drop", "one-group"
            f["part"] = {
                "of": part.of,
                "points_here": list(map(_at, part.points_here)),
                "same_values": list(map(_at, part.same_values)),
                "usual": _TREAT.get(kind, LEAVE_OUT),
                "why": why,
            }
            if f["part"]["usual"] in (NUMBER, CATEGORY):
                can.add(at)
            if not f["learn"] and ch.treat.get(at, f["part"]["usual"]) == DATE:
                f["treat"] = DATE  # as any other date: it isn't learned, and can order the rows
    for f in facts:
        at = f["table"], f["column"]
        if there := [b for b in ch.ends.get(at, ()) if b in can or b not in ch.parts]:
            f["learned_as"] = list(map(_at, there))
        if not f["learn"] and ("part" in f or "learned_as" in f):
            said[at] = column_text(f)
    for n in ld.notes:
        if n["action"] == "dropped" and (n["table"], n["column"]) in said:
            n["reason"] = said[n["table"], n["column"]]


def _kinds(labels: list[str], kind: str, empty: bool, merged: bool, rules: Rules = OWN) -> list[str]:
    """What each state is: a ``value``, a ``group`` of numbers, ``other`` or ``missing``. A value can be called *other* too."""
    found = ["group" if kind == "numeric" else "value"] * len(labels)
    if empty:
        found[-1] = "missing"
    if merged:
        found[rules.keep_values] = "other"
    return found


_TREAT = {"numeric": NUMBER, "categorical": CATEGORY, "date": DATE}
_KIND_OF = {**{treat: kind for kind, treat in _TREAT.items()}, LEAVE_OUT: "drop"}


def limit(x: float) -> float | None:
    """A cut point for JSON, which has no infinity."""
    return x if math.isfinite(x) else None


def _rounded_up(cut: float, values: Sequence[float], whole: bool, equal: bool) -> float | None:
    """The smallest number with six digits above ``cut``, or not below it when ``equal``. It has more digits if a value lies
    between the two or on it, so that each of ``values`` stays on its side. With more than six digits it isn't the cut itself, unless
    nothing lies between the cut and the next value. ``None`` for a cut that isn't a number."""
    if math.isinf(cut):
        return None
    above = min((v for v in values if v > cut), default=math.inf)
    size = cut or (above if math.isfinite(above) else 1.0)
    for digits in range(6, 17):
        unit = Decimal(1).scaleb(Decimal(repr(size)).adjusted() - digits + 1)
        if whole:
            unit = max(unit, Decimal(1))
        steps = (Decimal(repr(cut)) / unit).to_integral_value(ROUND_CEILING if equal else ROUND_FLOOR)
        found = float(steps * unit if equal else steps * unit + unit)
        if equal and digits > 6 and found == cut:  # a long number that a row may have: the next one says as much
            found = float(steps * unit + unit)
        if (cut <= found if equal else cut < found) and found < above:
            return found
    if equal:
        return cut
    return math.floor(cut) + 1.0 if whole else math.nextafter(cut, math.inf)


def group_edges(cuts: Sequence[float], values: Sequence[float], whole: bool) -> list[float | None]:
    """Where each group but the first begins, for a model that has the numbers themselves (#3398). A number that is exactly a cut
    point is in the lower group, so a group begins above it. The model may be given to others and a cut can be a value of the user's
    tables, so the edge is the cut rounded up to six digits, as the group's name has it, or to as many more as keep each of ``values`` in its group."""
    return [_rounded_up(float(cut), values, whole, equal=False) for cut in cuts]


def shared_limits(cuts: Sequence[float], values: Sequence[float], whole: bool) -> list[float | None]:
    """The limits of the groups for a file that may be given to others (#4392): each cut rounded up as in ``group_edges``. A group
    includes its limit, so a cut that is short already, such as 72.5, stays as it is."""
    return [_rounded_up(float(cut), values, whole, equal=True) for cut in cuts]


def numbers(cells: Iterable) -> list[float]:
    """The numbers of a column, without the cells that have none."""
    return [x for x in map(_to_float, cells) if x is not None and math.isfinite(x)]


def column_facts(
    ld: Loaded,
    db: RawDatabase,
    chosen: set[ColumnOf] = frozenset(),
    users: set[ColumnOf] = frozenset(),
    in_file: list[ColumnOf] | None = None,
) -> list[dict]:
    """How each column of ``db`` is treated in ``ld``, and why (#3029): the columns to learn in ``ld.order``, and each of the
    others where its table and the file put it, or ``in_file``. ``chosen`` are the columns the user left out because of their empty values, and ``users``
    those for which they chose another treatment than the usual one.

    Groups, kept values and counts are read off ``ld``. Counts are over all the rows of ``db``, also when ``ld`` was prepared
    from some of them (``train_rows``)."""
    by_name = {(c.table, c.column): c for c in ld.columns}
    template = {f"{t}.{c}": (t, c) for t, c in by_name}
    in_file = in_file or [(t, c) for t in _table_order(db, by_name=False) for c in db.tables[t].columns]
    to_learn = iter([template[a] for a in ld.order])
    found = []
    for at in in_file:
        t, c = at = next(to_learn) if by_name[at].learned else at
        col, cells = by_name[at], db.tables[t].data[c]
        reason = "chosen" if at in chosen else col.reason
        if at in users and reason == "declared":
            reason = USER
        written = Counter(cells)  # each spelling once: a long column has few
        empty = sum(k for v, k in written.items() if _is_missing(v))
        fact = {
            "table": t,
            "column": c,
            "treat": _TREAT.get(col.kind, LEAVE_OUT),
            "reason": reason,
            "learn": col.learned,
            "rows": len(cells),
            "empty": empty,
            "different": len({_label(v) for v in written if not _is_missing(v)}),
        }
        if col.learned:
            name = f"{t}.{c}"
            labels = ld.labels[name]
            rows = np.bincount(ld.values[name], minlength=len(labels)).tolist()
            is_a = _kinds(labels, col.kind, bool(empty), bool(col.merged), ld.rules)
            fact["states"] = [{"state": s, "is": i, "rows": k} for s, i, k in zip(labels, is_a, rows, strict=True)]
            if col.kind == "numeric":
                cuts = [limit(x) for x in col.cuts]
                fact["cuts"] = cuts
                known = numbers(written)
                if known:
                    fact["whole"] = all(x.is_integer() for x in known)
                    fact["edges"] = group_edges(col.cuts, known, fact["whole"])
                    fact["limits"] = shared_limits(col.cuts, known, fact["whole"])
                    fact["smallest"], fact["largest"] = min(known), max(known)
                if are_years(c, written):
                    fact["years"] = True
                for s, limits in zip(fact["states"], group_limits(cuts), strict=False):
                    s |= limits
            # whatever the order is; in a given one, only those above it
            near = {x.attr for x in candidate_slots(ld.schema, name, MAX_LINKS)}
            fact["can_depend_on"] = [a for a in ld.order if a in near]
            if col.merged:
                fact["other"] = {
                    "different": len(col.merged),
                    "rows": rows[ld.rules.keep_values],
                    "values": list(col.merged[:MERGED_LISTED]),
                }
        found.append(fact)
    return found


def check_data(source: str | Path, choices: list[dict] | None = None, reading: Reading | None = None) -> Check:
    """List every problem in the user's tables, apply the choices (or the defaults) and, if nothing is left to decide,
    give the tables in the learner's data model. Reads the source and writes nothing."""
    src = read_source(source, reading)
    asked = choices if isinstance(choices, Choices) else Choices(choices or ())
    ch = _Checker(src, asked.of(check_choices(asked)))
    ch.blocked += [f"{f['file']}{': line ' + str(f['line']) if f['line'] else ''}: {f['reason']}" for f in src.not_read]
    if any(f["file"] == "database.json" for f in src.not_read):
        # Its keys can't be trusted, and "no key is stated" about every table would hide the real problem
        return Check(src, _report(ch, [], [], None, []), asked.of(()), [], None)
    ch.table_keys()
    links = ch.links()
    ch.leave_rows_out(links)
    ch.find_parts(links)
    ch.check_columns()
    dropped = ch.empty_values()
    ch.one_of_the_same(dropped)
    for t, mask in ch.out.items():
        if len(mask) and mask.all():
            ch.blocked.append(f"{t}: every row would be left out")
    if ch.db.tables and len(ch.no_table) == len(ch.db.tables):
        ch.blocked.append("every table is left out")
    loaded, columns, db, given = (None, [], None, {}) if ch.blocked else _load(ch, links, dropped)
    left_out = [
        {"table": t, "row": int(i) + 1, "key": " + ".join(ch.keys[t][i] or ()), "reason": ch.why[t][int(i)]}
        | _why(ch.why[t][int(i)])
        for t, mask in ch.out.items()
        for i in np.flatnonzero(mask)
    ]
    fields = ("problem", "table", "columns", "references", "choice", "key", "links", "by")
    kept = [{k: p[k] for k in fields if k in p} for p in ch.problems if p["choice"]]
    kept += [{"columns": [], **{k: c[k] for k in fields if k in c}, "by": USER} for c in ch.changed]
    for p in ch.problems:
        if "proposed" in p:
            guess = {"choice": CHOOSE_KEY, **p["proposed"], "by": PROPOSED}
            kept.append({"problem": NO_KEY, "table": p["table"], "columns": [], **guess})
    report = _report(ch, links, ch.who_is_left_out(), loaded, columns)
    report["dates"] = [bytime.facts(c) for c in bytime.date_columns(db)] if db else []
    return Check(src, report, asked.of(kept), left_out, loaded, db, given)


def _seen(column: str, cells: list) -> dict:
    """What the page of a table's keys shows about a column: how many different values, and one of them."""
    values = {key_part(v) for v in set(cells) if not blank(v)}
    return {
        "column": column,
        "different": len(values),
        "example": next((key_part(v) for v in cells if not blank(v)), None),
    }


def _first(raw: RawTable) -> list[list[str | None]]:
    """The first rows as they were read, a cell for each column; an empty cell is None, and a long one is cut."""

    def shown(v) -> str | None:
        if blank(v):
            return None
        s = str(v)
        return s if len(s) <= FIRST_CELL else s[: FIRST_CELL - 1] + "\N{HORIZONTAL ELLIPSIS}"

    return [[shown(raw.data[c][i]) for c in raw.columns] for i in range(min(raw.n, FIRST_ROWS))]


def _tried(ch: _Checker, t: str) -> dict:
    """The key that doesn't tell the rows of a table apart, the user's or the stated one, with how many different ones there are."""
    asked = ch.asked.get((NO_KEY, t, (), None), {})
    key = list(asked.get("key") or ch.db.tables[t].primary_key)
    if t in ch.key or t in ch.no_table or not key or any(c not in ch.db.tables[t].data for c in key):
        return {}
    different = {k for k in row_keys(ch.db.tables[t], key) if k is not None}
    return {"tried": {"key": key, "different_keys": len(different)}}


def _parts(ch: _Checker, k: _Link) -> dict:
    """For each column of a link, how many different values it has and how many of those the other table has in its column."""
    if k.target is None:
        return {}

    def values(table: str, c: str) -> set[str]:
        return {key_part(v) for v in set(ch.db.tables[table].data[c]) if not blank(v)}

    parts = []
    for c, r in zip(k.fk.columns, k.there, strict=True):
        there = values(k.fk.references, r)
        # NA is an empty cell, unless the other table has it: it can be a country
        here = {v for v in values(k.fk.table, c) if v in there or not _is_missing(v)}
        parts.append({"column": c, "ref_column": r, "different": len(here), "found": len(here & there)})
    return {"parts": parts}


def _waits(k: _Link) -> bool:
    """Whether the user still has to confirm a proposed link or give it up."""
    return k.by == PROPOSED and k.unused in (None, ONLY_PROPOSED)


def _given_up(ch: _Checker, k: _Link, links: list[_Link]) -> dict:
    """For a link that is only proposed, how each of its columns would be treated if the user said that it isn't a link: by the
    usual rules, on the rows kept (#3560). Without the columns that this doesn't free: those of the key, and those the user left out.
    A column that is in other waiting links too names them: it is only free when all of them are given up."""
    t, raw = k.fk.table, ch.db.tables[k.fk.table]
    if not _waits(k):
        return {}
    found, kept = [], np.flatnonzero(~ch.out[t]).tolist()
    for c in k.fk.columns:
        if c in ch.key[t] or (t, c) in ch.treat:
            continue
        cells = [raw.data[c][i] for i in kept]
        kind, _, reason = _classify(t, c, cells, raw.kinds.get(c), OWN)
        different = len({_label(v) for v in cells if not _is_missing(v)})
        treat = _TREAT.get(kind, LEAVE_OUT)
        learn = treat in (NUMBER, CATEGORY)
        found.append({"column": c, "treat": treat, "reason": reason, "learn": learn, "different": different})
        if treat == CATEGORY and different > OWN.max_plain:
            found[-1]["other"] = different - OWN.keep_values  # as many values share the state "other"
        also = [o.fk for o in links if o is not k and o.fk.table == t and c in o.fk.columns and _waits(o)]
        if also:
            found[-1]["also_in"] = [{"columns": list(f.columns), "references": f.references} for f in also]
    return {"if_not_a_link": found}


def ask_limit(states: int) -> int:
    """About how many rows of one parent UnBBayes can still take into one question, when the column read in them has
    ``states`` states: it builds a table with a row for each combination (18 with two states, 12 with three; see
    docs/scaling-related-instances.md)."""
    return round(math.log(TABLE_CELLS) / math.log(states))


def _related(ch: _Checker, k: _Link, columns: list[dict]) -> dict:
    """The most rows that one parent has over the link ``k``, and, once the columns are known, above how many Ask may not
    be able to answer: for the column with the most states, which has the lowest limit."""
    if k.unused is not None or k.target is None:
        return {}
    kept = k.target[~ch.out[k.fk.table]]
    each = np.bincount(kept[kept >= 0]) if (kept >= 0).any() else np.zeros(1, dtype=int)
    found = {"most_rows": int(each.max())}
    sizes = [(len(c["states"]), c["column"]) for c in columns if c["table"] == k.fk.table and c["learn"]]
    limits = [(ask_limit(r), column) for r, column in sizes if r > 1]  # with one state there is only one combination
    if limits:
        limit, column = min(limits, key=lambda x: x[0])
        found |= {"ask_limit": limit, "ask_limit_column": column, "above_limit": int((each > limit).sum())}
    return found


def _report(ch: _Checker, links: list[_Link], who: list[dict], loaded: Loaded | None, columns: list[dict]) -> dict:
    src = ch.source
    tables = []
    for t, raw in ch.db.tables.items():
        mask = ch.out.get(t)
        named = {k for k in ch.keys.get(t, ()) if k is not None}
        row = {
            "table": t,
            "rows": raw.n,
            "key": ch.key.get(t),
            "key_by": ch.key_by.get(t),
            "different_keys": len(named),
        }
        row |= {"used": t not in ch.no_table, "columns": [_seen(c, raw.data[c]) for c in raw.columns]}
        row |= {"first": _first(raw), **_tried(ch, t)}
        if t in ch.no_table:
            row |= {"kept": 0, "left_out": raw.n, "belong_to": {}}
        else:
            out = int(mask.sum()) if mask is not None else 0
            row |= {"kept": raw.n - out, "left_out": out, "belong_to": dict(ch.through[t])}
        tables.append(row)
    unused = [c for k, c in ch.asked.items() if k not in ch.used]
    return {
        "v": 1,
        "source": src.name,
        "keys_from": src.keys_from,
        "inputs": dict(sorted(ch.db.inputs.items())),
        "ready": loaded is not None,
        "to_settle": ch.blocked,
        "files_not_read": src.not_read,
        "files_not_listed": src.not_listed,
        "problems": ch.problems,
        "choices_not_used": unused,
        "tables": tables,
        "links": [
            {
                "table": k.fk.table,
                "columns": list(k.fk.columns),
                "references": k.fk.references,
                "ref_columns": list(k.there),
                "by": k.by,
                "rows": ch.db.tables[k.fk.table].n,
                "match": None if k.target is None else int((k.target >= 0).sum()),
                "used": k.unused is None,
                "reason": k.unused,
                **_why(k.unused),
                **_parts(ch, k),
                **_related(ch, k, columns),
                **_given_up(ch, k, links),
            }
            for k in links
        ],
        "who_is_left_out": who,
        "columns": columns,
        "dates": [],
    }


# --------------------------------------------------------------------------------------
# The report in words
# --------------------------------------------------------------------------------------


def _closest_text(c: dict, rows: int) -> str:
    """How close the columns that almost name each row come, with an example of what is in the way."""
    said = []
    if c["repeats"]:
        said.append(f"the same in {c['repeats']:,} (such as {_words(c['example'])})")
    if c["empty"]:
        said.append(f"empty in {c['empty']:,}")
    return f" {_words(c['key'])} comes closest: of {_rows(rows)}, it is {' and '.join(said)}."


def problem_text(p: dict) -> str:
    """One problem as a sentence, with its table, its column and its count."""
    where, cols = p["table"], " + ".join(p["columns"])
    if p["problem"] == NO_KEY:
        said = f"{where}: {p['reason']}."
        if guess := p.get("proposed"):
            said += f" Proposed key: {' + '.join(guess['key'])}."
            if guess.get("links"):  # none are proposed for a table that states its own
                links = [f"{' + '.join(k['columns'])} to {k['references']}" for k in guess["links"]]
                said += f" Proposed links: {_listed(links)}."
        if close := p.get("closest"):
            said += _closest_text(close, p["of"])
        if p.get("links_later"):
            said += " Links between it and other tables can only be proposed once it has a key."
        return said
    if p["problem"] == UNMATCHED_KEY:
        named = ", ".join(e["value"] for e in p["examples"]) + (", ..." if p["different"] > len(p["examples"]) else "")
        said = f"{where}.{cols} names a row that isn't in {p['references']} in {p['rows']:,} of {_rows(p['of'])} ({named})."
        if near := p.get("as_numbers"):
            said += f" {near['rows']:,} of them would match if {near['key']} and {near['value']} were the same key."
        return said
    odd = [e["value"] for e in p.get("written_as", []) if e["value"]]
    said = f" Counted as empty: {', '.join(odd)}." if odd else ""
    return f"{where}.{cols} is empty in {p['rows']:,} of {_rows(p['of'])}.{said}"


def to_decide(r: dict) -> list[dict]:
    """The links that are only proposed, so that the user still has to confirm each one or give it up."""
    return [k for k in r["links"] if "if_not_a_link" in k]


def _as_column(x: dict) -> str:
    """What learning a column of a proposed link would mean, once the link is given up."""
    if not x["learn"]:
        return f"{x['column']} still isn't learned. {_WHY[x['reason']]}"
    if also := x.get("also_in"):
        to = _listed(list(dict.fromkeys(k["references"] for k in also)))
        links, all_of = ("link", "both") if len(also) == 1 else ("links", "all of them")
        alone = _as_column({k: v for k, v in x.items() if k != "also_in"})
        return f"{x['column']} is also in the proposed {links} to {to}, so it is learned only if you give up {all_of}. Then {alone}"
    if x["treat"] == NUMBER:
        return f"{x['column']} is learned as a number, in groups."
    if others := x.get("other"):
        return f'{x["column"]} is learned with its {x["different"] - others} most frequent values. The {others:,} others become "other".'
    return f"{x['column']} is learned with its {x['different']} values."


def proposed_text(k: dict) -> str:
    """A link that is only proposed: what it does now, and what each of the two ways out means (#3560)."""
    cols, free = k["columns"], k["if_not_a_link"]
    said = [f"We think {k['table']}.{' + '.join(cols)} names a row of {k['references']}."]
    learned = [x["column"] for x in free if x["learn"]]
    if learned:
        said.append(
            f"Until you decide, the link isn't used and {_listed(learned)} {'is' if len(learned) == 1 else 'are'}n't learned."
        )
        freed = [x["column"] for x in free if x["learn"] and "also_in" not in x]
        what = "an ordinary column" if len(freed) == 1 else "ordinary columns"
        said.append(
            f"Confirm the link, or say that it isn't one{f' to learn {_listed(freed)} as {what}' if freed else ''}."
        )
    else:
        said.append("Until you decide, the link isn't used. Confirm it, or say that it isn't one.")
    if free:
        said.append(f"If it isn't a link: {' '.join(map(_as_column, free))}")
    return " ".join(said)


def link_choices(r: dict) -> list[dict]:
    """For each table with proposed links, the two entries for ``choices`` of ``choices.json``: all of them confirmed, and none."""
    tables: dict[str, list[dict]] = {}
    for k in to_decide(r):
        tables.setdefault(k["table"], []).append({"columns": k["columns"], "references": k["references"]})
    key = {t["table"]: t["key"] for t in r["tables"]}
    found = []
    for t, links in tables.items():
        entry = {"problem": NO_KEY, "table": t, "columns": [], "choice": CHOOSE_KEY, "key": key[t]}
        found.append({"table": t, "confirm": entry | {"links": links}, "give_up": entry | {"links": []}})
    return found


def render_proposed(texts: list[str], choices: list[dict]) -> list[str]:
    """The part of a report about the links that are only proposed: what :func:`proposed_text` and :func:`link_choices` say.
    ``learn-data``'s report has it too, for a user who skips ``check-data``."""
    if not texts:
        return []
    out = ["## Proposed links", ""]
    out += [f"- {_cell(x)}" for x in texts]
    out += [
        "",
        (
            "Put one line for each table under `choices` in `choices.json`, in place of the table's entry if it has one. "
            "`links` replaces all the links of the table: the links you name are confirmed, and the others are given up."
        ),
        "",
    ]
    for x in choices:
        several = len(x["confirm"]["links"]) > 1
        out += [f"{_cell(x['table'])}: to confirm the link{'s' * several}", ""]
        out += ["```json", json.dumps(x["confirm"], ensure_ascii=False), "```", ""]
        out += [f"{_cell(x['table'])}: to say that {'they are not links' if several else 'it is not a link'}", ""]
        out += ["```json", json.dumps(x["give_up"], ensure_ascii=False), "```", ""]
    return out


_WHY = {
    "key": "It names the table's rows, so it isn't learned.",
    "link": "It is a link to another table, so it isn't learned.",
    "chosen": "It has empty values, and you chose not to learn it.",
    "one-value": "Only one value.",
    "all-empty": "Every row is empty.",
    "one-group": "Nearly all its numbers are the same, so it has only one group.",
    "identifier": "Looks like an identifier: every row has a different value.",
    "free-text": "Looks like free text.",
    "date": "A date isn't learned. It can order the rows, to test on later ones.",
    "few-numbers": "Few different numbers, so each is a state.",
    "declared": "database.json says so.",
    USER: "You chose it.",
}


_PART = {"key": "Part of the key.", "link": "Part of a link that isn't used."}


def _listed(words: list[str]) -> str:
    return " and ".join([", ".join(words[:-1]), words[-1]] if len(words) > 1 else words)


def _number(x: float | None, year: bool = False, digits: int = 6) -> str:
    """A cut point as a person writes it: 1,500,000 and not 1.5e+06, but the year 1999. ``digits`` are for one that isn't whole."""
    if x is None:
        return "infinity"
    if year or not (x.is_integer() or abs(x) >= 1e-6) or abs(x) >= 1e15:
        return f"{x:.{digits}g}"
    if x.is_integer():
        return f"{int(x):,}"
    digits = max(digits, len(str(int(abs(x)))))
    return f"{Decimal(f'{x:.{digits}g}'):,f}"


FULL_DIGITS = 12  # a limit with so many digits at most is written in full


def _digits(cuts: Sequence[float | None]) -> int:
    """How many digits the limits need: six, or more when one that was rounded has more (#4392). A quantile such as 71.00065333333333 doesn't count."""
    needed = [
        len(Decimal(repr(x)).normalize().as_tuple().digits) for x in map(float, (c for c in cuts if c is not None))
    ]
    return max([6, *(n for n in needed if n <= FULL_DIGITS)])


def group_names(cuts: Sequence[float | None], years: bool = False) -> list[str]:
    """The groups of a column of numbers in words, the lowest first. The one place that names them, for ``check-data``, the report
    and ``ask`` (#3575). A number that is exactly a cut point is in the lower group."""
    if not cuts:
        return ["any number"]
    for digits in range(_digits(cuts), 18):  # as many as it takes to tell two limits apart
        edges = [_number(x, years, digits) for x in cuts]
        if len(set(edges)) == len(edges):
            break
    return [f"up to {edges[0]}", *(f"{a} to {b}" for a, b in pairwise(edges)), f"over {edges[-1]}"]


def group_limits(cuts: Sequence[float | None]) -> list[dict]:
    """The limits of each group: more than ``over``, and not more than ``up_to``. ``None`` where the group is open."""
    return [{"over": low, "up_to": high} for low, high in pairwise([None, *cuts, None])]


def column_text(c: dict) -> str:
    """Why a column is treated as it is, in words; for a number its groups, and for a category what becomes *other*."""
    if not c["learn"] and (part := c.get("part")):
        said = [_PART[part["of"]]]
        if here := [_name(x.values()) for x in part["points_here"]]:
            said.append(f"{_listed(here)} {'points' if len(here) == 1 else 'point'} here.")
        if c["reason"] == "chosen" or c["treat"] == DATE or part["usual"] not in (NUMBER, CATEGORY):
            said.append(_WHY[c["reason"] if c["reason"] == "chosen" else "date" if c["treat"] == DATE else part["why"]])
        else:
            said.append(f"It is learned only if you choose it, as a {part['usual']}.")
        return " ".join(said)
    if there := c.get("learned_as"):
        tables = _listed(list(dict.fromkeys(x["table"] for x in there)))
        return f"It finds the row in {tables}. It can be learned as {' or '.join(_name(x.values()) for x in there)}."
    said = [_WHY[c["reason"]]] if c["reason"] in _WHY else []
    states = c.get("states", [])
    groups = [s for s in states if s["is"] == "group"]
    if groups:
        said.append(
            f"{len(groups)} groups: {', '.join(group_names(c.get('limits', c['cuts']), c.get('years', False)))}."
        )
    if other := c.get("other"):
        k = other["different"]
        many = f"The {k:,} other values, in {_rows(other['rows'])}, become" if k > 1 else ""
        one = f"The other value, in {_rows(other['rows'])}, becomes"
        said.append(f'Keeps {_listed([s["state"] for s in states if s["is"] == "value"])}. {many or one} "other".')
    elif c["treat"] == "category" and c["reason"] != "few-numbers":
        said.append(f"{c['different']} different values, and each is a state.")
    if c["learn"] and c["empty"]:
        said.append(f'Empty in {_rows(c["empty"])}, which is the state "missing".')
    return " ".join(said)


def date_text(d: dict) -> str:
    """What a column of dates holds, what can't be read in it, and the test on later rows that it allows."""
    said = [f"{d['table']}.{d['column']}:"]
    said.append(f"from {d['first']} to {d['last']}." if d["first"] else "no date can be read.")
    if d["empty"]:
        said.append(f"Empty in {_rows(d['empty'])}.")
    if d["unreadable"]:
        shown = ", ".join(x["value"] for x in d["examples"])
        said.append(f"Not a date like 2024-01-31 in {_rows(d['unreadable'])}, such as {shown}.")
    if d["proposed"]:
        s = d["by"][d["proposed"]]
        said.append(
            f"The test is on the last {s['test']} of {s['periods']} {d['proposed']}s: {_rows(s['test_rows'])} on {s['test_days']:,} "
            f"{'day' if s['test_days'] == 1 else 'days'}, from {s['test_from']} on."
        )
    elif d["first"]:
        said.append("All the rows are from one day, so later rows can't be tested.")
    return " ".join(said)


_DONE = {
    LEAVE_ROWS_OUT: "those rows are left out",
    DROP_LINK: "the rows are kept, and the link isn't used",
    LEARN_MISSING: '"missing" is learned as a state',
    LEAVE_COLUMN_OUT: "the column isn't learned",
    LEAVE_TABLE_OUT: "the table is left out",
}


def choice_text(p: dict) -> str:
    """The choice for a problem in the terminal."""
    if p.get("treat") == LEAVE_OUT:
        return "you left the column out"
    return p["choice"] or "to decide"


def _cell(v) -> str:
    """Text of the user's, safe inside a Markdown table."""
    return re.sub(r"\s+", " ", str(v)).replace("\\", "\\\\").replace("|", "\\|")


def render_check(r: dict) -> str:
    """The first part of ``import-report.md``: files, problems and choices, rows kept, and who is left out."""
    out = [f"# Your tables: {_cell(r['source'])}", ""]
    if r["to_settle"]:
        out += ["**Not ready to learn.** Still to settle:", ""] + [f"- {_cell(x)}" for x in r["to_settle"]] + [""]
    if r["files_not_listed"]:
        out += [f"Not in `database.json`, so not read: {_cell(', '.join(r['files_not_listed']))}.", ""]
    if r["problems"]:
        out += ["## Problems and choices", "", "| problem | choice | made by |", "|---|---|---|"]
        for p in r["problems"]:
            done = (
                "the column isn't learned, because you left it out"
                if p.get("treat") == LEAVE_OUT
                else f"its key is {' + '.join(p['key'])}"
                if p["choice"] == CHOOSE_KEY
                else _DONE.get(p["choice"], "**to decide**")
            )
            out.append(f"| {_cell(problem_text(p))} | {_cell(done)} | {p['by'] or ''} |")
        out.append("")
    if r["choices_not_used"]:
        out += [
            f"{len(r['choices_not_used'])} of your choices match no problem in these tables, so they did nothing.",
            "",
        ]
    out += [
        "## Rows kept",
        "",
        "| table | kept | left out | of those, they belong to a left-out row of |",
        "|---|---:|---:|---|",
    ]
    for t in r["tables"]:
        belong = ", ".join(f"{o} ({k:,})" for o, k in t["belong_to"].items())
        name = t["table"] + ("" if t["used"] else " (left out)")
        out.append(f"| {_cell(name)} | {t['kept']:,} | {t['left_out']:,} | {_cell(belong)} |")
    out.append("")
    out += render_proposed([proposed_text(k) for k in to_decide(r)], link_choices(r))
    unused = [k for k in r["links"] if not k["used"] and "if_not_a_link" not in k]
    if unused:
        out += ["## Links not used", ""]
        out += [
            f"- {_cell(k['table'])}.{_cell(' + '.join(k['columns']))} to {_cell(k['references'])}: {_cell(k['reason'])}"
            for k in unused
        ]
        out.append("")
    if r["links"]:
        out += ["## Links", "", "| link | to | rows that match | used |", "|---|---|---|---|"]
        for k in r["links"]:
            match = "" if k["match"] is None else f"{k['match']:,} of {k['rows']:,}"
            used = "once you confirm it" if "if_not_a_link" in k else "yes" if k["used"] else f"no: {k['reason']}"
            to = f"{k['references']}.{' + '.join(k['ref_columns'])}" if k["ref_columns"] else k["references"]
            out.append(
                f"| {_cell(k['table'])}.{_cell(' + '.join(k['columns']))} | {_cell(to)} | {match} | {_cell(used)} |"
            )
        out.append("")
    # Nobody expects to lose a column by confirming a link, and there is a way around it (#3313)
    for k in r["links"]:
        if len(k["columns"]) > 1 and (k["used"] or k["by"] == PROPOSED):
            *first, last = map(_cell, k["columns"])
            used = "would be" if r["ready"] and k["by"] == PROPOSED else "are"
            out += [
                (
                    f"**The columns {', '.join(first)} and {last} {used} used to find the row in {_cell(k['references'])}, so they aren't learned "
                    f"at first.** If one of them matters, tick it on *Columns*, where it is listed with {_cell(k['references'])}, or name it under "
                    "`columns` in `choices.json`. A date, or a column that is a link by itself, can't be learned."
                ),
                "",
            ]
    if many := [k for k in r["links"] if k.get("above_limit")]:
        out += ["## Many rows for one parent", ""]
        for k in many:
            t, to = _cell(k["table"]), _cell(k["references"])
            out.append(
                f"- {t}.{_cell(' + '.join(k['columns']))}: one row of {to} has {k['most_rows']:,} rows of {t}. The learner may still find an arc across "
                f"this link. Above about {k['ask_limit']}, Ask may not be able to answer questions that use {_cell(k['ask_limit_column'])}."
            )
        out.append("")
    for w in r["who_is_left_out"]:
        out += [f"## Who is left out of {_cell(w['table'])}", ""]
        if not w["columns"]:
            out += ["The table has no column to compare.", ""]
            continue
        c = w["columns"][0]
        out += [f"| {_cell(c['column'])} | left out ({w['left_out']:,}) | kept ({w['kept']:,}) |", "|---|---:|---:|"]
        out += [f"| {_cell(s['state'])} | {s['left_out']:.0f}% | {s['kept']:.0f}% |" for s in c["states"]]
        said = (
            "**A large difference.** Leaving these rows out changes what the model learns."
            if c["large"]
            else "Much like the rows kept."
        )
        out += ["", f"{said} This is the column where they differ most: {c['points']:.0f} percentage points.", ""]
    if shown := r["columns"]:
        free = {(k["table"], x["column"]): x for k in to_decide(r) for x in k["if_not_a_link"]}

        def why(c: dict) -> str:
            if c["reason"] == "link" and (x := free.get((c["table"], c["column"]))):
                return f"It is in a proposed link. If you say that it isn't one: {_as_column(x)}"
            return column_text(c)

        out += ["## How each column will be treated", ""]
        out += ["In the order to start with: a column can only depend on those above it.", ""]
        out += ["| table | column | treated as | learned | why |", "|---|---|---|---|---|"]
        out += [
            f"| {_cell(c['table'])} | {_cell(c['column'])} | {c['treat'].replace('-', ' ')} | "
            f"{'yes' if c['learn'] else 'no'} | {_cell(why(c))} |"
            for c in shown
        ]
        out.append("")
    if r.get("dates"):
        out += ["## Dates", ""]
        if len(r["dates"]) > 1:
            out += ["Pick the column that orders the rows with `learn-data --date`.", ""]
        out += [f"- {_cell(date_text(d))}" for d in r["dates"]] + [""]
    return "\n".join(out)


# --------------------------------------------------------------------------------------
# The run folder
# --------------------------------------------------------------------------------------


def _clear(run: Path) -> None:
    """Remove what an earlier check wrote, and only that: old tables must not be learned with new choices."""
    data = run / DATA_FOLDER
    schema = data / "schema.json"
    if schema.is_file():
        try:
            types = json.loads(schema.read_text())["types"]
        except (ValueError, KeyError, TypeError):
            raise NotOurFolder(
                f"{run.name}: {DATA_FOLDER}/schema.json is damaged, so its tables can't be replaced; choose another folder"
            ) from None
        for f in [
            *(f"{t}.csv" for t in types),
            "labels.json",
            KEYS_FILE,
            CELLS_FILE,
            MERGED_FILE,
            GROUPS_FILE,
            WARNINGS_FILE,
            "schema.json",
        ]:
            (data / f).unlink(missing_ok=True)
    for f in (CHOICES_FILE, LEFT_OUT_FILE, REPORT_FILE):
        (run / f).unlink(missing_ok=True)
    # If this check is stopped here, the folder says so, and can still be used again
    unfinished = {"v": 1, "ready": False, "to_settle": ["the check didn't finish; run it again"]}
    (run / CHECK_FILE).write_text(json.dumps(unfinished) + "\n", encoding="utf-8")


def write_keys(folder: Path, ld: Loaded) -> None:
    """``keys.json``: table -> ``columns``, and ``keys`` with one list of cells per row (``null``: a part is empty)."""
    keys = {t: {"columns": columns, "keys": rows} for t, (columns, rows) in ld.keys.items()}
    (folder / KEYS_FILE).write_text(json.dumps(keys, ensure_ascii=False) + "\n", encoding="utf-8")


NOT_TO_SHARE = (
    "**Before you share this folder:** it has rows of your tables, with their keys and exact numbers. They are in `data/`, "
    "`check.json`, `left-out.csv` and this report."
)


def write_cells(folder: Path, ld: Loaded, db: RawDatabase) -> None:
    """``cells.json``: column -> the cell of each row, as text (``null``: empty). Only for the columns whose states don't show it: a
    number is in a group, and a rare value is in *other*. ``ask`` shows them; the learner doesn't read them. Without such a column
    there is no file."""
    cells = {}
    for c in ld.columns:
        if c.learned and (c.cuts or c.merged):
            text = key_part if c.kind == "numeric" else _label  # a category's states are named with ``_label``
            raw = db.tables[c.table].data[c.column]
            cells[f"{c.table}.{c.column}"] = [None if _is_missing(v) else text(v) for v in raw]
    if cells:
        (folder / CELLS_FILE).write_text(json.dumps(cells, ensure_ascii=False) + "\n", encoding="utf-8")


def check_place(source: str | Path, run: str | Path) -> None:
    """Refuse a run folder that is in the user's data, or has it inside."""
    src, folder = Path(source).resolve(), Path(run)
    if folder.resolve() == src or src in folder.resolve().parents:
        raise NotOurFolder(f"{folder.name}: choose a run folder outside your data, which is never changed")
    if folder.resolve() in src.parents:  # an earlier check's files are cleared, and these could be among them
        raise NotOurFolder(f"{folder.name}: your data is inside this run folder; choose another run folder")


def write_check(done: Check, folder: Path, first_rows: bool = False) -> None:
    """The files of a check. An earlier check's files in ``folder`` are replaced.

    ``first_rows`` keeps the first rows of each table in ``check.json``. They have every column, also one that the user
    left out, so ``learn-data`` doesn't keep them. Its ``check/`` still isn't to be shared: see :data:`NOT_TO_SHARE`."""
    folder.mkdir(parents=True, exist_ok=True)
    _clear(folder)
    text = render_check(done.report)
    if done.loaded:
        ld, data = done.loaded, folder / DATA_FOLDER
        write_dataset(data, ld.schema, ld.order, ld.skeleton, ld.values)
        (data / "labels.json").write_text(json.dumps(ld.labels, indent=2) + "\n", encoding="utf-8")
        write_keys(data, ld)
        write_cells(data, ld, done.db)
        merged = {
            f"{c['table']}.{c['column']}": {"state": ld.rules.keep_values, **c["other"]}
            for c in done.report["columns"]
            if "other" in c
        }
        if merged:
            (data / MERGED_FILE).write_text(json.dumps(merged, indent=2) + "\n", encoding="utf-8")
        groups = {
            f"{c['table']}.{c['column']}": {
                k: c[k] for k in ("cuts", "limits", "years", "whole", "edges", "smallest", "largest") if k in c
            }
            for c in done.report["columns"]
            if "cuts" in c
        }
        if groups:
            (data / GROUPS_FILE).write_text(json.dumps(groups, indent=2) + "\n", encoding="utf-8")
        if skipped := skipped_relations(ld):
            (data / WARNINGS_FILE).write_text(json.dumps(skipped, indent=2) + "\n", encoding="utf-8")
        text += f"\n{render_import_report(ld).rstrip()}\n\n{NOT_TO_SHARE}\n"
    (folder / REPORT_FILE).write_text(text, encoding="utf-8")
    with open(folder / LEFT_OUT_FILE, "w", newline="", encoding="utf-8") as fh:
        w = csv.DictWriter(fh, ["table", "row", "key", "reason", "why"])
        w.writeheader()
        w.writerows(x | {"why": json.dumps(x["why"], ensure_ascii=False)} if "why" in x else x for x in done.left_out)
    fill_in = {"columns": [], "choice": CHOOSE_KEY, "key": [], "by": TO_DECIDE}
    to_decide = [p for p in done.report["problems"] if p["choice"] is None and "proposed" not in p]
    choices = {
        "v": 1,
        "choices": [*done.choices, *({k: p[k] for k in ("problem", "table")} | fill_in for p in to_decide)],
    }
    if done.choices.treat:
        choices["columns"] = [{"table": t, "column": c, "treat": x} for (t, c), x in done.choices.treat.items()]
    if done.choices.order:
        choices["order"] = done.choices.order
        if done.choices.order_v:
            choices["order_v"] = done.choices.order_v
    if done.choices.arcs:
        choices["arcs"] = done.choices.arcs
    (folder / CHOICES_FILE).write_text(json.dumps(choices, indent=2) + "\n", encoding="utf-8")
    report = done.report
    if not first_rows:
        report = report | {"tables": [{k: v for k, v in t.items() if k != "first"} for t in report["tables"]]}
    (folder / CHECK_FILE).write_text(json.dumps(report, indent=2) + "\n", encoding="utf-8")


def check_to_folder(
    source: str | Path, run: str | Path, choices: str | Path | None = None, reading: Reading | None = None
) -> Check:
    """:func:`check_data`, with the choices of a file, written to the run folder ``run``.

    ``run`` is new, empty, or the folder of an earlier check, which is replaced. The choices are read first, so
    ``run``'s own ``choices.json`` can be the file."""
    src, folder = Path(source).resolve(), Path(run)
    check_place(src, folder)
    if folder.exists() and (not folder.is_dir() or (any(folder.iterdir()) and not (folder / CHECK_FILE).is_file())):
        raise NotOurFolder(f"{folder.name}: this isn't an empty folder or an earlier check")
    done = check_data(source, read_choices(choices) if choices else None, reading)
    write_check(done, folder, first_rows=True)
    return done
