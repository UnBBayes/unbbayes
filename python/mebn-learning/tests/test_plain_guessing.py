"""Plain guessing beside H5's published losses (#2861, part C): exploratory, made after the results.

The script is ``docs/evidence/h5-plain-guessing-exploratory/plain_guessing.py``. The real databases aren't in the repository,
so it is tested here on a generated one, and its saved results are compared with the published report.
"""

import copy
import importlib.util
import json
from pathlib import Path

import numpy as np
import pytest

from mebn_learning import h5
from mebn_learning.relational import RULE_SETS, preprocess

FOLDER = Path(__file__).resolve().parents[1] / "docs/evidence/h5-plain-guessing-exploratory"
SAVED = FOLDER / "results/plain-guessing.json"


def _script():
    spec = importlib.util.spec_from_file_location("plain_guessing", FOLDER / "plain_guessing.py")
    module = importlib.util.module_from_spec(spec)
    spec.loader.exec_module(module)
    return module


script = _script()


def _published(rules):
    """A generated database, and H5's own report on it, as the published file has it."""
    db = h5.generated_database(3)
    report = h5.run_database(db, "T0", rules=RULE_SETS[rules], seed=7, arms=("A0", "ONE"))
    return db, json.loads(json.dumps(report.to_dict()))


@pytest.fixture(scope="module")
def generated():
    return _published("main")


@pytest.fixture(scope="module", params=["main", "sensitivity"])
def under_each_rule_set(request):
    return _published(request.param)


def test_the_rule_sets_differ_here(generated):
    """Or the tests under each of them would show nothing."""
    db, published = generated
    other = script.guess(db, _published("sensitivity")[1])
    assert other["rules"] == "sensitivity"
    assert other["plain_guessing"] != pytest.approx(script.guess(db, published)["plain_guessing"], abs=1e-4)


def test_it_is_the_frequencies_of_the_training_rows(under_each_rule_set):
    """Counted again by hand: (n + 1/r) / (N + 1) over the training rows of each fold, with r states."""
    db, published = under_each_rule_set
    rules = RULE_SETS[published["rules"]]
    got = script.guess(db, published)
    full = preprocess(db, rules)
    split = h5.make_split(full.schema, full.skeleton, "T0", 7)
    total, values = 0.0, 0
    for column in published["templates"]:
        mine = []
        for k in range(split.n_folds):
            ld = preprocess(db, rules, {t: split.fold[t] != k for t in full.schema.types})
            if column not in ld.order:
                continue
            a, y = ld.schema.attr(column), ld.values[column]
            test = split.fold[a.etype] == k
            for v in y[test]:
                mine.append(-np.log((np.sum(y[~test] == v) + 1 / a.r) / (np.sum(~test) + 1)))
        assert got["plain_guessing_per_template"][column] == pytest.approx(np.mean(mine), abs=1e-12)
        assert got["values_per_template"][column] == len(mine)
        total, values = total + sum(mine), values + len(mine)
    assert values == published["held_out_values"]
    assert got["plain_guessing"] == pytest.approx(total / values, abs=1e-12)
    assert got["published_loss"] == published["loss"]


def test_where_nothing_was_learned_it_is_a0(under_each_rule_set):
    """The proof that the split and the values are the published ones."""
    db, published = under_each_rule_set
    learned = {f["template"] for f in published["fragments"] if f["parents"]}
    same = [c for c in published["templates"] if c not in learned]
    assert same, "the database needs a column without a learned parent"
    got = script.guess(db, published)
    assert got["same_as_a0_by_construction"] == same
    for c in same:
        assert got["plain_guessing_per_template"][c] == pytest.approx(published["loss_per_template"][c]["A0"], abs=1e-9)
    other = copy.deepcopy(published)
    other["loss_per_template"][same[0]]["A0"] += 1e-6
    with pytest.raises(ValueError, match="has no learned parent"):
        script.guess(db, other)


@pytest.mark.parametrize(
    ("change", "message"),
    [
        (lambda p: p["split"]["entities"].update(T0=1), "entities of the split"),
        (lambda p: p["split"]["test_entities"].update(T0=1), "test entities of the split"),
        (lambda p: p["split"].update(dependant_via={}), "dependants of the split"),
        (lambda p: p["split"].update(independent=["x"]), "independent types of the split"),
        (lambda p: p["split"].update(kind="time"), "kind of the split"),
        (lambda p: p["notes"].append("x"), "notes of the split"),
        (lambda p: p["templates"].pop(), "columns differ"),
        (lambda p: p.update(held_out_values=1), "held-out values"),
        (lambda p: p["split"].update(seed=8), "has no learned parent"),
    ],
)
def test_it_stops_when_something_isnt_the_published_one(generated, change, message):
    db, published = generated
    other = copy.deepcopy(published)
    change(other)
    with pytest.raises(ValueError, match=message):
        script.guess(db, other)


def test_the_saved_results_copy_the_published_ones():
    """No published number changes: every loss of an arm is the one in H5's report."""
    raw = script.PUBLISHED.read_bytes()
    saved, published = json.loads(SAVED.read_text(encoding="utf-8")), json.loads(raw)
    assert saved["published"]["sha256"] == script.hashlib.sha256(raw).hexdigest()
    assert saved["published"]["sha256"] in (script.PUBLISHED.parents[1] / "SHA256SUMS").read_text(encoding="utf-8")
    entries = {(e["name"], e["rules"]): e for part in ("losses", "losses_second_rule_set") for e in published[part]}
    assert [(r["database"], r["rules"]) for r in saved["databases"]] == [
        (n, r) for n in script.NAMES for r in ("main", "sensitivity")
    ]
    for r in saved["databases"]:
        e = entries[r["database"], r["rules"]]
        assert r["published_loss"] == e["loss"]
        assert r["published_loss_per_template"] == e["loss_per_template"]
        assert r["held_out_values"] == e["held_out_values"] == sum(r["values_per_template"].values())
        mean = (
            sum(r["values_per_template"][c] * x for c, x in r["plain_guessing_per_template"].items())
            / r["held_out_values"]
        )
        assert r["plain_guessing"] == pytest.approx(mean, abs=1e-12)
        for c in r["same_as_a0_by_construction"]:
            assert r["plain_guessing_per_template"][c] == pytest.approx(
                e["loss_per_template"][c]["A0"], abs=script.SAME
            )


def test_every_number_is_labelled():
    """The Uber TL's first condition: the label is in every heading and in every table."""
    saved = json.loads(SAVED.read_text(encoding="utf-8"))
    report = script.render(saved["databases"])
    assert (SAVED.parent / "plain-guessing.md").read_text(encoding="utf-8") == report
    assert saved["label"] == script.LABEL == "exploratory, made after the results"
    assert all(r["label"] == script.LABEL for r in saved["databases"])
    for text in (report, (FOLDER / "README.md").read_text(encoding="utf-8")):
        lines = text.split("\n")
        assert script.LABEL in lines[0]
        tables = [i for i, line in enumerate(lines) if line.startswith("|---")]
        assert tables
        for i in tables:
            assert script.LABEL in lines[i - 1]
    assert all(script.LABEL in line for line in report.split("\n") if line.startswith("#"))


def test_the_readme_has_the_saved_numbers():
    readme = (FOLDER / "README.md").read_text(encoding="utf-8")
    for r in json.loads(SAVED.read_text(encoding="utf-8"))["databases"]:
        if r["rules"] == "main":
            p, g = r["published_loss"], r["plain_guessing"]
            row = (
                f"| {r['database']} | {g:.4f} | {p['A0']:.4f} | {p['ONE']:.4f} | {p['FLAT']:.4f} | {p['A0'] - g:+.4f} |"
            )
            assert row in readme
        worse = {c: r["published_loss_per_template"][c]["A0"] - g for c, g in r["plain_guessing_per_template"].items()}
        for c, d in worse.items():
            if d > script.SAME:
                assert c.split(".")[0] in readme and f"{d:+.4f}" in readme, f"{c} is worse than guessing"


def test_the_readme_s_examples_are_the_saved_ones():
    """The numbers in its sentences, not only those in its table."""
    readme = " ".join((FOLDER / "README.md").read_text(encoding="utf-8").split())
    saved = {
        r["database"]: r for r in json.loads(SAVED.read_text(encoding="utf-8"))["databases"] if r["rules"] == "main"
    }

    def part(name, *columns):
        """How much of A0's gain over guessing on a database comes from these columns, and the whole gain."""
        r = saved[name]
        gain = {
            c: (g - r["published_loss_per_template"][c]["A0"]) * r["values_per_template"][c] / r["held_out_values"]
            for c, g in r["plain_guessing_per_template"].items()
        }
        return sum(gain[c] for c in columns), sum(gain.values())

    salt = saved["rel-salt"]
    (billing,) = [c for c in salt["plain_guessing_per_template"] if c.endswith(".BILLINGCOMPANYCODE")]
    a0, guessed = salt["published_loss_per_template"][billing]["A0"], salt["plain_guessing_per_template"][billing]
    assert f"`BILLINGCOMPANYCODE` has a loss of {a0:.4f} with `SALESORGANIZATION`" in readme
    assert f"as its parent, and {guessed:.4f} when guessed" in readme
    name, gain = part("rel-stack", "badges.Name")
    assert f"`badges.Name` makes up {name:.4f} of the {gain:.4f}." in readme
    items = ("PLANT", "SHIPPINGPOINT", "ITEMINCOTERMSCLASSIFICATION")
    three, gain = part("rel-salt", *(f"salesdocumentitem.{c}" for c in items))
    assert f"three columns of `salesdocumentitem` make up {three:.2f} of the {gain:.2f}:" in readme
    assert all(f"`{c}`" in readme for c in items)
