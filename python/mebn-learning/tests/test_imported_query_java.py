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
