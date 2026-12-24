"""``mebn-learning describe`` (#3024): what a check of the learner would do, before it runs."""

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


def test_what_the_population_gives_is_not_learned():
    given = "isProcurementFinished"
    assert given in describe.describe(FRAUD)["attributes"]
    assert given not in describe.describe(FRAUD, FRAUD_POPULATION)["attributes"]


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
    assert out.startswith("7 attributes to learn, 8 arcs between them.\nThe learner can express 6 of the 8 arcs.\n")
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


@pytest.mark.parametrize("relations", ["x", [1], [{"args": ["o1"]}], [{"node": "Location"}]])
def test_a_population_with_a_bad_relation_is_refused(tmp_path, capsys, relations):
    p = tmp_path / "p.json"
    p.write_text(json.dumps({"entities": {"Object": ["o1"]}, "relations": relations}))
    assert main(["describe", str(VI), "--population", str(p)]) == 2
    assert "relations" in capsys.readouterr().err
