"""``mebn-learning describe`` (#3024): what there is to learn in a check of the learner, before it runs."""

from __future__ import annotations

import json
from pathlib import Path

import pytest
from prowl_builder import Builder

from mebn_learning import coverage, describe
from mebn_learning.cli import main

REPO = Path(__file__).resolve().parents[3]
MEBN, SAMPLES = REPO / "examples" / "mebn", REPO / "modules" / "unbbayes.learning.mebn" / "samples"
VI, VI_60 = (
    MEBN / "VehicleIdentification" / "VehicleIdentification.ubf",
    SAMPLES / "vehicle-identification-60.population.json",
)
FRAUD = MEBN / "CGU" / "FraudInPublicProcurement-v04.ubf"
FRAUD_POPULATION = SAMPLES / "fraud-in-public-procurement-v04.population.json"


def test_it_says_what_there_is_to_learn_and_which_arcs_cannot_be():
    d = describe.describe(VI)
    assert d["attributes"] == ["GISReport", "ImageTypeReport", "MTI", "ObjectType", "Speed", "TerrainType", "Weather"]
    assert (d["arcs"], d["learnable"]) == (8, 6)
    assert [(a["child"], a["parent"], a["code"]) for a in d["not_learnable"]] == [
        ("MTI", "Speed", "several-chains"),
        ("Speed", "Speed", "own-instances"),
    ]
    assert "things" not in d


def test_the_rows_are_those_of_the_tables_that_the_sampler_writes():
    """The numbers for Fraud are the lines of the files that ``SampleTables`` wrote; test_e2e_java.py compares them again."""
    rows = {t["type"]: (t["many"], t["rows"]) for t in describe.describe(VI, VI_60)["things"]}
    assert rows == {"Region": (10, [10]), "Object": (60, [60, 120]), "Report": (60, [60, 120]), "TimeStep": (2, [2])}
    fraud = {t["type"]: t["rows"] for t in describe.describe(FRAUD, FRAUD_POPULATION)["things"]}
    assert fraud == {"Enterprise": [3, 4], "Person": [4, 12, 16, 4, 3, 2], "Procurement": [2], "PublicAgency": [2]}


def without(tmp_path: Path, population: Path, node: str) -> Path:
    """The population, without what it gives of ``node``."""
    doc = json.loads(population.read_text())
    doc["relations"] = [r for r in doc["relations"] if r["node"] != node]
    (tmp_path / "p.json").write_text(json.dumps(doc))
    return tmp_path / "p.json"


def test_a_variable_that_the_population_gives_as_a_column_is_learned():
    """The learner has a family for ``isProcurementFinished``, which the population gives; a relation is a link or a table of pairs."""
    d = describe.describe(FRAUD, FRAUD_POPULATION)
    assert (len(d["attributes"]), d["arcs"], d["learnable"], d["not_given"]) == (17, 17, 11, [])
    assert "isProcurementFinished" in d["attributes"]
    assert not {"worksFor", "isParticipantIn"} & set(d["attributes"])


def test_a_link_that_the_population_leaves_out_is_drawn_and_links_nothing(tmp_path):
    d = describe.describe(VI, without(tmp_path, VI_60, "ReportedObject"))
    assert d["not_given"] == ["ReportedObject"]
    assert "ReportedObject" in d["attributes"] and len(d["attributes"]) == 8
    assert (d["arcs"], d["learnable"]) == (8, 4)
    assert [(a["child"], a["parent"], a["code"]) for a in d["not_learnable"]] == [
        ("ImageTypeReport", "ObjectType", "no-link"),
        ("ImageTypeReport", "Weather", "no-link"),
        ("MTI", "Speed", "no-link"),  # the time step still ties them, but to the speed of every object
        ("Speed", "Speed", "own-instances"),
    ]
    assert "The population doesn't give ReportedObject" in describe.says(d)


@pytest.mark.parametrize("ubf", sorted(MEBN.rglob("*.ubf")), ids=lambda p: p.stem)
def test_leaving_out_a_relation_never_makes_an_arc_learnable(ubf):
    try:
        owl = describe.owl_of(ubf)
        full = describe.model(owl)
    except describe.InputError:
        pytest.skip("no PR-OWL 1 model")
    stated = {a.label for a in full.stated_arcs}
    for relation in (v for v, x in full.variables.items() if x.rule in ("V2", "V3")):
        less = describe.model(owl, (set(full.variables) - full.relations) | {relation})
        assert {a.label for a in less.stated_arcs} <= stated
        assert [a.label for a in less.counted] == [a.label for a in full.counted]


def test_pairs_that_the_population_leaves_out_are_drawn_for_every_pair(tmp_path):
    d = describe.describe(FRAUD, without(tmp_path, FRAUD_POPULATION, "isParticipantIn"))
    assert d["not_given"] == ["isParticipantIn"] and "isParticipantIn" in d["attributes"]
    assert (d["arcs"], d["learnable"]) == (17, 10)
    assert {t["type"]: t["rows"] for t in d["things"]}["Enterprise"] == [3, 6]  # 3 enterprises x 2 procurements


def test_a_true_pair_listed_twice_is_one_row(tmp_path):
    doc = json.loads(FRAUD_POPULATION.read_text())
    doc["relations"] += [r for r in doc["relations"] if r["node"] == "isParticipantIn"]
    (tmp_path / "p.json").write_text(json.dumps(doc))
    assert (
        describe.describe(FRAUD, tmp_path / "p.json")["things"] == describe.describe(FRAUD, FRAUD_POPULATION)["things"]
    )


def test_every_reason_has_a_code():
    models = [coverage.analyse_file(p) for p in sorted(MEBN.rglob("*.owl"))]
    left = [a for c in models for a in c.arcs if not a.stated]
    assert left and {a.code for a in left} <= set(coverage.REASONS.values())
    b = Builder()
    for n, t in [("a", "A"), ("b", "B")]:
        b.ov("F", n, t)
    b.res("X", "F", ["a"], "cat")
    c = coverage.analyse(coverage.Graph.from_string(b.build()))
    assert [(v.arguments, v.rule) for v in c.variables.values()] == [(["A"], "V1")]


def test_the_command_prints_it_and_gives_it_as_an_event(capsys):
    assert main(["describe", str(VI), "--population", str(VI_60), "--progress", "json"]) == 0
    out, err = capsys.readouterr()
    assert out.startswith("7 attributes to learn.\nThe model has 8 arcs, and the learner can express 6 of them.\n")
    assert "Object: 60, which gives 60 + 120 rows" in out
    events = [json.loads(line) for line in err.splitlines()]
    assert events[1]["detail"] == describe.describe(VI, VI_60)
    assert events[-1] == {"v": 1, "event": "run", "state": "done"}
    assert str(REPO) not in err


@pytest.mark.parametrize(
    ("name", "text", "said"),
    [
        ("x.ubf", None, "no such MTheory file"),
        ("x.owl", "", "must be a .ubf file"),
        ("x.ubf", "nothing", "not a UBF file"),
        ("x.ubf", 'PrOwl="gone.owl"\n', "is missing"),
        ("x.ubf", 'PrOwl="bad.owl"\n', "cannot read the model"),
        ("x.ubf", 'PrOwl="empty.owl"\n', "no resident nodes"),
    ],
)
def test_a_model_that_cannot_be_read_is_refused(tmp_path, capsys, name, text, said):
    (tmp_path / "bad.owl").write_text("<no")
    (tmp_path / "empty.owl").write_text("<a/>")
    if text is not None:
        (tmp_path / name).write_text(text)
    assert main(["describe", str(tmp_path / name)]) == 2
    assert said in capsys.readouterr().err


ONE = {"Object": ["o1"], "Region": ["r1"]}


@pytest.mark.parametrize(
    ("entities", "relations", "said"),
    [
        ({"object": ["o1"]}, [], "no entity type 'object'; it has Object, Region, Report, TimeStep"),
        ({"Object": [1]}, [], "no name in quotes"),
        ({"Object": [""]}, [], "no name in quotes"),
        ({"Object": ["o1"], "Region": ["O1"]}, [], "used twice"),
        (ONE, "x", "must be a list"),
        (ONE, [1], "needs a 'node'"),
        (ONE, [{"node": ["a"], "args": ["o1"], "value": "r1"}], "needs a 'node'"),
        (ONE, [{"node": "Location", "value": "r1"}], "needs a 'node'"),
        (ONE, [{"node": "Location", "args": ["o1"], "value": True}], "in quotes"),
        (ONE, [{"node": "location", "args": ["o1"], "value": "r1"}], "no variable 'location'"),
        (ONE, [{"node": "Location", "args": ["r1"], "value": "r1"}], "entities of Object, in this order"),
        (ONE, [{"node": "Location", "args": ["o1", "o1"], "value": "r1"}], "entities of Object, in this order"),
        (ONE, [{"node": "Location", "args": ["o2"], "value": "r1"}], "entities of Object, in this order"),
        (ONE, [{"node": "Location", "args": ["o1"], "value": "True"}], "must be an entity of Region"),
        (ONE, [{"node": "Location", "args": ["o1"], "value": "true"}], "must be an entity of Region"),
        (ONE, [{"node": "Location", "args": ["o1"], "value": "o1"}], "must be an entity of Region"),
        (ONE, [{"node": "ObjectType", "args": ["o1"], "value": "r1"}], "ObjectType has states, so it is drawn"),
    ],
)
def test_a_population_that_the_sampler_would_refuse_is_refused(tmp_path, capsys, entities, relations, said):
    p = tmp_path / "p.json"
    p.write_text(json.dumps({"entities": entities, "relations": relations}))
    assert main(["describe", str(VI), "--population", str(p)]) == 2
    assert said in capsys.readouterr().err


@pytest.mark.parametrize("value", ["True", "e1", "false"])
def test_a_pair_is_true_or_false_and_not_both(tmp_path, capsys, value):
    doc = json.loads(FRAUD_POPULATION.read_text())
    true = next(r for r in doc["relations"] if r["node"] == "isParticipantIn" and r["value"] == "true")
    doc["relations"].append({**true, "value": value})
    (tmp_path / "p.json").write_text(json.dumps(doc))
    assert main(["describe", str(FRAUD), "--population", str(tmp_path / "p.json")]) == 2
    assert ("given as true too" if value == "false" else "must be true or false") in capsys.readouterr().err


def test_a_type_without_entities_has_nothing_to_learn(tmp_path):
    doc = json.loads(VI_60.read_text())
    doc["entities"]["TimeStep"] = []
    (tmp_path / "p.json").write_text(json.dumps(doc))
    d = describe.describe(VI, tmp_path / "p.json")
    assert d["attributes"] == ["GISReport", "ImageTypeReport", "ObjectType", "TerrainType", "Weather"]
    assert (d["arcs"], d["learnable"]) == (8, 4)
    assert "no-column" in {a["code"] for a in d["not_learnable"]}


def test_a_relation_given_for_only_some_is_named(tmp_path):
    doc = json.loads(VI_60.read_text())
    first = next(r for r in doc["relations"] if r["node"] == "Location")
    doc["relations"].remove(first)
    (tmp_path / "p.json").write_text(json.dumps(doc))
    d = describe.describe(VI, tmp_path / "p.json")
    assert d["partly_given"] == [{"variable": "Location", "given": 59, "of": 60}]
    assert "The population gives Location for 59 of 60 only." in describe.says(d)
    assert describe.describe(VI, VI_60)["partly_given"] == []


def test_a_population_without_relations_draws_them_all(tmp_path):
    p = tmp_path / "p.json"
    for none in ({}, {"relations": None}, {"relations": []}):
        p.write_text(json.dumps({"entities": json.loads(VI_60.read_text())["entities"], **none}))
        assert describe.describe(VI, p)["not_given"] == ["Location", "ReportedObject", "ReportedRegion"]


def _without(tmp_path: Path, population: Path, *types: str) -> Path:
    """The population with no entity of these types, nor a relation that names one."""
    doc = json.loads(population.read_text())
    gone = {n for t in types for n in doc["entities"][t]}
    doc["entities"].update({t: [] for t in types})
    doc["relations"] = [r for r in doc["relations"] if not gone & {*r["args"], r["value"]}]
    (tmp_path / "p.json").write_text(json.dumps(doc))
    return tmp_path / "p.json"


def test_a_relation_of_a_type_without_entities_is_not_drawn_and_not_named(tmp_path):
    before = describe.describe(FRAUD, FRAUD_POPULATION)["not_given"]
    d = describe.describe(FRAUD, _without(tmp_path, FRAUD_POPULATION, "Person"))
    types = coverage.analyse_file(describe.owl_of(FRAUD)).variables
    of_a_person = [v for v in types if "Person" in types[v].arguments]
    assert of_a_person and not set(of_a_person) & {*d["not_given"], *d["attributes"]}
    assert set(before) - set(of_a_person) <= set(d["not_given"]) <= set(d["attributes"])


def test_a_variable_without_a_value_to_take_is_named(tmp_path):
    d = describe.describe(VI, _without(tmp_path, VI_60, "Object"))
    assert d["no_values"] == [{"variable": "ReportedObject", "type": "Object"}]
    assert "ReportedObject can't be drawn: its values are entities of Object" in describe.says(d)
    assert describe.describe(VI, VI_60)["no_values"] == []


def test_a_condition_on_what_is_no_column_is_no_gate():
    owl = describe.owl_of(MEBN / "StarTrek" / "StarTrek.ubf")
    every = coverage.analyse_file(owl)
    assert ("CloakMode", "not IsOwnStarship", "gate") in every.gates
    rest = coverage.analyse_file(owl, set(every.variables) - {"IsOwnStarship"})
    assert rest.gates == [g for g in every.gates if "IsOwnStarship" not in (g[0], g[1].removeprefix("not "))]
    assert 0 < len(rest.gates) < len(every.gates)
