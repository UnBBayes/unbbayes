"""``save-data``: the rows of a ``learn-data`` run as a knowledge base (``.plm``) for the MEBN editor (#4121, docs/save-data.md).

The editor opens the model of the run (``learned.ubf``), then this file with *Load Knowledge Base*, and answers questions about the rows.
The file is written here and not by UnBBayes, so it needs no Java, and a large table takes a second. How a name must be written is the rule
of MEBN's ``PowerLoomNames``; ``tests/test_savedata_java.py`` reads the files back with MEBN itself.
"""

from __future__ import annotations

import json
import math
import os
import re
import tempfile
from collections import Counter
from collections.abc import Mapping, Sequence
from datetime import date
from importlib import resources
from pathlib import Path
from unicodedata import category

from . import __version__
from .ask import Tables

SLOW_ROWS = 3_000  # from here on, a question in the editor can take a minute (measured in #4121)
MAX_ROWS = 10_000  # what the editor could answer about in both measured models; one of them failed at 20,000
LISTED = 100  # so many are in the file's first lines

HEAD = """;;; -*- Mode: Lisp; Package: STELLA; Syntax: COMMON-LISP; Base: 10 -*-

(CL:IN-PACKAGE "STELLA")

(DEFMODULE "/PL-KERNEL-KB/PL-USER/GENERATIVE_MODULE_1/FINDINGS_MODULE_1"
  :CASE-SENSITIVE? FALSE)

(IN-MODULE "/PL-KERNEL-KB/PL-USER/GENERATIVE_MODULE_1/FINDINGS_MODULE_1")

(IN-DIALECT :KIF)
"""
SIGNS = "_-.*+!=$%~^"  # the signs that a bare name can have; it can have a ? too, but not in front
NUMBER = re.compile(r"[-+]?(\d+\.?\d*|\.\d+)([eE][-+]?\d+)?")
CUT = re.compile("[#?]")  # these can't be anywhere in a row's name
LOST = re.compile(r"[#?]|^\$")  # what a name with the table in front can't have: a table's own name can start with $
CODE = re.compile(r"~[uU]([0-9a-fA-F]{4})~")


class TooManyRows(ValueError):
    """More rows than the editor was measured with, and nobody said to write them all the same."""


def coded(name: str) -> str:
    """The name with MEBN's code for each character that PowerLoom can't save, as ``PowerLoomNames.withCodes`` does it. MEBN looks a row up
    by what it writes itself, so an accent must not get a code here."""
    units = CODE.sub(r"~U007E~U\1~", name).encode("utf-16-be")
    chars = [int.from_bytes(units[i : i + 2], "big") for i in range(0, len(units), 2)]
    return "".join(chr(c) if c < 256 else f"~U{c:04X}~" for c in chars)


def is_plain(name: str) -> bool:
    """Whether PowerLoom reads the bare name as one symbol."""
    signs = SIGNS + "?" if name[:1] != "?" else SIGNS
    return bool(name) and not NUMBER.fullmatch(name) and all(c in signs or category(c)[0] in "LN" for c in name)


def symbol(name: str) -> str:
    """A name as PowerLoom reads it: between bars, unless it is plain."""
    name = coded(name)
    return name if is_plain(name) else "|" + name.replace("\\", "\\\\").replace("|", "\\|") + "|"


def number(x: float) -> str:
    """PowerLoom reads a whole number without a point only up to 32 bits."""
    if not math.isfinite(x):
        raise ValueError(f"{x} can't be saved as a number")
    if x == int(x) and abs(x) < 2**31:
        return str(int(x))
    mantissa, _, exponent = repr(float(x)).partition("e")
    return mantissa + ("" if "." in mantissa else ".0") + (f"E{int(exponent)}" if exponent else "")


def _owned() -> frozenset[str]:
    text = resources.files("mebn_learning").joinpath("powerloom_names.txt").read_text(encoding="ascii")
    return frozenset(text.split("\n"))


def unusable(name: str, owned: frozenset[str]) -> bool:
    """Whether MEBN 1.26.0 drops a row of this name, or can't answer about it: PowerLoom has some words for itself (``type``, ``true``),
    and ``$`` in front means something to it. MEBN cuts a name at a ``#``, and takes a ``?`` for any row."""
    return name.upper() in owned or name[0] == "$" or bool(CUT.search(name))


def same(name: str) -> str:
    """Equal for two names that MEBN takes for one. Java compares each letter's capital and then its small letter, so to MEBN *İzmir* is
    *Izmir*, the Kelvin sign is a K, and *ẞ* is *ß*, which ``upper`` alone keeps apart. A few more names are equal here (*ß* and *ss*),
    which only gives one of them a number."""
    return name.upper().casefold().replace("\u0307", "")


class Names:
    """What each row is called in the file: ``of`` table, one for each row.

    A row is called what its key says. When a name of a table is in another table too (#4413), or MEBN can't use it (``unusable``), all
    rows of that table get the table before their name (``House 7``), so that nobody has to guess which form a row has. MEBN doesn't tell
    upper from lower case, so names that differ only there get a number. ``tables`` are those with the table in front, and ``odd`` the
    rows whose name isn't the key, with or without the table: (table, key, name).
    """

    def __init__(self, keys: Mapping[str, Sequence[str]]):
        owned = _owned()
        tables_with = Counter(s for own in keys.values() for s in {same(k) for k in own})
        self.tables = [t for t, own in keys.items() if any(tables_with[same(k)] > 1 or unusable(k, owned) for k in own)]
        # those that only have a name MEBN can't use: no other table has one of theirs
        self.unusable = [t for t in self.tables if all(tables_with[same(k)] == 1 for k in keys[t])]
        self.odd: list[tuple[str, str, str]] = []
        self.numbered: list[str] = []
        self.signs = 0
        self.of: dict[str, list[str]] = {t: [] for t in keys}
        plain = {
            t: [LOST.sub("_", f"{t} {k}") for k in own] if t in self.tables else list(own) for t, own in keys.items()
        }
        # a name that a row has anyway is never given to another one
        wanted = Counter(same(n) for own in plain.values() for n in own)
        used: set[str] = set()
        for table in sorted(keys, key=self.tables.__contains__):
            for key, given in zip(keys[table], plain[table], strict=True):
                name, n = given, 2
                while same(name) in used or (n > 2 and same(name) in wanted):
                    name, n = f"{given} ({n})", n + 1
                used.add(same(name))
                self.of[table].append(name)
                if name != given:
                    self.numbered.append(name)
                self.signs += table in self.tables and bool(CUT.search(key))
                if name != (f"{table} {key}" if table in self.tables else key):
                    self.odd.append((table, key, name))


def _said(names: Sequence[str], of: int | None = None) -> str:
    """The first names, and how many more there are, on one line."""
    shown = names[:LISTED]
    more = (len(names) if of is None else of) - len(shown)
    return ", ".join(" ".join(n.split()) for n in shown) + (f" and {more:,} more" if more else "")


def _count(n: int, one: str, many: str) -> str:
    return f"{n:,} {one if n == 1 else many}"


class Saved:
    """What a file has, for the command, the file's first lines and the window."""

    def __init__(self, run: Path):
        self.run = Path(run)
        learned, data = self.run / "learned", self.run / "check" / "data"
        self.model = learned / "learned.ubf"
        for f in (self.model, learned / "mapping.json", learned / "theory.json", data / "schema.json"):
            if not f.is_file():
                raise ValueError(
                    f"{self.run} isn't a finished run of 'learn-data': {f.relative_to(self.run)} is missing"
                )
        self.tables = Tables(data, learned / "theory.json")
        self.mapping = json.loads((learned / "mapping.json").read_text(encoding="utf-8"))
        schema = self.tables.schema
        if any(schema.subs.values()):
            raise ValueError(f"{self.run} has subclasses, which can't be saved")
        self.n = {t: self.tables.near.skel.n[t] for t in schema.types}
        self.rows = sum(self.n.values())
        self.called = Names({t: [self._key(t, i) for i in range(self.n[t])] for t in schema.types})
        self.names = self.called.of
        self.numbers = any("number" in of for of in self.mapping["attributes"].values())
        in_file = [n for names in self.names.values() for n in names]
        self.need_newer = [n for n in in_file if not n.isascii() or not is_plain(n) or n[0].isdigit()]
        self.missing = {}  # column -> how many empty cells
        check = json.loads((self.run / "check" / "check.json").read_text(encoding="utf-8"))
        for c in check["columns"]:
            empty = sum(s["rows"] for s in c.get("states") or [] if s["is"] == "missing")
            if empty and c["learn"]:
                self.missing[f"{c['table']}.{c['column']}"] = empty

    def _key(self, table: str, i: int) -> str:
        key = self.tables.keys.key(table, i)
        return ", ".join(key.values()) if key and all(key.values()) else f"row {i + 1}"

    def warnings(self) -> list[str]:
        said = ["These are your rows. Look through the file before you share it."]
        if self.rows > MAX_ROWS:
            said.append(
                f"With more than {MAX_ROWS:,} rows, the MEBN editor can take minutes for each question, or not answer at all."
            )
        elif self.rows >= SLOW_ROWS:
            said.append(
                "With this many rows, a question in the MEBN editor can take a minute, or several with many columns."
            )
        if tables := self.called.tables:
            of = tables[0] if len(tables) == 1 else f"{', '.join(tables[:-1])} and {tables[-1]}"
            like = " ".join(self.names[tables[0]][0].split())
            said.append(
                f"All rows of {of} have the table before their name, such as {like}: a name is in more than one table, or the MEBN "
                "editor can't use it."
            )
        if self.called.odd:
            _, key, name = self.called.odd[0]
            rows = _count(len(self.called.odd), "row has", "rows have")
            said.append(
                f"{rows} another name than the key, such as {' '.join(name.split())} for {' '.join(key.split())}."
            )
        if self.need_newer:
            examples = " and ".join(" ".join(n.split()) for n in self.need_newer[:2])
            said.append(
                f"{_count(len(self.need_newer), 'name', 'names')}, such as {examples}, "
                f"{'needs' if len(self.need_newer) == 1 else 'need'} the MEBN plug-in 1.26.0 or later."
            )
        elif self.numbers:
            said.append("The numbers need the MEBN plug-in 1.26.0 or later.")
        return said

    def summary(self, out: Path) -> str:
        of = sorted(self.n.items(), key=lambda x: -x[1])
        columns = _count(len(self.mapping["attributes"]), "column", "columns")
        return f"{out.name} gets {_count(self.rows, 'row', 'rows')}: {', '.join(f'{n:,} of {t}' for t, n in of)}, with their keys and the {columns} you learned."

    def facts(self) -> dict:
        """The same for the window, which says it in the user's language."""
        called = self.called
        same = [t for t in called.tables if t not in called.unusable]
        return {
            "rows": self.rows,
            "slow_rows": SLOW_ROWS,
            "max_rows": MAX_ROWS,
            "tables": [{"table": t, "rows": n} for t, n in self.n.items()],
            "columns": len(self.mapping["attributes"]),
            "table_first": [
                {"why": why, "tables": tables, "example": self.names[tables[0]][0]}
                for why, tables in (("same", same), ("unusable", called.unusable))
                if tables
            ],
            "numbered": {"rows": len(called.numbered), "example": called.numbered[0]} if called.numbered else None,
            "signs": called.signs,
            "needs_newer": bool(self.need_newer) or self.numbers,
        }

    def first_lines(self, out: Path, model: str | None = None) -> list[str]:
        lines = [
            f"{self.summary(out)} Written by mebn-learning {__version__} on {date.today().isoformat()}.",
            f"In the MEBN editor, open the model of this run ({model or self.model.name}), then this file with Load Knowledge Base.",
            *self.warnings(),
        ]
        if self.missing:
            lines.append(
                'An empty cell of your tables is there as "missing". To see what the value would have been, take that observation out first. '
                f"Empty cells: {', '.join(f'{n:,} in {a}' for a, n in self.missing.items())}."
            )
        for a, m in self.tables.merged.items():
            lines.append(f'"other" in {a} is one of {m["different"]:,} values: {_said(m["values"], m["different"])}.')
        if self.called.odd:
            pairs = [f"{key} of {table} is {name}" for table, key, name in self.called.odd]
            lines.append(f"Rows with another name than their key: {_said(pairs)}.")
        return ["; " + " ".join(line.split()) for line in lines]

    def statements(self):
        """The rows, the links and the values, as MEBN writes them."""
        for t, names in self.names.items():
            label = f"{self.mapping['entity_types'][t]}_label"
            for name in names:
                yield f"(ASSERT ({label} {symbol(name)}))"
        skel = self.tables.near.skel
        for f in self.tables.schema.fks:
            if f.name in self.mapping["relations"]:
                node, src, dst = self.mapping["relations"][f.name], self.names[f.src], self.names[f.dst]
                for i, j in enumerate(skel.fk[f.name]):
                    yield f"(ASSERT (= ({node} {symbol(src[i])}) {symbol(dst[int(j)])}))"
        for a in self.tables.schema.attrs:
            if a.name not in self.mapping["attributes"]:
                continue  # the model doesn't have this column
            of, names = self.mapping["attributes"][a.name], self.names[a.etype]
            cells = self.tables.cells.get(a.name) if "number" in of else None
            for i, k in enumerate(self.tables.values[a.name]):
                if cells is not None:
                    yield f"(ASSERT (= ({of['written']} {symbol(names[i])}) {number(float(cells[i]))}))"
                else:
                    node = of["number"]["group"] if "number" in of else of["written"]
                    yield f"(ASSERT (= ({node} {symbol(names[i])}) {symbol(of['states'][int(k)]['written'])}))"
        # PowerLoom writes a plain name in capitals; MEBN takes the spelling from these lines
        for names in self.names.values():
            for name in names:
                if is_plain(name) and re.search("[a-z]", name):
                    yield f"; UnBBayes name: {name}"


def write(saved: Saved, out: Path, model: str | None = None) -> None:
    """The whole file, or none: the old one stays when something fails."""
    text = "\n".join([*saved.first_lines(out, model), "", HEAD, *saved.statements()]) + "\n"
    handle, name = tempfile.mkstemp(prefix=".", suffix=".plm", dir=out.parent)
    try:
        with os.fdopen(handle, "w", encoding="utf-8", newline="\n") as fh:
            fh.write(text)
        os.replace(name, out)
    except BaseException:
        Path(name).unlink(missing_ok=True)
        raise


def save_data(run: Path, out: Path, all_rows: bool = False, model: str | None = None) -> list[str]:
    """Writes OUT for the MEBN editor. Returns what the user should know. ``model`` is the name of the model's file, if it has another one now."""
    out = Path(out)
    if out.suffix != ".plm":
        raise ValueError(f"{out}: the MEBN editor opens a file that ends in .plm")
    saved = Saved(run)
    if saved.rows > MAX_ROWS and not all_rows:
        raise TooManyRows(
            f"{saved.run} has {saved.rows:,} rows. With more than {MAX_ROWS:,}, the MEBN editor can take minutes for each question, or not "
            "answer at all. Ask here: 'mebn-learning ask' works with larger tables too. Or learn from fewer rows. --all-rows writes the file all the same"
        )
    write(saved, out, model)
    return [
        saved.summary(out),
        *saved.warnings(),
        f"In the MEBN editor, open {saved.model}, then {out} with Load Knowledge Base.",
    ]
