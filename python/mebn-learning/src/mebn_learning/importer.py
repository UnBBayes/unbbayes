"""``mebn-learning import``: a relational database in, a data folder (and a report of what was done) out."""

from __future__ import annotations

import json
from pathlib import Path

from .dataio import write_dataset
from .relational import MAIN, RULE_SETS, Loaded, Rules, load_database, preprocess


def render_import_report(ld: Loaded) -> str:
    """Markdown: rows per table, every template with its states, and every dropped or skipped column."""
    out = [f"# Import of {ld.name} (rules: {ld.rules.name})", ""]
    out += ["## Tables", "", "| table | rows (entities) | templates | relations |", "|---|---|---|---|"]
    for t in ld.schema.types:
        tmpl = sum(a.etype == t for a in ld.schema.attrs)
        rel = sum(f.src == t for f in ld.schema.fks)
        out.append(f"| {t} | {ld.row_counts[t]} | {tmpl} | {rel} |")
    out += ["", "## Templates", "", "| template | states | labels |", "|---|---|---|"]
    for a in ld.schema.attrs:
        out.append(f"| {a.name} | {a.r} | {', '.join(ld.labels[a.name])} |")
    out += ["", "## Relations", ""]
    out += [f"- {f.name}: {f.src} -> {f.dst}" for f in ld.schema.fks] or ["(none)"]
    skipped = skipped_relations(ld)
    if skipped:
        out += ["", "## WARNING: relations dropped", ""] + [f"- {warning_text(n)}" for n in skipped]
    out += ["", "## Decisions on columns and tables", "", "| table | column | action | reason |", "|---|---|---|---|"]
    out += [f"| {n['table']} | {n['column']} | {n['action']} | {n['reason']} |" for n in ld.notes]
    out += ["", "Template order given to the learner: " + ", ".join(ld.order), ""]
    return "\n".join(out)


WARNINGS_FILE = "import-warnings.json"
# in the data folder: the values behind each "other" state, for `export --mapping` (#3013). Only `check-data` writes it
MERGED_FILE = "merged.json"
GROUPS_FILE = "groups.json"
# in the data folder: the key that each row has in the user's tables, for `ask --key` (#3239). Only `check-data` writes it
KEYS_FILE = "keys.json"
#: the cells of the columns whose states don't show them: numbers in groups, and values that became "other" (#3023)
CELLS_FILE = "cells.json"


def skipped_relations(ld: Loaded) -> list[dict]:
    """The relations the import dropped (a null key, a composite key ...): structure the learner never sees."""
    return [n for n in ld.notes if n["action"] == "relation skipped"]


def warning_text(n: dict) -> str:
    return f"relation skipped at import: {n['table']}.{n['column']}: {n['reason']}"


def import_database(source: str | Path, out: str | Path, rules: Rules = MAIN) -> Loaded:
    """Read ``source`` (CSV folder with ``database.json``, or a SQLite file), preprocess it and write ``out``.

    ``out`` gets the data folder format (``schema.json``, one CSV per table), ``labels.json`` (the label of
    every state) and ``import-report.md``.
    """
    ld = preprocess(load_database(source), rules)
    folder = Path(out)
    for f in (KEYS_FILE, CELLS_FILE, MERGED_FILE, GROUPS_FILE):
        (folder / f).unlink(missing_ok=True)  # an earlier check-data's: these are other tables now
    write_dataset(folder, ld.schema, ld.order, ld.skeleton, ld.values)
    (folder / "labels.json").write_text(json.dumps(ld.labels, indent=2) + "\n")
    (folder / "import-report.md").write_text(render_import_report(ld))
    skipped = skipped_relations(ld)
    marker = folder / WARNINGS_FILE
    if skipped:
        marker.write_text(json.dumps(skipped, indent=2) + "\n")
    elif marker.exists():
        marker.unlink()
    return ld


__all__ = [
    "CELLS_FILE",
    "GROUPS_FILE",
    "KEYS_FILE",
    "MERGED_FILE",
    "RULE_SETS",
    "WARNINGS_FILE",
    "import_database",
    "render_import_report",
    "skipped_relations",
    "warning_text",
]
