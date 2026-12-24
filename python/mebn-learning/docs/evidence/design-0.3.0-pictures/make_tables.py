"""Makes the two derived sets of tables of the MEBN Learning 0.3.0 design from ``vehicle-400``.

usage: python make_tables.py OUT_DIR

* ``OUT_DIR/dated-360``: the first 360 objects and reports. Two reports a day, 60 a month, so report 1 is day 1 of month 1
  and report 360 is day 30 of month 6. From month 5 on, the image report's codes *Tracked* and *Wheeled* are swapped. The
  change is made up, and was written down before the one run whose result picture 18 shows.
* ``OUT_DIR/shuffled-120``: the first 120 objects and reports, with every learned column shuffled (seed 7), so that there
  is nothing left to find (picture 19).
"""

import csv
import random
import shutil
import sys
from pathlib import Path

SOURCE = Path(__file__).parent / "vehicle-400"
LEARNED = {
    "Region": ["TerrainType", "Weather"],
    "Object": ["ObjectType"],
    "Report": ["GISReport", "ImageTypeReport"],
    "Object_TimeStep": ["Speed"],
    "Report_TimeStep": ["MTI"],
    "TimeStep": [],
}
# the column that says which object or report a row belongs to, and that id's prefix
OWNER = {
    "Object": ("id", "0:o"),
    "Report": ("id", "0:p"),
    "Object_TimeStep": ("Object", "0:o"),
    "Report_TimeStep": ("Report", "0:p"),
}
SWAPPED = {"Tracked": "Wheeled", "Wheeled": "Tracked"}


def cut(n: int, out: Path, shuffle: bool = False, swap_after: int | None = None) -> None:
    """Writes the rows of the first ``n`` objects and reports, and all regions, to ``out``."""
    out.mkdir(parents=True)  # refuses to write over an earlier set
    rng = random.Random(7)
    for table, columns in LEARNED.items():
        with open(SOURCE / f"{table}.csv", newline="", encoding="utf-8") as fh:
            header, *rows = csv.reader(fh)
        if table in OWNER:
            column, prefix = OWNER[table]
            keep, j = {f"{prefix}{i + 1}" for i in range(n)}, header.index(column)
            rows = [row for row in rows if row[j] in keep]
        if shuffle:
            for column in columns:
                j = header.index(column)
                values = [row[j] for row in rows]
                rng.shuffle(values)
                for row, value in zip(rows, values, strict=True):
                    row[j] = value
        if swap_after is not None and table == "Report":
            j = header.index("ImageTypeReport")
            for row in rows:
                if int(row[0][3:]) > swap_after:  # "0:p241" is report 241
                    row[j] = SWAPPED.get(row[j], row[j])
        with open(out / f"{table}.csv", "w", newline="", encoding="utf-8") as fh:
            csv.writer(fh).writerows([header, *rows])
    shutil.copy(SOURCE / "database.json", out)


if __name__ == "__main__":
    if len(sys.argv) != 2:
        sys.exit(__doc__)
    root = Path(sys.argv[1])
    cut(360, root / "dated-360", swap_after=240)
    cut(120, root / "shuffled-120", shuffle=True)
