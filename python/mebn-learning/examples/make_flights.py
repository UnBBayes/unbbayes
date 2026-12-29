"""Make the tables of ``flights/`` from nycflights13's own three tables (#3540).

    python3 make_flights.py SOURCE OUT

SOURCE has ``flights.csv``, ``planes.csv`` and ``weather.csv``, written in R from the package nycflights13 1.0.2:

    library(nycflights13)
    for (t in c("flights", "planes", "weather"))
      write.csv(get(t), paste0("SOURCE/", t, ".csv"), row.names = FALSE)

The rule was fixed for the size of the files, before anything was learned from them: every 50th row of ``flights``, starting at
the first; the rows of ``planes`` and ``weather`` that those flights name; nothing repaired or filled in. Two columns are added
to ``flights``: ``id``, the row's number in the package's table, and ``late``, ``yes`` for an arrival 15 minutes late or more.
"""

from __future__ import annotations

import csv
import sys
from pathlib import Path

STEP = 50
LATE = 15


def read(path: Path) -> list[dict[str, str]]:
    with path.open(encoding="utf-8", newline="") as f:
        return list(csv.DictReader(f))


def write(path: Path, rows: list[dict[str, str]]) -> None:
    with path.open("w", encoding="utf-8", newline="") as f:
        out = csv.DictWriter(f, list(rows[0]), lineterminator="\n")
        out.writeheader()
        out.writerows(rows)


def late(delay: str) -> str:
    """A flight without a recorded arrival delay stays ``NA``."""
    return "NA" if delay == "NA" else "yes" if float(delay) >= LATE else "no"


def main(source: Path, out: Path) -> None:
    flights = [{"id": str(k + 1), **row} for k, row in enumerate(read(source / "flights.csv")) if k % STEP == 0]
    for row in flights:
        row["late"] = late(row["arr_delay"])
    planes = {row["tailnum"] for row in flights}
    hours = {(row["origin"], row["time_hour"]) for row in flights}
    out.mkdir(parents=True, exist_ok=True)
    write(out / "flights.csv", flights)
    write(out / "planes.csv", [r for r in read(source / "planes.csv") if r["tailnum"] in planes])
    write(out / "weather.csv", [r for r in read(source / "weather.csv") if (r["origin"], r["time_hour"]) in hours])


if __name__ == "__main__":
    if len(sys.argv) != 3:
        sys.exit(__doc__)
    main(Path(sys.argv[1]), Path(sys.argv[2]))
