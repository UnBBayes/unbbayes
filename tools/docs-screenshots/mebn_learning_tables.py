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


def flights(folder: Path) -> None:
    """Nine airports, few different numbers, numbers, an identifier, one value, empty cells, and two columns of dates."""
    shutil.rmtree(folder, ignore_errors=True)
    folder.mkdir()
    planes = [f"p{i}" for i in range(1, 41)]
    old = {p: rng.random() < 0.4 for p in planes}
    write(
        folder / "Plane.csv",
        [["id", "Maker", "Age", "Bought"]]
        + [
            [
                p,
                rng.choice(["Airbus", "Boeing", "Embraer"]),
                "old" if old[p] else "new",
                f"20{rng.randint(10, 22)}-0{rng.randint(1, 9)}-15",
            ]
            for p in planes
        ],
    )
    airports, often = ["ATL", "LAX", "ORD", "MCO", "BOS", "SEA", "SFO", "DEN", "JFK"], [30, 22, 16, 13, 10, 3, 3, 2, 1]
    rows = []
    for i in range(1, 901):
        p, origin = rng.choice(planes), rng.choices(airports, often)[0]
        delay = round(max(0, rng.gauss(35 if old[p] else 12, 12)), 1)
        day = f"2024-{rng.randint(1, 12):02d}-{rng.randint(1, 28):02d}"
        rows.append(
            [
                f"f{i}",
                p,
                day,
                origin,
                rng.randint(3, 6),
                "" if rng.random() < 0.04 else delay,
                f"K{i * 7919 % 100003:06d}",
                "USD",
                "yes" if delay > 30 else "no",
            ]
        )
    write(
        folder / "Flight.csv", [["id", "Plane", "Day", "Origin", "Crew", "Delay", "Ticket", "Currency", "Late"], *rows]
    )
    stated = {
        "tables": {t: {"primary_key": ["id"]} for t in ("Plane", "Flight")},
        "foreign_keys": [{"table": "Flight", "columns": ["Plane"], "references": "Plane"}],
    }
    (folder / "database.json").write_text(json.dumps(stated, indent=1), encoding="utf-8")


def airport(folder: Path) -> None:
    """The hour is part of two keys: the weather's, with the airport and the day, and the staff's, with the airport (#3315)."""
    shutil.rmtree(folder, ignore_errors=True)
    folder.mkdir()
    airports, days, hours = ["BOS", "JFK", "LGA", "ORD"], [f"d{i}" for i in range(1, 31)], range(6, 22)
    weather = {(a, d, h): "yes" if rng.random() < 0.25 else "no" for a in airports for d in days for h in hours}
    staff = {(a, h): "few" if h in (6, 7, 20, 21) or rng.random() < 0.2 else "many" for a in airports for h in hours}
    write(folder / "Weather.csv", [["airport", "day", "hour", "rain"], *([*k, v] for k, v in weather.items())])
    write(folder / "Staff.csv", [["airport", "hour", "people"], *([*k, v] for k, v in staff.items())])
    rows = []
    for i in range(1, 2401):
        a, d, h = rng.choice(airports), rng.choice(days), rng.choice(hours)
        risk = 0.08 + 0.3 * (h >= 17) + 0.25 * (weather[a, d, h] == "yes") + 0.1 * (staff[a, h] == "few")
        rows.append([f"f{i}", a, d, h, "yes" if rng.random() < risk else "no"])
    write(folder / "Flight.csv", [["id", "airport", "day", "hour", "late"], *rows])
    keys = {"Weather": ["airport", "day", "hour"], "Staff": ["airport", "hour"], "Flight": ["id"]}
    links = [{"table": "Flight", "columns": keys[t], "references": t} for t in ("Weather", "Staff")]
    stated = {"tables": {t: {"primary_key": k} for t, k in keys.items()}, "foreign_keys": links}
    (folder / "database.json").write_text(json.dumps(stated, indent=1), encoding="utf-8")


def wide(folder: Path) -> None:
    """So many columns and rows that learning takes well over 10 minutes with 3 parents, also on a fast computer."""
    shutil.rmtree(folder, ignore_errors=True)
    folder.mkdir()
    names = [f"Sensor{i:03d}" for i in range(1, 141)]
    rows = [[f"r{i}", *(rng.choice(["low", "normal", "high"]) for _ in names)] for i in range(1, 20001)]
    write(folder / "Reading.csv", [["id", *names], *rows])
    (folder / "database.json").write_text(
        json.dumps({"tables": {"Reading": {"primary_key": ["id"]}}}), encoding="utf-8"
    )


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
flights(out / "flights")
wide(out / "wide")
airport(out / "airport-tables")
(out / "empty-folder").mkdir(exist_ok=True)
