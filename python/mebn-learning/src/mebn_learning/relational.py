"""Reading a relational database (CSV tables plus a schema file, or SQLite) into the learner's data model.

The model (problem formulation, section 3): entity types are tables, relations are foreign keys (each row of the
source table points at exactly one row of the target table), templates are columns. The preprocessing rules
are those of the evaluation plan, section 2.3, "Preprocessing, fixed here", in two rule sets:

=============  ===========================  =========================================  ==============
rule set       numeric columns              categorical columns with many values       missing values
=============  ===========================  =========================================  ==============
``MAIN``       three bins at the terciles   more than 6 values: the 5 most frequent    a state of their
               of the training rows         and "other"                                own
``SENSITIVITY``  two bins (the median)      more than 4 values: the 3 most frequent    a state of their
                                            and "other"                                own
=============  ===========================  =========================================  ==============

``OWN``, for a user's own tables (``owndata.py``), is ``MAIN`` without the bins that no training row is in: such a bin comes
from where the cuts fall, not from the data (#3250). It is not a rule set of the evaluation.

Free text, identifiers and columns with one value are dropped; dates are dropped (their values are kept in
``Loaded.dates`` so that a later split can order by them). Every dropped, skipped or interpreted column is listed
in ``Loaded.notes`` with the reason.

Choices the plan's text does not make (each is also written to ``notes`` or the import report):

* a *discrete* numeric column with at most as many distinct values as a categorical column may have is treated as
  categorical (one state per value), not binned;
* a table that links two types and has no attributes is kept as an entity type with two relations, because the
  language has functional relations only (a many-to-many relation is not expressible yet);
* a relation whose foreign key has missing values is skipped (a row must point at exactly one row);
* composite keys are not supported: such a relation is skipped;
* the order of the templates, which the learner takes as given, is the table order sorted so that referenced tables
  come first, then the column order in the source; a ``"order"`` list in the schema file overrides it. The table order is
  exact: at each step the next table is the first by name among those whose referenced tables are all placed; names are
  compared by Unicode code point, case-sensitive, with no locale (``Bio`` before ``dispat``); every declared reference
  counts for readiness (a table's reference to itself does not); if no table is ready (a cycle), the first remaining table
  by name is placed (known limit: a table outside a cycle that references it can be placed before it).
"""

from __future__ import annotations

import csv
import hashlib
import json
import math
import re
import sqlite3
from collections.abc import Callable
from dataclasses import dataclass, field
from pathlib import Path

import numpy as np

from .core import FK, Attr, Schema, Skeleton

Reading = Callable[
    [str, int, int], None
]  # hears of a table before it is read: its name, its number from 1, and of how many

MISSING_TOKENS = {"", "null", "na", "n/a", "nan", "none", "?"}
_DATE = re.compile(r"^\d{4}-\d{2}-\d{2}([T ]\d{2}:\d{2}(:\d{2}(\.\d+)?)?)?$")
_KINDS = ("numeric", "categorical", "text", "date", "id", "drop")


@dataclass(frozen=True)
class Rules:
    """One rule set of the plan's preprocessing."""

    name: str
    numeric_bins: int  # bins for a numeric column (cut at equal quantiles of the training rows)
    keep_values: int  # most frequent values kept when a categorical column has too many
    max_plain: int  # a categorical column with at most this many values keeps all of them
    merge_empty: bool = False  # a bin that no training row is in becomes part of a neighbour (#3250)
    dates_from: float = 1.0  # a column is one of dates when at least this part of its values look like one (#3011)


MAIN = Rules("main", 3, 5, 6)
SENSITIVITY = Rules("sensitivity", 2, 3, 4)
RULE_SETS = {r.name: r for r in (MAIN, SENSITIVITY)}
# A user's own tables: MAIN without empty bins, and a few typing errors don't turn dates into text. No part of the evaluation
OWN = Rules("own", 3, 5, 6, merge_empty=True, dates_from=0.9)


@dataclass
class RawTable:
    """One table as read: column names and, per column, a list of cell values (``None`` for SQL NULL)."""

    name: str
    columns: list[str]
    data: dict[str, list]
    primary_key: list[str] = field(default_factory=list)
    kinds: dict[str, str] = field(default_factory=dict)  # declared column kinds (see _KINDS)
    learn_too: frozenset[str] = (
        frozenset()
    )  # columns of a key or a link that are learned as well (#3315); only for a user's own data

    @property
    def n(self) -> int:
        return len(next(iter(self.data.values()))) if self.data else 0


@dataclass(frozen=True)
class ForeignKey:
    table: str
    columns: tuple[str, ...]
    references: str
    ref_columns: tuple[str, ...] = ()  # empty: the primary key of ``references``


@dataclass
class RawDatabase:
    """A database as read, before any preprocessing."""

    name: str
    tables: dict[str, RawTable]
    foreign_keys: list[ForeignKey]
    order: list[str] | None = None  # optional explicit template order ("table.column" names)
    inputs: dict[str, str] = field(default_factory=dict)  # file read -> its sha256, checked against a declaration


@dataclass(frozen=True)
class Column:
    """What the preprocessing decided about one column. It is recorded while the column is prepared, so whoever shows it
    (``owndata.py``) shows what the learner gets."""

    table: str
    column: str
    kind: str  # one of _KINDS
    reason: str  # a code: the ones of _classify, "key", "link" or "one-group"
    learned: bool
    cuts: tuple[float, ...] = ()  # numeric: group i holds the values up to cuts[i]
    merged: tuple[str, ...] = ()  # categorical: the values in "other", the most frequent of the training rows first


@dataclass
class Loaded:
    """A database in the learner's data model, with what was done to get there."""

    name: str
    rules: Rules
    schema: Schema
    order: list[str]
    skeleton: Skeleton
    values: dict[str, np.ndarray]
    labels: dict[str, list[str]]  # template -> label of each state
    row_counts: dict[str, int]  # table -> rows (= entities of the type)
    notes: list[dict]  # {table, column, action, reason}
    dates: dict[str, dict[str, list]] = field(default_factory=dict)  # table -> date column -> raw values
    columns: list[Column] = field(default_factory=list)  # every column of every table, in the order they were read
    # table -> the columns of its key, and the key of each row kept. Only ``owndata.py`` gives it; the learner doesn't read it
    keys: dict[str, tuple[list[str], list[tuple[str, ...] | None]]] = field(default_factory=dict)


# --------------------------------------------------------------------------------------
# Reading
# --------------------------------------------------------------------------------------


def load_csv_database(folder: str | Path) -> RawDatabase:
    """Read ``<folder>/database.json`` and the CSV file of every table it lists.

    ``database.json``::

        {"name": "...",
         "tables": {"person": {"primary_key": ["p_id"], "columns": {"name": "text"}}, ...},
         "foreign_keys": [{"table": "takes", "columns": ["p_id"], "references": "person"}],
         "order": ["person.age", ...]}      (optional)

    Each table needs ``<table>.csv`` with a header row. ``columns`` only declares kinds that should not be
    inferred (``numeric``, ``categorical``, ``text``, ``date``, ``id`` or ``drop``). Errors name the file.
    """
    src = Path(folder)
    spec_path = src / "database.json"
    if not spec_path.exists():
        raise ValueError(f"{spec_path}: schema file is missing")
    spec = json.loads(spec_path.read_text())
    tables: dict[str, RawTable] = {}
    for name, tspec in spec["tables"].items():
        path = src / f"{name}.csv"
        if not path.exists():
            raise ValueError(f"{path}: table file is missing")
        with open(path, newline="", encoding="utf-8") as fh:
            reader = csv.reader(fh)
            header = next(reader, None)
            if header is None:
                raise ValueError(f"{path}: empty file (no header row)")
            data: dict[str, list] = {c: [] for c in header}
            for i, row in enumerate(reader, start=2):
                if len(row) != len(header):
                    raise ValueError(f"{path}: line {i} has {len(row)} cells, the header has {len(header)}")
                for c, v in zip(header, row, strict=True):
                    data[c].append(v)
        kinds = dict(tspec.get("columns", {}))
        for c, k in kinds.items():
            if k not in _KINDS or c not in data:
                raise ValueError(
                    f"{spec_path}: table {name}: column '{c}' kind '{k}' is not valid or the column is missing"
                )
        pk = list(tspec.get("primary_key", []))
        for c in pk:
            if c not in data:
                raise ValueError(f"{spec_path}: table {name}: primary key column '{c}' is missing from {path}")
        tables[name] = RawTable(name, header, data, pk, kinds)
    fks = [
        ForeignKey(f["table"], tuple(f["columns"]), f["references"], tuple(f.get("ref_columns", ())))
        for f in spec.get("foreign_keys", [])
    ]
    for fk in fks:
        if fk.table not in tables or fk.references not in tables:
            raise ValueError(f"{spec_path}: foreign key {fk.table} -> {fk.references} names an unknown table")
        for c in fk.columns:
            if c not in tables[fk.table].data:
                raise ValueError(f"{spec_path}: foreign key column '{c}' is missing from table {fk.table}")
    return RawDatabase(spec.get("name", src.name), tables, fks, spec.get("order"))


def _quote(name: str) -> str:
    """A table name as a quoted SQLite identifier: a double quote inside the name is doubled."""
    return '"' + name.replace('"', '""') + '"'


def load_sqlite(path: str | Path, reading: Reading | None = None) -> RawDatabase:
    """Read every table of a SQLite file; keys come from its PRIMARY KEY and FOREIGN KEY declarations.

    The file is opened read-only. SQLite types guide nothing here: numeric versus categorical is inferred from
    the values, as for CSV.
    """
    p = Path(path)
    if not p.exists():
        raise ValueError(f"{p}: file is missing")
    # a URI, so that a path with ?, # or % in it still opens; mode=ro: the file is never written
    con = sqlite3.connect(p.resolve().as_uri() + "?mode=ro", uri=True)
    try:
        names = [
            r[0]
            for r in con.execute(
                # substr compares case-sensitively and has no wildcard: LIKE 'sqlite_%' would also drop SqliteOrders
                "SELECT name FROM sqlite_master WHERE type='table' AND substr(name, 1, 7) != 'sqlite_' ORDER BY rowid"
            )
        ]
        tables: dict[str, RawTable] = {}
        fks: list[ForeignKey] = []
        for number, t in enumerate(names, start=1):
            if reading:
                reading(t, number, len(names))
            info = con.execute(f"PRAGMA table_info({_quote(t)})").fetchall()
            cols = [r[1] for r in info]
            pk = [r[1] for r in sorted((r for r in info if r[5] > 0), key=lambda r: r[5])]
            try:
                rows = con.execute(f"SELECT * FROM {_quote(t)} ORDER BY rowid").fetchall()
            except sqlite3.OperationalError:  # a WITHOUT ROWID table has no rowid: take the stored order
                rows = con.execute(f"SELECT * FROM {_quote(t)}").fetchall()
            data = {c: [r[i] for r in rows] for i, c in enumerate(cols)}
            tables[t] = RawTable(t, cols, data, pk)
            groups: dict[int, list] = {}
            for r in con.execute(f"PRAGMA foreign_key_list({_quote(t)})"):
                groups.setdefault(r[0], []).append(r)
            for g in groups.values():
                g.sort(key=lambda r: r[1])
                fks.append(ForeignKey(t, tuple(r[3] for r in g), g[0][2], tuple(r[4] for r in g if r[4])))
    finally:
        con.close()
    return RawDatabase(p.stem, tables, fks)


def load_database(source: str | Path) -> RawDatabase:
    """A folder with ``database.json`` (CSV tables) or a SQLite file (suffix .sqlite, .sqlite3 or .db)."""
    p = Path(source)
    if p.is_dir():
        return load_csv_database(p)
    if p.suffix.lower() in (".sqlite", ".sqlite3", ".db"):
        return load_sqlite(p)
    raise ValueError(f"{p}: expected a folder with database.json or a SQLite file (.sqlite, .sqlite3, .db)")


# --------------------------------------------------------------------------------------
# RelBench databases (parquet), for H5 (evaluation plan section 2.3; issue #2425)
# --------------------------------------------------------------------------------------

PARQUET_EXTRA = "parquet"
_SHA256 = re.compile(r"^[0-9a-f]{64}$")
# Kinds whose values are never needed: such a column is dropped, so it is not read at all (rel-stack's post bodies
# alone are hundreds of megabytes of text).
_UNREAD_KINDS = ("id", "text", "drop")


def _parquet():
    """``pyarrow`` and ``pyarrow.parquet``, imported only when a parquet file is read.

    pyarrow is the optional extra ``parquet`` (Uber TL ruling on #2425): the base install stays numpy and scipy.
    Without it this raises ``ImportError`` naming the extra and how to install it.
    """
    try:
        import pyarrow as pa
        import pyarrow.parquet as pq
    except ImportError as e:  # pragma: no cover - the message is tested by hiding the module
        raise ImportError(
            f"reading parquet files needs the optional extra '{PARQUET_EXTRA}': "
            f"pip install 'mebn-learning[{PARQUET_EXTRA}]' or uv sync --extra {PARQUET_EXTRA}"
        ) from e
    return pa, pq


def sha256_file(path: str | Path) -> str:
    """The SHA-256 of a file, read in blocks of one megabyte."""
    h = hashlib.sha256()
    with open(path, "rb") as fh:
        for block in iter(lambda: fh.read(1 << 20), b""):
            h.update(block)
    return h.hexdigest()


def _without_comment(raw: str, where: str) -> str:
    """The value part of ``raw`` (what follows ``key:``) without a trailing ``# comment``, as YAML reads it (#2498).

    A ``#`` starts a comment only at the start of the value or after a space; inside quotes, or inside a word such as
    ``c#sharp``, it is text. After a quoted string only spaces and a comment may follow.
    """
    v = raw.strip()
    if v.startswith("#"):
        return ""
    if v[:1] in ("'", '"'):
        q, i = v[0], 1
        while i < len(v):
            if v[i] == q:
                if q == "'" and v[i + 1 : i + 2] == "'":  # '' is one quote inside single quotes
                    i += 2
                    continue
                break
            i += 1
        rest = v[i + 1 :]
        if i >= len(v) or (rest.strip() and not re.match(r"\s+#", rest)):
            raise ValueError(f"{where}: a quoted value must end at its closing quote (a comment may follow)")
        return v[: i + 1]
    m = re.search(r"\s#", v)
    return v[: m.start()].rstrip() if m else v


def _yaml_scalar(raw: str, where: str):
    """One scalar of the manifest subset: null, {}, a quoted string or a plain string (a trailing comment is dropped)."""
    v = _without_comment(raw, where)
    if v in ("null", "~", ""):
        return None
    if v == "{}":
        return {}
    if len(v) >= 2 and v[0] == v[-1] == "'":
        return v[1:-1].replace("''", "'")  # YAML single quotes: '' is one quote
    if len(v) >= 2 and v[0] == v[-1] == '"':
        inner = v[1:-1]
        if "\\" in inner:
            raise ValueError(f"{where}: escapes in double-quoted strings are not supported")
        return inner
    if v[0] in "[{&*!|>%@`\"'":
        raise ValueError(f"{where}: value '{v}' is outside the manifest subset this reader accepts")
    return v


def read_manifest(path: str | Path) -> dict:
    """Read a RelBench ``manifest.yaml``: nested mappings of scalars, nothing else.

    The file is untrusted data, so it is parsed here by a small reader of that subset (no YAML library, no tags, no
    anchors, no lists); anything outside it is an error naming the line. Indentation is spaces only. A comment, whole-line
    or after a value (`` # ...``), is dropped as YAML drops it (#2498).
    """
    p = Path(path)
    return parse_manifest(p.read_text(encoding="utf-8"), str(p))


def parse_manifest(text: str, name: str = "manifest.yaml") -> dict:
    """:func:`read_manifest` on text already read (``name`` is used in the errors): the subset, nothing else."""
    p = name
    root: dict = {}
    stack: list[tuple[int, dict]] = [(-1, root)]
    for no, line in enumerate(text.splitlines(), start=1):
        where = f"{p}: line {no}"
        if not line.strip() or line.lstrip().startswith("#"):
            continue
        if "\t" in line[: len(line) - len(line.lstrip())]:
            raise ValueError(f"{where}: tab in indentation")
        indent = len(line) - len(line.lstrip(" "))
        key, sep, rest = line.strip().partition(":")
        if not sep or not key or key.startswith("- "):
            raise ValueError(f"{where}: expected 'key: value'")
        if rest and not rest.startswith(" "):
            raise ValueError(f"{where}: expected a space after ':'")
        while stack[-1][0] >= indent:
            stack.pop()
        parent = stack[-1][1]
        if key in parent:
            raise ValueError(f"{where}: key '{key}' repeats")
        if _without_comment(rest, where):  # "key:  # comment" opens a mapping, as "key:" does
            parent[key] = _yaml_scalar(rest, where)
        else:
            child: dict = {}
            parent[key] = child
            stack.append((indent, child))
    return root


def read_declaration(path: str | Path) -> dict:
    """Read and check a database's declaration file (``data/h5/<db>/declaration.json``).

    The file is written from the database's documentation and manifest, never from its values (plan 2.3)::

        {"name": "rel-f1",
         "source": {"repository": "stanford-star/relbench-v1", "revision": "<commit>",
                    "files": {"manifest.yaml": "<sha256>", "db/races.parquet": "<sha256>", ...}},
         "tables": {"races": {"columns": {"name": "text", "date": "date"}}, ...},
         "doc": {"races.name": {"source": "<url or file>", "line": "<the line it comes from>"}, ...}}

    ``columns`` declares kinds as in ``database.json``; every declared kind needs its ``doc`` entry, and every ``doc``
    entry a declared kind. Errors name the file and the entry.
    """
    p = Path(path)
    decl = json.loads(p.read_text(encoding="utf-8"))
    for key in ("name", "source", "tables", "doc"):
        if key not in decl:
            raise ValueError(f"{p}: '{key}' is missing")
    src = decl["source"]
    for key in ("repository", "revision", "files"):
        if key not in src:
            raise ValueError(f"{p}: source.{key} is missing")
    for rel, digest in src["files"].items():
        rp = Path(rel)
        if rp.is_absolute() or ".." in rp.parts:
            raise ValueError(f"{p}: source.files: '{rel}' must be a path inside the database folder")
        if not isinstance(digest, str) or not _SHA256.match(digest):
            raise ValueError(f"{p}: source.files: '{rel}' needs a sha256 of 64 lower-case hex digits")
    declared = set()
    for t, tspec in decl["tables"].items():
        for c, k in tspec.get("columns", {}).items():
            if k not in _KINDS:
                raise ValueError(f"{p}: table {t}: column '{c}' kind '{k}' is not one of {list(_KINDS)}")
            declared.add(f"{t}.{c}")
    doc = decl["doc"]
    missing = sorted(declared - set(doc))
    if missing:
        raise ValueError(f"{p}: these declared kinds cite no documentation in 'doc': {missing}")
    extra = sorted(set(doc) - declared)
    if extra:
        raise ValueError(f"{p}: 'doc' entries without a declared kind: {extra}")
    for name, cite in doc.items():
        if not isinstance(cite, dict) or not cite.get("source") or not cite.get("line"):
            raise ValueError(f"{p}: doc '{name}' needs a 'source' and the 'line' it comes from")
    return decl


def _checked_bytes(folder: Path, rel: str, files: dict[str, str], decl_path: Path) -> tuple[Path, bytes]:
    """``folder/rel`` and its bytes, read once, after checking their SHA-256 against the declaration.

    The bytes that were checked are the bytes that are parsed, so a file changed between the check and the read cannot
    slip in (review of #2488). Refuses a file the declaration lacks.
    """
    if rel not in files:
        raise ValueError(f"{decl_path}: source.files has no sha256 for '{rel}', so it is not read")
    path = folder / rel
    if not path.is_file():
        raise ValueError(f"{path}: file is missing")
    data = path.read_bytes()
    got = hashlib.sha256(data).hexdigest()
    if got != files[rel]:
        raise ValueError(f"{path}: sha256 {got} differs from its declaration ({files[rel]}); the file is refused")
    return path, data


def load_relbench(folder: str | Path, declaration: str | Path) -> RawDatabase:
    """Read a RelBench database: ``<folder>/manifest.yaml`` and ``<folder>/db/<table>.parquet``.

    Keys and time columns come from the manifest (``pkey``, ``fkeys``, ``time_col``); column kinds from the
    declaration (``read_declaration``). Every file is read once into memory and its SHA-256 checked against the
    declaration; a file whose digest differs is refused, and the checked bytes are the ones parsed (#2499), so a file
    changed on disk after the check cannot reach the result. The data stay where they are: nothing is written.

    * a table with ``pkey: null`` (a link table) gets no primary key; its rows are still entities (plan 2.3, "Relations");
    * a time column must be declared ``date``: its values are kept as text (``YYYY-MM-DD HH:MM:SS...``) to order a split;
    * columns declared ``id``, ``text`` or ``drop`` are not read (their cells are ``None``); they are dropped anyway;
    * the template order is the plan's rule (``_table_order``); a declaration has no ``order`` list.

    Needs the optional extra ``parquet`` (pyarrow).
    """
    pa, pq = _parquet()
    src = Path(folder)
    decl_path = Path(declaration)
    decl = read_declaration(decl_path)
    files = decl["source"]["files"]
    inputs: dict[str, str] = {}
    manifest_path, manifest_bytes = _checked_bytes(src, "manifest.yaml", files, decl_path)
    inputs["manifest.yaml"] = files["manifest.yaml"]
    manifest = parse_manifest(manifest_bytes.decode("utf-8"), str(manifest_path))
    if manifest.get("name") != decl["name"]:
        raise ValueError(f"{decl_path}: name '{decl['name']}' differs from the manifest's '{manifest.get('name')}'")
    mtables = manifest.get("tables") or {}
    unknown = sorted(set(decl["tables"]) - set(mtables))
    if unknown:
        raise ValueError(f"{decl_path}: tables {unknown} are not in the manifest")
    tables: dict[str, RawTable] = {}
    fks: list[ForeignKey] = []
    for t in sorted(mtables):  # by name, so the result does not depend on the manifest's order
        spec = mtables[t] or {}
        rel = f"db/{t}.parquet"
        path, raw_bytes = _checked_bytes(src, rel, files, decl_path)
        buf = pa.BufferReader(raw_bytes)  # parse the checked bytes, never the file again
        inputs[rel] = files[rel]
        kinds = dict(decl["tables"].get(t, {}).get("columns", {}))
        pkey = spec.get("pkey")
        time_col = spec.get("time_col")
        fkeys = spec.get("fkeys") or {}
        schema = pq.read_schema(buf)
        header = list(schema.names)
        for c in [*kinds, *([pkey] if pkey else []), *([time_col] if time_col else []), *fkeys]:
            if c not in header:
                raise ValueError(f"{path}: column '{c}' (declared or in the manifest) is missing")
        if time_col and kinds.get(time_col) != "date":
            raise ValueError(f"{decl_path}: table {t}: time column '{time_col}' must be declared 'date'")
        keys = {pkey, *fkeys} - {None}
        read = [c for c in header if c in keys or kinds.get(c) not in _UNREAD_KINDS]
        arrow = pq.read_table(pa.BufferReader(raw_bytes), columns=read)
        n = arrow.num_rows
        data: dict[str, list] = {}
        for c in header:
            if c not in read:
                data[c] = [None] * n  # declared id, text or drop: never needed, never read
                continue
            col = arrow.column(c)
            if pa.types.is_timestamp(col.type) or pa.types.is_date(col.type):
                col = col.cast(pa.string())  # ISO text, which the date rule recognises and a split can sort
            data[c] = col.to_pylist()
        tables[t] = RawTable(t, header, data, [pkey] if pkey else [], kinds)
        for c, target in fkeys.items():
            if target not in mtables:
                raise ValueError(f"{manifest_path}: table {t}: foreign key '{c}' points at unknown table '{target}'")
            fks.append(ForeignKey(t, (c,), target))
    return RawDatabase(decl["name"], tables, fks, None, inputs)


def dry_load_report(db: RawDatabase, loaded: Loaded, declaration: dict | None = None) -> dict:
    """What loading a database gives, before any learning (issue #2425): no score, no fit, nothing written.

    ``{name, rules, inputs, tables: {t: rows}, columns: [{table, column, kind, action, reason}], references_left_out,
    relations, table_order, template_order}``. ``references_left_out`` lists every foreign key not used as a
    relation, with why (empty in some rows, several columns: plan 2.3, "Relations").

    The report carries no data value, so it can be published whatever the database's licence: a binned column says
    how many bins it got, not where they were cut. With the ``declaration`` (``read_declaration``), a declared column's
    reason is its documentation line and source.
    """
    decl_kinds = {
        f"{t}.{c}": k for t, spec in (declaration or {}).get("tables", {}).items() for c, k in spec["columns"].items()
    }
    doc = (declaration or {}).get("doc", {})
    left_out = [n for n in loaded.notes if n["action"] == "relation skipped"]
    columns = []
    for n in loaded.notes:
        if n["action"] == "relation skipped" or not n["column"]:
            continue
        name = f"{n['table']}.{n['column']}"
        reason = re.sub(r", cut points \[[^\]]*\]", "", n["reason"])  # cut points are data values
        if name in decl_kinds and name in doc:
            reason = f'declared {decl_kinds[name]}: "{doc[name]["line"]}" ({doc[name]["source"]})'
        columns.append({**n, "reason": reason})
    return {
        "name": db.name,
        "rules": loaded.rules.name,
        "inputs": dict(db.inputs),
        "tables": dict(loaded.row_counts),
        "rows": sum(loaded.row_counts.values()),
        "columns": columns,
        "templates": len(loaded.order),
        "references_left_out": left_out,
        "relations": [f.name for f in loaded.schema.fks],
        "table_order": list(loaded.schema.types),
        "template_order": list(loaded.order),
    }


def render_dry_load(report: dict) -> str:
    """The dry-load report as Markdown, for a PR body or a run record."""
    out = [f"# Dry load: {report['name']} (rules: {report['rules']})", ""]
    counts = f"{report['rows']:,} rows in {len(report['tables'])} tables, {report['templates']} templates."
    out += [f"{counts} No learning run and no score.", ""]
    if report["inputs"]:
        out += ["| input | sha256 |", "|---|---|"]
        out += [f"| `{k}` | `{v}` |" for k, v in sorted(report["inputs"].items())]
        out.append("")
    out += ["| table | rows |", "|---|---:|"]
    out += [f"| {t} | {n:,} |" for t, n in report["tables"].items()]
    out += ["", "## Columns", "", "| table | column | action | reason |", "|---|---|---|---|"]
    out += [f"| {c['table']} | {c['column']} | {c['action']} | {c['reason']} |" for c in report["columns"]]
    out += ["", "## Relations", ""]
    out += [f"- `{r}`" for r in report["relations"]] or ["- none"]
    out += ["", "## References left out", ""]
    out += [f"- `{n['table']}.{n['column']}`: {n['reason']}" for n in report["references_left_out"]] or ["- none"]
    out += ["", '## Template order (plan 2.3, "Order on real data")', ""]
    out += [f"Tables: {', '.join(report['table_order'])}.", ""]
    out += [f"{i}. `{a}`" for i, a in enumerate(report["template_order"], start=1)]
    return "\n".join(out) + "\n"


# --------------------------------------------------------------------------------------
# Column handling
# --------------------------------------------------------------------------------------


def _is_missing(v) -> bool:
    return (
        v is None
        or (isinstance(v, float) and math.isnan(v))
        or (isinstance(v, str) and v.strip().lower() in MISSING_TOKENS)
    )


def _to_float(v) -> float | None:
    if isinstance(v, bool):
        return float(v)
    if isinstance(v, int | float):
        return float(v)
    try:
        return float(str(v).strip())
    except ValueError:
        return None


_SAYS_YEAR = re.compile(r"(?i:year)|(?<![A-Za-z])([Aa]nos?(?![a-z])|ANOS?(?![A-Za-z]))|(?<=[a-z])Anos?(?![a-z])")


def are_years(column: str, cells) -> bool:
    """Whether a column of numbers holds years, which are shown without a comma (#3561): its name has *year* in it, or the word
    *ano* or *anos* (Portuguese, also as in *NascAno*), and every number is whole and from 1000 to 2999. A quantity such as 1,250 keeps its comma."""
    numbers = (_to_float(v) for v in cells if not _is_missing(v))
    return bool(_SAYS_YEAR.search(column)) and all(
        x is not None and x.is_integer() and 1000 <= x <= 2999 for x in numbers
    )


def mostly_dates(texts: list[str], least: float) -> bool:
    """Whether at least the part ``least`` of ``texts`` look like a date."""
    return sum(1 for s in texts if _DATE.match(s)) >= least * len(texts)


def _classify(table: str, col: str, cells: list, declared: str | None, rules: Rules) -> tuple[str, str, str]:
    """The kind of a non-key column, the reason in words and the reason as a code, applying the plan's drop rules."""
    present = [v for v in cells if not _is_missing(v)]
    n_missing = len(cells) - len(present)
    if declared:
        return declared, "declared in the schema file", "declared"
    if len({str(v) for v in present}) + (1 if n_missing else 0) <= 1:
        return "drop", "one value only (constant)", "one-value" if present else "all-empty"
    nums = [_to_float(v) for v in present]
    if present and all(x is not None for x in nums):
        distinct = len(set(nums))
        integral = all(float(x).is_integer() for x in nums)  # type: ignore[arg-type]
        if integral and distinct == len(present) and len(present) > 1 and re.search(r"(^|_)id$", col, re.IGNORECASE):
            return "id", "integer column named like an identifier, unique per row", "identifier"
        if distinct <= rules.max_plain:
            return "categorical", "numeric with few distinct values: one state each", "few-numbers"
        return "numeric", "numeric", "numbers"
    strs = [str(v) for v in present]
    if mostly_dates([s.strip() for s in strs], rules.dates_from):
        return "date", "dates are dropped (kept only to order a split)", "date"
    if strs and sum(len(s) for s in strs) / len(strs) >= 40:
        return "text", "free text (mean length 40 or more)", "free-text"
    if len(set(strs)) == len(strs) and len(strs) > 1:
        return "id", "string column with a different value in every row", "identifier"
    return "categorical", "categorical", "values"


def _sort_key(label: str):
    f = _to_float(label)
    return (0, f, label) if f is not None else (1, 0.0, label)


def _encode_numeric(cells: list, train: np.ndarray, rules: Rules) -> tuple[np.ndarray, list[str], list[float]]:
    """Bin a numeric column at equal quantiles of the training rows; missing gets the last state."""
    vals = np.array([np.nan if _is_missing(v) else float(_to_float(v)) for v in cells])  # type: ignore[arg-type]
    ok = ~np.isnan(vals)
    base = vals[train & ok]
    qs = [k / rules.numeric_bins for k in range(1, rules.numeric_bins)]
    cuts = sorted({float(c) for c in np.quantile(base, qs)}) if len(base) else []
    if rules.merge_empty:
        cuts = _without_empty_bins(cuts, base)
    state = np.where(ok, np.searchsorted(np.array(cuts), np.where(ok, vals, 0.0), side="left"), -1)
    labels = []
    for i in range(len(cuts) + 1):
        lo = "-inf" if i == 0 else f"{cuts[i - 1]:g}"
        hi = "+inf" if i == len(cuts) else f"{cuts[i]:g}"
        labels.append(f"({lo}, {hi}]")
    if (~ok).any():
        state[~ok] = len(labels)
        labels.append("missing")
    return state.astype(np.int64), labels, cuts


def _without_empty_bins(cuts: list[float], values: np.ndarray) -> list[float]:
    """The cut points without those that close a bin with none of ``values`` in it (the last one, for the last bin). If that
    leaves none, most values are the largest: one cut at the second largest keeps them apart from the rest (#3250)."""
    cuts, i = list(cuts), 0
    while cuts and i <= len(cuts):
        rows = np.bincount(np.searchsorted(np.array(cuts), values, side="left"), minlength=len(cuts) + 1)
        if rows[i]:
            i += 1
        else:
            cuts.pop(min(i, len(cuts) - 1))
    different = np.unique(values)
    return cuts or [float(x) for x in different[-2:-1]]


def _encode_categorical(cells: list, train: np.ndarray, rules: Rules) -> tuple[np.ndarray, list[str], list[str]]:
    """One state per value, or the most frequent values plus "other"; missing gets its own state. Also returns the values
    that are in "other", the most frequent first."""
    strs = [None if _is_missing(v) else _label(v) for v in cells]
    distinct = sorted({s for s in strs if s is not None}, key=_sort_key)
    if len(distinct) <= rules.max_plain:
        keep, merged = distinct, []
    else:
        counts: dict[str, int] = {}
        for s, t in zip(strs, train, strict=True):
            if s is not None and t:
                counts[s] = counts.get(s, 0) + 1
        ranked = sorted(distinct, key=lambda s: (-counts.get(s, 0), s))
        keep, merged = sorted(ranked[: rules.keep_values], key=_sort_key), ranked[rules.keep_values :]
    labels = list(keep) + (["other"] if merged else [])
    index = {s: i for i, s in enumerate(keep)}
    state = np.array([-1 if s is None else index.get(s, len(keep)) for s in strs], dtype=np.int64)
    if (state < 0).any():
        state[state < 0] = len(labels)
        labels.append("missing")
    return state, labels, merged


def _label(v) -> str:
    f = _to_float(v)
    if f is not None and float(f).is_integer():
        return str(int(f))
    return str(v).strip()


# --------------------------------------------------------------------------------------
# Preprocessing
# --------------------------------------------------------------------------------------


def _table_order(db: RawDatabase, by_name: bool = True) -> list[str]:
    """Tables sorted so that referenced tables come first; ties, and the tables of a cycle, go by table name (or, for a
    user's own data, in the order of the source: ``by_name=False``).

    By name is the plan's rule (section 2.3), so two schema files that list the same tables in different orders give
    the same order. Columns stay in the order of the source.
    """
    names = sorted(db.tables) if by_name else list(db.tables)
    deps = {t: {f.references for f in db.foreign_keys if f.table == t and f.references != t} for t in names}
    out: list[str] = []
    while len(out) < len(names):
        ready = [t for t in names if t not in out and deps[t] <= set(out)]
        out.append((ready or [t for t in names if t not in out])[0])
    return out


def preprocess(
    db: RawDatabase,
    rules: Rules = MAIN,
    train_rows: dict[str, np.ndarray] | None = None,
    links: dict[str, np.ndarray | str] | None = None,
) -> Loaded:
    """Apply the plan's preprocessing and return the database in the learner's data model.

    ``train_rows`` maps a table to a boolean mask of its training rows; cut points of numeric columns and the
    ranking of frequent categorical values use only those rows (default: all rows). Raises ``ValueError`` naming
    the table when a foreign key points at a row that does not exist or a key is not unique.

    ``links`` is for a caller that has matched the keys itself (``owndata.py``): for each foreign key's name, the row it
    points at for every row, or the reason why it isn't used. No key is looked at then. The evaluation never gives it.
    """
    notes: list[dict] = []

    def note(table, column, action, reason, rows=None):
        entry = {"table": table, "column": column, "action": action, "reason": reason}
        if rows is not None:
            entry["rows"] = rows  # how many rows the decision concerns (a relation dropped for missing keys)
        notes.append(entry)

    order_tables = _table_order(db)
    types = order_tables
    n = {t: db.tables[t].n for t in types}

    # --- relations: keys, then one functional array per usable foreign key
    key_index: dict[str, dict[str, int]] = {}

    def index_of(t: str) -> dict[str, int] | None:
        raw = db.tables[t]
        if len(raw.primary_key) != 1:
            return None
        if t not in key_index:
            col = raw.data[raw.primary_key[0]]
            idx: dict[str, int] = {}
            for i, v in enumerate(col):
                k = _label(v)
                if k in idx:
                    raise ValueError(f"table {t}: primary key '{raw.primary_key[0]}' repeats the value '{k}'")
                idx[k] = i
            key_index[t] = idx
        return key_index[t]

    fks: list[FK] = []
    fk_arrays: dict[str, np.ndarray] = {}
    fk_columns: dict[str, set[str]] = {t: set() for t in types}
    for f in db.foreign_keys:
        fk_columns[f.table].update(f.columns)
    for f in db.foreign_keys:
        name = f"{f.table}.{'+'.join(f.columns)}"
        if links is not None:
            given = links[name]
            if isinstance(given, str):
                note(f.table, "+".join(f.columns), "relation skipped", given)
            else:
                fks.append(FK(name, f.table, f.references))
                fk_arrays[name] = np.asarray(given, dtype=np.int64)
            continue
        if len(f.columns) != 1:
            note(f.table, "+".join(f.columns), "relation skipped", "composite foreign key (not supported)")
            continue
        target = index_of(f.references) if not f.ref_columns else None
        if f.ref_columns:
            if len(f.ref_columns) != 1:
                note(f.table, f.columns[0], "relation skipped", "composite referenced key (not supported)")
                continue
            idx: dict[str, int] = {}
            for i, v in enumerate(db.tables[f.references].data[f.ref_columns[0]]):
                idx.setdefault(_label(v), i)
            target = idx
        if target is None:
            note(f.table, f.columns[0], "relation skipped", f"table {f.references} has no single-column primary key")
            continue
        cells = db.tables[f.table].data[f.columns[0]]
        miss = [i for i, v in enumerate(cells) if _is_missing(v)]
        if miss:
            note(
                f.table,
                f.columns[0],
                "relation skipped",
                f"{len(miss)} rows have no target (a row must point at exactly one row)",
                rows=len(miss),
            )
            continue
        arr = np.empty(len(cells), dtype=np.int64)
        for i, v in enumerate(cells):
            j = target.get(_label(v))
            if j is None:
                raise ValueError(
                    f"table {f.table}: column '{f.columns[0]}' row {i + 1} points at '{_label(v)}', missing from {f.references}"
                )
            arr[i] = j
        fks.append(FK(name, f.table, f.references))
        fk_arrays[name] = arr
    # --- link tables kept as entity types
    for t in types:
        outgoing = [f for f in fks if f.src == t]
        raw = db.tables[t]
        key_cols = (set(raw.primary_key) | fk_columns[t]) - raw.learn_too
        rest = [c for c in raw.columns if c not in key_cols]
        if len(outgoing) >= 2 and not rest:
            note(
                t,
                "",
                "kept as entity type",
                "links two types and has no attributes; kept as an entity type with relations "
                "(many-to-many relations are not expressible yet)",
            )

    # --- templates
    attrs: list[Attr] = []
    values: dict[str, np.ndarray] = {}
    labels: dict[str, list[str]] = {}
    dates: dict[str, dict[str, list]] = {}
    columns: list[Column] = []
    by_table: dict[str, list[str]] = {t: [] for t in types}
    for t in types:
        raw = db.tables[t]
        train = (
            np.ones(raw.n, dtype=bool)
            if train_rows is None or t not in train_rows
            else np.asarray(train_rows[t], dtype=bool)
        )
        key_cols = (set(raw.primary_key) | fk_columns[t]) - raw.learn_too
        for c in raw.columns:
            if c in key_cols:
                note(t, c, "dropped", "primary or foreign key (an identifier)")
                columns.append(Column(t, c, "id", "link" if c in fk_columns[t] else "key", False))
                continue
            kind, why, code = _classify(t, c, raw.data[c], raw.kinds.get(c), rules)
            if kind in ("id", "text", "drop"):
                note(t, c, "dropped", why)
                columns.append(Column(t, c, kind, code, False))
                continue
            if kind == "date":
                note(t, c, "dropped", why)
                columns.append(Column(t, c, kind, code, False))
                dates.setdefault(t, {})[c] = list(raw.data[c])
                continue
            if kind == "numeric":
                state, lab, cuts = _encode_numeric(raw.data[c], train, rules)
                if len(lab) - (1 if lab[-1] == "missing" else 0) < 2:
                    note(t, c, "dropped", "one bin after cutting at the training quantiles")
                    columns.append(Column(t, c, "drop", "one-group", False))
                    continue
                note(t, c, "binned", f"{len(cuts) + 1} bins, cut points {[round(x, 6) for x in cuts]}")
                columns.append(Column(t, c, kind, code, True, cuts=tuple(cuts)))
            else:
                state, lab, merged = _encode_categorical(raw.data[c], train, rules)
                note(
                    t,
                    c,
                    "kept",
                    f"categorical, {len(lab)} states" + (" (most frequent values and other)" if "other" in lab else ""),
                )
                columns.append(Column(t, c, kind, code, True, merged=tuple(merged)))
            name = f"{t}.{c}"
            attrs.append(Attr(name, t, len(lab)))
            values[name] = state
            labels[name] = lab
            by_table[t].append(name)
    template_order = [a for t in types for a in by_table[t]]
    if db.order:
        unknown = [a for a in db.order if a not in values]
        if unknown or set(db.order) != set(values):
            raise ValueError(f"database.json: 'order' must list exactly the templates {sorted(values)}")
        template_order = list(db.order)
    schema = Schema(list(types), fks, attrs, {})
    skel = Skeleton(dict(n), fk_arrays, {})
    return Loaded(db.name, rules, schema, template_order, skel, values, labels, dict(n), notes, dates, columns)
