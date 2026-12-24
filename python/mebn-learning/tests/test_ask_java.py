"""``ask`` and ``compare`` on the real UnBBayes (#3015): the near rows answer as all rows do, and 400 findings of each kind
as the closed form does. Skips without ``$MEBN_LEARNING_CLASSPATH``, so it runs in the bridge jar's job."""

import json
import os
from pathlib import Path

import numpy as np
import pytest

from mebn_learning import ask, cli, compare
from mebn_learning.core import Skeleton
from mebn_learning.dataio import read_dataset, schema_from_dict, write_dataset
from mebn_learning.near import Near, known_values
from mebn_learning.roundtrip import roundtrip_fixture

pytestmark = pytest.mark.skipif(
    not os.environ.get("MEBN_LEARNING_CLASSPATH"), reason="needs the Java side ($MEBN_LEARNING_CLASSPATH)"
)

ROOT = Path(__file__).resolve().parents[3]
SITES = ROOT / "modules/unbbayes.learning.mebn/src/test/resources/improbable-findings/theory.json"
TABLES = Path(__file__).resolve().parents[1] / "docs/evidence/design-0.3.0-pictures"


def _values(order: str) -> list[int]:
    return [0] * 400 + [1] * 400 if order == "blocks" else [0, 1] * 400


def _closed_form(theory: dict, node: str, sensor: str, readings: list[int]) -> np.ndarray:
    """Bayes' rule in logarithms, on the numbers UnBBayes holds: its tables are single precision."""
    prior, given = (np.float32(theory["families"][a]["map"]["table"]).astype(float) for a in (node, sensor))
    logs = np.log(prior[0]) + sum(k * np.log(given[:, s]) for s, k in enumerate(np.bincount(readings)))
    p = np.exp(logs - logs.max())
    return p / p.sum()


@pytest.mark.parametrize("order", ["blocks", "alternating"])
@pytest.mark.parametrize(("node", "sensor"), [("Wet", "Reading"), ("Soil", "Probe")])  # two states, and three
def test_400_findings_for_each_of_two_states_give_the_closed_form_on_both_paths(tmp_path, node, sensor, order):
    theory = json.loads(SITES.read_text())
    schema, _ = schema_from_dict(theory["schema"])
    readings = _values(order)
    want = _closed_form(theory, node, sensor, readings)
    n = len(readings)
    skel = Skeleton({"Site": 1, "Sensor": n}, {"at": np.zeros(n, dtype=int)})
    known = {(sensor, i): s for i, s in enumerate(readings)}

    got = ask.ask(Near(schema, skel, theory), (node, 0), known, ask.engine(SITES))
    assert got["calculation"] == "exact" and len(got["known"]) == n
    assert got["probabilities"] == pytest.approx(want, abs=1e-6)

    # compare's learned side: a run folder with the same findings, in the original's names
    (tmp_path / "learned").mkdir()
    assert cli.main(["export", str(SITES), str(tmp_path / "learned" / "learned.ubf")]) == 0
    values = {a.name: np.zeros(skel.n[a.etype], dtype=int) for a in schema.attrs}
    write_dataset(tmp_path / "learned" / "data", schema, theory["schema"]["order"], skel, values)
    names = {a.name: {str(k): f"{a.name}_s{k}" for k in range(a.r)} for a in schema.attrs}
    sensors = [f"n{i}" for i in range(n)]
    run = compare.Run(
        folder=tmp_path,
        run={},
        mapping={
            "attributes": {
                a: {"resident": a, "states": s, "original_states": list(s.values())} for a, s in names.items()
            },
            "entities": {"site": ["Site", 0], **{e: ["Sensor", i] for i, e in enumerate(sensors)}},
        },
        learned=theory,
        queries=[
            {
                "id": "q001",
                "entities": {"Site": ["site"], "Sensor": sensors},
                "findings": [
                    {"node": sensor, "arguments": [e], "state": f"{sensor}_s{s}"}
                    for e, s in zip(sensors, readings, strict=True)
                ],
                "question": {"node": node, "arguments": ["site"]},
            }
        ],
        original_theory=None,
        conditionals=[],
        links=[{"node": "at", "arguments": [e], "state": "site"} for e in sensors],
    )
    # QueryWorld answers for the original in the same way, so one of the two JVMs is enough here
    row = compare._Linked(run).ask(run.queries[0], compare.headless_runner(), tmp_path / "learned" / "learned.ubf")
    assert "error" not in row, row
    assert row["marginals"] == pytest.approx(want, abs=1e-6)


@pytest.fixture(scope="module")
def vehicles(tmp_path_factory):
    """The design's tables: 400 objects in 60 regions (docs/evidence/design-0.3.0-pictures)."""
    return _learned(tmp_path_factory.mktemp("vehicles"), "vehicle-400")


def _learned(folder, tables):
    assert cli.main(["import", str(TABLES / tables), str(folder / "data")]) == 0
    assert (
        cli.main(["learn", str(folder / "data"), "--out", str(folder / "learned"), "--aggregators", "VALUE,ANY"]) == 0
    )
    return folder / "data", folder / "learned" / "theory.json"


@pytest.mark.parametrize(
    ("observe", "want"),
    [
        ("Region.TerrainType,Region.Weather,Report.GISReport,Report.ImageTypeReport", [0.0087, 0.9728, 0.0185]),
        ("", [0.0978, 0.4788, 0.4234]),
    ],
)
def test_the_question_of_the_designs_picture(vehicles, tmp_path, capsys, observe, want):
    data, theory = vehicles
    out = tmp_path / "answer.json"
    question = ["--node", "Object.ObjectType", "--row", "194", "--observe", observe, "--out", str(out)]
    assert cli.main(["ask", str(data), str(theory), *question]) == 0
    answer = json.loads(out.read_text())
    assert answer["probabilities"] == pytest.approx(want, abs=5e-5)
    assert answer["calculation"] == "exact" and answer["rows"]["left_out"] == 0
    assert answer["warnings"] == answer["context_failures"] == []
    assert "calculated exactly from the learned model" in capsys.readouterr().out


def test_the_near_rows_answer_as_all_rows_do(tmp_path):
    """60 objects, of which only the reports are known. At 400 objects the question with all rows takes 7 s."""
    data, theory_file = _learned(tmp_path, "vehicle-60")
    schema, order, skel, values = read_dataset(data)
    theory = json.loads(theory_file.read_text())
    near, run = Near(schema, skel, theory), ask.engine(theory_file)
    reports = [a.name for a in schema.attrs if a.etype.startswith("Report")]
    answer = ask.ask(near, ("Object.ObjectType", 30), known_values(schema, values, reports), run)
    assert 1 < answer["rows"]["used"] < sum(skel.n.values()) / 4 and answer["rows"]["left_out"] == 0
    world = roundtrip_fixture(schema, order, skel, values, theory, queries_per_template=0)
    for a in schema.attrs:
        if a.name not in reports:
            world["states"]["values"][a.name] = [None] * skel.n[a.etype]
    everything = run(world, "Object.ObjectType", "Objectx30")
    assert answer["probabilities"] == pytest.approx(everything["exact"], abs=1e-6)
