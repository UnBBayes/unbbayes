"""Tests of the H5 harness (issue #2426): the split, the arms, the verdict, the report and the command line.

Everything runs on generated data or on tiny hand-made databases; no H5 database is read (the harness refuses one
before the run freeze, which is tested too).
"""

from __future__ import annotations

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


def test_to_many_share_counts_the_learned_parents():
    assert h5.to_many_share([_fake("x", [0.0], [0.0], [0])]) == (1, 2)


# ----------------------------------------------------------------------------------------------
# No H5 database before the run freeze, and the command line
# ----------------------------------------------------------------------------------------------


COMMIT = "a" * 40


def _freeze(tmp_path, **override) -> object:
    """A valid run freeze for rel-f1 (root drivers, split by time on dob, seed 7) at COMMIT, with ``override`` applied."""
    freeze = {
        "format": h5.FREEZE_FORMAT,
        "harness_commit": COMMIT,
        "databases": {"rel-f1": {"root": "drivers", "time_column": "dob", "seed": 7}},
    }
    freeze.update(override)
    path = tmp_path / "freeze.json"
    path.write_text(json.dumps(freeze))
    return path


def _check(path, name="rel-f1", root="drivers", time_column="dob", seed=7, commit=COMMIT):
    return h5.check_run_freeze(name, path, root, time_column, seed, commit=commit)


def test_a_correct_freeze_passes(tmp_path):
    """#2514: the freeze names the database with the run's root, time column and seed, at the checked-out commit."""
    assert _check(_freeze(tmp_path)) == {"root": "drivers", "time_column": "dob", "seed": 7}
    assert (
        h5.check_run_freeze("rel-f1", _freeze(tmp_path), commit=COMMIT)["seed"] == 7
    )  # settings not given: not checked
    assert h5.check_run_freeze("generated", None) is None  # not an H5 database: no freeze needed


@pytest.mark.parametrize("name", h5.H5_DATABASES)
def test_an_h5_database_is_refused_without_a_freeze_file(name, tmp_path):
    with pytest.raises(ValueError, match="run freeze file"):
        h5.check_run_freeze(name, None)
    with pytest.raises(ValueError, match="missing"):
        h5.check_run_freeze(name, tmp_path / "missing.json", commit=COMMIT)
    db = RawDatabase(name, {"T": RawTable("T", ["id"], {"id": ["1"]}, ["id"])}, [])
    with pytest.raises(ValueError, match="run freeze"):
        h5.run_database(db, "T")


@pytest.mark.parametrize(
    ("content", "message"),
    [
        ("", "empty"),
        ("  \n", "empty"),
        ("{}", "exactly the keys"),
        ("not json", "not JSON"),
        ("[]", "exactly the keys"),
    ],
)
def test_an_empty_or_malformed_freeze_is_refused(tmp_path, content, message):
    path = tmp_path / "freeze.json"
    path.write_text(content)
    with pytest.raises(ValueError, match=message):
        _check(path)


@pytest.mark.parametrize(
    ("override", "message"),
    [
        ({"format": "mebn-learning-h5-freeze/0"}, "format"),
        ({"harness_commit": "abc"}, "40 lower-case hex"),
        ({"databases": {}}, "at least one database"),
        ({"databases": {"rel-f1": {"root": "drivers", "seed": 7}}}, "exactly the keys"),
        (
            {"databases": {"rel-f1": {"root": "drivers", "time_column": "dob", "seed": 7, "folds": 5}}},
            "exactly the keys",
        ),
        ({"databases": {"rel-f1": {"root": "", "time_column": None, "seed": 7}}}, "root must be"),
        ({"databases": {"rel-f1": {"root": "drivers", "time_column": "", "seed": 7}}}, "time_column must be"),
        ({"databases": {"rel-f1": {"root": "drivers", "time_column": None, "seed": "7"}}}, "seed must be an integer"),
        ({"databases": {"rel-f1": {"root": "drivers", "time_column": None, "seed": True}}}, "seed must be an integer"),
        ({"extra": 1}, "exactly the keys"),
    ],
)
def test_a_freeze_outside_the_format_is_refused(tmp_path, override, message):
    with pytest.raises(ValueError, match=message):
        _check(_freeze(tmp_path, **override))


def test_a_freeze_for_another_database_is_refused(tmp_path):
    path = _freeze(tmp_path)
    with pytest.raises(ValueError, match="does not name rel-stack"):
        _check(path, name="rel-stack")


@pytest.mark.parametrize(
    ("change", "message"),
    [
        ({"root": "results"}, "root 'results' is not the frozen 'drivers'"),
        ({"time_column": None}, "time_column None is not the frozen 'dob'"),
        ({"time_column": "date"}, "time_column 'date' is not the frozen 'dob'"),
        ({"seed": 8}, "seed 8 is not the frozen 7"),
    ],
)
def test_a_run_whose_settings_differ_from_the_freeze_is_refused(tmp_path, change, message):
    with pytest.raises(ValueError, match=message):
        _check(_freeze(tmp_path), **change)


def test_a_freeze_at_another_commit_is_refused(tmp_path, monkeypatch):
    path = _freeze(tmp_path)
    with pytest.raises(ValueError, match="check out the frozen commit"):
        _check(path, commit="b" * 40)
    # without an explicit commit the git rule decides (tested on a real repository below); its refusal is a ValueError

    def refuse(harness, freeze):
        raise RuntimeError(f"the checked-out commit {'c' * 40} does not descend from the harness commit {harness}")

    monkeypatch.setattr(h5, "verify_harness_commit", refuse)
    with pytest.raises(ValueError, match="cannot check the harness commit: the checked-out commit"):
        h5.check_run_freeze("rel-f1", path, "drivers", "dob", 7)
    monkeypatch.setattr(h5, "verify_harness_commit", lambda harness, freeze: harness)
    assert h5.check_run_freeze("rel-f1", path, "drivers", "dob", 7)["root"] == "drivers"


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


def test_run_database_checks_the_freeze_with_its_own_settings(tmp_path, monkeypatch):
    """The settings the harness runs with are the ones checked: a seed other than the frozen one is refused."""
    monkeypatch.setattr(h5, "verify_harness_commit", lambda harness, freeze: harness)
    db = RawDatabase("rel-f1", {"drivers": RawTable("drivers", ["id"], {"id": ["1"]}, ["id"])}, [])
    with pytest.raises(ValueError, match="seed 0 is not the frozen 7"):
        h5.run_database(db, "drivers", seed=0, time_column="dob", run_freeze=_freeze(tmp_path))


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
