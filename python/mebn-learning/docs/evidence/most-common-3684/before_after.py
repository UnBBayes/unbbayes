"""The same tables and hidden rows, learned without and with the most common value: which parents and which scores change. Run it in
``python/mebn-learning``; the README beside it has the commands."""

import argparse
from pathlib import Path

import numpy as np

from mebn_learning import heldout, learndata
from mebn_learning.learn import learn_theory
from mebn_learning.owndata import check_data, read_choices


def parents(family: dict) -> list[str]:
    def path(f: dict) -> str:
        return "/".join(("" if s["fwd"] else "~") + s["fk"] for s in f["path"])

    return sorted(f"{f['attr']} {path(f)} {f['agg']}" for f in family["map"]["features"])


def main() -> None:
    p = argparse.ArgumentParser(description=__doc__)
    p.add_argument("source")
    p.add_argument("--choices")
    p.add_argument("--seeds", type=int, default=1)
    p.add_argument("--date", help="test on later rows, by this column")
    a = p.parse_args()
    done = check_data(a.source, read_choices(a.choices) if a.choices else None)
    if not done.loaded:
        raise SystemExit(f"something is left to settle: {done.report['to_settle']}")
    tables = {on: heldout.Tables(done.db, done.links, done.loaded, [], on) for on in (False, True)}
    d = tables[True].whole
    large = learndata._most_common(tables[True])["too_large"]
    print(f"{Path(a.source).name}: offered on {len(tables[True].mode_slots)} links, too large on {len(large)}")
    saved = {
        on: learn_theory(
            d.schema,
            d.order,
            d.skeleton,
            d.values,
            aggregators=list(t.aggregators),
            mode_slots=t.mode_slots if on else None,
        )["families"]
        for on, t in tables.items()
    }
    changed = [c for c in d.order if parents(saved[False][c]) != parents(saved[True][c])]
    print(f"  saved model: {len(changed)} of {len(d.order)} columns have other parents {changed or ''}")
    for seed in range(a.seeds):
        scored = {}
        for on, t in tables.items():
            later = learndata.by_time(t, learndata.Dates(a.date))[0] if a.date else None
            scored[on] = heldout.score_hidden_rows(t, seed, 2, planned=heldout.plan(t, seed, later))
        other = {}
        for c in d.order:
            change = [
                np.concatenate([y.parents - x.parents, (y.given_all - x.given_all)[np.arange(len(x.values)), x.values]])
                for x, y in zip(scored[False][c].rounds, scored[True][c].rounds, strict=True)
            ]
            if change and np.concatenate(change).any():
                other[c] = float(np.concatenate(change).mean())
        print(f"  seed {seed}: the scores of {len(other)} columns differ {other or ''}")


if __name__ == "__main__":
    main()
