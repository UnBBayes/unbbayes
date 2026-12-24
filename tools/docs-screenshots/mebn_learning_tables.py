"""Tables for the pictures of the MEBN Learning window's Data page (#3019): python3 mebn_learning_tables.py EXAMPLE OUT

EXAMPLE is the folder of the vehicle tables that come with the plug-in. The others are made from it, always the same: with gaps, without keys, without links, in
a SQLite file, with a line that can't be read; and one of machines, whose readings have a key of two columns."""

import contextlib
import csv
import json
import random
import shutil
import sqlite3
import sys
from pathlib import Path

example, out = Path(sys.argv[1]), Path(sys.argv[2])
rng = random.Random(3)


def write(path: Path, rows: list) -> None:
    with open(path, "w", newline="", encoding="utf-8") as fh:
        csv.writer(fh, lineterminator="\n").writerows(rows)


def copy(name: str) -> Path:
    shutil.rmtree(out / name, ignore_errors=True)
    return Path(shutil.copytree(example, out / name))


def gaps(folder: Path) -> None:
    """12 reports without a region, 3 about an object that isn't there, and 25 without an image type."""
    with open(folder / "Report.csv", newline="", encoding="utf-8") as fh:
        head, *rows = csv.reader(fh)
    order = rng.sample(range(len(rows)), 39)
    for column, value, which in (
        ("ReportedRegion", "", order[:12]),
        ("ReportedObject", "o999", order[12:15]),
        ("ImageTypeReport", "", order[14:39]),
    ):
        for i in which:
            rows[i][head.index(column)] = value
    write(folder / "Report.csv", [head, *rows])


def factory(folder: Path) -> None:
    shutil.rmtree(folder, ignore_errors=True)
    folder.mkdir()
    machines, days = [f"m{i}" for i in range(1, 61)], [f"d{i}" for i in range(1, 9)]
    pairs = [(m, d) for m in machines for d in days if rng.random() < 0.9]
    write(folder / "Machine.csv", [["id", "Age"], *([m, rng.choice(["new", "old"])] for m in machines)])
    write(
        folder / "Reading.csv",
        [["Machine", "Day", "Temperature"], *([m, d, round(rng.uniform(40, 90), 1)] for m, d in pairs)],
    )
    alarms = ([f"a{i}", *rng.choice(pairs), rng.choice(["Heat", "Noise", "Stop"])] for i in range(1, 201))
    write(folder / "Alarm.csv", [["id", "Machine", "Day", "Kind"], *alarms])
    keys = {"Machine": ["id"], "Reading": ["Machine", "Day"], "Alarm": ["id"]}
    links = [{"table": "Reading", "columns": ["Machine"], "references": "Machine"}]
    stated = {"tables": {t: {"primary_key": k} for t, k in keys.items()}, "foreign_keys": links}
    (folder / "database.json").write_text(json.dumps(stated, indent=1), encoding="utf-8")


def sqlite(source: Path, database: Path) -> None:
    """The same tables in a SQLite file, with the keys stated in it."""
    spec = json.loads((source / "database.json").read_text(encoding="utf-8"))
    with contextlib.closing(sqlite3.connect(database)) as db, db:
        for table, about in spec["tables"].items():
            head, *rows = csv.reader((source / f"{table}.csv").read_text(encoding="utf-8").splitlines())
            parts = [f'"{c}" TEXT' for c in head] + [f"PRIMARY KEY ({', '.join(about['primary_key'])})"]
            for link in spec["foreign_keys"]:
                if link["table"] == table:
                    parts.append(f'FOREIGN KEY ({", ".join(link["columns"])}) REFERENCES "{link["references"]}"')
            db.execute(f'CREATE TABLE "{table}" ({", ".join(parts)})')
            db.executemany(f'INSERT INTO "{table}" VALUES ({", ".join("?" * len(head))})', rows)


out.mkdir(parents=True, exist_ok=True)
copy("vehicle-tables")
gaps(copy("vehicle-gaps"))
(copy("vehicle-nokeys") / "database.json").unlink()
unlinked = copy("vehicle-unlinked") / "database.json"
unlinked.write_text(
    json.dumps(json.loads(unlinked.read_text(encoding="utf-8")) | {"foreign_keys": []}), encoding="utf-8"
)
database = out / "vehicle.sqlite"
database.unlink(missing_ok=True)
sqlite(out / "vehicle-tables", database)
broken = copy("vehicle-broken") / "Report.csv"
lines = broken.read_text(encoding="utf-8").split("\n")
lines[212] += ",extra"
broken.write_text("\n".join(lines), encoding="utf-8")
factory(out / "factory-tables")
(out / "empty-folder").mkdir(exist_ok=True)
