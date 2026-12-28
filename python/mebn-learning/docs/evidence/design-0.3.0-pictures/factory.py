"""The made-up factory tables behind pictures 22 to 25 and 27 to 32 of the MEBN Learning 0.3.0 design, and their numbers.

usage: python factory.py tables DIR [MACHINES]   writes Machine.csv, Reading.csv, Alarm.csv and database.json
       python factory.py numbers DIR             prints each arc's own gain, the random halves, the answers of 25 and 29
       python factory.py parts DIR               counts the rows of 31 and 32 (made with 4000 machines)

The tables are drawn with seed 7. A reading is named by its machine and its day, and an alarm finds its reading by both.
A machine often stops when at least one of its readings is over 74 degrees.

Supports, tables and cases in the pictures come from ``mebn-learning check-data`` and ``learn --aggregators VALUE,ANY``.
The numbers here have no command yet. Design evidence, not product code: like picture_numbers.py, it uses private functions
of the learner as they were when this was written.
"""

import csv
import json
import random
import sys
import tempfile
from pathlib import Path

ORDER = ["Machine.Type", "Reading.Load", "Reading.Temperature", "Machine.Stopped", "Alarm.Kind"]
KINDS = ["Heat", "Noise", "Oil"]
ARCS = [
    ("Reading.Load", "Reading.Temperature"),
    ("Machine.Type", "Reading.Temperature"),
    ("Reading.Temperature", "Machine.Stopped"),
    ("Reading.Temperature", "Alarm.Kind"),
]


def write(folder: Path, name: str, head: list[str], rows: list[list]) -> None:
    with open(folder / f"{name}.csv", "w", newline="", encoding="utf-8") as fh:
        w = csv.writer(fh)
        w.writerow(head)
        w.writerows(rows)


def tables(folder: Path, size: int = 400) -> None:
    folder.mkdir(parents=True, exist_ok=True)
    r = random.Random(7)
    machines, readings, alarms = [], [], []
    for i in range(1, size + 1):
        kind = r.choices(["Press", "Saw", "Lathe"], [0.4, 0.35, 0.25])[0]
        hot = False
        for d in range(1, r.randint(3, 8) + 1):
            load = round(min(100, max(5, r.gauss(58, 18))), 1)
            temp = round(r.gauss(38 + 0.45 * load + {"Press": 8, "Saw": 0, "Lathe": -3}[kind], 5), 1)
            readings.append([f"m{i}", f"d{d}", load, temp])
            hot |= temp > 74
            level = 0 if temp > 74 else 1 if temp > 62 else 2
            if r.random() < (0.75, 0.3, 0.12)[level]:
                why = r.choices(KINDS, ([0.75, 0.15, 0.1], [0.3, 0.45, 0.25], [0.05, 0.5, 0.45])[level])[0]
                alarms.append([f"a{len(alarms) + 1}", f"m{i}", f"d{d}", why])
        machines.append([f"m{i}", kind, "yes" if r.random() < (0.75 if hot else 0.1) else "no"])
    write(folder, "Machine", ["id", "Type", "Stopped"], machines)
    write(folder, "Reading", ["Machine", "Day", "Load", "Temperature"], readings)
    write(folder, "Alarm", ["id", "Machine", "Day", "Kind"], alarms)
    keys = {"Machine": ["id"], "Reading": ["Machine", "Day"], "Alarm": ["id"]}
    links = [("Reading", ["Machine"], "Machine"), ("Alarm", ["Machine", "Day"], "Reading")]
    database(folder, keys, links)


def database(folder: Path, keys: dict, links: list) -> None:
    text = {
        "tables": {t: {"primary_key": k} for t, k in keys.items()},
        "foreign_keys": [{"table": t, "columns": c, "references": to} for t, c, to in links],
        "order": ORDER,
    }
    (folder / "database.json").write_text(json.dumps(text, indent=1) + "\n", encoding="utf-8")


def read(folder: Path, name: str) -> list[dict]:
    with open(folder / f"{name}.csv", newline="", encoding="utf-8") as fh:
        return list(csv.DictReader(fh))


def numbers(folder: Path) -> None:
    import numpy as np
    from picture_numbers import _Cached, fit, log_p, parents

    from mebn_learning import relational as R

    machine, reading, alarm = (read(folder, t) for t in ("Machine", "Reading", "Alarm"))
    n = len(machine)
    # The private functions take keys of one column, so a copy joins machine and day into one.
    with tempfile.TemporaryDirectory() as tmp:
        copy = Path(tmp)
        write(copy, "Machine", ["id", "Type", "Stopped"], [list(m.values()) for m in machine])
        write(copy, "Reading", ["id", "Machine", "Load", "Temperature"],
              [[f"{x['Machine']}-{x['Day']}", x["Machine"], x["Load"], x["Temperature"]] for x in reading])  # fmt: skip
        write(
            copy,
            "Alarm",
            ["id", "Reading", "Kind"],
            [[a["id"], f"{a['Machine']}-{a['Day']}", a["Kind"]] for a in alarm],
        )
        keys = {t: ["id"] for t in ("Machine", "Reading", "Alarm")}
        database(copy, keys, [("Reading", ["Machine"], "Machine"), ("Alarm", ["Reading"], "Reading")])
        db = R.load_database(str(copy))
        number = {m["id"]: i for i, m in enumerate(machine)}
        owner = {
            "Machine": np.arange(n),
            "Reading": np.array([number[x["Machine"]] for x in reading]),
            "Alarm": np.array([number[x["Machine"]] for x in alarm]),
        }

        def learn(chosen, column):
            rows = {t: np.isin(o, chosen) for t, o in owner.items()}
            data = R.preprocess(db, R.MAIN, rows)
            base = _Cached(data.schema, data.skeleton)
            train = np.flatnonzero(rows[data.schema.attr(column).etype])
            return data, base, train, fit(data, base, column, train)

        rng = np.random.default_rng(7)
        shuffled, gains = rng.permutation(n), {a: [] for a in ARCS}
        for k in range(5):
            hidden = shuffled[k::5]
            chosen = np.setdiff1d(np.arange(n), hidden)
            for parent, child in ARCS:
                data, base, train, model = learn(chosen, child)
                table = data.schema.attr(child).etype
                test = np.flatnonzero(np.isin(owner[table], hidden))
                gain = np.zeros(len(test))
                if parent in parents(model):
                    again = fit(data, base, child, train, without=parent, only=set(parents(model)))
                    gain = log_p(data, base, child, test, model, data.values) - log_p(
                        data, base, child, test, again, data.values
                    )
                gains[parent, child].append((owner[table][test], gain))
        for (parent, child), parts in gains.items():
            o, g = (np.concatenate(x) for x in zip(*parts, strict=True))
            total, count = np.bincount(o, g, n), np.bincount(o, minlength=n)
            draws = (rng.integers(0, n, n) for _ in range(10000))
            low, high = np.quantile([total[i].sum() / count[i].sum() for i in draws], [0.005, 0.995])
            print(f"{parent} -> {child}: own gain {g.mean():.2f} ({low:.2f} to {high:.2f}, 99%)")
        found: dict = {}
        for _ in range(20):
            half = rng.permutation(n)[: n // 2]
            for child in sorted({c for _, c in ARCS}):
                for f in learn(half, child)[3][0]:
                    key = (f.slot.attr, child, f.agg[0])
                    found[key] = found.get(key, 0) + 1
        for (parent, child, how), times in sorted(found.items()):
            print(f"{parent} -> {child}, {how}: found in {times} of 20 random halves")

        # Picture 25: the Temperature of machine m3 on day d3, given the rest. No other reading of m3 is in the top group, so
        # "at least one" is true exactly when this one is.
        table = {c: learn(np.arange(n), c)[3][2] for c in {c for _, c in ARCS}}
        press, yes, heat = 1, 1, 0  # states in alphabetical order; a Load of 46.1 is in the first of three groups
        stopped, kind = table["Machine.Stopped"], table["Alarm.Kind"]
        for group, note in ((0, ""), (2, " with a Load of 120")):  # picture 29: 120 counts as the last group
            prior = table["Reading.Temperature"][3 * group + press]
            p = np.array([prior[s] * stopped[int(s == 2), yes] * kind[s, heat] for s in range(3)])
            print(f"Temperature of m3, d3{note}:", ", ".join(f"{x:.4f}" for x in p / p.sum()))

        # Before any of them, only the links are known: Load and Type at their learned shares, and nothing below Temperature.
        load, kinds = (learn(np.arange(n), c)[3][2][0] for c in ("Reading.Load", "Machine.Type"))
        shares = np.outer(load, kinds).ravel()
        print("Before any of them:", ", ".join(f"{x:.4f}" for x in shares @ table["Reading.Temperature"]))


def parts(folder: Path) -> None:
    machine, reading, alarm = (read(folder, t) for t in ("Machine", "Reading", "Alarm"))
    print(f"all: {len(machine) + len(reading) + len(alarm)} rows")

    def count(name: str, machines: set, readings: list) -> None:
        keys = {(x["Machine"], x["Day"]) for x in readings}
        alarms = sum((a["Machine"], a["Day"]) in keys for a in alarm)
        cut = sum(x["Machine"] in machines for x in reading) - len(readings)
        total = len(machines) + len(readings) + alarms
        print(f"{name}: {total} rows, {len(machines)} + {len(readings)} + {alarms}; {cut} linked readings missing")

    first = {m["id"] for m in machine[:1100]}
    count("the first 1100 machines", first, [x for x in reading if x["Machine"] in first])
    chosen = [x for x in reading if (x["Machine"], x["Day"]) in {("m3", "d3"), ("m7", "d2")}]
    for name, rows in (("the first 6500 readings", reading[:6500]), ("m3, d3 and m7, d2", chosen)):
        count(name, {x["Machine"] for x in rows}, rows)
    both = {"m3", "m7"}
    count("the machines m3 and m7", both, [x for x in reading if x["Machine"] in both])


if __name__ == "__main__":
    command = {"tables": tables, "numbers": numbers, "parts": parts}[sys.argv[1]]
    command(Path(sys.argv[2]), *map(int, sys.argv[3:]))
