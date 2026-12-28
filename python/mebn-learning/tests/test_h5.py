"""Tests of the H5 harness (issue #2426): the split, the arms, the verdict, the report and the command line.

Everything runs on generated data or on tiny hand-made databases; no H5 database is read (the harness refuses one
before the run freeze, which is tested too).
"""

from __future__ import annotations

import hashlib
import json
import math

import numpy as np
import pytest

from mebn_learning import bootstrap as bs
from mebn_learning import h5
from mebn_learning.cli import main
from mebn_learning.core import FK, Schema, Skeleton, candidate_slots
from mebn_learning.relational import ForeignKey, RawDatabase, RawTable, preprocess


def _schema3() -> tuple[Schema, Skeleton]:
    """A root type R, a dependant D (two relations to R: ``a`` and ``b``) and an independent type I."""
    schema = Schema(["R", "D", "I"], [FK("b", "D", "R"), FK("a", "D", "R")], [], {})
    skel = Skeleton({"R": 10, "D": 30, "I": 7}, {"a": np.arange(30) % 10, "b": (np.arange(30) + 3) % 10}, {})
    return schema, skel


# ----------------------------------------------------------------------------------------------
# The split
# ----------------------------------------------------------------------------------------------


def test_folds_are_balanced_and_dependants_follow_their_root_by_the_first_relation_by_name():
    schema, skel = _schema3()
    sp = h5.make_split(schema, skel, "R", seed=1)
    assert sp.kind == "folds" and sp.n_folds == 5
    assert sorted(np.bincount(sp.fold["R"]).tolist()) == [2, 2, 2, 2, 2]
    # "a" comes before "b" by name, whatever the order of the schema's list
    assert sp.dependant_via == {"D": "a"}
    assert (sp.fold["D"] == sp.fold["R"][skel.fk["a"]]).all()
    assert (sp.cluster["D"] == skel.fk["a"]).all()
    # the independent type is split on its own, with clusters of its own above the root entities
    assert sp.independent == ["I"]
    assert set(sp.fold["I"].tolist()) <= set(range(5)) and (sp.fold["I"] >= 0).all()
    assert sp.cluster["I"].tolist() == list(range(10, 17))
    assert any("reach no root entity" in n for n in sp.notes)


def test_a_dependant_follows_the_first_relation_by_name_that_reaches_a_root_entity():
    """rel-salt's shape (#2427): an item's customer relations come first by name but reach no root entity.

    ``salesdocumentitem.BILLTOPARTY`` (and the other customer relations) sort before
    ``salesdocumentitem.SALESDOCUMENT``, but ``customer`` has no relation to the root type, so the item must follow its
    sales document; the customers are split on their own.
    """
    item, doc, cust = "salesdocumentitem", "salesdocument", "customer"
    names = ["BILLTOPARTY", "PAYERPARTY", "SALESDOCUMENT", "SHIPTOPARTY", "SOLDTOPARTY"]
    fks = [FK(f"{item}.{c}", item, doc if c == "SALESDOCUMENT" else cust) for c in reversed(names)]
    schema = Schema([cust, item, doc], fks, [], {})
    n_item = 40
    arrays = {f.name: (np.arange(n_item) * 3) % (10 if f.dst == doc else 6) for f in fks}
    skel = Skeleton({doc: 10, item: n_item, cust: 6}, arrays, {})
    for dates in (None, [f"2020-01-{d:02d}" for d in range(1, 11)]):  # random folds and the split by time
        sp = h5.make_split(schema, skel, doc, seed=3, dates=dates)
        assert sp.dependant_via == {item: f"{item}.SALESDOCUMENT"}
        assert (sp.fold[item] == sp.fold[doc][arrays[f"{item}.SALESDOCUMENT"]]).all()
        assert (sp.cluster[item] == arrays[f"{item}.SALESDOCUMENT"]).all()
        assert sp.independent == [cust]


def test_the_split_is_fixed_by_the_seed():
    schema, skel = _schema3()
    a, b, c = (h5.make_split(schema, skel, "R", seed=s) for s in (4, 4, 5))
    assert (a.fold["R"] == b.fold["R"]).all() and (a.fold["I"] == b.fold["I"]).all()
    assert not (a.fold["R"] == c.fold["R"]).all()


def test_split_by_time_takes_the_last_fifth_with_ties_and_keeps_undated_entities_in_training():
    schema, skel = _schema3()
    # nine dated root entities: the last fifth is ceil(9 / 5) = 2 entities; the cut is the date of the first of them
    # (2020-01-08, entity 8); entity 7 is the latest (2020-01-09); entity 9 has no date
    dates = [f"2020-01-0{d}" for d in range(1, 8)] + ["2020-01-09", "2020-01-08", None]
    sp = h5.make_split(schema, skel, "R", seed=0, dates=dates)
    assert sp.kind == "time" and sp.n_folds == 1
    assert np.flatnonzero(sp.fold["R"] == 0).tolist() == [7, 8]
    assert sp.fold["R"][9] == -1  # no date: training
    assert (sp.fold["I"] == -1).all()  # an independent type is not scored in a split by time
    assert "1 with no date stay in training" in sp.notes[0]
    ties = ["2021-05-05"] * 4 + ["2020-01-01"] * 6
    sp2 = h5.make_split(schema, skel, "R", seed=0, dates=ties)
    assert (sp2.fold["R"][:4] == 0).all() and (sp2.fold["R"][4:] == -1).all()  # the cut's whole date is test


@pytest.mark.parametrize(
    ("dates", "message"),
    [
        (["2020-01-01"] * 9, "values for 10 root entities"),
        (["01/02/2020"] * 10, "not an ISO date"),
        ([None] * 10, "no date"),
    ],
)
def test_split_by_time_rejects_bad_dates(dates, message):
    schema, skel = _schema3()
    with pytest.raises(ValueError, match=message):
        h5.make_split(schema, skel, "R", seed=0, dates=dates)


def test_unknown_root_and_one_fold_are_refused():
    schema, skel = _schema3()
    with pytest.raises(ValueError, match="root type 'X'"):
        h5.make_split(schema, skel, "X", seed=0)
    with pytest.raises(ValueError, match="at least two folds"):
        h5.make_split(schema, skel, "R", seed=0, folds=1)


# ----------------------------------------------------------------------------------------------
# The arms see no held-out value
# ----------------------------------------------------------------------------------------------


@pytest.fixture(scope="module")
def generated():
    return h5.generated_database(11, 40)


def _score(arm, ld, base, values, child, cand, tr, te) -> np.ndarray:
    """Log probability of each test value under one arm."""
    if arm == "A0":
        return h5._a0(ld.schema, base, values, child, cand, tr, te, h5.PRIOR_BDEU1)[0]
    if arm == "ONE":
        return h5._one(ld.schema, base, values, child, cand, tr, te, np.random.default_rng(3))
    return h5._flat(ld.schema, base, values, child, cand, tr, te)


def test_no_arm_fits_on_a_held_out_value(generated):
    """Changing one test value changes the prediction of that value only: the tables come from training rows."""
    ld = preprocess(generated)
    sp = h5.make_split(ld.schema, ld.skeleton, "T0", seed=0)
    base = h5._Cached(ld.schema, ld.skeleton)
    checked = 0
    for i, child in enumerate(ld.order):
        a = ld.schema.attr(child)
        cand = candidate_slots(ld.schema, child, h5.MAX_LEN, allowed=set(ld.order[:i]))
        if not cand:
            continue
        te, tr = np.flatnonzero(sp.fold[a.etype] == 0), np.flatnonzero(sp.fold[a.etype] != 0)
        changed = dict(ld.values)
        changed[child] = ld.values[child].copy()
        changed[child][te[0]] = (changed[child][te[0]] + 1) % a.r
        for arm in ("A0", "ONE", "FLAT"):
            before = _score(arm, ld, base, ld.values, child, cand, tr, te)
            after = _score(arm, ld, h5._Cached(ld.schema, ld.skeleton), changed, child, cand, tr, te)
            assert np.allclose(before[1:], after[1:]), (arm, child)
            assert np.isfinite(before).all() and (before <= 0).all()
        checked += 1
    assert checked >= 3


def test_flat_averages_its_table_over_the_joined_rows_and_falls_back_to_the_marginal():
    """A hand world: entity type P with value V, children C pointing at P. FLAT for V over the slot C.X."""
    p = RawTable("P", ["id", "V"], {"id": [str(i) for i in range(6)], "V": ["y", "n", "y", "n", "y", "n"]}, ["id"])
    c = RawTable(
        "C",
        ["id", "p", "X"],
        {"id": [str(i) for i in range(8)], "p": ["0", "0", "1", "2", "3", "4", "4", "1"], "X": list("aabbabba")},
        ["id"],
    )
    db = RawDatabase("hand", {"P": p, "C": c}, [ForeignKey("C", ("p",), "P")])
    ld = preprocess(db)
    ld.order = ["C.X", "P.V"]  # C.X first, so that P.V has the slot ~C.p:C.X
    cand = candidate_slots(ld.schema, "P.V", 2, allowed={"C.X"})
    base = h5._Cached(ld.schema, ld.skeleton)
    tr, te = np.array([0, 1, 2, 3]), np.array([4, 5])  # entity 5 has no child: no joined row
    ll = h5._flat(ld.schema, base, ld.values, "P.V", cand, tr, te)
    ytr = ld.values["P.V"][tr]
    marginal = (np.bincount(ytr, minlength=2) + 0.5) / (len(ytr) + 1.0)
    assert math.isclose(ll[1], math.log(marginal[ld.values["P.V"][5]]))
    assert np.isfinite(ll[0])


# ----------------------------------------------------------------------------------------------
# One database, end to end
# ----------------------------------------------------------------------------------------------


def test_every_entity_is_held_out_once_and_every_value_has_its_root_cluster(generated):
    res = h5.run_database(generated, "T0", seed=2)
    ld = preprocess(generated)
    assert set(res.ll) == set(h5.ARMS)
    n = ld.skeleton.n
    per_template = {t: (res.template == i).sum() for i, t in enumerate(res.templates)}
    for t, count in per_template.items():
        assert count == n[ld.schema.attr(t).etype], t
    assert set(np.unique(res.fold).tolist()) == set(range(5))
    assert len(np.unique(res.cluster)) == n["T0"]  # G-main: every type depends on the root
    assert all(np.isfinite(v).all() and (v <= 0).all() for v in res.ll.values())
    assert {f["template"] for f in res.fragments} == set(res.templates)


def test_a_split_by_time_scores_only_the_last_fifth(generated):
    res = h5.run_database(generated, "T0", seed=0, time_column="created", arms=("A0", "ONE"))
    assert res.split["kind"] == "time" and set(res.fold.tolist()) == {0}
    assert res.split["test_entities"]["T0"] >= math.ceil(0.2 * 40)
    assert set(res.ll) == {"A0", "ONE"}
    with pytest.raises(ValueError, match="no date column 'nope'"):
        h5.run_database(generated, "T0", time_column="nope")


def test_unknown_arm_is_refused(generated):
    with pytest.raises(ValueError, match="unknown arms"):
        h5.run_database(generated, "T0", arms=("A1",))


def test_the_same_seed_gives_the_same_numbers(generated):
    a = h5.run_database(generated, "T0", seed=5, arms=("A0", "ONE"))
    b = h5.run_database(generated, "T0", seed=5, arms=("A0", "ONE"))
    assert all(np.array_equal(a.ll[k], b.ll[k]) for k in a.ll)


# ----------------------------------------------------------------------------------------------
# Verdict and intervals
# ----------------------------------------------------------------------------------------------


@pytest.mark.parametrize(
    ("calls", "verdict"),
    [
        (["below"] * 3, "supported"),
        (["below", "below", "across"], "inconclusive"),
        (["below", "below", "above"], "inconclusive"),
        (["above", "above", "below"], "refuted"),
        (["below", "below", "below", "across"], "supported"),  # three of four, the plan's wording
        (["below", "below", "below", "above"], "inconclusive"),
        (["above", "above", "below", "below"], "refuted"),  # half of four
        ([], "inconclusive"),
    ],
)
def test_the_h5_rule(calls, verdict):
    assert h5.h5_verdict(calls) == verdict


def test_database_call_against_the_bar():
    def iv(lo, hi):
        return bs.Interval((lo + hi) / 2, lo, hi, np.zeros(1))

    assert h5.database_call(iv(-0.05, 0.009)) == "below"
    assert h5.database_call(iv(-0.05, 0.01)) == "across"  # touching the bar is not below it
    assert h5.database_call(iv(0.011, 0.03)) == "above"
    assert h5.database_call(iv(0.01, 0.03)) == "across"


def _fake(name, ll_a0, ll_one, cluster) -> h5.DatabaseResult:
    n = len(cluster)
    return h5.DatabaseResult(
        name,
        "main",
        {},
        ["t"],
        {"A0": np.asarray(ll_a0, float), "ONE": np.asarray(ll_one, float)},
        np.asarray(cluster),
        np.zeros(n, dtype=np.int64),
        np.zeros(n, dtype=np.int64),
        [{"fold": 0, "template": "t", "parents": [["a", True], ["b", False]], "gate": None}],
        [],
    )


def test_the_interval_resamples_clusters_and_the_point_is_the_mean_per_value():
    # loss(A0) - loss(ONE) per value: 0.1, 0.1, 0.4 -> mean 0.2; two clusters
    r = _fake("x", [-1.1, -1.1, -1.4], [-1.0, -1.0, -1.0], [0, 0, 1])
    iv = h5.difference(r, "A0", "ONE", seed=0, resamples=2000)
    assert math.isclose(iv.point, 0.2)
    # resampling two clusters: {0,0} -> 0.1, {1,1} -> 0.4, mixed -> 0.2
    assert set(np.round(np.unique(iv.draws), 9)) <= {0.1, 0.2, 0.4}
    pooled = h5.pooled_difference([r, _fake("y", [-1.0], [-1.0], [0])], "A0", "ONE", seed=0, resamples=500)
    assert math.isclose(pooled.point, 0.1)


def test_summary_and_report(tmp_path, generated):
    summary = h5.run([(generated, "T0", None)], out=tmp_path, resamples=300)
    data = json.loads((tmp_path / "h5.json").read_text())
    assert data["primary"]["verdict"] in ("supported", "refuted", "inconclusive")
    assert [d["database"] for d in data["primary"]["databases"]] == ["generated"]
    assert data["secondary"]["second_rule_set"]["databases"][0]["rules"] == "sensitivity"
    assert set(data["losses"][0]["loss"]) == set(h5.ARMS)
    md = (tmp_path / "h5.md").read_text()
    for text in ("# H5: held-out prediction", "Verdict:", "Against FLAT", "Cell prior", "Second rule set", "to-many"):
        assert text in md
    assert summary["primary"] == data["primary"]


def test_a_tie_on_independent_columns_is_supported_and_the_report_says_what_that_means(tmp_path):
    """Nothing to learn (#2861): every column is drawn at random, so A0 and ONE tie and the verdict is "supported"."""
    rng = np.random.default_rng(2861)

    def table(name: str, n: int, links: dict[str, int]) -> RawTable:
        data = {"id": [str(i) for i in range(n)]}
        data |= {f: [str(int(j)) for j in rng.integers(0, m, size=n)] for f, m in links.items()}
        data |= {f"{name}_{c}": [f"s{int(v)}" for v in rng.integers(0, 3, size=n)] for c in "ab"}
        return RawTable(name, list(data), data, ["id"], {})

    tables = {
        "customer": table("customer", 300, {}),
        "product": table("product", 100, {}),
        "orders": table("orders", 2000, {"customer_id": 300, "product_id": 100}),
    }
    links = [ForeignKey("orders", (f"{t}_id",), t) for t in ("customer", "product")]
    db = RawDatabase("random", tables, links)
    summary = h5.run([(db, "customer", None)], out=tmp_path, resamples=300, second_rule_set=False)

    assert summary["primary"]["verdict"] == "supported"
    assert abs(summary["primary"]["databases"][0]["point"]) < 0.001
    families = summary["losses"][0]["fragments"]
    assert len(families) == 30  # six columns, five folds
    none = sum(not f["parents"] for f in families)
    assert none >= 25
    md = (tmp_path / "h5.md").read_text()
    verdict, meaning = (
        md.index("**Verdict: supported.**"),
        md.index("Supported means no worse than `ONE` by more than 0.01"),
    )
    assert verdict < meaning < md.index("| database | rules |")
    assert "A tie counts, so this alone does not show that the model predicts well." in md
    assert f"- random: {none} of 30\n" in md


def test_families_without_parent_counts_each_database():
    losses = [
        {"name": "x", "fragments": [{"parents": []}, {"parents": [["a", False]]}, {"parents": []}]},
        {"name": "y", "fragments": [{"parents": [["a", True]]}]},
    ]
    assert h5.families_without_parent(losses) == [("x", 2, 3), ("y", 0, 1)]


def test_to_many_share_counts_the_learned_parents():
    assert h5.to_many_share([_fake("x", [0.0], [0.0], [0])]) == (1, 2)


# ----------------------------------------------------------------------------------------------
# No H5 database before the run freeze, and the command line
# ----------------------------------------------------------------------------------------------


COMMIT = "a" * 40
DECL = {"rel-f1": "1" * 64, "rel-stack": "2" * 64, "rel-salt": "3" * 64}


def _entries():
    return {
        "rel-f1": {
            "root": "drivers",
            "time_column": "dob",
            "seed_name": "H5/rel-f1",
            "declaration_sha256": DECL["rel-f1"],
        },
        "rel-stack": {
            "root": "users",
            "time_column": None,
            "seed_name": "H5/rel-stack",
            "declaration_sha256": DECL["rel-stack"],
        },
        "rel-salt": {
            "root": "items",
            "time_column": None,
            "seed_name": "H5/rel-salt",
            "declaration_sha256": DECL["rel-salt"],
        },
    }


def _freeze(tmp_path, **override) -> object:
    """A valid run freeze of the three H5 databases at COMMIT, with ``override`` applied to its top level."""
    freeze = {"format": h5.FREEZE_FORMAT, "harness_commit": COMMIT, "databases": _entries()}
    freeze.update(override)
    path = tmp_path / "freeze.json"
    path.write_text(json.dumps(freeze))
    return path


FREEZE_COMMIT = "c" * 40  # <c>: the run-freeze merge commit (git checks: the tests on a throwaway repository below)


def _check(path, name="rel-f1", root="drivers", time_column="dob", seed=h5._UNSET, head=COMMIT, c=FREEZE_COMMIT):
    return h5.check_run_freeze(name, path, root, time_column, seed, c, head=head)


def test_a_correct_freeze_passes_and_its_seeds_come_from_the_merge_commit(tmp_path):
    """#2514, #2519: the freeze names the database with the run's root and time column at the frozen code; each seed is
    base_seed(<c>, "H5/<database>") and the bootstrap's base_seed(<c>, "H5/bootstrap"), with <c> the run-freeze merge
    commit (plan section 1, rule 2; research lead's ruling on #2524). No seed is written anywhere."""
    from mebn_learning.seeds import base_seed

    entry = _check(_freeze(tmp_path))
    assert entry["root"] == "drivers" and entry["seed"] == base_seed(FREEZE_COMMIT, "H5/rel-f1")
    fr = h5.load_frozen_run(_freeze(tmp_path), FREEZE_COMMIT, head=COMMIT)
    assert (fr.folds, fr.resamples) == (h5.FOLDS, bs.RESAMPLES)  # absent from the freeze: the plan's values
    assert fr.seeds == {n: base_seed(FREEZE_COMMIT, f"H5/{n}") for n in h5.H5_RUN_SET}
    assert fr.bootstrap_seed == base_seed(FREEZE_COMMIT, "H5/bootstrap")
    assert h5.load_frozen_run(_freeze(tmp_path), "e" * 40, head=COMMIT).seeds != fr.seeds  # another merge, new seeds
    assert len(set(fr.seeds.values())) == 3
    assert h5.check_run_freeze("generated", None) is None  # not an H5 database: no freeze needed
    with pytest.raises(ValueError, match="needs the run-freeze commit"):
        h5.load_frozen_run(_freeze(tmp_path), None, head=COMMIT)
    with pytest.raises(ValueError, match="full SHA"):
        h5.load_frozen_run(_freeze(tmp_path), "abc", head=COMMIT)


@pytest.mark.parametrize("name", h5.H5_DATABASES)
def test_an_h5_database_is_refused_without_a_freeze_file(name, tmp_path):
    with pytest.raises(ValueError, match="run freeze file"):
        h5.check_run_freeze(name, None)
    with pytest.raises(ValueError, match="missing"):
        h5.check_run_freeze(name, tmp_path / "missing.json", freeze_commit=FREEZE_COMMIT, head=COMMIT)
    db = RawDatabase(name, {"T": RawTable("T", ["id"], {"id": ["1"]}, ["id"])}, [])
    with pytest.raises(ValueError, match="run freeze"):
        h5.run_database(db, "T")


def test_rel_arxiv_is_refused_even_with_a_valid_freeze(tmp_path):
    with pytest.raises(ValueError, match="does not name rel-arxiv"):
        _check(_freeze(tmp_path), name="rel-arxiv")


@pytest.mark.parametrize(
    ("content", "message"),
    [("", "empty"), ("  \n", "empty"), ("{}", "has the keys"), ("not json", "not JSON"), ("[]", "has the keys")],
)
def test_an_empty_or_malformed_freeze_is_refused(tmp_path, content, message):
    path = tmp_path / "freeze.json"
    path.write_text(content)
    with pytest.raises(ValueError, match=message):
        _check(path)


def _entry_with(name, **change):
    e = _entries()
    e[name] = {**e[name], **change}
    return {"databases": e}


@pytest.mark.parametrize(
    ("override", "message"),
    [
        ({"format": "mebn-learning-h5-freeze/0"}, "format"),
        ({"format": "mebn-learning-h5-freeze/1"}, "format 'mebn-learning-h5-freeze/1' is not"),  # #2514's keys
        ({"harness_commit": "abc"}, "40 lower-case hex"),
        ({"extra": 1}, "has the keys"),
        ({"seed": 11}, "has the keys"),  # no seed of anyone's choosing (research lead's ruling on #2524)
        ({"folds": 1}, "folds must be an integer of at least 2"),
        ({"resamples": "10000"}, "resamples must be an integer"),
        ({"databases": {}}, "name exactly rel-f1, rel-stack, rel-salt"),
        ({"databases": {k: v for k, v in _entries().items() if k != "rel-salt"}}, "name exactly"),
        ({"databases": {**_entries(), "rel-arxiv": _entries()["rel-f1"]}}, "name exactly"),
        (_entry_with("rel-f1", seed=7), "exactly the keys"),
        (_entry_with("rel-f1", root=""), "root must be"),
        (_entry_with("rel-f1", time_column=""), "time_column must be"),
        (_entry_with("rel-f1", seed_name=""), "seed_name must be H5/rel-f1"),
        (_entry_with("rel-f1", seed_name="H5/rel-stack"), "seed_name must be H5/rel-f1"),
        (_entry_with("rel-f1", declaration_sha256="abc"), "declaration_sha256 must be"),
    ],
)
def test_a_freeze_outside_the_format_is_refused(tmp_path, override, message):
    with pytest.raises(ValueError, match=message):
        _check(_freeze(tmp_path, **override))


@pytest.mark.parametrize(
    ("change", "message"),
    [
        ({"root": "results"}, "root 'results' is not the frozen 'drivers'"),
        ({"time_column": None}, "time_column None is not the frozen 'dob'"),
        ({"time_column": "date"}, "time_column 'date' is not the frozen 'dob'"),
        ({"seed": 0}, "seed 0 is not the frozen"),
    ],
)
def test_a_run_whose_settings_differ_from_the_freeze_is_refused(tmp_path, change, message):
    with pytest.raises(ValueError, match=message):
        _check(_freeze(tmp_path), **change)


def test_a_freeze_at_another_commit_is_refused(tmp_path, monkeypatch):
    path = _freeze(tmp_path)
    with pytest.raises(ValueError, match="check out the frozen commit"):
        _check(path, head="b" * 40)

    def refuse(harness, freeze, *_):
        raise RuntimeError(f"the checked-out commit {'c' * 40} does not descend from the harness commit {harness}")

    monkeypatch.setattr(h5, "verify_harness_commit", refuse)
    with pytest.raises(ValueError, match="cannot check the run freeze: the checked-out commit"):
        h5.check_run_freeze("rel-f1", path, "drivers", "dob", freeze_commit=FREEZE_COMMIT)


# --- #2519: every result-changing option of the command (the research lead's 11), checked against the freeze


def _frozen(tmp_path, **override):
    return h5.load_frozen_run(_freeze(tmp_path, **override), FREEZE_COMMIT, head=COMMIT)


def _given(**change):
    """The arguments of check_frozen_options for the frozen run itself, with ``change`` applied."""
    rel = [(n, e["root"], e["time_column"], e["declaration_sha256"]) for n, e in _entries().items()]
    kw = {
        "db": False,
        "generated": False,
        "root_entities": False,
        "seed": False,
        "folds": h5.FOLDS,
        "resamples": bs.RESAMPLES,
        "second_rule_set": True,
    }
    if "relbench" in change:
        rel = change.pop("relbench")
    kw.update(change)
    return rel, kw


def _options(fr, **change):
    rel, kw = _given(**change)
    h5.check_frozen_options(fr, rel, **kw)


def _rel(name, **change):
    out = []
    for n, e in _entries().items():
        row = {"root": e["root"], "time_column": e["time_column"], "decl": e["declaration_sha256"]}
        if n == name:
            row.update(change)
        out.append((n, row["root"], row["time_column"], row["decl"]))
    return out


def test_the_frozen_run_itself_passes(tmp_path):
    _options(_frozen(tmp_path))


def test_option_1_the_set_of_databases(tmp_path):
    fr = _frozen(tmp_path)
    rows = _rel("")
    for wrong in (rows[:2], [*rows, ("rel-arxiv", "papers", None, "4" * 64)], [*rows, rows[0]], []):
        with pytest.raises(ValueError, match="exactly the databases rel-f1, rel-salt, rel-stack, once each"):
            _options(fr, relbench=wrong)
    _options(fr, relbench=list(reversed(rows)))  # the order does not matter


@pytest.mark.parametrize("option", ["db", "generated"])
def test_option_2_db_and_generated_are_refused(tmp_path, option):
    flag = "--db" if option == "db" else "--generated"
    with pytest.raises(ValueError, match=f"{flag} is refused under --run-freeze"):
        _options(_frozen(tmp_path), **{option: True})


def test_option_3_root_entities_is_refused(tmp_path):
    with pytest.raises(ValueError, match="--root-entities is refused under --run-freeze"):
        _options(_frozen(tmp_path), root_entities=True)


def test_option_4_the_declaration_sha256(tmp_path):
    with pytest.raises(ValueError, match="rel-stack: the declaration sha256 '" + "9" * 64):
        _options(_frozen(tmp_path), relbench=_rel("rel-stack", decl="9" * 64))


def test_option_6_the_root(tmp_path):
    with pytest.raises(ValueError, match="rel-salt: the root 'sales' is not the frozen 'items'"):
        _options(_frozen(tmp_path), relbench=_rel("rel-salt", root="sales"))


def test_option_7_the_time_column_given_or_left_out(tmp_path):
    fr = _frozen(tmp_path)
    with pytest.raises(ValueError, match="rel-f1: the time column None is not the frozen 'dob'"):
        _options(fr, relbench=_rel("rel-f1", time_column=None))  # left out where the freeze has one
    with pytest.raises(ValueError, match="rel-stack: the time column 'CreationDate' is not the frozen None"):
        _options(fr, relbench=_rel("rel-stack", time_column="CreationDate"))  # given where the freeze has none
    _options(fr, relbench=_rel("rel-f1", time_column="dob"))


def test_option_8_seed_is_refused_even_at_its_default(tmp_path):
    with pytest.raises(ValueError, match="--seed is refused under --run-freeze: each database's seed comes from"):
        _options(_frozen(tmp_path), seed=True)


@pytest.mark.parametrize(("option", "frozen", "default"), [("folds", 4, h5.FOLDS), ("resamples", 2000, bs.RESAMPLES)])
def test_options_9_and_10_folds_and_resamples(tmp_path, option, frozen, default):
    flag = f"--{option}"
    fr = _frozen(tmp_path)  # the freeze does not name it: the plan's value
    _options(fr, **{option: default})
    with pytest.raises(ValueError, match=f"{flag} {default + 1} is not the frozen {default}"):
        _options(fr, **{option: default + 1})
    named = _frozen(tmp_path, **{option: frozen})
    _options(named, **{option: frozen})
    with pytest.raises(ValueError, match=f"{flag} {default} is not the frozen {frozen}"):
        _options(named, **{option: default})


def test_option_11_no_second_rule_set_is_refused(tmp_path):
    with pytest.raises(ValueError, match="--no-second-rule-set is refused under --run-freeze"):
        _options(_frozen(tmp_path), second_rule_set=False)


def test_no_environment_or_config_file_overrides_the_harness_constants():
    """#2519 (research lead): TEST_SHARE, BAR, MAX_LEN, MAX_PARENTS, the arms and the rule sets are fixed by the commit."""
    import inspect

    src = inspect.getsource(h5)
    for word in ("os.environ", "getenv", "configparser", "tomllib", "dotenv"):
        assert word not in src, word
    assert (h5.TEST_SHARE, h5.BAR, h5.MAX_LEN, h5.MAX_PARENTS, h5.ARMS) == (
        0.2,
        0.01,
        2,
        2,
        ("A0", "ONE", "FLAT", "A0-CELL1"),
    )


# --- the git rule (review of #2515): a freeze committed after the harness commit, in a throwaway repository


def _git(repo, *args):
    import subprocess

    out = subprocess.run(
        ["git", "-C", str(repo), "-c", "user.name=t", "-c", "user.email=t@example.invalid", *args],
        check=True,
        capture_output=True,
        text=True,
    )
    return out.stdout.strip()


@pytest.fixture
def repo(tmp_path):
    """A repository with a package folder ``pkg`` (code.py) and an unrelated folder ``other``; returns (repo, harness)."""
    r = tmp_path / "repo"
    (r / "pkg" / "data").mkdir(parents=True)
    (r / "other").mkdir()
    (r / "pkg" / "code.py").write_text("x = 1\n")
    (r / "other" / "a.txt").write_text("a\n")
    _git(r, "init", "-q", "-b", "main")
    _git(r, "add", "-A")
    _git(r, "commit", "-q", "-m", "harness")
    return r, _git(r, "rev-parse", "HEAD")


def _commit_freeze(r, harness, also=None):
    f = r / "pkg" / "data" / "run-freeze.json"
    f.write_text(json.dumps({"harness_commit": harness}))
    if also:
        (r / also).write_text("changed\n")
    _git(r, "add", "-A")
    _git(r, "commit", "-q", "-m", "run freeze")
    return f


def test_a_freeze_committed_after_the_harness_commit_passes(repo):
    r, harness = repo
    f = _commit_freeze(r, harness)
    assert h5.verify_harness_commit(harness, f, r / "pkg") == _git(r, "rev-parse", "HEAD")
    assert h5.verify_harness_commit(harness, f, r / "pkg") == _git(r, "rev-parse", "HEAD")  # HEAD is harness + freeze


def test_a_freeze_whose_commit_also_changes_the_package_is_refused(repo):
    r, harness = repo
    f = _commit_freeze(r, harness, also="pkg/code.py")
    with pytest.raises(RuntimeError, match="the repository changed since the harness commit .*pkg/code.py"):
        h5.verify_harness_commit(harness, f, r / "pkg")


def test_a_change_anywhere_else_in_the_repository_is_refused(repo):
    """The Uber TL's rule: the diff from the harness commit lists only the freeze file, in the whole repository."""
    r, harness = repo
    f = _commit_freeze(r, harness)
    (r / "other" / "a.txt").write_text("b\n")
    _git(r, "commit", "-q", "-am", "elsewhere")
    with pytest.raises(RuntimeError, match="the repository changed since the harness commit .*other/a.txt"):
        h5.verify_harness_commit(harness, f, r / "pkg")


def test_a_head_that_does_not_descend_from_the_harness_commit_is_refused(repo):
    r, _ = repo
    _git(r, "checkout", "-q", "-b", "side")
    (r / "pkg" / "code.py").write_text("x = 2\n")
    _git(r, "commit", "-q", "-am", "side")
    side = _git(r, "rev-parse", "HEAD")
    _git(r, "checkout", "-q", "main")
    f = _commit_freeze(r, side)
    with pytest.raises(RuntimeError, match="does not descend from the harness commit"):
        h5.verify_harness_commit(side, f, r / "pkg")


def test_an_untracked_outside_or_uncommitted_freeze_is_refused(repo, tmp_path):
    r, harness = repo
    f = r / "pkg" / "data" / "run-freeze.json"
    f.write_text("{}")  # untracked: the tree is dirty
    with pytest.raises(RuntimeError, match="working tree has changes"):
        h5.verify_harness_commit(harness, f, r / "pkg")
    f.unlink()
    outside = tmp_path / "freeze.json"
    outside.write_text("{}")
    with pytest.raises(RuntimeError, match="outside the repository"):
        h5.verify_harness_commit(harness, outside, r / "pkg")
    with pytest.raises(RuntimeError, match="is not committed"):
        h5.verify_harness_commit(harness, f, r / "pkg")  # inside, clean tree, but never committed (it does not exist)
    _commit_freeze(r, harness)
    (r / "pkg" / "code.py").write_text("x = 3\n")  # an uncommitted change to the code
    with pytest.raises(RuntimeError, match="working tree has changes"):
        h5.verify_harness_commit(harness, f, r / "pkg")


def _merged_freeze(r, harness, *, amend=False, evil=None, main_moves=False):
    """Open a run-freeze "pull request" (a branch holding the freeze), merge it into main with a merge commit, and check
    out its head, as the run does (research lead's ruling on #2524). Returns (freeze path, <c>, run commit)."""
    _git(r, "checkout", "-q", "-b", "freeze")
    f = r / "pkg" / "data" / "run-freeze.json"
    f.parent.mkdir(exist_ok=True)  # git keeps no empty folder
    f.write_text(json.dumps({"format": h5.FREEZE_FORMAT, "harness_commit": harness, "databases": _entries()}))
    _git(r, "add", "-A")
    _git(r, "commit", "-q", "-m", "run freeze")
    if amend:  # amended before the merge: it does not matter, the seeds exist only after the merge
        _git(r, "commit", "-q", "--amend", "-m", "run freeze, amended")
    head = _git(r, "rev-parse", "HEAD")
    _git(r, "checkout", "-q", "main")
    if main_moves:
        (r / "other" / "a.txt").write_text("main moved\n")
        _git(r, "commit", "-q", "-am", "main moves on")
    _git(r, "merge", "-q", "--no-ff", "--no-commit", "freeze")
    if evil:  # a merge commit that also changes another file
        (r / evil).write_text("in the merge\n")
        _git(r, "add", "-A")
    _git(r, "commit", "-q", "-m", "Merge the run freeze")
    c = _git(r, "rev-parse", "HEAD")
    _git(r, "checkout", "-q", head)
    return f, c, head


def _load(r, f, c):
    return h5.load_frozen_run(f, c, package_dir=r / "pkg", main_ref="main")


def test_a_frozen_run_at_the_merge_heads_second_parent_passes(repo):
    from mebn_learning.seeds import base_seed

    r, harness = repo
    f, c, head = _merged_freeze(r, harness)
    fr = _load(r, f, c)
    assert (fr.freeze_commit, fr.run_commit, fr.harness_commit) == (c, head, harness)
    assert fr.seeds == {n: base_seed(c, f"H5/{n}") for n in h5.H5_RUN_SET}
    assert fr.bootstrap_seed == base_seed(c, "H5/bootstrap")
    rec = fr.record()
    assert (rec["freeze_commit"], rec["run_commit"], rec["harness_commit"]) == (c, head, harness)
    assert rec["seed_names"] == {**{n: f"H5/{n}" for n in h5.H5_RUN_SET}, "bootstrap": "H5/bootstrap"}
    assert rec["seeds"] == {**fr.seeds, "bootstrap": fr.bootstrap_seed}
    assert rec["file_sha256"] == hashlib.sha256(f.read_bytes()).hexdigest()


def test_an_amended_freeze_before_the_merge_does_not_matter(repo):
    """Uber TL's test: recommitting or amending before the merge changes nothing that exists, since seeds come only
    from <c>; before the merge there is no <c> to run with (the freeze commit itself is refused)."""
    from mebn_learning.seeds import base_seed

    r, harness = repo
    f, c, head = _merged_freeze(r, harness, amend=True)
    assert _load(r, f, c).seeds == {n: base_seed(c, f"H5/{n}") for n in h5.H5_RUN_SET}
    with pytest.raises(ValueError, match="is not on main's first-parent line"):
        _load(r, f, head)  # the pull request's head is not the merge: no seeds before the merge


def test_main_moving_on_before_the_merge_is_fine(repo):
    r, harness = repo
    f, c, head = _merged_freeze(r, harness, main_moves=True)
    assert _load(r, f, c).run_commit == head  # <c>^1..<c> is still the freeze only


def test_a_freeze_commit_off_mains_first_parent_line_is_refused(repo):
    r, harness = repo
    f, c, _ = _merged_freeze(r, harness)
    with pytest.raises(ValueError, match="is not on main's first-parent line"):
        _load(r, f, harness[:-1] + ("0" if harness[-1] != "0" else "1"))  # not a commit at all
    _git(r, "checkout", "-q", "-b", "side", c)
    (r / "other" / "a.txt").write_text("side\n")
    _git(r, "commit", "-q", "-am", "side")
    _git(r, "checkout", "-q", "main")
    _git(r, "merge", "-q", "--no-ff", "-m", "merge side", "side")
    side_merge_parent = _git(r, "rev-parse", "side")
    _git(r, "checkout", "-q", f"{c}^2")
    with pytest.raises(ValueError, match="is not on main's first-parent line"):
        _load(r, f, side_merge_parent)  # on main, but through a second parent


def test_a_run_not_at_the_merges_second_parent_is_refused(repo):
    r, harness = repo
    f, c, _ = _merged_freeze(r, harness)
    _git(r, "checkout", "-q", c)  # at <c> itself: the code is the same, but the run must be at <c>^2
    with pytest.raises(ValueError, match=r"is not the second parent of the run-freeze commit"):
        _load(r, f, c)


def test_a_merge_that_changes_another_file_is_refused(repo):
    r, harness = repo
    f, c, _ = _merged_freeze(r, harness, evil="other/a.txt")
    with pytest.raises(ValueError, match="must change only the freeze file .*; it changes .*other/a.txt"):
        _load(r, f, c)


def _fake_dbs():
    return [
        (RawDatabase(n, {"T": RawTable("T", ["id"], {"id": ["1"]}, ["id"])}, []), e["root"], e["time_column"])
        for n, e in _entries().items()
    ]


def test_run_takes_each_database_seed_from_the_freeze(tmp_path, monkeypatch):
    """A frozen ``run``: no seed may be given; each database runs with its derived seed, the bootstrap with its own."""
    path = _freeze(tmp_path)
    monkeypatch.setattr(h5, "verify_harness_commit", lambda harness, freeze, *_: harness)
    monkeypatch.setattr(h5, "verify_freeze_commit", lambda c, freeze, *_: COMMIT)
    fr = h5.load_frozen_run(path, FREEZE_COMMIT)
    with pytest.raises(ValueError, match="--seed is refused under --run-freeze"):
        h5.run(_fake_dbs(), seed=0, run_freeze=path, freeze_commit=FREEZE_COMMIT)
    with pytest.raises(ValueError, match="needs the run-freeze commit"):
        h5.run(_fake_dbs(), seed=None, run_freeze=path)
    seen = []

    def fake_run_database(db, root, rules, seed, tc, folds, arms=h5.ARMS, run_freeze=None, freeze_commit=None):
        seen.append((db.name, rules.name, seed))
        h5.check_run_freeze(db.name, run_freeze, root, tc, seed, freeze_commit)
        return _fake(db.name, [0.0], [0.0], [0])

    monkeypatch.setattr(h5, "run_database", fake_run_database)
    boot = []
    monkeypatch.setattr(h5, "summarise", lambda main, second, seed, resamples: boot.append(seed) or {"primary": {}})
    summary = h5.run(_fake_dbs(), seed=None, run_freeze=path, freeze_commit=FREEZE_COMMIT)
    assert summary["run_freeze"] == fr.record()
    assert sorted(seen) == sorted((n, r, fr.seeds[n]) for n in h5.H5_RUN_SET for r in ("main", "sensitivity"))
    assert boot == [fr.bootstrap_seed]
    with pytest.raises(ValueError, match="seed None is only for a frozen run"):
        h5.run([(RawDatabase("g", {}, []), "T0", None)], seed=None)


def test_cli_runs_on_a_generated_database(tmp_path, capsys):
    assert main(["h5", "--generated", "4", "--root-entities", "30", "--resamples", "200", "--out", str(tmp_path)]) == 0
    assert "verdict" in capsys.readouterr().out
    assert json.loads((tmp_path / "h5.json").read_text())["primary"]["databases"][0]["database"] == "generated-4"


def test_cli_refuses_an_h5_database_and_bad_arguments(tmp_path, capsys):
    (tmp_path / "database.json").write_text(json.dumps({"name": "rel-stack", "tables": {"t": {"primary_key": ["id"]}}}))
    (tmp_path / "t.csv").write_text("id,x\n1,a\n2,b\n")
    assert main(["h5", "--db", str(tmp_path), "t"]) == 1
    assert "rel-stack is an H5 database" in capsys.readouterr().err
    assert main(["h5", "--db", str(tmp_path)]) == 1
    assert main(["h5"]) == 1


def test_cli_runs_on_a_csv_database_with_a_split_by_time(tmp_path):
    db = h5.generated_database(8, 30)
    spec = {"name": "csv-db", "tables": {}, "foreign_keys": []}
    for t, raw in db.tables.items():
        spec["tables"][t] = {"primary_key": raw.primary_key, "columns": raw.kinds}
        lines = [",".join(raw.columns)] + [",".join(raw.data[c][i] for c in raw.columns) for i in range(raw.n)]
        (tmp_path / f"{t}.csv").write_text("\n".join(lines) + "\n")
    spec["foreign_keys"] = [
        {"table": f.table, "columns": list(f.columns), "references": f.references} for f in db.foreign_keys
    ]
    (tmp_path / "database.json").write_text(json.dumps(spec))
    out = tmp_path / "out"
    assert (
        main(
            [
                "h5",
                "--db",
                str(tmp_path),
                "T0",
                "created",
                "--resamples",
                "100",
                "--no-second-rule-set",
                "--out",
                str(out),
            ]
        )
        == 0
    )
    data = json.loads((out / "h5.json").read_text())
    assert data["losses"][0]["split"]["kind"] == "time"
    assert "second_rule_set" not in data["secondary"]
