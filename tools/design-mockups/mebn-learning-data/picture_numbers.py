"""The numbers in pictures 08, 09, 10, 11, 18 and 19 of the MEBN Learning 0.3.0 design, from the tables in this folder.

usage: python picture_numbers.py TABLES region [--splits FILE]
       python picture_numbers.py TABLES day ROWS_PER_MONTH [--splits FILE]

* ``region`` hides whole regions with their objects and reports, in five rounds.
* ``day`` learns on months 1 to 4 and tests once on months 5 and 6, then hides random days in five rounds. Two reports are
  one day; the month comes from the report's number.

For every column it prints the gain over the column's own frequencies, given everything else that is known about the row and
given the parents only; the gain over the one-row method; the hits among the 10% ranked highest; each arc's own gain; and in
how many of 20 random halves each arc was found. ``--splits`` writes which regions, days or objects each round and each half
used, so that another program can use the same ones.

Design evidence, not product code: it uses private functions of ``mebn_learning.h5`` as they were when this was written, and
it expects the tables of this example (one report for each object).
"""

import argparse
import csv
import json
from collections.abc import Callable
from pathlib import Path

import numpy as np
from mebn_learning import relational as R
from mebn_learning.h5 import (
    MAX_LEN,
    MAX_PARENTS,
    PRIOR_BDEU1,
    _Cached,
    _feature_key,
    _one,
    _predict,
    _Rows,
    candidate_slots,
)
from mebn_learning.learn import fitted_table, map_family

FIRM = 30  # days or regions needed before a gain may be called better or worse
ROUNDS, HALVES = 5, 20


class Example:
    """The tables, and for every row the region, object and report it belongs to."""

    def __init__(self, folder: Path):
        self.db = R.load_database(str(folder))
        full = R.preprocess(self.db, R.MAIN)
        self.order, self.n = full.order, full.skeleton.n
        self.rows = {t: self._read(folder / f"{t}.csv") for t in full.schema.types}
        assert all(len(self.rows[t]) == self.n[t] for t in full.schema.types)
        self.all = {t: np.ones(self.n[t], bool) for t in full.schema.types}
        self.types = full.schema.types

        index = {t: {r["id"]: i for i, r in enumerate(self.rows[t])} for t in ("Region", "Object", "Report")}

        def link(table: str, column: str, to: str) -> np.ndarray:
            return np.array([index[to][r[column]] for r in self.rows[table]])

        obj = {"Object": np.arange(self.n["Object"]), "Report": link("Report", "ReportedObject", "Object")}
        obj["Object_TimeStep"] = link("Object_TimeStep", "Object", "Object")
        report_of_step = link("Report_TimeStep", "Report", "Report")
        obj["Report_TimeStep"] = obj["Report"][report_of_step]
        self.region_of_object = link("Object", "Location", "Region")
        region = {t: self.region_of_object[v] for t, v in obj.items()}
        region["Region"] = np.arange(self.n["Region"])
        report_of_object = np.empty(self.n["Object"], int)
        report_of_object[obj["Report"]] = np.arange(self.n["Report"])  # one report for each object
        report = {t: report_of_object[obj[t]] for t in ("Object", "Object_TimeStep")}
        report |= {"Report": np.arange(self.n["Report"]), "Report_TimeStep": report_of_step}
        self.owner = {"Region": region, "Object": obj, "Report": report}
        # "0:o17" is object 17
        self.number = np.array([int(r["id"].split("|")[0][3:]) for r in self.rows["Object"]])

    @staticmethod
    def _read(file: Path) -> list[dict]:
        with open(file, newline="", encoding="utf-8") as fh:
            return list(csv.DictReader(fh))

    def load(self, train: dict) -> R.Loaded:
        """The learner's data model; tables that ``train`` doesn't name are used whole."""
        return R.preprocess(self.db, R.MAIN, {t: train.get(t, self.all[t]) for t in self.types})

    def table(self, data: R.Loaded, column: str) -> str:
        return data.schema.attr(column).etype


def fit(data, base, column, train, without=None, only=None):
    """Learns one column on the rows ``train``: (features, gate, table). ``without`` leaves one parent out, and ``only``
    limits the parents to a set."""
    attr = data.schema.attr(column)
    earlier = set(data.order[: data.order.index(column)])
    slots = [
        s
        for s in candidate_slots(data.schema, column, MAX_LEN, allowed=earlier)
        if s.attr != without and (only is None or s.attr in only)
    ]
    y = data.values[column][train]
    if not slots:
        return (), None, fitted_table(y, attr.r, [], [], prior=PRIOR_BDEU1)
    values = dict(data.values)
    values[column] = y
    rows = _Rows(base, attr.etype, train)
    m = map_family(data.schema, rows, values, column, slots, MAX_PARENTS, True, None, PRIOR_BDEU1)
    return m["feats"], m["gate"], m["table"]


def log_p(data, base, column, rows, model, values):
    """The log-probability that ``model`` gives to the values of ``rows``."""
    table = data.schema.attr(column).etype
    y = values[column][rows]
    if not model[0] and model[1] is None:
        return np.log(model[2][0, y])
    return _predict(_Rows(base, table, rows), table, model[0], model[1], model[2], values, y)


def parents(model) -> list[str]:
    return sorted({x.slot.attr for x in model[0]})


def one_round(ex: Example, train: dict, test: dict, arcs: dict) -> dict:
    """Learns every column on ``train`` and scores it on ``test``."""
    data = ex.load(train)
    base = _Cached(data.schema, data.skeleton)

    def rows_of(column):
        table = ex.table(data, column)
        return np.flatnonzero(train.get(table, ex.all[table]))

    models = {c: fit(data, base, c, rows_of(c)) for c in data.order}
    out = {}
    for i, c in enumerate(data.order):
        attr = data.schema.attr(c)
        learned_on = rows_of(c)
        tested = np.flatnonzero(test[attr.etype]) if attr.etype in test else np.array([], int)
        if not len(tested):
            continue
        frequencies = np.log(fitted_table(data.values[c][learned_on], attr.r, [], [])[0, data.values[c][tested]])
        from_parents = log_p(data, base, c, tested, models[c], data.values)

        own = {}  # each arc's own gain: the column learned again from its other arcs only
        for q in arcs.get(c, ()):
            own[q] = np.zeros(len(tested))
            if q in parents(models[c]):
                again = fit(data, base, c, learned_on, without=q, only=parents(models[c]))
                own[q] = from_parents - log_p(data, base, c, tested, again, data.values)

        # given everything else: the column's own table times the tables of the columns that depend on it, for each value
        scores = np.zeros((len(tested), attr.r))
        position = np.full(ex.n[attr.etype], -1)
        position[tested] = np.arange(len(tested))
        for v in range(attr.r):
            values = dict(data.values)
            values[c] = values[c].copy()
            values[c][tested] = v
            changed = _Cached(data.schema, data.skeleton)
            scores[:, v] = log_p(data, changed, c, tested, models[c], values)
            for d in data.order:
                if c in parents(models[d]):
                    owner = position[ex.owner[attr.etype][ex.table(data, d)]]
                    r = np.flatnonzero(owner >= 0)
                    weights = log_p(data, changed, d, r, models[d], values)
                    scores[:, v] += np.bincount(owner[r], weights=weights, minlength=len(tested))
        top = scores.max(1, keepdims=True)
        scores = scores - top - np.log(np.exp(scores - top).sum(1, keepdims=True))

        slots = candidate_slots(data.schema, c, MAX_LEN, allowed=set(data.order[:i]))
        rng = np.random.default_rng([0, 0, i])
        out[c] = {
            "rows": tested,
            "table": attr.etype,
            "frequencies": frequencies,
            "parents": from_parents,
            "arcs": own,
            "everything": scores[np.arange(len(tested)), data.values[c][tested]],
            "one row": _one(data.schema, base, data.values, c, slots, learned_on, tested, rng),
            "scores": scores,
            "y": data.values[c][tested],
        }
    return out


def gain(d: np.ndarray, groups: np.ndarray, level: float) -> tuple[float, float, float, int]:
    """The mean of ``d`` with its range, from 20,000 resamples of whole groups, and the number of groups."""
    _, inverse = np.unique(groups, return_inverse=True)
    sums = np.column_stack([np.bincount(inverse, weights=d), np.bincount(inverse).astype(float)])
    rng = np.random.default_rng(0)
    means = []
    for _ in range(40):
        s = sums[rng.integers(0, len(sums), size=(500, len(sums)))].sum(1)
        means.append(s[:, 0] / s[:, 1])
    lo, hi = np.percentile(np.concatenate(means), [(100 - level) / 2, 100 - (100 - level) / 2])
    return round(float(d.mean()), 3), round(float(lo), 3), round(float(hi), 3), len(sums)


def label(_, lo, hi, n) -> str:
    return "Better" if n >= FIRM and lo > 0 else "Worse" if n >= FIRM and hi < 0 else "Not clear"


def report(ex: Example, rounds: list[dict], group: dict, arcs: dict, title: str) -> None:
    """Prints the scores of all rounds together. ``group`` gives every row's region or day."""
    columns = [c for c in ex.order if any(c in r for r in rounds)]
    level = 100 - 5 / len(columns)
    print(f"== {title}: {len(columns)} columns, level {level:.1f}%")
    for c in columns:
        parts = [r[c] for r in rounds if c in r]

        def every(f: Callable, parts=parts) -> np.ndarray:
            return np.concatenate([f(p) for p in parts])

        groups = every(lambda p: group[p["table"]][p["rows"]])
        base = every(lambda p: p["frequencies"])
        rest = gain(every(lambda p: p["everything"]) - base, groups, level)
        only = gain(every(lambda p: p["parents"]) - base, groups, level)
        print(
            f"{c:16} rows {len(base):4} groups {rest[3]:3} | everything else {rest[:3]} {label(*rest)} | "
            f"parents only {only[:3]} {label(*only)}"
        )
        print(f"      over the one-row method {gain(every(lambda p: p['parents'] - p['one row']), groups, level)[:3]}")
        if c == "Report.ImageTypeReport":
            names = np.array([r["ImageTypeReport"] for r in ex.rows["Report"]])[every(lambda p: p["rows"])]
            y, scores = every(lambda p: p["y"]), every(lambda p: p["scores"])
            for state in sorted(set(names)):
                k, n = y[names == state][0], len(y) // 10
                top = np.argsort(-scores[:, k], kind="stable")[:n]
                print(f"      top {n} for {state}: {(y[top] == k).sum()} hits, at random {n * (y == k).mean():.1f}")
        for q in arcs.get(c, ()):
            x = gain(every(lambda p, q=q: p["arcs"][q]), groups, level)
            print(f"      arc {q} -> {c}: own gain {x[:3]} {'TICK' if x[1] > 0 and x[3] >= FIRM else '?'}")


def halves(ex: Example, units: np.ndarray, unit_of: dict, train: dict, arcs: dict, name: str, splits: dict) -> None:
    """Counts in how many random halves of ``units`` the learner finds each arc again."""
    rng = np.random.default_rng(7)
    count = {(q, c): 0 for c in arcs for q in arcs[c]}
    splits[f"halves of {name}"] = []
    for _ in range(HALVES):
        half = rng.permutation(units)[: len(units) // 2]
        splits[f"halves of {name}"].append(sorted(half.tolist()))
        keep = np.zeros(max(u.max() for u in unit_of.values()) + 1, bool)
        keep[half] = True
        rows = {t: keep[u] & train.get(t, ex.all[t]) for t, u in unit_of.items()}
        data = ex.load(rows)
        base = _Cached(data.schema, data.skeleton)
        for c in data.order:
            table = ex.table(data, c)
            found = parents(fit(data, base, c, np.flatnonzero(rows.get(table, ex.all[table]))))
            for q in arcs.get(c, ()):
                count[q, c] += q in found
    print("halves of", name, {f"{q}->{c}": k for (q, c), k in count.items()})


def learned_arcs(ex: Example, train: dict) -> dict:
    """The arcs of the model learned on ``train``, printed with their paths."""
    data = ex.load(train)
    base = _Cached(data.schema, data.skeleton)
    arcs = {}
    for c in data.order:
        table = ex.table(data, c)
        model = fit(data, base, c, np.flatnonzero(train.get(table, ex.all[table])))
        if model[0]:
            arcs[c] = parents(model)
            print("learned", c, [_feature_key(x) for x in model[0]])
    return arcs


def random_rounds(ex: Example, group: dict, arcs: dict, name: str, splits: dict) -> list[dict]:
    """Hides whole groups at random, each group in one of the rounds."""
    units = np.unique(np.concatenate(list(group.values())))
    fold = np.zeros(units.max() + 1, int)
    fold[np.random.default_rng(0).permutation(units)] = np.arange(len(units)) % ROUNDS
    splits[f"rounds of {name}"] = [units[fold[units] == k].tolist() for k in range(ROUNDS)]
    return [
        one_round(ex, {t: fold[v] != k for t, v in group.items()}, {t: fold[v] == k for t, v in group.items()}, arcs)
        for k in range(ROUNDS)
    ]


def main() -> None:
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.add_argument("tables", type=Path)
    parser.add_argument("mode", choices=["region", "day"])
    parser.add_argument("rows_per_month", type=int, nargs="?")
    parser.add_argument("--splits", type=Path)
    args = parser.parse_args()
    if args.mode == "day" and not args.rows_per_month:
        parser.error("day needs ROWS_PER_MONTH")
    ex = Example(args.tables)
    objects = ex.owner["Object"]
    # units are given as row positions, from 0, in Region.csv and Object.csv, and as day numbers, from 0
    splits: dict = {}
    if args.mode == "region":
        regions = ex.owner["Region"]
        arcs = learned_arcs(ex, {})
        report(ex, random_rounds(ex, regions, arcs, "regions", splits), regions, arcs, "hidden regions, 5 rounds")
        halves(ex, np.unique(ex.region_of_object), regions, {}, arcs, "regions", splits)
        halves(ex, np.arange(ex.n["Object"]), objects, {}, arcs, "objects and their reports", splits)
    else:
        month = {t: (ex.number[v] - 1) // args.rows_per_month for t, v in objects.items()}
        day = {t: (ex.number[v] - 1) // 2 for t, v in objects.items()}
        train = {t: m < 4 for t, m in month.items()}
        test = {t: m >= 4 for t, m in month.items()}
        arcs = learned_arcs(ex, train)
        report(ex, [one_round(ex, train, test, arcs)], day, arcs, "months 5-6, learned on 1-4")
        halves(ex, np.unique(day["Object"][train["Object"]]), day, train, arcs, "learning days", splits)
        report(ex, random_rounds(ex, day, arcs, "days", splits), day, arcs, "random days, 5 rounds, all months")
    if args.splits:
        args.splits.write_text(json.dumps(splits) + "\n", encoding="utf-8")


if __name__ == "__main__":
    main()
