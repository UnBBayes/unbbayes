"""``ask`` and ``compare`` on the real UnBBayes (#3015): the near rows answer as all rows do, and 400 findings of each kind
as the closed form does. Skips without ``$MEBN_LEARNING_CLASSPATH``, so it runs in the bridge jar's job."""

import json
import os
import re
from concurrent.futures import ThreadPoolExecutor
from pathlib import Path

import numpy as np
import pytest
from test_ask_page import RARE, made_machines
from test_given import learned, with_empty_cells
from test_learn_data import loaded
from test_mode import towns

from mebn_learning import ask, cli, compare, mode, ve
from mebn_learning.core import FK, Attr, Feature, Grounder, Schema, Skeleton, Slot, Step
from mebn_learning.dataio import feature_to_dict, read_dataset, schema_from_dict, schema_to_dict, write_dataset
from mebn_learning.given import log_given_all
from mebn_learning.heldout import AGGREGATORS
from mebn_learning.learn import learn_theory
from mebn_learning.near import Near, known_values
from mebn_learning.roundtrip import roundtrip_fixture

pytestmark = pytest.mark.skipif(
    not os.environ.get("MEBN_LEARNING_CLASSPATH"), reason="needs the Java side ($MEBN_LEARNING_CLASSPATH)"
)

ROOT = Path(__file__).resolve().parents[3]
SITES = ROOT / "modules/unbbayes.learning.mebn/src/test/resources/improbable-findings/theory.json"
TABLES = Path(__file__).resolve().parents[1] / "docs/evidence/design-0.3.0-pictures"

SENSORS = [("Wet", "Reading"), ("Soil", "Probe")]  # a node of two states, and one of three


def _values(order: str) -> list[int]:
    return [0] * 400 + [1] * 400 if order == "blocks" else [0, 1] * 400


def _closed_form(theory: dict, node: str, sensor: str, readings: list[int]) -> np.ndarray:
    """Bayes' rule in logarithms, on the numbers UnBBayes holds: its tables are single precision."""
    prior, given = (np.float32(theory["families"][a]["map"]["table"]).astype(float) for a in (node, sensor))
    logs = np.log(prior[0]) + sum(k * np.log(given[:, s]) for s, k in enumerate(np.bincount(readings)))
    p = np.exp(logs - logs.max())
    return p / p.sum()


CASES = [(node, sensor, order) for node, sensor in SENSORS for order in ("blocks", "alternating")]


@pytest.fixture(scope="module")
def answers(tmp_path_factory):
    """Each case on each path, four at a time: a JVM takes about 3 s for 800 findings."""
    model = tmp_path_factory.mktemp("sites") / "learned.ubf"
    assert cli.main(["export", str(SITES), str(model)]) == 0
    folders = {case: tmp_path_factory.mktemp("run") for case in CASES}
    with ThreadPoolExecutor(4) as pool:
        asked = {case: pool.submit(_ask, *case) for case in CASES}
        compared = {case: pool.submit(_compare, folders[case], model, *case) for case in CASES}
        return {c: (asked[c].result(), compared[c].result()) for c in CASES}


def _world(sensor: str, order: str):
    theory = json.loads(SITES.read_text())
    readings = _values(order)
    n = len(readings)
    skel = Skeleton({"Site": 1, "Sensor": n}, {"at": np.zeros(n, dtype=int)})
    return theory, schema_from_dict(theory["schema"])[0], skel, readings


def _ask(node: str, sensor: str, order: str) -> dict:
    theory, schema, skel, readings = _world(sensor, order)
    known = {(sensor, i): s for i, s in enumerate(readings)}
    return ask.ask(Near(schema, skel, theory), (node, 0), known, ask.engine(SITES))


def _compare(folder: Path, model: Path, node: str, sensor: str, order: str) -> dict:
    """compare's learned side: a run folder with the same findings, in the original's names."""
    theory, schema, skel, readings = _world(sensor, order)
    values = {a.name: np.zeros(skel.n[a.etype], dtype=int) for a in schema.attrs}
    write_dataset(folder / "learned" / "data", schema, theory["schema"]["order"], skel, values)
    names = {a.name: {str(k): f"{a.name}_s{k}" for k in range(a.r)} for a in schema.attrs}
    sensors = [f"n{i}" for i in range(len(readings))]
    run = compare.Run(
        folder=folder,
        run={},
        mapping={
            "attributes": {
                a: {"resident": a, "states": s, "original_states": list(s.values())} for a, s in names.items()
            },
            "entities": {"site": ["Site", 0], **{e: ["Sensor", i] for i, e in enumerate(sensors)}},
        },
        learned=theory,
        queries=[],
        original_theory=None,
        conditionals=[],
        links=[{"node": "at", "arguments": [e], "state": "site"} for e in sensors],
    )
    question = {
        "id": "q001",
        "entities": {"Site": ["site"], "Sensor": sensors},
        "findings": [
            {"node": sensor, "arguments": [e], "state": f"{sensor}_s{s}"}
            for e, s in zip(sensors, readings, strict=True)
        ],
        "question": {"node": node, "arguments": ["site"]},
    }
    # QueryWorld answers for the original in the same way, so one of the two JVMs is enough here
    return compare._Linked(run).ask(question, compare.headless_runner(), model)


@pytest.mark.parametrize("case", CASES, ids="-".join)
def test_400_findings_for_each_of_two_states_give_the_closed_form_on_both_paths(answers, case):
    node, sensor, order = case
    want = _closed_form(json.loads(SITES.read_text()), node, sensor, _values(order))
    asked, compared = answers[case]
    assert asked["calculation"] == "exact" and len(asked["known"]) == 800
    assert asked["probabilities"] == pytest.approx(want, abs=1e-6)
    assert "error" not in compared, compared
    assert compared["marginals"] == pytest.approx(want, abs=1e-6)


@pytest.mark.parametrize("late", [[], [137]], ids=["none", "one"])
def test_200_known_flights_of_one_airport_give_the_tables_own_numbers(late, tmp_path):
    """#3230: over about 19 linked rows UnBBayes can't build the table, so the known ones that change nothing stay out. The first
    bag is in the file, since a type can't be empty, and so is its flight, which isn't late: it needs its value there."""
    theory = json.loads(SITES.read_text())
    schema = Schema(
        ["Airport", "Flight", "Bag"],
        [FK("at", "Flight", "Airport"), FK("on", "Bag", "Flight")],
        [Attr("Late", "Flight", 2), Attr("Busy", "Airport", 2), Attr("Lost", "Bag", 2)],
    )
    any_late = Feature(Slot((Step("at", False),), "Late"), ("ANY", 1))
    order, busy = ["Late", "Busy", "Lost"], [[0.9, 0.1], [0.2, 0.8]]
    families = {}
    for a, feats, table in zip(schema.attrs, ([], [any_late], []), ([[0.7, 0.3]], busy, [[0.6, 0.4]]), strict=True):
        learned = {"features": [feature_to_dict(f) for f in feats], "gate": None, "table": table, "related": []}
        families[a.name] = {"entity_type": a.etype, "states": 2, "arcs": [], "map": learned}
    theory = {**theory, "schema": schema_to_dict(schema, order), "families": families}
    (tmp_path / "theory.json").write_text(json.dumps(theory))
    skel = Skeleton({"Airport": 1, "Flight": 200, "Bag": 2}, {"at": np.zeros(200, dtype=int), "on": np.array([5, 6])})
    known = {("Late", i): int(i in late) for i in range(200)}
    answer = ask.ask(Near(schema, skel, theory), ("Busy", 0), known, ask.engine(tmp_path / "theory.json"))
    assert answer["probabilities"] == pytest.approx(busy[len(late)], abs=1e-6)
    assert answer["calculation"] == "exact" and len(answer["known"]) == 200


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
    question = ["--node", "Object.ObjectType", "--row", "194", "--observe", observe, "--before", "--out", str(out)]
    assert cli.main(["ask", str(data), str(theory), *question]) == 0
    answer = json.loads(out.read_text())
    assert answer["probabilities"] == pytest.approx(want, abs=5e-5)
    assert answer["before"]["probabilities"] == pytest.approx([0.0978, 0.4788, 0.4234], abs=5e-5)
    assert answer["before"]["calculation"] == "exact"
    assert answer["calculation"] == "exact" and answer["rows"]["left_out"] == 0
    assert answer["warnings"] == answer["context_failures"] == []
    assert "calculated exactly from the learned model" in capsys.readouterr().out


def test_a_what_if_is_answered_as_if_the_tables_said_so(vehicles, tmp_path):
    """The same question on UnBBayes, once with the other value in ``--known`` and once in the tables themselves."""
    data, theory = vehicles
    out, known, other = tmp_path / "answer.json", tmp_path / "known.json", tmp_path / "data"
    known.write_text(json.dumps([{"node": "Report.ImageTypeReport", "row": 194, "state_number": 2}]))
    question = ["--node", "Object.ObjectType", "--row", "194", "--out", str(out)]
    assert cli.main(["ask", str(data), str(theory), *question, "--known", str(known)]) == 0
    answer = json.loads(out.read_text())
    schema, order, skel, values = read_dataset(data)
    assert values["Report.ImageTypeReport"][194] == 1
    values["Report.ImageTypeReport"][194] = 2
    write_dataset(other, schema, order, skel, values)
    assert cli.main(["ask", str(other), str(theory), *question]) == 0
    assert answer["probabilities"] == pytest.approx(json.loads(out.read_text())["probabilities"], abs=1e-9)
    changed = [k for k in answer["known"] if k.get("changed")]
    assert [(k["node"], k["state"], k["in_tables"]["state"]) for k in changed] == [
        ("Report.ImageTypeReport", "Wheeled", "Tracked")
    ]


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


def test_the_score_given_everything_else_is_the_answer_of_unbbayes(tmp_path):
    """``learn-data`` scores a cell as ``ask`` answers it, also with empty cells above and below the asked column (#3014)."""
    data = loaded(with_empty_cells(tmp_path / "machines")).whole
    models = learned(data)
    limits = {"aggregators": list(AGGREGATORS)}
    theory = learn_theory(data.schema, data.order, data.skeleton, data.values, **limits)  # as it is saved
    (tmp_path / "theory.json").write_text(json.dumps(theory))
    near, known = Near(data.schema, data.skeleton, theory), known_values(data.schema, data.values)
    run = ask.engine(tmp_path / "theory.json")
    empty = {c: data.values[c] == data.labels[c].index("missing") for c in data.order if "missing" in data.labels[c]}
    of = data.skeleton.fk[data.schema.fks[0].name]  # each repair's machine
    machines = np.flatnonzero(
        empty["Machine.Maker"] & (np.bincount(of, weights=empty["Repair.Cost"], minlength=60) > 0)
    )
    assert len(machines) >= 2
    for c, rows in (("Machine.Kind", machines[:2]), ("Repair.Cost", np.flatnonzero(empty["Machine.Kind"][of])[:1])):
        found = np.exp(log_given_all(Grounder(data.schema, data.skeleton), c, rows, models, data.values))
        for p, i in zip(found, rows):
            answer = ask.ask(near, (c, int(i)), {k: v for k, v in known.items() if k != (c, i)}, run)
            assert answer["probabilities"] == pytest.approx(p, abs=1e-6)


def test_a_model_learned_with_three_parents_answers_a_question(tmp_path, capsys):
    """``learn-data`` from the user's tables to the exported model and an answer (#3014)."""
    out = tmp_path / "run"
    assert cli.main(["learn-data", str(TABLES / "vehicle-400"), str(out), "--max-parents", "3"]) == 0
    assert (out / "learned/learned.ubf").stat().st_size > 1000
    assert "It predicts 6 of your 7 columns better" in capsys.readouterr().out
    question = ["--node", "Object.ObjectType", "--row", "194", "--out", str(tmp_path / "answer.json")]
    assert cli.main(["ask", str(out / "check/data"), str(out / "learned/theory.json"), *question]) == 0
    assert sum(json.loads((tmp_path / "answer.json").read_text())["probabilities"]) == pytest.approx(1)


def test_no_exact_number_or_key_is_in_the_report_or_the_model(tmp_path):
    """``cells.json`` has the numbers of the user's tables; the files that ``own-data.md`` calls safe to give away don't (#3023)."""
    numbers, keys = made_machines(tmp_path / "mine")
    run = tmp_path / "run"
    assert cli.main(["learn-data", str(tmp_path / "mine"), str(run)]) == 0
    cells = json.loads((run / "check/data/cells.json").read_text())
    assert set(cells) == {"Reading.Temp", "Reading.Part"} and set(cells["Reading.Temp"]) == set(numbers)

    def held(file, words):
        text = file.read_text(encoding="utf-8")
        return [w for w in words if re.search(rf"(?<![\w.]){re.escape(w)}(?![\w])", text)]

    assert len(held(run / "check/data/cells.json", numbers)) == len(set(numbers))  # they would be found
    assert held(run / "check/data/keys.json", keys)
    safe = [run / "report.md", run / "report.json", *(run / "learned").iterdir()]
    assert {"learned.ubf", "learned.owl", "theory.json"} <= {f.name for f in safe}
    for file in safe:
        assert not held(file, [*numbers, *(str(float(x)) for x in numbers), *keys, *RARE]), file.name
    assert "Before you share this folder" in (run / "check/import-report.md").read_text()


@pytest.mark.parametrize("states", [2, 3, 5])
def test_the_most_common_value_is_the_learners_own(states, tmp_path):
    """#3684: towns with no house, with ties and with as many houses as the limit allows. Asked for the town, which reads its houses,
    and for a house, which the town and the other houses say something about."""
    rng, most = np.random.default_rng(states), mode.rows_that_fit(states)
    schema = Schema(
        ["Town", "House"], [FK("at", "House", "Town")], [Attr("Paint", "House", states), Attr("Style", "Town", states)]
    )
    f = Feature(Slot((Step("at", False),), "Paint"), ("MODE",))
    tables = {
        "Paint": ([], rng.dirichlet(np.ones(states), 1)),
        "Style": ([f], rng.dirichlet(np.ones(states), states + 1)),
    }
    families = {
        a.name: {
            "entity_type": a.etype,
            "states": states,
            "arcs": [],
            "map": {
                "features": [feature_to_dict(x) for x in tables[a.name][0]],
                "gate": None,
                "table": tables[a.name][1].tolist(),
                "related": [],
            },
        }
        for a in schema.attrs
    }
    order = ["Paint", "Style"]
    theory = {"format": "mebn-learning-theory/1", "mode_as": "helper", "subclass_shares": {}, "min_support": 20}
    theory |= {"schema": schema_to_dict(schema, order), "families": families}
    (tmp_path / "theory.json").write_text(json.dumps(theory))
    houses = [0, 1, 2, 4, most]
    skel = Skeleton({"Town": 5, "House": sum(houses)}, {"at": np.repeat(np.arange(5), houses)})
    near, run = Near(schema, skel, theory), ask.engine(tmp_path / "theory.json", mode_as="helper")
    net = ve.ground(schema, skel, {}, theory, order)
    tie = {("Paint", 3): 1, ("Paint", 4): 0, ("Paint", 5): 1, ("Paint", 6): 0}  # the town with four houses
    questions = [(("Style", t), {}) for t in range(5)] + [
        (("Style", 3), tie),
        (("Style", 3), {k: v for k, v in tie.items() if k != ("Paint", 6)}),
        (("Paint", 1), {("Style", 2): 1}),
        (("Paint", 7), {("Style", 4): 0, ("Paint", 8): 1, ("Paint", 9): 1}),
    ]
    with ThreadPoolExecutor(4) as pool:
        answers = list(pool.map(lambda x: ask.ask(near, *x, run), questions))
    for (asked, known), answer in zip(questions, answers, strict=True):
        assert answer["calculation"] == "exact" and answer["warnings"] == []
        assert all("as the learner reads it" in x for x in answer["context_failures"])  # a town with no house
        assert answer["probabilities"] == pytest.approx(ve.posterior(net, asked, known), abs=1e-6), (asked, known)


def test_a_model_learned_with_the_most_common_value_opens_and_answers(tmp_path):
    source, choices = towns(tmp_path / "towns")
    out, answer = tmp_path / "run", tmp_path / "answer.json"
    more = ["--choices", str(choices), "--most-common"]
    assert cli.main(["learn-data", str(source), str(out), *more]) == 0
    report = json.loads((out / "learned/export-report.json").read_text())
    assert {f["fidelity"] for f in report["families"].values()} == {"exact"} and not report["approximated"]
    assert report["families"]["Town.Style"]["buildable_on_training_data"]
    theory = json.loads((out / "learned/theory.json").read_text())
    for row in ("0", "1"):  # the first town has 11 houses
        question = ["--node", "Town.Style", "--row", row, "--out", str(answer)]
        assert cli.main(["ask", str(out / "check/data"), str(out / "learned/theory.json"), *question]) == 0
        found = json.loads(answer.read_text())
        (line,) = found["cases"]
        assert line["when"][0]["is"] == "most" and found["calculation"] == "exact"
        state = ["blue", "red", "white"].index(line["when"][0]["state"])
        table = theory["families"]["Town.Style"]["map"]["table"]
        assert found["probabilities"] == pytest.approx(table[state], abs=1e-6)
