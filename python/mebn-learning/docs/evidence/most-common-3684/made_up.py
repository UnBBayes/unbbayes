"""Made-up towns, with a known cause of their style: how often the learner chooses the most common value, and what that changes on
hidden towns. Run it in ``python/mebn-learning``: ``uv run python docs/evidence/most-common-3684/made_up.py [towns ...]``."""

import csv
import json
import sys
import tempfile
from pathlib import Path

import numpy as np

from mebn_learning import heldout
from mebn_learning.owndata import check_data, read_choices

PAINTS = ["blue", "red", "white"]
SEEDS = 20


def write(folder: Path, name: str, rows: list[dict]) -> None:
    with (folder / f"{name}.csv").open("w", newline="") as f:
        w = csv.DictWriter(f, list(rows[0]))
        w.writeheader()
        w.writerows(rows)


def make(folder: Path, cause: str, n: int, seed: int):
    """``n`` towns of 0 to 11 houses. In 80 % of them the style follows ``cause``, in the others it is random."""
    rng = np.random.default_rng([seed, n])
    town, house = [], []
    for i in range(n):
        k = int(rng.integers(0, 12))
        paint = rng.choice(3, size=k, p=rng.dirichlet(np.ones(3)))
        counts = np.bincount(paint, minlength=3)
        style = {"most": int(counts.argmax()) if k else 2, "any": int(counts[1] > 0), "nothing": int(rng.integers(3))}[
            cause
        ]
        if rng.random() > 0.8:
            style = int(rng.integers(3))
        town.append({"id": f"t{i}", "Style": PAINTS[style]})
        house += [{"id": f"t{i}h{j}", "town": f"t{i}", "Paint": PAINTS[p]} for j, p in enumerate(paint)]
    write(folder, "Town", town)
    write(folder, "House", house)
    keys = {
        "name": "towns",
        "tables": {
            "Town": {"primary_key": ["id"], "columns": {"Style": "categorical"}},
            "House": {"primary_key": ["id"], "columns": {"Paint": "categorical"}},
        },
        "foreign_keys": [{"table": "House", "columns": ["town"], "references": "Town"}],
    }
    (folder / "database.json").write_text(json.dumps(keys))
    choices = folder / "choices.json"
    choices.write_text(json.dumps({"v": 1, "choices": [], "order": ["House.Paint", "Town.Style"]}))
    return check_data(folder, read_choices(choices))


def main(sizes: list[int]) -> None:
    print("| The style follows | Towns | Models with it, of 20 | Gain without | Gain with | Change: mean (lowest to highest) |")
    print("|---|---|---|---|---|---|")
    for cause in ("most", "any", "nothing"):
        for n in sizes:
            chosen, gain = 0, {False: [], True: []}
            for seed in range(SEEDS):
                with tempfile.TemporaryDirectory() as folder:
                    d = make(Path(folder), cause, n, seed)
                    for on in (False, True):
                        t = heldout.Tables(d.db, d.links, d.loaded, [], on)
                        rounds = heldout.score_hidden_rows(t, seed)["Town.Style"].rounds
                        gain[on].append(np.concatenate([r.parents - r.frequencies for r in rounds]).mean())
                    g = heldout._Cached(t.whole.schema, t.whole.skeleton)
                    found = heldout.learn_column(t.whole, g, "Town.Style", np.arange(n), 2, None, t.mode_slots)[0]
                    chosen += any(f.agg[0] == "MODE" for f in found)
            change = np.array(gain[True]) - np.array(gain[False])
            print(
                f"| {cause} | {n} | {chosen} | {np.mean(gain[False]):.3f} | {np.mean(gain[True]):.3f} "
                f"| {change.mean():+.3f} ({change.min():+.3f} to {change.max():+.3f}) |"
            )


if __name__ == "__main__":
    main([int(x) for x in sys.argv[1:]] or [60, 200, 600])
