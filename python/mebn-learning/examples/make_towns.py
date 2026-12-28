# SPDX-License-Identifier: GPL-3.0-or-later
"""Makes the tables of ``examples/towns``: 160 made-up towns and their houses.

    uv run python examples/make_towns.py FOLDER

The rule is known. In a hot climate the houses don't matter: the style is white. In a cold one the style is the paint that most of the
town's houses have, and of equally common ones the first by name. In 8 towns of 100 the style is drawn at random instead. No town
has more than 11 houses, the most that the most common of three values can have in UnBBayes."""

import csv
import random
import sys
from pathlib import Path

PAINTS = ["blue", "red", "white"]


def tables(n: int = 160, seed: int = 3684) -> dict[str, list[dict]]:
    rng = random.Random(seed)
    town, house = [], []
    for i in range(1, n + 1):
        usual = [rng.random() ** 2 for _ in PAINTS]
        paints = rng.choices(PAINTS, usual, k=11 if i == 1 else rng.randint(1, 8))
        climate = rng.choice(["cold", "cold", "hot"])
        style = "white" if climate == "hot" else max(PAINTS, key=paints.count)
        if rng.random() < 0.08:
            style = rng.choice(PAINTS)
        town.append({"id": f"t{i}", "climate": climate, "style": style})
        house += [{"id": f"t{i}h{j}", "town": f"t{i}", "paint": p} for j, p in enumerate(paints, 1)]
    return {"town": town, "house": house}


def main(folder: Path) -> None:
    folder.mkdir(parents=True, exist_ok=True)
    for name, rows in tables().items():
        with (folder / f"{name}.csv").open("w", newline="", encoding="utf-8") as f:
            w = csv.DictWriter(f, list(rows[0]), lineterminator="\n")
            w.writeheader()
            w.writerows(rows)


if __name__ == "__main__":
    main(Path(sys.argv[1]))
