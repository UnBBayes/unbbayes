"""The known-answer run of ``mebn-learning e2e`` with the real Java side (#2580).

It skips without ``$MEBN_LEARNING_CLASSPATH``, so it runs in the bridge jar's job (mebn-learning-bridge-build.yml),
on the jar just built. The run is Vehicle Identification, which ships with UnBBayes, on the small population of
docs/sampling.md with seed 7: the run docs/e2e.md shows, and the one the end-to-end tutorial (#2583) runs.

What is known in advance, whatever the learner does:
- the ground network of that population (34 nodes, 25 of them drawn; the other 9 are given relations);
- the original's answers to its root questions are its own tables (TerrainType and Weather of a region);
- the learned model's answer to a root question is its own learned table, as theory.json has it;
- a second run with the same seed writes the same report.
"""

from __future__ import annotations

import json
import os
import shutil
from pathlib import Path

import numpy as np
import pytest

from mebn_learning import askboth, bridge, compare, describe, e2e

pytestmark = pytest.mark.skipif(
    not os.environ.get("MEBN_LEARNING_CLASSPATH"), reason="needs the Java side ($MEBN_LEARNING_CLASSPATH)"
)

HERE = Path(__file__).resolve().parent
REPO = HERE.parents[2]
VI = REPO / "examples" / "mebn" / "VehicleIdentification" / "VehicleIdentification.ubf"
POPULATION = REPO / "modules" / "unbbayes.learning.mebn" / "samples" / "vehicle-identification.population.json"
FRAUD = REPO / "examples" / "mebn" / "CGU" / "FraudInPublicProcurement-v04.ubf"
FRAUD_POPULATION = (
    REPO / "modules" / "unbbayes.learning.mebn" / "samples" / "fraud-in-public-procurement-v04.population.json"
)
SEED = 7
# VehicleIdentification.ubf's own tables of its two root residents of a region
TERRAIN_TYPE = {"OffRoad": 0.3, "Road": 0.5, "VeryRough": 0.2}
WEATHER = {"Clear": 0.75, "Cloudy": 0.25}


@pytest.fixture(scope="module")
def run_dir(tmp_path_factory) -> Path:
    out = tmp_path_factory.mktemp("e2e-java") / "run"
    assert e2e.run(VI, POPULATION, SEED, out) == e2e.EXIT_OK
    return out


def _report(run_dir: Path) -> dict:
    return json.loads((run_dir / "report.json").read_text())


def _answers(row: dict, side: str) -> dict:
    a = row[side]
    assert "error" not in a, a
    return dict(zip(a["states"], a["marginals"], strict=True))


def test_the_ground_network_is_the_populations(run_dir):
    sample = json.loads((run_dir / "data" / "sample.json").read_text())
    assert (sample["ground_nodes"], sample["sampled_nodes"], sample["seed"], sample["worlds"]) == (34, 25, SEED, 1)


def test_the_rows_are_those_that_describe_says(run_dir):
    tables = [p for p in (run_dir / "data").glob("*.csv")]
    said = [n for t in describe.describe(VI, POPULATION)["things"] for n in t["rows"]]
    assert sorted(said) == sorted(len(p.read_text().splitlines()) - 1 for p in tables)


def test_the_report_counts_the_arcs_as_describe_does_when_a_relation_is_left_out(tmp_path):
    doc = json.loads(POPULATION.read_text())
    doc["relations"] = [r for r in doc["relations"] if r["node"] != "ReportedObject"]
    p, out = tmp_path / "p.json", tmp_path / "run"
    p.write_text(json.dumps(doc))
    assert e2e.run(VI, p, SEED, out, queries_off=True) == e2e.EXIT_OK
    said, s = describe.describe(VI, p), _report(out)["structure"]
    assert said["not_given"] == s["not_given"] == ["ReportedObject"]
    assert said["not_learnable"] == s["unstated_arcs"]
    assert said["learnable"] == sum(s["counts"][k] for k in ("in_both", "missing", "reversed", "other_path")) == 4


def test_the_original_answers_its_root_questions_with_its_own_tables(run_dir):
    rows = {r["question"]["node"]: r for r in _report(run_dir)["queries"].values()}
    for node, table in (("TerrainType", TERRAIN_TYPE), ("Weather", WEATHER)):
        got = _answers(rows[node], "original")
        assert set(got) == set(table)
        assert all(abs(got[s] - p) < 1e-6 for s, p in table.items()), (node, got)  # the engine's float32


def test_every_question_is_answered_by_both_models(run_dir):
    rows = _report(run_dir)["queries"]
    assert len(rows) == 5
    for qid, row in rows.items():
        assert "error" not in row["original"], (qid, row["original"])
        assert "error" not in row["learned"], (qid, row["learned"])
        assert "tv" in row and "state_mismatch" not in row, (qid, row)  # every question is compared, state by state


def test_ask_both_gives_the_reports_answer_and_one_with_the_drawn_values(run_dir, tmp_path):
    """#3024: a question of the user's is asked as the report asks, and again with what the run drew near it."""
    row = next(r for r in _report(run_dir)["queries"].values() if r["question"]["node"] == "ObjectType")
    entity = row["question"]["arguments"][0]
    out = tmp_path / "both.json"
    askboth.ask_file(run_dir, "ObjectType", entity.split(":")[-1], out)
    both = json.loads(out.read_text())
    alone, known = both["links_known"], both["values_known"]
    assert alone["states"] == row["original"]["states"]
    assert alone["original"] == pytest.approx(row["original"]["marginals"], abs=1e-9)
    assert alone["tv"] == pytest.approx(row["tv"], abs=1e-9)
    assert {f["node"] for f in both["values"]} == {"GISReport", "ImageTypeReport", "TerrainType", "Weather"}
    for a in (known["original"], known["learned"]):
        assert sum(a) == pytest.approx(1)
    assert max(abs(a - b) for a, b in zip(known["original"], alone["original"], strict=True)) > 0.01  # the values count


def test_a_link_that_the_population_leaves_out_has_the_right_answer(tmp_path):
    """#4178: nobody says where the objects are. The original's answer then uses what is known of each region: 0.4.0 said 0.1."""
    doc = json.loads(POPULATION.with_name("vehicle-identification-60.population.json").read_text())
    doc["relations"] = [r for r in doc["relations"] if r["node"] != "Location"]
    p, run = tmp_path / "p.json", tmp_path / "run"
    p.write_text(json.dumps(doc))
    assert e2e.run(VI, p, 1, run, queries_off=True) == e2e.EXIT_OK
    assert _report(run)["structure"]["not_given"] == ["Location"]
    both = askboth.ask_file(run, "Location", "o1", tmp_path / "both.json")
    assert {f["node"]: f["state"] for f in both["values"]} == {
        "GISReport": "VeryRough",
        "ImageTypeReport": "Tracked",
        "ObjectType": "Wheeled",
    }
    # the model's own tables, for Road, OffRoad and VeryRough; the report is about r1, and nothing is known of the other 9 regions
    terrain, rough, wheeled = (0.5, 0.3, 0.2), (0.05, 0.1, 0.85), (0.8, 0.1, 0.1)
    here = sum(t * r * w for t, r, w in zip(terrain, rough, wheeled, strict=True))
    here /= sum(t * r for t, r in zip(terrain, rough, strict=True))
    elsewhere = sum(t * w for t, w in zip(terrain, wheeled, strict=True))
    right = here / (here + 9 * elsewhere)
    assert right == pytest.approx(0.0420, abs=5e-5)
    known = both["values_known"]
    assert known["original"][known["states"].index("r1")] == pytest.approx(right, abs=1e-6)
    assert "left_out" not in known


def test_a_plm_beside_the_mtheory_does_not_change_the_answers(run_dir, tmp_path):
    """#2886: the data are sampled without the facts of the MTheory's own ``.plm``, so both models answer without them.

    ``run_dir`` ran on the example folder, which has the ``.plm``; this run is on a copy of the ``.ubf`` and ``.owl`` only.
    """
    assert (run_dir / "original.plm").is_file()
    for suffix in (".ubf", ".owl"):
        shutil.copyfile(VI.with_suffix(suffix), tmp_path / f"VehicleIdentification{suffix}")
    alone = tmp_path / "run"
    assert e2e.run(tmp_path / VI.name, POPULATION, SEED, alone) == e2e.EXIT_OK
    assert not (alone / "original.plm").exists()
    assert _report(alone) == _report(run_dir)


def test_an_entity_stored_in_the_mtheory_does_not_reach_a_question_with_findings():
    """#2886: FraudInPublicProcurement-v04.ubf stores a ``procurement1`` of its own. Kept, it leaves a context node unknown
    and the question fails; removed, as the sampler removes it, the question is answered on its own findings."""
    population = json.loads(FRAUD_POPULATION.read_text(encoding="utf-8"))
    given = [{"node": r["node"], "arguments": r["args"], "state": r["value"]} for r in population["relations"]]
    procurement = population["entities"]["Procurement"][0]
    finished = next(f for f in given if f["node"] == "isProcurementFinished")
    call = {
        "entities": population["entities"],
        "findings": given,
        "queries": [
            {"node": "doFurtherInvestigation", "arguments": [procurement]},
            {"node": finished["node"], "arguments": finished["arguments"]},
        ],
    }
    result = compare.headless_runner()(FRAUD, call)
    assert "error" not in result, result
    asked, given_back = result["answers"]
    assert abs(sum(asked["marginals"]) - 1) < 1e-5
    # the question's own findings are used: a finding asked back has probability 1
    assert abs(dict(zip(given_back["states"], given_back["marginals"], strict=True))[finished["state"]] - 1) < 1e-5


def test_the_learned_model_answers_a_root_question_with_its_learned_table(run_dir):
    theory = json.loads((run_dir / "learned" / "theory.json").read_text())
    mapping = json.loads((run_dir / "mapping.json").read_text())
    rows = {r["question"]["node"]: r for r in _report(run_dir)["queries"].values()}
    for attr, fam in theory["families"].items():
        resident = mapping["attributes"][attr]["resident"]
        if fam["map"]["features"] or resident not in rows:
            continue  # a root family has one row: its table is the marginal
        table = np.asarray(fam["map"]["table"], dtype=float)[0]
        names = mapping["attributes"][attr]["states"]
        want = {names[str(k)]: float(p) for k, p in enumerate(table)}
        got = rows[resident]["learned"]
        assert "error" not in got, got
        by_name = {compare._state_name(s, names): p for s, p in zip(got["states"], got["marginals"], strict=True)}
        assert set(by_name) == set(want), (resident, by_name, want)
        assert all(abs(by_name[s] - p) < 1e-6 for s, p in want.items()), (resident, by_name, want)


def test_a_second_run_with_the_same_seed_writes_the_same_files(run_dir, tmp_path):
    """The Java steps (sampler, export) give the same bytes again. The second run leaves out the questions (part c), which
    are a pure function of the two UBFs compared here; that keeps the bridge job's added time down (#1508)."""
    again = tmp_path / "again"
    assert e2e.run(VI, POPULATION, SEED, again, queries_off=True) == e2e.EXIT_OK
    for f in ("run.json", "mapping.json", "queries.json", "learned/theory.json", "learned/learned.ubf", "original.ubf"):
        assert (again / f).read_bytes() == (run_dir / f).read_bytes(), f
    for f in sorted(p.name for p in (run_dir / "data").iterdir()):
        assert (again / "data" / f).read_bytes() == (run_dir / "data" / f).read_bytes(), f
    first, second = _report(run_dir), _report(again)
    for part in ("run", "inputs_sha256", "unmapped", "structure", "parameters"):
        assert first[part] == second[part], part


def test_no_file_of_a_run_names_a_folder_of_this_computer(run_dir):
    """#2712: a run folder is made to be shared. The MTheory's .repository file and the export's log named the user's folders."""
    folders = {
        str(p)
        for f in (Path.home(), bridge.cache_dir(), run_dir, Path(os.environ["MEBN_LEARNING_CLASSPATH"]).parent)
        for p in (f.absolute(), f.resolve())
    }
    files = [p for p in run_dir.rglob("*") if p.is_file()]
    assert {"report.json", "export.log", "learned.owl", "cost.json"} <= {p.name for p in files}
    found = [(p.name, f) for p in files for f in folders if f.encode() in p.read_bytes()]
    assert found == []
