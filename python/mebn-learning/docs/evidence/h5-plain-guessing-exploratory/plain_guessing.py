"""EXPLORATORY, MADE AFTER THE RESULTS of H5: plain guessing beside H5's published losses (#2861, part C).

usage: python plain_guessing.py FOLDER_OF_REL_F1 FOLDER_OF_REL_STACK FOLDER_OF_REL_SALT --out OUTPUT_FOLDER

Plain guessing (the base rate) gives every held-out value the frequencies of its own column in the training rows, whatever
else is known. It is fitted like a family of A0 without parents: ``fitted_table`` with A0's prior.

No arm runs here. The losses of the arms are read from the published ``h5.json``. What this computes again is what H5's
harness computes before any arm: the split, with the published seed, and the preprocessing on the training rows. Three
checks show that they are the published ones, and the script stops at the first that fails:

* the split is the published one: its kind, its notes, how each type hangs on the root, the entities and the test entities;
* the columns and the number of held-out values are the published ones;
* where A0 learned no parents, plain guessing *is* A0, so its loss must be A0's published loss.

The published report has no loss per cluster. An interval for a difference would need the arms to run again, so there is none.
"""

import argparse
import hashlib
import json
from pathlib import Path

import numpy as np
from mebn_learning.core import PRIOR_BDEU1, fitted_table
from mebn_learning.h5 import make_split
from mebn_learning.relational import RULE_SETS, RawDatabase, load_relbench, preprocess

LABEL = "exploratory, made after the results"
PROJECT = Path(__file__).resolve().parents[3]
PUBLISHED = PROJECT / "docs/evidence/h5-confirmatory-e47644fc1/run/h5.json"
NAMES = ("rel-f1", "rel-stack", "rel-salt")
SAME = 1e-9  # nats


def guess(db: RawDatabase, published: dict) -> dict:
    """The held-out loss of plain guessing on one database under one rule set, on the published split.

    ``published`` is the database's entry in ``losses`` or ``losses_second_rule_set``. Raises ``ValueError`` when the split,
    the columns or a loss that has to be the same differs.
    """
    rules, split = RULE_SETS[published["rules"]], published["split"]
    full = preprocess(db, rules)
    dates = None if split["time_column"] is None else full.dates[split["root"]][split["time_column"]]
    mine = make_split(full.schema, full.skeleton, split["root"], split["seed"], dates, split["folds"])
    for what, here, there in (
        ("kind", mine.kind, split["kind"]),
        ("folds", mine.n_folds, split["folds"]),
        ("notes", mine.notes, published["notes"]),
        ("dependants", mine.dependant_via, split["dependant_via"]),
        ("independent types", mine.independent, split["independent"]),
        ("entities", {t: len(mine.fold[t]) for t in full.schema.types}, split["entities"]),
        ("test entities", {t: int((mine.fold[t] >= 0).sum()) for t in full.schema.types}, split["test_entities"]),
    ):
        if here != there:
            raise ValueError(f"{db.name}: the {what} of the split differ from the published ones: {here!r}, not {there!r}")

    terms: dict[str, list[np.ndarray]] = {}
    for k in range(mine.n_folds):
        ld = preprocess(db, rules, {t: mine.fold[t] != k for t in full.schema.types})
        for child in ld.order:
            a = ld.schema.attr(child)
            test = mine.fold[a.etype] == k
            if test.any() and not test.all():
                y = ld.values[child]
                table = fitted_table(y[~test], a.r, [], [], prior=PRIOR_BDEU1)
                terms.setdefault(child, []).append(-np.log(table[0, y[test]]))
    if list(terms) != published["templates"]:
        raise ValueError(f"{db.name}: the columns differ from the published ones: {list(terms)}, not {published['templates']}")
    columns = {c: np.concatenate(x) for c, x in terms.items()}
    values = sum(len(x) for x in columns.values())
    if values != published["held_out_values"]:
        raise ValueError(f"{db.name}: {values} held-out values, not the published {published['held_out_values']}")

    loss = {c: float(x.mean()) for c, x in columns.items()}
    learned = {f["template"] for f in published["fragments"] if f["parents"]}
    same = [c for c in columns if c not in learned]
    for c in same:
        a0 = published["loss_per_template"][c]["A0"]
        if abs(loss[c] - a0) > SAME:
            raise ValueError(f"{db.name}: {c} has no learned parent, but plain guessing gives {loss[c]!r} and A0 {a0!r}")
    return {
        "label": LABEL,
        "database": db.name,
        "rules": published["rules"],
        "held_out_values": values,
        "values_per_template": {c: len(x) for c, x in columns.items()},
        "plain_guessing": sum(float(x.sum()) for x in columns.values()) / values,
        "plain_guessing_per_template": loss,
        "published_loss": published["loss"],
        "published_loss_per_template": published["loss_per_template"],
        "same_as_a0_by_construction": same,
    }


def _d(x: float) -> str:
    return "0.0000" if abs(x) < 0.00005 else f"{x:+.4f}"


def _l(x: float) -> str:
    return "0.0000" if abs(x) < 0.00005 else f"{x:.4f}"


def render(results: list[dict], label: str = LABEL) -> str:
    """The report. Every table carries the label in its heading and above its numbers."""
    out = [
        f"# Plain guessing beside H5's published losses ({label})",
        "",
        f"**{label[0].upper() + label[1:]}.** H5 is inconclusive, and nothing here changes that. No claim rests on these numbers.",
        "",
        "Held-out log-loss per attribute value, in nats; lower is better. *Plain guessing* gives every value its column's own",
        "frequencies in the training rows. The losses of the arms are copied from the published report; no arm ran again. A",
        "difference is the arm minus plain guessing: below zero, the arm predicts better than guessing. The differences have no",
        "intervals, because the published report has no loss per cluster.",
        "",
    ]
    for rules, title in (("main", "The registered rules"), ("sensitivity", "The second rule set")):
        rows = [r for r in results if r["rules"] == rules]
        if not rows:
            continue
        arms = list(rows[0]["published_loss"])
        out += [
            f"## {title} ({label})",
            "",
            f"| {label} | held-out values | plain guessing | " + " | ".join(f"{a} − guessing" for a in arms) + " |",
            "|---|---:|---:|" + "---:|" * len(arms),
        ]
        for r in rows:
            diffs = [_d(r["published_loss"][a] - r["plain_guessing"]) for a in arms]
            out.append(f"| {r['database']} | {r['held_out_values']} | {_l(r['plain_guessing'])} | " + " | ".join(diffs) + " |")
        out.append("")
        for r in rows:
            out += [
                f"### {r['database']}, column by column ({label})",
                "",
                f"| {label} | held-out values | plain guessing | " + " | ".join(f"{a} − guessing" for a in arms) + " |",
                "|---|---:|---:|" + "---:|" * len(arms),
            ]
            for c, g in r["plain_guessing_per_template"].items():
                there = r["published_loss_per_template"][c]
                mark = " (no learned parent)" if c in r["same_as_a0_by_construction"] else ""
                diffs = [_d(there[a] - g) for a in arms]
                out.append(f"| {c}{mark} | {r['values_per_template'][c]} | {_l(g)} | " + " | ".join(diffs) + " |")
            out.append("")
    return "\n".join(out)


def main() -> None:
    p = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    p.add_argument("folders", nargs=3, metavar="FOLDER", help="the data of rel-f1, rel-stack and rel-salt, in this order")
    p.add_argument("--out", required=True, type=Path)
    args = p.parse_args()
    raw = PUBLISHED.read_bytes()
    published = json.loads(raw)
    results = []
    for name, folder in zip(NAMES, args.folders):
        # load_relbench compares every file with the sha256 in the declaration, as the published run did
        db = load_relbench(folder, PROJECT / "data/h5" / name / "declaration.json")
        for part in ("losses", "losses_second_rule_set"):
            entry = next(d for d in published[part] if d["name"] == name)
            results.append(guess(db, entry))
            r = results[-1]
            same = len(r["same_as_a0_by_construction"])
            print(f"{name}, {r['rules']} ({LABEL}): plain guessing {r['plain_guessing']:.4f}; {same} columns are A0's own numbers")
    args.out.mkdir(parents=True, exist_ok=True)
    source = {"file": PUBLISHED.relative_to(PROJECT).as_posix(), "sha256": hashlib.sha256(raw).hexdigest()}
    head = {"label": LABEL, "published": source}
    (args.out / "plain-guessing.json").write_text(json.dumps(head | {"databases": results}, indent=1) + "\n", encoding="utf-8")
    (args.out / "plain-guessing.md").write_text(render(results), encoding="utf-8")


if __name__ == "__main__":
    main()
