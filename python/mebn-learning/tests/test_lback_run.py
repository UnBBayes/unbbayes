"""The harness of the learn-back runs (#2567): lback_run and lback_dq, without Java or the frozen learner."""

import json
import os
import subprocess
from pathlib import Path

import pytest

from mebn_learning import lback, lback_dq, lback_run, usefulness

STATES = {"ObjectType": ["Tracked", "Wheeled"], "Weather": ["Clear", "Cloudy"], "Speed": ["Fast", "Slow"]}
POP = {
    "entities": {"Object": ["o1", "o2"], "Region": ["r1"], "TimeStep": ["T0"]},
    "relations": [
        {"args": ["o1"], "node": "Location", "value": "r1"},
        {"args": ["o2"], "node": "Location", "value": "r1"},
    ],
}


DATABASE = {
    "name": "sampled",
    "tables": {
        "Object": {"primary_key": ["id"], "columns": {"ObjectType": "categorical"}},
        "Object_TimeStep": {"primary_key": ["id"], "columns": {"Speed": "categorical"}},
        "Region": {"primary_key": ["id"], "columns": {"Weather": "categorical"}},
        "TimeStep": {"primary_key": ["id"], "columns": {}},
    },
    "foreign_keys": [
        {"table": "Object", "columns": ["Location"], "references": "Region"},
        {"table": "Object_TimeStep", "columns": ["Object"], "references": "Object"},
        {"table": "Object_TimeStep", "columns": ["TimeStep"], "references": "TimeStep"},
    ],
}


def sampled(folder: Path, world: int = 0, speeds=("Fast", "Slow"), object_columns=("Location", "ObjectType")) -> Path:
    """A sampled world in the sampler's tables (docs/sampling.md): two objects, one region, one time step."""
    folder.mkdir(parents=True)
    (folder / "states.json").write_text(json.dumps(STATES))
    (folder / "database.json").write_text(json.dumps(DATABASE))
    w = f"{world}:"
    values = {"Location": f"{w}r1", "ObjectType": None}
    rows = [f"id,{','.join(object_columns)}"]
    for o, t in (("o1", "Tracked"), ("o2", "Wheeled")):
        values["ObjectType"] = t
        rows.append(f"{w}{o}," + ",".join(values[c] for c in object_columns))
    (folder / "Object.csv").write_text("\n".join(rows) + "\n")
    (folder / "Region.csv").write_text(f"id,Weather\n{w}r1,Cloudy\n")
    (folder / "TimeStep.csv").write_text(f"id\n{w}T0\n")
    (folder / "Object_TimeStep.csv").write_text(
        f"id,Object,TimeStep,Speed\n{w}o1|{w}T0,{w}o1,{w}T0,{speeds[0]}\n{w}o2|{w}T0,{w}o2,{w}T0,{speeds[1]}\n"
    )
    return folder


def train_run(folder: Path) -> Path:
    """The parts of a training run folder that lback_dq reads: the learned schema, the mapping and the theory."""
    data = folder / "learned" / "data"
    data.mkdir(parents=True)
    schema = {
        "types": ["Object", "Region", "TimeStep", "Object_TimeStep"],
        "fks": [
            {"name": "Object.Location", "src": "Object", "dst": "Region"},
            {"name": "Object_TimeStep.Object", "src": "Object_TimeStep", "dst": "Object"},
            {"name": "Object_TimeStep.TimeStep", "src": "Object_TimeStep", "dst": "TimeStep"},
        ],
        "attrs": [],
        "order": ["Object.ObjectType", "Region.Weather", "Object_TimeStep.Speed"],
    }
    (data / "schema.json").write_text(json.dumps(schema))
    attrs = {
        "Object.ObjectType": {"resident": "ObjectType", "states": {"0": "Tracked", "1": "Wheeled"}},
        "Region.Weather": {"resident": "Weather", "states": {"0": "Cloudy"}},  # Clear was never drawn in training
        "Object_TimeStep.Speed": {"resident": "Speed", "states": {"0": "Fast", "1": "Slow"}},
    }
    (folder / "mapping.json").write_text(json.dumps({"attributes": attrs}))
    theory = {
        "families": {
            "Object_TimeStep.Speed": {"map": {"features": [{"attr": "Object.ObjectType", "agg": ["MODE"]}]}},
            "Object.ObjectType": {"map": {"features": []}},
        }
    }
    (folder / "learned" / "theory.json").write_text(json.dumps(theory))
    return folder


# --- lback_run -------------------------------------------------------------------------------------------------------


def test_the_template_order_puts_templates_it_does_not_name_first_by_name(tmp_path):
    (tmp_path / "schema.json").write_text(json.dumps({"order": ["P.b", "P.zeta", "Q.a", "P.alpha"]}))
    order, unnamed = lback_run.set_template_order(tmp_path, ["a", "b", "missing"])
    assert unnamed == ["P.alpha", "P.zeta"]
    assert order == ["P.alpha", "P.zeta", "Q.a", "P.b"]
    assert json.loads((tmp_path / "schema.json").read_text())["order"] == order


def test_two_templates_of_one_resident_are_refused(tmp_path):
    (tmp_path / "schema.json").write_text(json.dumps({"order": ["P.a", "Q.a"]}))
    with pytest.raises(ValueError, match="two templates"):
        lback_run.set_template_order(tmp_path, ["a"])


def test_the_frozen_checkout_must_be_the_frozen_commit(tmp_path):
    with pytest.raises(lback_run.FrozenCheckoutError, match="not a git checkout"):
        lback_run.frozen_source(tmp_path)
    subprocess.run(["git", "init", "-q", str(tmp_path)], check=True)
    (tmp_path / "f").write_text("x")
    env = ["-c", "user.name=t", "-c", "user.email=t@example.invalid"]
    subprocess.run(["git", "-C", str(tmp_path), "add", "f"], check=True)
    subprocess.run(["git", "-C", str(tmp_path), *env, "commit", "-qm", "x"], check=True)
    with pytest.raises(lback_run.FrozenCheckoutError, match="not the frozen learner"):
        lback_run.frozen_source(tmp_path)


def test_a_world_names_its_seeds_and_tag_from_the_record():
    w = lback_run.World(lback.MODELS[1], 3, 2, setting="G-large")
    assert w.tag == "fraud-v04-x3-2-G-large"
    assert w.seed("test") == lback.seed("fraud-v04", 3, "test", 2)
    smoke = lback_run.World(lback.MODELS[0], 1, 0, smoke=True)
    assert smoke.tag == "vehicle-identification-x1-smoke-0-A0"
    assert smoke.seed("train") == lback.seed("vehicle-identification", 1, "train", 0, smoke=True)
    assert lback_run.SETTINGS == {"A0": {"max_len": 2, "max_parents": 2}, "G-large": {"max_len": 3, "max_parents": 3}}


# --- lback_dq ----------------------------------------------------------------------------------------------------------


def test_a_sampled_world_is_read_with_entity_names_and_link_arguments(tmp_path):
    w = lback_dq.read_world(sampled(tmp_path / "d"), POP)
    assert w.values["ObjectType"] == {("o1",): "Tracked", ("o2",): "Wheeled"}
    assert w.values["Speed"] == {("o1", "T0"): "Fast", ("o2", "T0"): "Slow"}
    assert "Location" not in w.values  # given, not drawn
    assert w.rows["Object_TimeStep"][0] == {"id": "o1|T0", "Object": "o1", "TimeStep": "T0", "Speed": "Fast"}


def test_the_reference_call_gives_relations_and_known_values_and_asks_every_instance(tmp_path):
    w = lback_dq.read_world(sampled(tmp_path / "d"), POP)
    call = lback_dq.original_call(w, "Speed", {"Weather"})
    assert call["entities"] == POP["entities"]
    assert {"node": "Location", "arguments": ["o1"], "state": "r1"} in call["findings"]
    assert {"node": "Weather", "arguments": ["r1"], "state": "Cloudy"} in call["findings"]
    assert not any(f["node"] in ("Speed", "ObjectType") for f in call["findings"])
    assert call["queries"] == [
        {"node": "Speed", "arguments": ["o1", "T0"]},
        {"node": "Speed", "arguments": ["o2", "T0"]},
    ]


def test_the_learned_call_makes_every_row_an_entity_and_names_states_as_the_export_does(tmp_path):
    w = lback_dq.read_world(sampled(tmp_path / "d"), POP)
    names = lback_dq.LearnedNames.read(train_run(tmp_path / "train"), POP)
    call, targets, dropped = lback_dq.learned_call(w, names, "Speed", {"ObjectType", "Weather"})
    assert targets == [("o1", "T0"), ("o2", "T0")]
    assert call["entities"]["Object_TimeStep"] == ["Object_TimeStep_o1_T0", "Object_TimeStep_o2_T0"]
    f = call["findings"]
    assert {"node": "Object__Location", "arguments": ["o1"], "state": "r1"} in f
    assert {"node": "Object_TimeStep__Object", "arguments": ["Object_TimeStep_o2_T0"], "state": "o2"} in f
    assert {"node": "Object__ObjectType", "arguments": ["o2"], "state": "Object__ObjectType_s1"} in f
    assert {"node": "Region__Weather", "arguments": ["r1"], "state": "Region__Weather_s0"} in f
    assert dropped == lback_dq.LeftOut(0, 0)
    assert call["queries"][1] == {"node": "Object_TimeStep__Speed", "arguments": ["Object_TimeStep_o2_T0"]}


def test_a_known_value_in_a_state_training_never_drew_is_counted_not_given(tmp_path):
    folder = sampled(tmp_path / "d")
    (folder / "Region.csv").write_text("id,Weather\n0:r1,Clear\n")
    w = lback_dq.read_world(folder, POP)
    names = lback_dq.LearnedNames.read(train_run(tmp_path / "train"), POP)
    call, _, dropped = lback_dq.learned_call(w, names, "Speed", {"Weather"})
    assert dropped == lback_dq.LeftOut(never_drawn=1, not_exported=0)
    assert not any(x["node"] == "Region__Weather" for x in call["findings"])


def test_probabilities_give_zero_to_a_state_the_model_lacks_and_none_on_error():
    answer = {"answers": [{"states": ["a", "b"], "marginals": [0.25, 0.75]}]}
    assert lback_dq.probabilities(answer, "b") == [0.75]
    assert lback_dq.probabilities(answer, "c") == [0.0]
    assert lback_dq.probabilities({"error": {"code": "X"}}, "a") is None


def test_a_budget_of_half_the_instances_or_more_gives_no_lift():
    assert lback_dq.no_lift_by_budget(10)  # budget 5 of 10
    assert lback_dq.no_lift_by_budget(9)
    assert not lback_dq.no_lift_by_budget(11)
    assert "5" in lback_dq.no_lift_by_budget(10) and "10" in lback_dq.no_lift_by_budget(10)


def test_the_two_worlds_combine_by_column_name_and_the_test_world_moves_to_world_1(tmp_path):
    train = sampled(tmp_path / "train")
    test = sampled(tmp_path / "test", object_columns=("ObjectType", "Location"))
    out = lback_dq.combined_data(train, test, tmp_path / "both")
    lines = (out / "Object.csv").read_text().splitlines()
    assert lines[0] == "id,Location,ObjectType"
    assert lines[3:] == ["1:o1,1:r1,Tracked", "1:o2,1:r1,Wheeled"]
    assert (out / "Object_TimeStep.csv").read_text().splitlines()[-1] == "1:o2|1:T0,1:o2,1:T0,Slow"


def test_a_given_value_written_as_a_column_is_no_id_and_stays(tmp_path):
    train, test = sampled(tmp_path / "train"), sampled(tmp_path / "test")
    for f in (train, test):
        (f / "Region.csv").write_text("id,Weather,isFinished\n0:r1,Cloudy,true\n")
    out = lback_dq.combined_data(train, test, tmp_path / "both")
    assert (out / "Region.csv").read_text().splitlines()[-1] == "1:r1,Cloudy,true"


def test_evaluate_scores_the_reference_the_learned_model_and_extra_systems(tmp_path):
    folder = tmp_path / "w"
    train = train_run(folder / "train")
    sampled(folder / "test" / "data")
    calls = []

    def engine(model, call):
        calls.append((model.name, call))
        n = len(call["queries"])
        learned = model.name == "learned.ubf"
        states = ["Object_TimeStep__Speed_s0", "Object_TimeStep__Speed_s1"] if learned else ["Fast", "Slow"]
        return {"answers": [{"states": states, "marginals": [0.9 - 0.8 * i, 0.1 + 0.8 * i]} for i in range(n)]}

    q = usefulness.DecisionQuery("Speed", "Fast")
    rows = lback_dq.evaluate(train, folder / "test" / "data", POP, [q], engine, 7, {"ONE": lambda q, t: [0.5] * len(t)})
    assert [c[0] for c in calls] == ["original.ubf", "learned.ubf"]
    (row,) = rows
    assert row.n_instances == 2 and row.mode_family
    assert set(row.result.systems) == {"learned", "ONE", "reference"}
    assert row.result.no_lift  # budget 2 of 2 instances
    assert all(s.lift_recovered is None for s in row.result.systems.values())


def test_the_listed_queries_are_the_records():
    record = (Path(__file__).parents[1] / "docs" / "l-back" / "run-record.md").read_text()
    for queries in lback_dq.LISTED.values():
        for target, state, known in queries:
            assert f"`{target}" in record and state in record
            for k in known:
                assert f"`{k}`" in record, k
    (vi,) = lback_dq.LISTED["vehicle-identification"]
    assert "Speed" not in vi[2] and {"ImageTypeReport", "MTI"} <= set(vi[2])  # the research lead's corrected rule


def test_the_report_labels_every_number_and_keeps_smoke_and_mode_apart(tmp_path):
    def world(item, counted, mode):
        r = {"no_lift": "", "systems": {"learned": {"precision": 0.5, "lift_recovered": 0.4, "log_loss": 0.3}}}
        return {
            "world": {"model": "fraud-v04", "scale": 3 if counted else 1, "item": item, "counted": counted},
            "learner": {
                "setting": "A0",
                "templates_outside_the_order": ["Procurement.isProcurementFinished"],
                "commit": "c34e",
                "interpreter": "3.11.9 macOS",
                "uv_lock_sha256": "ab12",
            },
            "repair_effort": {"distance": 4, "reference_size": 11, "effort_saved": 0.636},
            "arcs_from_outside_the_order": ["Procurement.hasValue <- Procurement.isProcurementFinished"]
            if item
            else [],
            "decision_quality": [
                {
                    "query": {"target": "t", "state": "s", "origin": "mechanical"},
                    "n_instances": 30,
                    "mode_family": mode,
                    "findings_left_out": 2,
                    "log_loss_detail": {"learned": {"infinite_rows": 1, "finite_mean": 0.25}},
                    "notes": [],
                    "result": r,
                }
            ],
        }

    for i, w in enumerate([world(0, True, False), world(1, True, True), world(0, False, False)]):
        d = tmp_path / "worlds" / f"w{i}"
        d.mkdir(parents=True)
        (d / "measures.json").write_text(json.dumps(w))
    text = lback_run.render_report(tmp_path)
    assert "**Learn-back (demonstration).**" in text
    assert "## fraud-v04, x3, A0\n" in text and "## fraud-v04, x1, A0 (smoke, not counted)" in text
    assert "| t = s | mechanical | MODE in 1 of 2 | 30 | 0 of 2 | 2 of 2: 0.500 / 0.400 / 0.300 |" in text
    assert text.index("x3, A0\n") < text.index("smoke, not counted")
    assert "placed first, no parents): Procurement.isProcurementFinished." in text
    assert "- item 1: arcs drawn from them (extra arcs in the repair distance): Procurement.hasValue <-" in text
    assert "- item 0: arcs drawn from them (extra arcs in the repair distance): none" in text
    assert "| t = s | mechanical | 4 / 0 | 2 / 0.250 (finite) |" in text
    assert "Learner `c34e`; interpreter 3.11.9 macOS; `uv.lock` sha256 `ab12`." in text
    assert "computed later on the same stored worlds" in text and "at least as good by the score" in text


def test_the_report_shows_worlds_answered_not_answered_and_the_infinite_rows_before_and_after(tmp_path):
    """Amendment 4 in the report: answered worlds per system, "not answered", the not-exported findings apart, the
    infinite rows the earlier reading gave, the evaluation's commit, settings with identical tables, and the legends."""

    def world(item, setting, answered):
        systems = {"ONE": {"precision": 0.2, "lift_recovered": None, "log_loss": 0.5}}
        if answered:
            systems["reference"] = {"precision": 1.0, "lift_recovered": 1.0, "log_loss": 0.1}
        dq = {
            "query": {"target": "t", "state": "s", "origin": "mechanical"},
            "n_instances": 6,
            "mode_family": False,
            "findings_left_out": 1,
            "findings_not_exported": 3,
            "not_answered": {"learned": "not answered (family not exported)"}
            | ({} if answered else {"reference": "not answered (evidence of probability 0 in float32)"}),
            "off_sum": {"reference": 1} if answered else {},
            "infinite_before_amendment_4": {} if answered else {"reference": 5},
            "log_loss_detail": {"ONE": {"infinite_rows": 0, "finite_mean": 0.5}}
            | ({"reference": {"infinite_rows": 0, "finite_mean": 0.1}} if answered else {}),
            "notes": [],
            "result": {"no_lift": "" if answered else "the engine cannot compute the reference", "systems": systems},
        }
        return {
            "world": {"model": "fraud-v04", "scale": 3, "item": item, "counted": True},
            "learner": {"setting": setting, "commit": "c34e", "interpreter": "3.11", "uv_lock_sha256": "ab"},
            "evaluation": {"commit": "e4e4", "dirty": False, "amendment": 4},
            "repair_effort": {},
            "decision_quality": [dq],
        }

    for setting in ("A0", "G-large"):
        for item, answered in ((0, True), (1, False)):
            d = tmp_path / "worlds" / f"{setting}-{item}"
            d.mkdir(parents=True)
            (d / "measures.json").write_text(json.dumps(world(item, setting, answered)))
    text = lback_run.render_report(tmp_path)
    assert "| 2 of 2: 0.200 / - / 0.500 | 0 of 2: not answered | 1 of 2: 1.000 / 1.000 / 0.100 |" in text
    assert "| t = s | mechanical | 2 / 6 | 0 / 0.500 (finite) | not answered | 0 / 0.100 (finite) |" in text
    assert (
        "| t = s | mechanical | reference | not answered (evidence of probability 0 in float32): 1 of 2 | 1 | 0 | 5 / 0 |"
        in text
    )
    assert "| t = s | mechanical | learned | not answered (family not exported): 2 of 2 | 0 | 0 | 0 / 0 |" in text
    assert "Evaluated at `e4e4`, under amendment 4 of the record." in text
    assert "- fraud-v04, x3: the decision-quality tables of A0 and G-large are identical, world by world." in text
    assert "**Lift** (lift recovered) =" in text and "unstable" in text
    assert (
        "MODE is not exported yet" in text
        and "it says nothing about the structure it learned" in text
        and "CELL_CAP_EXCEEDED" in text
    )


def test_reevaluate_keeps_the_counted_measures_and_measures_every_stored_world_again(tmp_path, monkeypatch):
    for tag in ("fraud-v04-x3-0-A0", "fraud-v04-x3-1-A0"):
        train = tmp_path / "worlds" / tag / "train"
        train.mkdir(parents=True)
        (train / "run.json").write_text(json.dumps({"lback": {"model": "fraud-v04"}}))
        (train.parent / "measures.json").write_text('{"counted": true}')
    (tmp_path / "queries").mkdir()
    (tmp_path / "queries" / "fraud-v04.json").write_text(json.dumps({"queries": []}))
    seen = []

    def measure(folder, fixed, classpath, java, extra):
        seen.append(folder.name)
        (folder / "measures.json").write_text('{"amendment": 5}')

    monkeypatch.setattr(lback_run, "measure_world", measure)
    lback_run.reevaluate(tmp_path)
    lback_run.reevaluate(tmp_path)  # a second run keeps the first copy of the counted measures
    assert seen == ["fraud-v04-x3-0-A0", "fraud-v04-x3-1-A0"] * 2
    for tag in ("fraud-v04-x3-0-A0", "fraud-v04-x3-1-A0"):
        kept = tmp_path / "worlds" / tag / lback_run.BEFORE
        assert json.loads(kept.read_text()) == {"counted": True}


def test_the_log_loss_detail_counts_infinite_rows_and_means_the_finite_ones():
    d = lback_dq.log_loss_detail([0.0, 0.5, 1.0], [True, True, True])
    assert d["infinite_rows"] == 1
    assert d["finite_mean"] == pytest.approx((0.6931471805599453 + 0.0) / 2)
    assert lback_dq.log_loss_detail([1.0], [False]) == {"infinite_rows": 1, "finite_mean": None}


def test_evaluate_records_findings_left_out_and_the_log_loss_detail_per_system(tmp_path):
    folder = tmp_path / "w"
    train = train_run(folder / "train")
    data = sampled(folder / "test" / "data")
    (data / "Region.csv").write_text("id,Weather\n0:r1,Clear\n")  # a state training never drew

    def engine(model, call):
        learned = model.name == "learned.ubf"
        states = ["Object_TimeStep__Speed_s0", "Object_TimeStep__Speed_s1"] if learned else ["Fast", "Slow"]
        return {"answers": [{"states": states, "marginals": [0.0, 1.0]} for _ in call["queries"]]}

    (row,) = lback_dq.evaluate(train, data, POP, [usefulness.DecisionQuery("Speed", "Fast")], engine, 7)
    assert row.findings_left_out == 1
    assert row.log_loss_detail["learned"] == {"infinite_rows": 1, "finite_mean": 0.0}  # o1 is Fast, given 0
    assert row.log_loss_detail["reference"]["infinite_rows"] == 1


def test_arcs_from_templates_outside_the_order_are_listed(tmp_path):
    train = train_run(tmp_path / "train")
    assert lback_run.arcs_from_outside(train, ["Object.ObjectType"]) == ["Object_TimeStep.Speed <- Object.ObjectType"]
    assert lback_run.arcs_from_outside(train, []) == []


def test_one_fits_on_training_rows_only_and_records_its_slots(tmp_path):
    folder = tmp_path / "w"
    sampled(folder / "train" / "data")
    sampled(folder / "test" / "data", speeds=("Slow", "Fast"))
    one = lback_dq.one_system(folder / "train", folder / "test" / "data", folder / "one", 3, POP)
    q = usefulness.DecisionQuery("Speed", "Fast")
    p = one(q, [("o1", "T0"), ("o2", "T0")])
    assert len(p) == 2 and all(0.0 < x < 1.0 for x in p)
    slots = one.slots["mechanical:Speed=Fast"]
    assert slots["candidates"] and set(slots["chosen"]) <= set(slots["candidates"])
    assert not any("Speed" in c for c in slots["candidates"])  # the target is no candidate
    # the test world's own target values never enter the fit: flipping them leaves ONE's answer unchanged
    sampled(tmp_path / "w2" / "train" / "data")
    sampled(tmp_path / "w2" / "test" / "data", speeds=("Fast", "Slow"))
    other = lback_dq.one_system(tmp_path / "w2" / "train", tmp_path / "w2" / "test" / "data", tmp_path / "o2", 3, POP)
    assert other(q, [("o1", "T0"), ("o2", "T0")]) == p


def _rows():
    src = [
        {"id": "0:o1|0:T0", "Object": "0:o1", "TimeStep": "0:T0", "Speed": "Fast"},
        {"id": "1:o1|1:T0", "Object": "1:o1", "TimeStep": "1:T0", "Speed": "Slow"},
        {"id": "1:o2|1:T0", "Object": "1:o2", "TimeStep": "1:T0", "Speed": "Fast"},
    ]
    cols = {c: [r[c] for r in src] for c in ("Object", "TimeStep", "Speed")}
    return src, cols, [("o1", "T0"), ("o2", "T0")]


def test_check_rows_ties_each_imported_row_to_its_source_row():
    src, imported, targets = _rows()
    tr, te = lback_dq.check_rows(src, "Speed", imported, targets, entity_table=False)
    assert tr.tolist() == [0] and te.tolist() == [1, 2]
    ents = [{"id": "0:o1", "ObjectType": "a"}, {"id": "1:o9", "ObjectType": "b"}]
    cols = {"ObjectType": ["a", "b"]}
    assert lback_dq.check_rows(ents, "ObjectType", cols, [("o9",)], entity_table=True)[1].tolist() == [1]


def test_check_rows_fails_on_a_reordered_import():
    src, imported, targets = _rows()
    with pytest.raises(ValueError, match="imported row 0"):
        lback_dq.check_rows(src, "Speed", {**imported, "Speed": ["Slow", "Fast", "Fast"]}, targets, entity_table=False)


def test_check_rows_fails_on_a_row_count_other_targets_or_a_third_world():
    src, imported, targets = _rows()
    with pytest.raises(ValueError, match="2 imported rows for 3"):
        lback_dq.check_rows(src, "Speed", {k: v[:2] for k, v in imported.items()}, targets, entity_table=False)
    with pytest.raises(ValueError, match="not the target's instances"):
        lback_dq.check_rows(src, "Speed", imported, targets[::-1], entity_table=False)
    src[0]["id"] = "2:o1|2:T0"
    with pytest.raises(ValueError, match="worlds other than"):
        lback_dq.check_rows(src, "Speed", imported, targets, entity_table=False)


def test_check_rows_catches_two_rows_with_the_same_target_swapped_across_the_split():
    """Rows 0 (training) and 2 (test) both have Speed = Fast: a check of the target alone passes the swap; the other
    columns (the foreign keys to the object and the time step) catch it."""
    src, imported, targets = _rows()
    swapped = {c: [v[2], v[1], v[0]] for c, v in imported.items()}
    assert swapped["Speed"] == imported["Speed"]  # the target alone cannot see it
    with pytest.raises(ValueError, match="imported row 0"):
        lback_dq.check_rows(src, "Speed", swapped, targets, entity_table=False)


def test_a_failed_reference_call_is_noted_on_its_row(tmp_path):
    folder = tmp_path / "w"
    train = train_run(folder / "train")
    data = sampled(folder / "test" / "data")

    def engine(model, call):
        if model.name == "original.ubf":
            return {"error": {"code": "SSBN_FAILED", "message": "x"}}
        return {"answers": [{"states": ["Object_TimeStep__Speed_s0"], "marginals": [1.0]} for _ in call["queries"]]}

    (row,) = lback_dq.evaluate(train, data, POP, [usefulness.DecisionQuery("Speed", "Fast")], engine, 7)
    assert any("reference's call failed" in n and "SSBN_FAILED" in n for n in row.notes)
    assert row.result.no_lift == "the engine cannot compute the reference"


# --- amendment 4 (found after the counted results were seen) ----------------------------------------------------------


def _not_exported(train: Path, attr: str = "Object_TimeStep.Speed") -> Path:
    """The export report of a run whose exporter did not write ``attr``'s family (as Vehicle Identification's Speed)."""
    report = {"families": {attr: {"reason": "aggregator MODE (not exported yet)", "fidelity": "not_exported"}}}
    (train / "learned" / "export-report.json").write_text(json.dumps(report))
    return train


def test_vanished_marginals_are_not_answered_and_other_sums_are_flagged():
    zero = {
        "answers": [{"states": ["a", "b"], "marginals": [0.0, 0.0]}, {"states": ["a", "b"], "marginals": [0.4, 0.6]}]
    }
    got = lback_dq.read_answers(zero, "a")
    assert got.probabilities is None and got.not_answered == lback_dq.NOT_ANSWERED_ZERO  # one vanished: the whole call
    off = {
        "answers": [
            {"states": ["a", "b"], "marginals": [0.3, 0.7 + 1e-5]},
            {"states": ["a", "b"], "marginals": [0.5, 0.5]},
        ]
    }
    got = lback_dq.read_answers(off, "a")
    assert got.probabilities == [0.3, 0.5] and got.off_sum == 1 and not got.not_answered  # flagged, kept
    assert lback_dq.read_answers({"error": {"code": "X"}}, "a") == lback_dq.Answers(None)


def test_the_not_answered_rule_is_the_same_for_the_reference_and_the_learned_model(tmp_path):
    """Before amendment 4 the zeros were read as probabilities: infinite log-loss where the state happened (o1 is Fast),
    0 elsewhere. Now neither model gets a score on that world, the rows that reading made infinite are kept, and with
    no reference answer no system gets a lift."""
    folder = tmp_path / "w"
    train = train_run(folder / "train")
    data = sampled(folder / "test" / "data")

    def engine(model, call):
        learned = model.name == "learned.ubf"
        states = ["Object_TimeStep__Speed_s0", "Object_TimeStep__Speed_s1"] if learned else ["Fast", "Slow"]
        return {"answers": [{"states": states, "marginals": [0.0, 0.0]} for _ in call["queries"]]}

    one = {"ONE": lambda q, t: [0.5] * len(t)}
    (row,) = lback_dq.evaluate(train, data, POP, [usefulness.DecisionQuery("Speed", "Fast")], engine, 7, one)
    assert row.not_answered == {"reference": lback_dq.NOT_ANSWERED_ZERO, "learned": lback_dq.NOT_ANSWERED_ZERO}
    assert set(row.result.systems) == {"ONE"} and set(row.log_loss_detail) == {"ONE"}
    assert row.infinite_before_amendment_4 == {"reference": 1, "learned": 1}
    assert row.result.no_lift == "the engine cannot compute the reference"


def test_the_engines_refusals_are_not_answered_and_float64_answers_are_counted(tmp_path):
    """Since #2731 and #2792 the engine refuses itself (IMPOSSIBLE_EVIDENCE, EVIDENCE_UNDERFLOW) or answers from its
    double-precision pass, marked "precision": "float64" (the TL's ruling on #2812). Refusals are not answered, each with
    its reason (since #2926 EVIDENCE_UNDERFLOW says the engine's check could not run, amendment 5), with no infinite rows "before" (nothing was read as a probability); float64 answers count."""
    for code, why in (
        ("IMPOSSIBLE_EVIDENCE", lback_dq.NOT_ANSWERED_IMPOSSIBLE),
        ("EVIDENCE_UNDERFLOW", lback_dq.NOT_ANSWERED_UNCHECKED),
    ):
        got = lback_dq.read_answers({"error": {"code": code, "message": "x"}}, "a")
        assert got == lback_dq.Answers(None, why)
    assert lback_dq.read_answers({"error": {"code": "CELL_CAP_EXCEEDED"}}, "a").not_answered == ""  # a failed call
    answer = {
        "answers": [
            {"states": ["a", "b"], "marginals": [1.0, 0.0], "precision": "float64"},
            {"states": ["a", "b"], "marginals": [0.4, 0.6], "precision": "float32"},
            {"states": ["a", "b"], "marginals": [0.5, 0.5]},  # an engine before #2792 writes no precision
        ]
    }
    got = lback_dq.read_answers(answer, "a")
    assert got.probabilities == [1.0, 0.4, 0.5] and got.float64 == 1 and not got.not_answered

    folder = tmp_path / "w"
    train = train_run(folder / "train")
    data = sampled(folder / "test" / "data")

    def engine(model, call):
        if model.name == "original.ubf":
            return {"error": {"code": "EVIDENCE_UNDERFLOW", "message": "x"}}
        states = ["Object_TimeStep__Speed_s0", "Object_TimeStep__Speed_s1"]
        return {
            "answers": [{"states": states, "marginals": [0.6, 0.4], "precision": "float64"} for _ in call["queries"]]
        }

    (row,) = lback_dq.evaluate(train, data, POP, [usefulness.DecisionQuery("Speed", "Fast")], engine, 7)
    assert row.not_answered == {"reference": lback_dq.NOT_ANSWERED_UNCHECKED}
    assert row.answers["reference"] == {"error": "EVIDENCE_UNDERFLOW"}
    assert row.answers["learned"]["answers"][0]["marginals"] == [0.6, 0.4]
    assert row.infinite_before_amendment_4 == {}
    assert row.float64 == {"learned": 2}
    assert set(row.result.systems) == {"learned"} and row.result.no_lift == "the engine cannot compute the reference"


def test_findings_of_a_family_not_exported_are_left_out_and_counted_apart(tmp_path):
    folder = sampled(tmp_path / "d")
    (folder / "Region.csv").write_text("id,Weather\n0:r1,Clear\n")  # never drawn in training
    w = lback_dq.read_world(folder, POP)
    names = lback_dq.LearnedNames.read(_not_exported(train_run(tmp_path / "train"), "Object.ObjectType"), POP)
    assert names.not_exported == {"Object.ObjectType": "aggregator MODE (not exported yet)"}
    call, _, dropped = lback_dq.learned_call(w, names, "Speed", {"ObjectType", "Weather"})
    assert dropped == lback_dq.LeftOut(never_drawn=1, not_exported=2)  # two objects' ObjectType
    assert not any(x["node"] == "Object__ObjectType" for x in call["findings"])
    with pytest.raises(ValueError, match="did not write"):
        lback_dq.learned_call(w, names, "ObjectType", {"Speed"})


def test_a_target_whose_family_was_not_exported_is_not_answered_for_the_learned_model(tmp_path):
    folder = tmp_path / "w"
    train = _not_exported(train_run(folder / "train"))
    data = sampled(folder / "test" / "data")
    models = []

    def engine(model, call):
        models.append(model.name)
        return {"answers": [{"states": ["Fast", "Slow"], "marginals": [0.9, 0.1]} for _ in call["queries"]]}

    (row,) = lback_dq.evaluate(train, data, POP, [usefulness.DecisionQuery("Speed", "Fast")], engine, 7)
    assert models == ["original.ubf"]  # the learned model is not asked
    assert row.not_answered == {"learned": lback_dq.NOT_ANSWERED_NOT_EXPORTED}
    assert set(row.result.systems) == {"reference"}
    assert any("aggregator MODE (not exported yet)" in n for n in row.notes)


def test_the_environment_records_the_interpreter_and_the_lock_hash():
    import sys

    env = lback_run.environment(sys.executable)
    assert env["interpreter"].split()[0] == sys.version.split()[0]
    lock = Path(__file__).parents[1] / "uv.lock"
    if lock.is_file():
        import hashlib

        assert env["uv_lock_sha256"] == hashlib.sha256(lock.read_bytes()).hexdigest()


def test_the_report_pairs_the_systems_on_the_worlds_the_learned_model_answered(tmp_path):
    """The research lead's read of #2791: the learned model answers only where it did not choose MODE, so its worlds
    are chosen by its own output. A paired table gives every system's means over the worlds the learned model and the
    others all answered, labelled as a descriptive presentation added after amendment 4; nothing when it answered all."""

    def world(item, learned):
        systems = {
            "ONE": {"precision": 0.1 * (item + 1), "lift_recovered": 0.5, "log_loss": 0.5},
            "reference": {"precision": 1.0, "lift_recovered": 1.0, "log_loss": 0.1},
        }
        if learned:
            systems["learned"] = {"precision": 0.6, "lift_recovered": 0.8, "log_loss": 0.3}
        dq = {
            "query": {"target": "t", "state": "s", "origin": "mechanical"},
            "n_instances": 6,
            "mode_family": False,
            "not_answered": {} if learned else {"learned": "not answered (family not exported)"},
            "log_loss_detail": {},
            "notes": [],
            "result": {"no_lift": "", "systems": systems},
        }
        return {
            "world": {"model": "vehicle-identification", "scale": 10, "item": item, "counted": True},
            "learner": {"setting": "A0", "commit": "c", "interpreter": "3.11", "uv_lock_sha256": "ab"},
            "repair_effort": {},
            "decision_quality": [dq],
        }

    for item, learned in ((0, True), (1, False), (2, False)):
        d = tmp_path / "worlds" / f"w{item}"
        d.mkdir(parents=True)
        (d / "measures.json").write_text(json.dumps(world(item, learned)))
    text = lback_run.render_report(tmp_path)
    assert lback_run.PAIRED_LABEL in text
    # ONE's mean over all 3 worlds is 0.200; paired on the learned model's one world it is 0.100
    assert "| 3 of 3: 0.200 / 0.500 / 0.500 | 1 of 3: 0.600 / 0.800 / 0.300 |" in text
    assert (
        "| t = s | mechanical | 1 of 3 | 0.100 / 0.500 / 0.500 | 0.600 / 0.800 / 0.300 | 1.000 / 1.000 / 0.100 |"
        in text
    )

    for item in (1, 2):
        (tmp_path / "worlds" / f"w{item}" / "measures.json").write_text(json.dumps(world(item, True)))
    assert lback_run.PAIRED_LABEL not in lback_run.render_report(tmp_path)


# --- amendment 5 (two engines on the same worlds) ---------------------------------------------------------------------


def _answer(*p):
    return {"states": ["a", "b", "c"][: len(p)], "marginals": list(p)}


def test_an_answer_moved_when_any_state_changed_by_more_than_the_tolerance():
    old = {"answers": [_answer(0.5, 0.5), _answer(0.2, 0.3, 0.5), _answer(1.0, 0.0)]}
    new = {"answers": [_answer(0.500009, 0.499991), _answer(0.2, 0.29, 0.51), _answer(0.0, 1.0)]}
    got = lback_run.compare_answers(old, new)
    assert (got["both"], got["moved"], got["largest"]) == (3, 2, 1.0)
    assert (got["gained"], got["lost"], got["neither"]) == (0, 0, 0)
    vanished, refused = {"answers": [_answer(0.0, 0.0)]}, {"error": "EVIDENCE_UNDERFLOW"}
    for a, b, which in ((vanished, new, "gained"), (old, refused, "lost"), (vanished, refused, "neither")):
        got = lback_run.compare_answers(a, b)
        assert got[which] == 1 and got["both"] == got["moved"] == 0
        assert got["gained"] + got["lost"] + got["neither"] == 1
    # a number that is not finite on one side is a move, wherever the state stands, and never the largest change
    nan = float("nan")
    for x, y in (
        ((0.0, nan), (0.9, 0.1)),
        ((nan, 0.0), (0.1, 0.9)),
        ((nan, 0.9), (0.1, 0.9)),
        ((0.1, 0.9), (0.1, nan)),
    ):
        got = lback_run.compare_answers({"answers": [_answer(*x)]}, {"answers": [_answer(*y)]})
        assert (got["both"], got["moved"], got["not_finite"]) == (1, 1, 1), (x, y)
        assert got["largest"] == (0.9 if 0.0 in x else 0.0)
    got = lback_run.compare_answers({"answers": [_answer(nan, 0.9)]}, {"answers": [_answer(nan, 0.9)]})
    assert (got["moved"], got["not_finite"], got["largest"]) == (
        0,
        1,
        0.0,
    )  # the same on both sides: counted, not moved
    with pytest.raises(ValueError, match="different states"):
        lback_run.compare_answers({"answers": [_answer(1.0)]}, {"answers": [_answer(0.5, 0.5)]})


def test_the_class_path_hash_tells_two_builds_apart(tmp_path):
    for name, code in (("a", b"1"), ("b", b"1"), ("c", b"2")):
        (tmp_path / name / "p").mkdir(parents=True)
        (tmp_path / name / "p" / "X.class").write_bytes(code)
    (tmp_path / "lib.jar").write_bytes(b"jar")
    a, b, c = (lback_run.classpath_sha256(f"{tmp_path / n}{os.pathsep}{tmp_path / 'lib.jar'}") for n in "abc")
    assert a == b != c


#: The evaluation's code in these tests: a clean commit, whatever the checkout they run in.
CODE = {"commit": "c0de", "dirty": False, "amendment": 5}


def _evaluated(root, monkeypatch, commit, reference, published=None, learned=0.6, setting="A0"):
    """One stored world of ``root`` evaluated through :func:`lback_run.reevaluate` with an engine that answers ``reference``
    for the original and ``learned`` for the learned model; with ``published``, the scores that world had before."""
    folder = root / "worlds" / f"vi-0-{setting}"
    train_run(folder / "train")
    record = {"lback": {"model": "vi", "scale": 10, "item": 0, "counted": True, "seeds": {"test": 7}}}
    record["learner"] = {"setting": setting, "commit": "c34e", "interpreter": "3.11", "uv_lock_sha256": "ab"}
    (folder / "train" / "run.json").write_text(json.dumps(record))
    (folder / "train" / "report.json").write_text(json.dumps({"structure": {}}))
    sampled(folder / "test" / "data")
    (folder / "test.population.json").write_text(json.dumps(POP))
    if published is not None:
        (folder / "measures.json").write_text(json.dumps(published))
    (root / "queries").mkdir(exist_ok=True)
    q = {"target": "Speed", "state": "Fast", "known": None, "origin": "mechanical"}
    (root / "queries" / "vi.json").write_text(json.dumps({"queries": [q]}))
    (root / "engine.class").write_text(commit)

    def runner(classpath, java):
        def engine(model, call):
            if model.name == "original.ubf":
                return reference
            states = ["Object_TimeStep__Speed_s0", "Object_TimeStep__Speed_s1"]
            return {"answers": [{"states": states, "marginals": [learned, 1 - learned]} for _ in call["queries"]]}

        return engine

    monkeypatch.setattr(lback_run, "evaluation_source", lambda: dict(CODE))
    monkeypatch.setattr(lback_dq, "engine_runner", runner)
    monkeypatch.setattr(
        lback_dq, "one_system", lambda *_: lambda q, targets: [0.5] * len(targets)
    )  # no training data here
    lback_run.reevaluate(root, str(root / "engine.class"), engine_commit=commit)
    return json.loads((folder / "measures.json").read_text())


def _reference(*p):
    return {"answers": [{"states": ["Fast", "Slow"], "marginals": [x, 1 - x]} for x in p]}


def test_the_comparison_shows_both_engines_and_refuses_an_old_one_that_does_not_reproduce(tmp_path, monkeypatch):
    published = _evaluated(tmp_path / "published", monkeypatch, "old", _reference(0.9, 0.2))
    _evaluated(tmp_path / "old", monkeypatch, "old", _reference(0.9, 0.2), published)
    _evaluated(tmp_path / "new", monkeypatch, "new", _reference(0.4, 0.2), published)
    assert json.loads((tmp_path / "new" / "worlds" / "vi-0-A0" / lback_run.BEFORE).read_text()) == published
    text = lback_run.render_comparison(tmp_path / "old", tmp_path / "new")
    assert "| reference | vi, x10 | all | 2 | 1 | 5.0e-01 | 0 | 0 | 0 | 0 |" in text
    assert "| learned | vi, x10 | A0 | 2 | 0 | 0.0e+00 | 0 | 0 | 0 | 0 |" in text
    rows = [x for x in text.splitlines() if x.startswith("| Speed = Fast | mechanical |")]
    assert [r.split(" | ")[2] for r in rows if "| **no** |" in r] == ["reference"]
    assert "STOP" not in text and "Over the worlds both engines answered" not in text
    assert "- old: `old`; class path sha256 `" in text and "- new: `new`; class path sha256 `" in text
    assert "Engine at `new`; class path sha256 `" in lback_run.render_report(tmp_path / "new")
    with pytest.raises(ValueError, match="does not reproduce the published scores: vi-0-A0: Speed = Fast"):
        lback_run.render_comparison(tmp_path / "new", tmp_path / "old")


def test_a_learned_answer_that_moved_says_stop_and_one_not_checked_does_not(tmp_path, monkeypatch):
    published = _evaluated(tmp_path / "published", monkeypatch, "old", _reference(0.9, 0.2))
    _evaluated(tmp_path / "old", monkeypatch, "old", _reference(0.9, 0.2), published)
    _evaluated(tmp_path / "moved", monkeypatch, "new", _reference(0.9, 0.2), published, learned=0.7)
    text = lback_run.render_comparison(tmp_path / "old", tmp_path / "moved")
    assert "STOP (amendment 5, item 7): 2 of the learned model's answers moved." in text.splitlines()[2]
    # the reference refused: a call only the old engine answered, no move, and no stop
    refused = {"error": {"code": "EVIDENCE_UNDERFLOW", "message": "x"}}
    _evaluated(tmp_path / "refused", monkeypatch, "new", refused, published)
    text = lback_run.render_comparison(tmp_path / "old", tmp_path / "refused")
    assert "| reference | vi, x10 | all | 0 | 0 | 0.0e+00 | 0 | 0 | 1 | 0 |" in text and "STOP" not in text
    assert "| Speed = Fast | mechanical | reference | 0 / 0 | - / - / - | - / - / - |" in text


def test_the_references_answers_are_counted_once_over_the_settings(tmp_path, monkeypatch):
    for root, p in (("old", 0.9), ("new", 0.4)):
        for setting in ("A0", "G-large"):
            _evaluated(
                tmp_path / "published" / root / setting, monkeypatch, root, _reference(0.9, 0.2), setting=setting
            )
            world = tmp_path / "published" / root / setting / "worlds" / f"vi-0-{setting}"
            before = json.loads((world / "measures.json").read_text())
            one = _evaluated(tmp_path / root / setting, monkeypatch, root, _reference(p, 0.2), before, setting=setting)
            assert one["learner"]["setting"] == setting
            both = tmp_path / f"{root}-both"
            (both / "worlds").mkdir(parents=True, exist_ok=True)
            (tmp_path / root / setting / "worlds" / f"vi-0-{setting}").rename(both / "worlds" / f"vi-0-{setting}")
            # the two folders' class paths are the same file by content, so one engine.json fits both worlds
            (both / "engine.json").write_text((tmp_path / root / setting / "engine.json").read_text())
    text = lback_run.render_comparison(tmp_path / "old-both", tmp_path / "new-both")
    counted = [x for x in text.splitlines() if x.startswith("| reference | vi")]
    assert counted == ["| reference | vi, x10 | all | 2 | 1 | 5.0e-01 | 0 | 0 | 0 | 0 |"]
    # test worlds that are not the same are refused, not counted once
    f = tmp_path / "new-both" / "worlds" / "vi-0-G-large" / "answers.json"
    rows = json.loads(f.read_text())
    rows[0]["reference"]["answers"][0]["marginals"] = [0.3, 0.7]
    f.write_text(json.dumps(rows))
    with pytest.raises(ValueError, match="differ between the settings"):
        lback_run.render_comparison(tmp_path / "old-both", tmp_path / "new-both")


def test_the_means_over_the_worlds_both_engines_answered():
    def d(precision=None, lift=None):
        one = {} if precision is None else {"r": {"precision": precision, "lift_recovered": lift, "log_loss": 0.5}}
        return {"result": {"systems": one}}

    old, new = [d(0.9, 1.0), d(0.5, 0.2), d()], [d(0.7, 0.6), d(), d(0.1, 0.1)]
    assert lback_run._common_cells(old, new, "r") == ("1 / 1", "0.900 / 1.000 / 0.500", "0.700 / 0.600 / 0.500")
    assert lback_run._common_cells(old, old, "r") is None
    # the same worlds answered, but a lift on different ones (the reference answered one more)
    assert lback_run._common_cells([d(0.9, 1.0), d(0.5)], [d(0.9, 1.0), d(0.5, 0.2)], "r") == (
        "2 / 1",
        "0.700 / 1.000 / 0.500",
        "0.700 / 1.000 / 0.500",
    )


def test_a_run_that_stopped_leaves_no_answers_under_the_new_engines_name(tmp_path, monkeypatch):
    """The reviewer's case: an evaluated folder copied, and the next engine's run stopped in its first world."""
    import shutil

    published = _evaluated(tmp_path / "published", monkeypatch, "old", _reference(0.9, 0.2))
    _evaluated(tmp_path / "old", monkeypatch, "old", _reference(0.9, 0.2), published)
    old, new = tmp_path / "old", tmp_path / "new"
    shutil.copytree(old, new)
    (new / "engine.class").write_text("new")
    measure = lback_run.measure_world

    def stops(*_):
        raise KeyboardInterrupt

    monkeypatch.setattr(lback_run, "measure_world", stops)
    with pytest.raises(KeyboardInterrupt):
        lback_run.reevaluate(new, str(new / "engine.class"), engine_commit="new")
    for refuses in (lambda: lback_run.render_comparison(old, new), lambda: lback_run.render_report(new)):
        with pytest.raises(ValueError, match="vi-0-A0 was not evaluated with the engine of .* none on record"):
            refuses()
    # a world that another engine answered is refused by name
    (new / "worlds" / "vi-0-A0" / "engine.json").write_text((old / "engine.json").read_text())
    with pytest.raises(ValueError, match="but with old"):
        lback_run.render_comparison(old, new)
    monkeypatch.setattr(lback_run, "measure_world", measure)
    lback_run.reevaluate(new, str(new / "engine.class"), engine_commit="new")  # the whole run again
    assert "- the evaluation's code, for both: `c0de`" in lback_run.render_comparison(old, new)


def test_the_comparison_refuses_code_it_cannot_name(tmp_path, monkeypatch):
    published = _evaluated(tmp_path / "published", monkeypatch, "old", _reference(0.9, 0.2))
    for code in ({"commit": "c0de", "dirty": True}, {"commit": None, "dirty": None}):
        monkeypatch.setitem(CODE, "commit", code["commit"])
        monkeypatch.setitem(CODE, "dirty", code["dirty"])
        root = tmp_path / str(code["dirty"])
        _evaluated(root / "old", monkeypatch, "old", _reference(0.9, 0.2), published)
        _evaluated(root / "new", monkeypatch, "new", _reference(0.9, 0.2), published)
        with pytest.raises(ValueError, match="does not name its code"):
            lback_run.render_comparison(root / "old", root / "new")
