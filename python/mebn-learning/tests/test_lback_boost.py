"""The gradient-boosting baseline of the learn-back demonstration (#2567, amendment 3 of the run record)."""

import json
import math

import numpy as np
import pytest

from mebn_learning import lback_boost, lback_dq, lback_run, usefulness

POP = {"entities": {"Person": [], "Order": []}, "relations": []}
STATES = {"Risk": ["Low", "High"], "City": ["A", "B", "C"], "Size": ["S", "M", "L"]}

DATABASE = {
    "name": "sampled",
    "tables": {
        "Person": {"primary_key": ["id"], "columns": {"Risk": "categorical", "City": "categorical"}},
        "Order": {"primary_key": ["id"], "columns": {"Size": "categorical"}},
    },
    "foreign_keys": [{"table": "Order", "columns": ["Person"], "references": "Person"}],
}


def world(folder, people, seed, all_low=False):
    """A sampled world of the sampler's layout: orders point to people; a person is High when most orders are L."""
    rng = np.random.default_rng(seed)
    folder.mkdir(parents=True)
    orders = []
    risk = []
    for i in range(people):
        n = int(rng.integers(0, 4))  # some people have no order
        sizes = [["S", "M", "L"][int(k)] for k in rng.integers(0, 3, n)]
        orders += [(i, x) for x in sizes]
        risk.append("High" if sizes.count("L") * 2 > n and not all_low else "Low")
    with open(folder / "Person.csv", "w") as f:
        f.write("id,Risk,City\n")
        f.writelines(f"0:p{i},{risk[i]},{'ABC'[int(rng.integers(0, 3))]}\n" for i in range(people))
    with open(folder / "Order.csv", "w") as f:
        f.write("id,Person,Size\n")
        f.writelines(f"0:x{j},0:p{i},{x}\n" for j, (i, x) in enumerate(orders))
    (folder / "states.json").write_text(json.dumps(STATES))
    (folder / "database.json").write_text(json.dumps(DATABASE))
    pop = {"entities": {"Person": [f"p{i}" for i in range(people)], "Order": [f"x{j}" for j in range(len(orders))]}}
    return pop | {"relations": []}, risk


@pytest.fixture
def worlds(tmp_path):
    world(tmp_path / "train" / "data", 120, 1)
    pop, risk = world(tmp_path / "test", 40, 2)
    return tmp_path, pop, risk


def test_ten_candidates_in_the_order_ties_go_by():
    assert len(lback_boost.CANDIDATES) == 10 and lback_boost.CANDIDATES[0] == {}
    grid = [(c["learning_rate"], c["max_leaf_nodes"], c["max_iter"]) for c in lback_boost.CANDIDATES[1:]]
    assert grid == [(r, n, 200) for r in (0.03, 0.1, 0.3) for n in (2, 4, 8)]


def test_the_one_row_table_has_values_counts_shares_and_modes_with_nan_for_none(worlds):
    root, pop, _ = worlds
    w = lback_dq.OneRowWorlds.read(root / "train", root / "test", root / "work", pop)
    q = usefulness.DecisionQuery("Risk", "High")
    a, tr, te, slots = w.of(q, [(p,) for p in pop["entities"]["Person"]])
    assert (len(tr), len(te)) == (120, 40)
    x, names, categorical = lback_boost.table(w, a.etype, slots)
    assert x.shape == (160, len(names)) and len(categorical) == len(names)
    assert not any("Risk" in n for n in names)  # the target is never a feature
    size = next(s for s in slots if s.attr == "Order.Size" and len(s.path) == 1)
    j = names.index(f"count {size}")
    assert [n.split(" ")[0] for n in names[j : j + 5]] == ["count", "share", "share", "share", "mode"]
    assert categorical[j : j + 5] == [False, False, False, False, True]
    lines = [r.split(",") for r in (root / "train" / "data" / "Order.csv").read_text().split()[1:]]
    for i in range(120):
        mine = [r[2] for r in lines if r[1] == f"0:p{i}"]
        count, *shares, mode = x[i, j : j + 5]
        assert count == len(mine)
        if not mine:
            assert np.isnan(shares).all() and math.isnan(mode)
            continue
        states = w.labels["Order.Size"]
        assert shares == pytest.approx([mine.count(s) / len(mine) for s in states])
        assert mode == max(range(3), key=lambda k: (mine.count(states[k]), -k))  # a tie goes to the first state


def test_a_listed_query_reads_its_known_attributes_only(worlds):
    root, pop, _ = worlds
    w = lback_dq.OneRowWorlds.read(root / "train", root / "test", root / "work", pop)
    targets = [(p,) for p in pop["entities"]["Person"]]
    *_, slots = w.of(usefulness.DecisionQuery("Risk", "High", ("City",), "listed"), targets)
    assert slots and {s.attr for s in slots} == {"Person.City"}


def test_the_defaults_are_used_when_the_fold_cannot_choose():
    x = np.zeros((40, 1))
    few = lback_boost.choose(x, np.arange(40) % 2 == 0, [False], 7, 0)
    assert few["chosen"] == 0 and few["fold_rows"] == 8 and "fewer than 10" in few["reason"] and not few["losses"]
    y = np.zeros(100, dtype=bool)
    held = np.random.default_rng([7, 0]).permutation(100)[:20]
    y[np.setdiff1d(np.arange(100), held)[:30]] = True  # no positive row in the fold
    got = lback_boost.choose(np.zeros((100, 1)), y, [False], 7, 0)
    assert got["chosen"] == 0 and got["reason"].endswith("one class only in the fold")
    got = lback_boost.choose(np.zeros((100, 1)), np.isin(np.arange(100), held[:5]), [False], 7, 0)
    assert got["reason"].endswith("one class only in the rows that fit")


def test_the_lowest_log_loss_wins_and_a_tie_goes_to_the_earlier_candidate(monkeypatch):
    p_true = {0: 0.6, 3: 0.8, 5: 0.8 + 1e-14, 7: 0.7}  # candidate -> the probability it gives what happens
    y = np.arange(100) % 2 == 0

    class Fake:
        def __init__(self, i):
            self.i = i

        def fit(self, x, y):
            assert len(y) == 80  # four fifths
            return self

        def predict_proba(self, x):
            p = np.where(x[:, 0] == 1, p_true.get(self.i, 0.5), 1 - p_true.get(self.i, 0.5))
            return np.column_stack([1 - p, p])

    monkeypatch.setattr(
        lback_boost,
        "_classifier",
        lambda c, seed, cat: Fake(next(i for i, d in enumerate(lback_boost.CANDIDATES) if d is c)),
    )
    got = lback_boost.choose(y[:, None].astype(float), y, [False], 1, 2)
    assert got["chosen"] == 3 and got["reason"] == "" and len(got["losses"]) == 10


def test_the_message_names_the_extra_when_it_is_not_installed(monkeypatch):
    import sys

    monkeypatch.setitem(sys.modules, "sklearn", None)
    monkeypatch.setitem(sys.modules, "sklearn.ensemble", None)
    with pytest.raises(lback_boost.BoostingExtraError, match="--extra boosting"):
        lback_boost._classifier({}, 0, [False])


def stored_world(root, pop, risk, reference_precision=1.0):
    folder = root / "out" / "worlds" / "fraud-v04-x3-0-A0"
    folder.mkdir(parents=True)
    (root / "train").rename(folder / "train")
    (folder / "test").mkdir()
    (root / "test").rename(folder / "test" / "data")
    (folder / "test.population.json").write_text(json.dumps(pop))
    (folder / "train" / "run.json").write_text(json.dumps({"lback": {"model": "fraud-v04", "seeds": {"test": 5}}}))
    q = {"target": "Risk", "state": "High", "known": None, "origin": "mechanical"}
    base = risk.count("High") / len(risk)
    systems = {"reference": {"precision": reference_precision, "log_loss": 0.1, "lift_recovered": 1.0}}
    measures = {
        "world": {"model": "fraud-v04", "scale": 3, "item": 0, "counted": True},
        "learner": {"setting": "A0", "commit": "c34e", "interpreter": "3.11", "uv_lock_sha256": "ab"},
        "repair_effort": {},
        "decision_quality": [
            {
                "query": q,
                "n_instances": len(risk),
                "mode_family": False,
                "not_answered": {},
                "log_loss_detail": {"reference": {"infinite_rows": 0, "finite_mean": 0.1}},
                "notes": [],
                "result": {
                    "n_entities": len(risk),
                    "base_rate": base,
                    "reference_precision": reference_precision,
                    "no_lift": "",
                    "systems": systems,
                },
            }
        ],
    }
    (folder / "measures.json").write_text(json.dumps(measures))
    (root / "out" / "queries").mkdir()
    (root / "out" / "queries" / "fraud-v04.json").write_text(json.dumps({"queries": [q]}))
    return folder, base


def test_one_class_in_training_is_not_answered_and_fits_nothing(tmp_path):
    world(tmp_path / "train" / "data", 30, 1, all_low=True)
    pop, risk = world(tmp_path / "test", 40, 2)
    folder, _ = stored_world(tmp_path, pop, risk)
    fn = lback_boost.boosting_system(folder / "train", folder / "test" / "data", tmp_path / "w", 5, pop)
    p, record = fn(usefulness.DecisionQuery("Risk", "High"), [(x,) for x in pop["entities"]["Person"]], 0)
    assert p is None and record["not_answered"] == "not answered (one class in training)"


def test_boost_scores_a_stored_world_the_same_way_twice_and_the_report_shows_it(worlds):
    pytest.importorskip("sklearn", reason="needs the optional extra 'boosting'")
    root, pop, risk = worlds
    folder, base = stored_world(root, pop, risk)
    before = (folder / "measures.json").read_bytes()
    assert lback_run.boost(root / "out") == [folder]
    first = (folder / lback_boost.MEASURES).read_bytes()
    lback_run.boost(root / "out")
    assert (folder / lback_boost.MEASURES).read_bytes() == first  # the same numbers again
    assert (folder / "measures.json").read_bytes() == before  # the counted measures stay
    got = json.loads(first)
    (row,) = got["queries"]
    score = row["score"]
    assert score["log_loss"] < -base * math.log(base) - (1 - base) * math.log(1 - base)  # it learned the rule
    assert score["lift_recovered"] == pytest.approx((score["precision"] - base) / (1.0 - base))
    assert len(row["fit"]["selection"]["losses"]) == 10 and row["fit"]["selection"]["fold_rows"] == 24
    assert got["evaluation"]["amendment"] == 3 and got["environment"]["versions"]["scikit-learn"] == "1.9.1"
    text = lback_run.render_report(root / "out")
    assert "boosting: answered / precision / lift / log-loss" in text
    assert f"1 of 1: {score['precision']:.3f} / {score['lift_recovered']:.3f} / {score['log_loss']:.3f}" in text
    assert f"`uv.lock` sha256 `{got['environment']['uv_lock_sha256']}` (not the learner's)" in text
    assert "is not in these tables" not in text and "Boosting's settings, over 1 fits: the fold chose in 1" in text


def test_the_test_worlds_target_values_never_reach_the_fit(tmp_path):
    pytest.importorskip("sklearn", reason="needs the optional extra 'boosting'")
    answers = []
    for name, flip in (("a", False), ("b", True)):
        world(tmp_path / name / "train" / "data", 120, 1)
        pop, _ = world(tmp_path / name / "test", 40, 2)
        if flip:
            f = tmp_path / name / "test" / "Person.csv"
            text = f.read_text().replace(",High,", ",?,").replace(",Low,", ",High,").replace(",?,", ",Low,")
            f.write_text(text)
        fn = lback_boost.boosting_system(
            tmp_path / name / "train", tmp_path / name / "test", tmp_path / name / "w", 5, pop
        )
        answers.append(fn(usefulness.DecisionQuery("Risk", "High"), [(x,) for x in pop["entities"]["Person"]], 0)[0])
    assert answers[0] == answers[1]


def test_measures_of_another_world_are_refused(worlds):
    root, pop, risk = worlds
    folder, _ = stored_world(root, pop, risk)
    m = json.loads((folder / "measures.json").read_text())
    m["decision_quality"][0]["result"]["base_rate"] += 0.1
    (folder / "measures.json").write_text(json.dumps(m))
    with pytest.raises(ValueError, match="not of this test world"):
        lback_run.boost(root / "out")


def test_the_report_refuses_a_baseline_on_some_worlds_only_and_pairs_boosting(worlds):
    root, pop, risk = worlds
    folder, _ = stored_world(root, pop, risk)
    m = json.loads((folder / "measures.json").read_text())
    q = m["decision_quality"][0]["query"]
    base = {"evaluation": {"commit": "c", "dirty": False, "amendment": 3}, "seed": 5}
    base["environment"] = {
        "interpreter": "3.11",
        "uv_lock_sha256": "cd",
        "versions": {"scikit-learn": "1.9.1"},
        "threads": 1,
    }
    score = {"precision": 0.5, "log_loss": 0.4, "lift_recovered": 0.25}
    detail = {"infinite_rows": 0, "finite_mean": 0.4}
    yes = {"query": q, "score": score, "log_loss_detail": detail, "not_answered": ""}
    no = {"query": q, "score": None, "log_loss_detail": None, "not_answered": lback_boost.NOT_ANSWERED_ONE_CLASS}
    (folder / lback_boost.MEASURES).write_text(json.dumps(base | {"queries": [yes]}))
    other = folder.with_name("fraud-v04-x3-1-A0")
    other.mkdir()
    m["world"]["item"] = 1
    (other / "measures.json").write_text(json.dumps(m))
    with pytest.raises(ValueError, match="1 of 2 worlds"):
        lback_run.render_report(root / "out")
    (other / lback_boost.MEASURES).write_text(json.dumps(base | {"queries": [no]}))
    text = lback_run.render_report(root / "out")
    assert "| Risk = High | mechanical | boosting | not answered (one class in training): 1 of 2 | 0 | 0 / 0 |" in text
    assert "paired, on boosting's worlds (a presentation added after amendment 4; descriptive)" in text
    assert "| Risk = High | mechanical | 1 of 2 | 0.500 / 0.250 / 0.400 | 1.000 / 1.000 / 0.100 |" in text

    # the learned model answered the second world only, where boosting did not: its table keeps that world, without boosting
    m["decision_quality"][0]["result"]["systems"]["learned"] = {
        "precision": 0.8,
        "log_loss": 0.2,
        "lift_recovered": 0.7,
    }
    (other / "measures.json").write_text(json.dumps(m))
    text = lback_run.render_report(root / "out")
    learned, boosting = text.split("paired, on the learned model's worlds")[1].split("paired, on boosting's worlds")
    assert "| Risk = High | mechanical | 1 of 2 | 0.800 / 0.700 / 0.200 | 1.000 / 1.000 / 0.100 |" in learned
    assert "boosting" not in learned
    assert "| Risk = High | mechanical | 0 of 2 | - | - | - |" in boosting


def test_a_query_with_nothing_to_read_gives_the_training_share_and_is_named_in_the_report(worlds):
    pytest.importorskip("sklearn", reason="needs the optional extra 'boosting'")
    root, pop, risk = worlds
    folder, _ = stored_world(root, pop, risk)
    m = json.loads((folder / "measures.json").read_text())
    q = m["decision_quality"][0]["query"] | {"known": [], "origin": "listed"}
    m["decision_quality"][0]["query"] = q
    (folder / "measures.json").write_text(json.dumps(m))
    (root / "out" / "queries" / "fraud-v04.json").write_text(json.dumps({"queries": [q]}))
    lback_run.boost(root / "out")
    (row,) = json.loads((folder / lback_boost.MEASURES).read_text())["queries"]
    assert row["fit"]["slots"] == [] and row["fit"]["features"] == 1
    share, base = row["fit"]["train_rows_in_state"] / row["fit"]["train_rows"], risk.count("High") / len(risk)
    assert row["score"]["log_loss"] == pytest.approx(-base * math.log(share) - (1 - base) * math.log(1 - share))
    text = lback_run.render_report(root / "out")
    assert "where boosting is the overall rate: 1 (fraud-v04 x3 Risk = High (listed))." in text
