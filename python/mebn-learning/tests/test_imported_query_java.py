"""#2700 end to end: a theory learned on an imported database (``Table.Column`` names) is exported and queried in UnBBayes.

It skips without ``$MEBN_LEARNING_CLASSPATH``, so it runs in the bridge jar's job (mebn-learning-bridge-build.yml), on the jar just
built. The theory and its findings file are the Java tests' (modules/unbbayes.learning.mebn/src/test/resources/imported): learned
(VALUE,ANY) on tables sampled from Vehicle Identification and imported, so every name has a dot. Each query of the findings file carries
the learner's own posterior (exact variable elimination in Python). Before #2700 the export opened but every question failed in the table
compiler (TableFunctionMalformedException).
"""

from __future__ import annotations

import json
import os
from pathlib import Path

import pytest

from mebn_learning import cli, compare, mtheory

pytestmark = pytest.mark.skipif(
    not os.environ.get("MEBN_LEARNING_CLASSPATH"), reason="needs the Java side ($MEBN_LEARNING_CLASSPATH)"
)

IMPORTED = Path(__file__).resolve().parents[3] / "modules/unbbayes.learning.mebn/src/test/resources/imported"


@pytest.fixture(scope="module")
def exported(tmp_path_factory) -> Path:
    out = tmp_path_factory.mktemp("imported")
    ubf = out / "imported.ubf"
    assert cli.main(["export", str(IMPORTED / "theory.json"), str(ubf), "--report", str(out / "report.json")]) == 0
    return out


def _weather_query() -> dict:
    fx = json.loads((IMPORTED / "findings.json").read_text())
    return next(q for q in fx["queries"] if q["attr"] == "Region.Weather")


def test_the_export_report_keeps_the_learners_names_and_says_how_each_is_written(exported):
    report = json.loads((exported / "report.json").read_text())
    assert "Region.TerrainType" in report["families"]
    assert report["names"]["Region.TerrainType"] == "Region__TerrainType"
    assert report["names"]["Object.Location"] == "Object__Location"


def test_query_takes_the_learners_names_and_gives_the_learners_posterior(exported):
    q = _weather_query()  # Region.Weather given Region.TerrainType of the same region
    out = exported / "posteriors.json"
    argv = ["query", str(exported / "imported.ubf"), str(IMPORTED / "findings.json"), "--node", q["attr"]]
    assert cli.main(argv + ["--entity", q["entity"], "--observe", "Region.TerrainType", "--out", str(out)]) == 0
    got = json.loads(out.read_text())["queries"][0]
    assert got["built"] is True
    assert got["probabilities"] == pytest.approx(q["expected"], abs=1e-6)


def test_headless_mebn_cli_answers_on_the_written_names(exported):
    q = _weather_query()
    fx = json.loads((IMPORTED / "findings.json").read_text())
    i = fx["entities"]["Region"].index(q["entity"])
    terrain = fx["states"]["values"]["Region.TerrainType"][i]
    call = {
        # every type needs its instances, or a relation into it has no states; the types are written as identifiers too
        "entities": {mtheory.identifier(t): names for t, names in fx["entities"].items()},
        "findings": [
            {"node": "Region__TerrainType", "arguments": [q["entity"]], "state": f"Region__TerrainType_s{terrain}"}
        ],
        "queries": [{"node": "Region__Weather", "arguments": [q["entity"]]}],
    }
    result = compare.headless_runner()(exported / "imported.ubf", call)
    assert "error" not in result, result
    answer = result["answers"][0]
    assert answer["states"] == ["Region__Weather_s0", "Region__Weather_s1"]
    assert answer["marginals"] == pytest.approx(q["expected"], abs=1e-6)  # the engine's float32


def test_a_link_with_a_key_of_several_columns_is_exported_and_queried(tmp_path):
    """#3010: a flight finds its weather by airport, day and hour. The whole path: check-data, learn, export, query."""
    src, run = tmp_path / "flights", tmp_path / "run"
    src.mkdir()
    at = [(a, d, h) for a in ("JFK", "LGA", "EWR", "BOS") for d in range(1, 6) for h in (6, 7)]
    rain = {k: "yn"[(i * 7) % 5 % 2] for i, k in enumerate(at)}
    weather = [f"{a},{d},{h},{rain[a, d, h]}" for a, d, h in at]
    trips = [(i, at[i * 11 % 40]) for i in range(240)]
    late = [("no" if i % 9 == 0 else "yes") if rain[k] == "y" else ("yes" if i % 9 == 0 else "no") for i, k in trips]
    flight = [f"{i},{a},{d},{h},{x}" for (i, (a, d, h)), x in zip(trips, late, strict=True)]
    (src / "Weather.csv").write_text("\n".join(["airport,day,hour,rain", *weather]) + "\n")
    (src / "Flight.csv").write_text("\n".join(["id,airport,day,hour,late", *flight]) + "\n")
    parts = ["airport", "day", "hour"]
    spec = {
        "tables": {"Weather": {"primary_key": parts}, "Flight": {"primary_key": ["id"]}},
        "foreign_keys": [{"table": "Flight", "columns": parts, "references": "Weather"}],
    }
    (src / "database.json").write_text(json.dumps(spec))
    assert cli.main(["check-data", str(src), str(run)]) == 0
    assert cli.main(["learn", str(run / "data"), "--aggregators", "VALUE,ANY"]) == 0
    theory = run / "data" / "learned" / "theory.json"
    learned = json.loads(theory.read_text())["families"]["Flight.late"]["map"]
    assert [f["path"] for f in learned["features"]] == [[{"fk": "Flight.airport+day+hour", "fwd": True}]]
    ubf = tmp_path / "flights.ubf"
    assert cli.main(["export", str(theory), str(ubf)]) == 0
    findings = {
        "entities": {"Weather": ["w0", "w1"], "Flight": ["f0", "f1"]},
        "relations": {"Flight.airport+day+hour": [["f0", "w0"], ["f1", "w1"]]},
        "subclasses": {},
        "states": {"order": ["Weather.rain"], "values": {"Weather.rain": [0, 1]}},
    }
    (tmp_path / "findings.json").write_text(json.dumps(findings))
    for flight_name, row in (("f0", 0), ("f1", 1)):
        out = tmp_path / f"{flight_name}.json"
        ask = ["query", str(ubf), str(tmp_path / "findings.json"), "--node", "Flight.late", "--entity", flight_name]
        assert cli.main([*ask, "--observe", "Weather.rain", "--out", str(out)]) == 0
        got = json.loads(out.read_text())["queries"][0]
        assert got["built"] is True and got["probabilities"] == pytest.approx(learned["table"][row], abs=1e-6)
    # ``ask`` takes the row's link from the tables themselves
    for row, which in enumerate((["--row", "0"], ["--row", "1"], ["--key", "2"], ["--key", "3"])):
        out = tmp_path / f"row-{row}.json"
        argv = ["ask", str(run / "data"), str(theory), "--node", "Flight.late", *which, "--out", str(out)]
        assert cli.main(argv) == 0
        answer = json.loads(out.read_text())
        assert (answer["row"], answer["key"]) == (row, {"id": str(row)})
        state = json.loads((run / "data" / "labels.json").read_text())["Weather.rain"].index(rain[trips[row][1]])
        assert answer["probabilities"] == pytest.approx(learned["table"][state], abs=1e-6)
