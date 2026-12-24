"""What the plug-in's *Ask* page needs of ``ask`` (#3023), without Java: the known values near a row, single values left out or
changed, the answer before them, the cases behind it, and the cells that a state doesn't show."""

import json
import shutil

import numpy as np
import pytest
from test_near import AIRPORT, FLIGHTS, _airport, _answer, _theory, worlds  # noqa: F401 (worlds is a fixture)

from mebn_learning import ask, cli
from mebn_learning.core import Feature, Grounder, Slot, Step, config_index
from mebn_learning.dataio import read_dataset, schema_to_dict, write_dataset
from mebn_learning.importer import import_database
from mebn_learning.near import known_values

PICTURE = "docs/evidence/design-0.3.0-pictures/vehicle-400"  # the tables of the design's picture 12


# --- the lines of the tables --------------------------------------------------------------------------------------


def test_the_line_of_a_value_is_the_one_the_learner_counts_it_in(worlds):  # noqa: F811
    """Against the learner's own index of every row, on random models with links both ways and gates."""
    seen = {"gated": 0, "some": 0, "none": 0, "is": 0}
    for near, schema, _theory_, _net, asked, _known in worlds[::4]:
        rng = np.random.default_rng(len(asked[0]) + asked[1])
        values = {a.name: rng.integers(a.r, size=near.skel.n[a.etype]) for a in schema.attrs}
        known, g = known_values(schema, values), Grounder(schema, near.skel)
        for a in schema.attrs:
            cols, cards = [], []
            for f in near.features[a.name]:
                col, card = g.column(a.etype, f, values)
                cols.append(col)
                cards.append(card)
            index, default = config_index(cols, cards, near.skel.n[a.etype])
            inside = g.gate_mask(near.gates[a.name], a.etype)
            for i in range(near.skel.n[a.etype]):
                place, says = near.line((a.name, i), known)
                assert place == (index[i] if inside[i] else default)
                assert [x[2:] for x in says] == [
                    ("is", c[i]) if f.agg[0] == "VALUE" else ("some" if c[i] else "none", f.agg[1])
                    for f, c in zip(near.features[a.name] if inside[i] else [], cols, strict=False)
                ]
                seen["gated"] += not inside[i]
                for x in says:
                    seen[x[2]] += 1
    assert min(seen.values()) > 20  # each kind was there


def test_a_line_is_open_only_when_an_unknown_value_can_change_it():
    near, known = _airport(4)  # only the last flight is late
    busy = ("Busy", 0)
    assert near.line(busy, known)[0] == 1
    del known["Late", 0]
    assert near.line(busy, known)[0] == 1  # one late flight is enough
    known["Late", 3] = 0
    assert near.line(busy, known) == (None, [])
    known["Late", 0] = 0
    assert near.line(busy, known)[0] == 0
    del known["Late", 2]
    assert near.line(("Lost", 2), known) == (None, []) and near.line(("Lost", 1), known)[0] == 0


def test_the_answer_comes_from_no_other_table_than_those_named(worlds):  # noqa: F811
    """With every other table replaced by a random one, the answer is the same; with a named one replaced, it can change."""
    others, changed = 0, 0
    for k, (near, schema, theory, _net, asked, known) in enumerate(worlds):
        q = near.question(asked, known)
        named = {a for a, _ in near.read_from(q)}
        rng = np.random.default_rng(k)

        def answer(which, near=near, schema=schema, theory=theory, q=q, rng=rng):
            fams = {}
            for a, fam in theory["families"].items():
                t = np.asarray(fam["map"]["table"])
                new = rng.dirichlet(np.ones(t.shape[1]), size=len(t)).tolist() if a in which else t.tolist()
                fams[a] = {"map": {**fam["map"], "table": new}}
            me = near.name(near.type_of[q.asked[0]], q.asked[1])
            return _answer(schema, {**theory, "families": fams}, near.world(q), q.asked[0], me)

        same, rest = answer(set()), theory["families"].keys() - named
        assert answer(rest) == pytest.approx(same, abs=1e-9)
        others += bool(rest)
        changed += abs(answer(named) - same).max() > 1e-6
    assert others > 40 and changed > 150


# --- the command, on tables of the user ---------------------------------------------------------------------------


def _engine(theory, *_):
    """UnBBayes' part, played by the learner's own exact inference."""
    learned = json.loads(theory.read_text())
    schema = ask.schema_from_dict(learned["schema"])[0]

    def run(world, attr, entity):
        p = [float(x) for x in _answer(schema, learned, world, attr, entity)]
        return {"built": True, "exact": p, "states": [f"s{k}" for k in range(len(p))], "warnings": []}

    return run


@pytest.fixture(scope="module")
def flights(tmp_path_factory):
    """Six airports, and 60 flights at two of them: *Dest* has 12 values, so some become *other*; *Miles* is in groups, with an empty cell."""
    d = tmp_path_factory.mktemp("flights")
    src = d / "mine"
    src.mkdir()
    (src / "Port.csv").write_text("code,busy\nJFK,yes\nLGA,no\nBOS,yes\nDEN,no\nMIA,no\nORD,yes\n")
    often = ["ATL", "BOS", "DEN", "IAH", "LAX", "MIA", "ORD"] * 7  # 49 flights
    rare = ["SEA", "SEA", "SEA", "SFO", "SFO", "PHX", "PHX", "TPA", "TPA", "SLC", "SLC"]
    rows = [
        f"{i},{'JFK' if i % 3 else 'LGA'},{dest},{'' if i == 5 else 100 + 7 * i + 0.5},{'yes' if i % 4 == 0 else 'no'}"
        for i, dest in enumerate(often + rare)
    ]
    (src / "Flight.csv").write_text("\n".join(["id,port,dest,miles,late", *rows]) + "\n")
    spec = {
        "tables": {"Port": {"primary_key": ["code"]}, "Flight": {"primary_key": ["id"]}},
        "foreign_keys": [{"table": "Flight", "columns": ["port"], "references": "Port"}],
    }
    (src / "database.json").write_text(json.dumps(spec))
    assert cli.main(["check-data", str(src), str(d / "run")]) == 0
    data = d / "run/data"
    schema, order, *_ = read_dataset(data)
    size = {a.name: a.r for a in schema.attrs}

    def family(attr, *feats):
        lines = int(np.prod([size[f.slot.attr] if f.agg[0] == "VALUE" else 2 for f in feats])) if feats else 1
        table = np.random.default_rng(len(attr)).dirichlet(np.ones(size[attr]), size=lines)
        return list(feats), None, table

    def of(c):
        return Feature(Slot((), f"Flight.{c}"), ("VALUE",))

    some_late = Feature(Slot((Step("Flight.port", False),), "Flight.late"), ("ANY", 1))
    theory = _theory(
        {
            "Flight.dest": family("Flight.dest"),
            "Flight.miles": family("Flight.miles", of("dest")),
            "Flight.late": family("Flight.late", of("dest"), of("miles")),
            "Port.busy": family("Port.busy", some_late),
        }
    )
    for k, fam in enumerate(theory["families"].values()):
        fam["map"]["rows"] = [{"cases": 100 * k + i, "low": i == 0} for i in range(len(fam["map"]["table"]))]
    (d / "theory.json").write_text(json.dumps({**theory, "schema": schema_to_dict(schema, order)}))
    return d


@pytest.fixture
def asked(flights, tmp_path, monkeypatch, capsys):
    """Asks with these options: the file and the printed line, or the error."""
    monkeypatch.setattr(ask, "engine", _engine)

    def run(node, key, *more, known=None, data=flights / "run/data", theory=flights / "theory.json"):
        out, file = tmp_path / "out.json", tmp_path / "known.json"
        out.unlink(missing_ok=True)
        if known is not None:
            file.write_text(known if isinstance(known, str) else json.dumps(known))
            more = [*more, "--known", str(file)]
        code = cli.main(["ask", str(data), str(theory), "--node", node, "--key", key, "--out", str(out), *more])
        said = capsys.readouterr()
        assert out.exists() == (code == 0)
        return (json.loads(out.read_text()), said.out) if code == 0 else said.err

    return run


def _by(values):
    return {(k["node"], k["row"]): k for k in values}


def test_the_list_has_what_is_known_in_the_words_and_cells_of_the_tables(asked, monkeypatch):
    with monkeypatch.context() as m:
        m.setattr(ask, "engine", None)  # it needs no Java
        found, said = asked("Flight.late", "52", "--list")
    assert found["schema"] == "mebn-learning/known/1" and found["in_tables"]["state"] == "yes"
    n = sum(k["used"] for k in found["known"])
    assert said == f"Flight.late of id 52: the answer rests on {n} known values\n"
    assert {(k["node"], k["row"]) for k in found["known"] if k["used"]} == set(
        _by(asked("Flight.late", "52")[0]["known"])
    )
    known = _by(found["known"])
    assert ("Flight.late", 52) not in known  # what is asked
    dest, miles = known["Flight.dest", 52], known["Flight.miles", 52]
    assert (dest["state"], dest["cell"], dest["used"], dest["left_out"]) == ("other", "SFO", True, False)
    assert miles["cell"] == "464.5" and miles["limits"]["over"] < 464.5
    assert miles["limits"]["up_to"] is None or miles["limits"]["up_to"] >= 464.5
    assert miles["state"] == found["columns"]["Flight.miles"]["states"][miles["state_number"]]
    assert found["columns"]["Flight.miles"]["limits"][miles["state_number"]] == miles["limits"]
    assert found["columns"]["Flight.miles"]["states"][-1] == "missing"
    assert found["columns"]["Flight.dest"]["states"][-1] == "other"
    other = found["other"]["Flight.dest"]
    assert found["columns"]["Flight.dest"]["states"][other["state_number"]] == "other"
    assert (
        "SFO" in other["values"]
        and len(other["values"]) == other["different"]
        and set(found["other"]) == {"Flight.dest"}
    )


def test_an_empty_cell_and_a_kept_value_are_shown_as_they_are(asked):
    known = _by(asked("Flight.late", "5", "--list")[0]["known"])
    assert known["Flight.miles", 5]["cell"] is None and known["Flight.miles", 5]["state"] == "missing"
    assert "limits" not in known["Flight.miles", 5]
    dest = _by(asked("Flight.late", "7", "--list")[0]["known"])["Flight.dest", 7]
    assert dest["cell"] == dest["state"] == "ATL"
    busy = asked("Port.busy", "JFK", "--list")[0]
    assert "cell" not in busy["in_tables"]  # its state says it all


def test_a_value_can_be_left_out_or_changed(asked):
    whole, _ = asked("Flight.late", "52")
    assert whole["in_tables"] == {"state": "yes", "state_number": 1}  # what the tables have there; the model isn't told
    assert whole["other"] == asked("Flight.late", "52", "--list")[0]["other"] and set(whole["other"]) == {"Flight.dest"}
    assert (
        asked("Port.busy", "JFK")[0]["other"] == asked("Port.busy", "JFK", "--list", "--observe", "")[0]["other"] == {}
    )
    miles = _by(whole["known"])["Flight.miles", 52]["state_number"]
    out = {"node": "Flight.miles", "row": 52, "state_number": None}
    without, _ = asked("Flight.late", "52", known=[out])
    assert ("Flight.miles", 52) not in _by(without["known"])
    assert without["probabilities"] != pytest.approx(whole["probabilities"], abs=1e-6)
    listed = _by(asked("Flight.late", "52", "--list", known=[out])[0]["known"])["Flight.miles", 52]
    assert (listed["left_out"], listed["used"], listed["state_number"]) == (
        True,
        False,
        miles,
    ) and "changed" not in listed

    new = (miles + 1) % 2
    what_if, _ = asked("Flight.late", "52", known=[{**out, "state_number": new}])
    entry = _by(what_if["known"])["Flight.miles", 52]
    assert entry["changed"] and entry["state_number"] == new and "cell" not in entry
    assert entry["in_tables"]["state_number"] == miles and entry["in_tables"]["cell"] == "464.5"
    assert what_if["probabilities"] != pytest.approx(whole["probabilities"], abs=1e-6)
    assert "changed" not in _by(what_if["known"])["Flight.dest", 52]

    same, _ = asked("Flight.late", "52", known=[{**out, "state_number": miles}])
    assert same == whole  # the value of the tables is no change
    # it also gives a value that --observe took away
    back, _ = asked("Flight.late", "52", "--observe", "Flight.dest", known=[{**out, "state_number": miles}])
    assert back["probabilities"] == pytest.approx(
        asked("Flight.late", "52", "--observe", "Flight.dest,Flight.miles")[0]["probabilities"]
    )


def test_the_answer_before_the_known_values(asked, monkeypatch):
    whole, _ = asked("Flight.late", "52", "--before")
    alone, _ = asked("Flight.late", "52", "--observe", "")
    assert whole["before"] == {k: alone[k] for k in ("probabilities", "calculation", "rows")}
    assert whole["before"]["probabilities"] != pytest.approx(whole["probabilities"], abs=1e-6)
    assert "before" not in alone

    def only_with_values(theory, *_):
        run = _engine(theory)

        def small(world, attr, entity):
            if all(s is None for v in world["states"]["values"].values() for s in v):
                return {"built": False, "error": "a table too large", "code": "TOO_LARGE"}
            return run(world, attr, entity)

        return small

    monkeypatch.setattr(ask, "engine", only_with_values)
    answer, _ = asked("Flight.late", "52", "--before")
    assert answer["probabilities"] == whole["probabilities"]  # it stands without the other
    assert set(answer["before"]) == {"no_answer"} and "too large" in answer["before"]["no_answer"]


def test_the_cases_behind_an_answer(asked, flights):
    answer, _ = asked("Port.busy", "JFK")
    late = [{"node": "Flight.late", "link": "~Flight.port", "is": "some", "state": "yes"}]
    assert answer["cases"] == [{"node": "Port.busy", "values": 1, "when": late, "cases": 301, "low": False}]

    # the asked value's own table comes first
    answer, _ = asked("Flight.miles", "52", known=[{"node": "Flight.dest", "row": 52, "state_number": None}])
    assert [c["node"] for c in answer["cases"]] == ["Flight.miles", "Flight.dest", "Flight.late"]

    # the port says something about its flight, and whether the flight is late depends on two other values
    answer, _ = asked("Flight.late", "52")
    known, top = _by(answer["known"]), int(np.argmax(answer["probabilities"]))
    own = answer["cases"][0]
    dest, miles = (known[f"Flight.{c}", 52]["state_number"] for c in ("dest", "miles"))
    size = len(asked("Flight.late", "52", "--list")[0]["columns"]["Flight.miles"]["states"])
    assert own["node"] == "Flight.late" and own["cases"] == 200 + dest * size + miles
    assert [(w["node"], w["link"], w["is"], w["state"]) for w in own["when"]] == [
        (f"Flight.{c}", "same entity", "is", known[f"Flight.{c}", 52]["state"]) for c in ("dest", "miles")
    ]
    assert [c["node"] for c in answer["cases"]] == [
        "Flight.late"
    ]  # another late flight already settles the port's line

    # without the miles, the line hangs on them; their own table is behind the answer now
    answer, _ = asked("Flight.late", "52", known=[{"node": "Flight.miles", "row": 52, "state_number": None}])
    cases = {c["node"]: c for c in answer["cases"]}
    assert cases["Flight.late"] == {"node": "Flight.late", "values": 1, "when": [], "cases": None, "low": None}
    assert cases["Flight.miles"]["cases"] == 100 + dest and cases["Flight.miles"]["low"] is (dest == 0)

    # the most likely answer decides the lines of what depends on it
    answer, _ = asked("Flight.dest", "52")
    names, top = answer["states"], int(np.argmax(answer["probabilities"]))
    cases = {c["node"]: c for c in answer["cases"]}
    assert cases["Flight.miles"]["when"][0]["state"] == names[top] and cases["Flight.miles"]["cases"] == 100 + top


def test_values_read_from_one_line_are_counted_together(asked, tmp_path):
    near, known = _airport(5)
    order = [a.name for a in AIRPORT.attrs]
    values = {a.name: np.array([known[a.name, i] for i in range(near.skel.n[a.etype])]) for a in AIRPORT.attrs}
    write_dataset(tmp_path / "d", AIRPORT, order, near.skel, values)
    fams = json.loads(json.dumps(FLIGHTS))
    (tmp_path / "t.json").write_text(json.dumps({**fams, "schema": schema_to_dict(AIRPORT, order)}))
    record = ask.ask_file(tmp_path / "d", tmp_path / "t.json", "Busy", "0", tmp_path / "o.json", ["Lost"])
    assert record["cases"] is None  # a theory without the counts
    assert record["known"][0]["state"] == 0 and record["other"] == {}  # no names in this folder: the number
    for fam in fams["families"].values():
        fam["map"]["rows"] = [{"cases": 7, "low": True}] * len(fam["map"]["table"])
    (tmp_path / "t.json").write_text(json.dumps({**fams, "schema": schema_to_dict(AIRPORT, order)}))
    record = ask.ask_file(tmp_path / "d", tmp_path / "t.json", "Busy", "0", tmp_path / "o.json", ["Lost"])
    late = next(c for c in record["cases"] if c["node"] == "Late")
    assert (late["values"], late["cases"], late["low"]) == (5, 7, True)


@pytest.mark.parametrize(
    ("known", "says"),
    [
        ("{", "isn't JSON"),
        ({}, "isn't a list of values"),
        ([3], "isn't a list of values"),
        ([{"node": "Flight.dest", "row": 52}], "and nothing else: state_number"),
        ([{"node": "Flight.dest", "row": 52, "state_number": 0, "state": "x"}], "and nothing else: state"),
        ([{"node": 3, "row": 52, "state_number": 0}], "the tables have no '3'"),
        ([{"node": "Flight.to", "row": 52, "state_number": 0}], "the tables have no 'Flight.to'"),
        ([{"node": "Flight.dest", "row": 60, "state_number": 0}], "has no row 60: give a number from 0 to 59"),
        ([{"node": "Flight.dest", "row": -1, "state_number": 0}], "has no row -1"),
        ([{"node": "Flight.dest", "row": True, "state_number": 0}], "has no row True"),
        ([{"node": "Flight.dest", "row": 52, "state_number": 99}], "has no state 99"),
        ([{"node": "Port.busy", "row": 0, "state_number": 2}], "has no state 2: give a number from 0 to 1"),
        ([{"node": "Flight.dest", "row": 52, "state_number": "SFO"}], "has no state 'SFO'"),
        ([{"node": "Flight.late", "row": 52, "state_number": 1}], "is what you ask about"),
        ([{"node": "Flight.dest", "row": 52, "state_number": 0}] * 2, "is there twice"),
    ],
)
def test_a_wrong_file_of_values_is_refused(asked, known, says):
    assert says in asked("Flight.late", "52", known=known)
    assert says in asked("Flight.late", "52", "--list", known=known)


@pytest.mark.parametrize("more", [["--before"], ["--max-rows", "3"]])
def test_the_list_takes_no_option_of_an_answer(asked, more):
    assert "--list asks nothing" in asked("Flight.late", "52", "--list", *more)


def test_the_values_in_the_designs_picture(tmp_path, monkeypatch, capsys):
    """Picture 12: the eight known values, the answer, the one before it, and the cases of its two tables."""
    run, theory, out = tmp_path / "run", tmp_path / "learned/theory.json", tmp_path / "out.json"
    assert cli.main(["check-data", PICTURE, str(run)]) == 0
    assert not (run / "data/cells.json").exists()  # no numbers and nothing merged
    assert cli.main(["learn", str(run / "data"), "--out", str(theory.parent), "--aggregators", "VALUE,ANY"]) == 0
    monkeypatch.setattr(ask, "engine", _engine)
    question = [
        "ask",
        str(run / "data"),
        str(theory),
        "--node",
        "Object.ObjectType",
        "--key",
        "0:o195",
        "--out",
        str(out),
    ]
    assert cli.main([*question, "--list"]) == 0
    known = json.loads(out.read_text())["known"]
    assert [(k["node"].split(".")[1], k["key"]["id"], k["state"]) for k in known] == [
        ("Speed", "0:o195|0:T0", "Slow"),
        ("Speed", "0:o195|0:T1", "Slow"),
        ("TerrainType", "0:r1", "VeryRough"),
        ("Weather", "0:r1", "Clear"),
        ("GISReport", "0:p195", "VeryRough"),
        ("ImageTypeReport", "0:p195", "Tracked"),
        ("MTI", "0:p195|0:T0", "Slow"),
        ("MTI", "0:p195|0:T1", "Slow"),
    ]
    assert [k["node"] for k in known if not k["used"]] == ["Region.Weather", "Report.GISReport"]  # the terrain is known
    assert not any(k["left_out"] for k in known)  # they are known all the same
    ticked = "Region.TerrainType,Region.Weather,Report.GISReport,Report.ImageTypeReport"
    assert cli.main([*question, "--observe", ticked, "--before"]) == 0
    answer = json.loads(out.read_text())
    assert answer["states"] == ["NonVehicle", "Tracked", "Wheeled"]
    assert answer["probabilities"] == pytest.approx([0.009, 0.973, 0.018], abs=6e-4)
    assert answer["before"]["probabilities"] == pytest.approx([0.098, 0.479, 0.423], abs=6e-4)
    assert [(c["node"], c["cases"]) for c in answer["cases"]] == [
        ("Object.ObjectType", 226),
        ("Report.ImageTypeReport", 200),
    ]


def test_the_cells_go_when_other_tables_come(flights, tmp_path):
    data = tmp_path / "data"
    shutil.copytree(flights / "run/data", data)
    cells = json.loads((data / "cells.json").read_text())
    assert set(cells) == {"Flight.dest", "Flight.miles"} and all(len(c) == 60 for c in cells.values())
    import_database(PICTURE, data)
    assert not (data / "cells.json").exists()

    run = tmp_path / "run"
    shutil.copytree(flights / "run", run)
    assert cli.main(["check-data", PICTURE, str(run)]) == 0  # a new check in the same folder
    assert not (run / "data/cells.json").exists()


RARE = ("zeta", "eta", "theta")  # parts that become *other*


def made_machines(folder):
    """45 machines and 400 readings, two of them in the middle of the table with a machine that isn't there. The numbers
    and the keys of the readings that stay."""
    rng = np.random.default_rng(3)
    folder.mkdir()
    machines = [f"mqx{i},{('Press', 'Drill', 'Saw')[i % 3]}" for i in range(45)]
    (folder / "Machine.csv").write_text("\n".join(["id,Kind", *machines]) + "\n")
    rows, numbers, keys = [], [], [f"mqx{i}" for i in range(45)]
    for i in range(400):
        m = int(rng.integers(45))
        temp = f"{60 + 10 * (m % 3) + 3 * rng.normal():.5f}"
        part = rng.choice(["a", "b", "c", "d", "e", *RARE], p=[0.3, 0.25, 0.2, 0.1, 0.09, 0.03, 0.02, 0.01])
        lost = i in (100, 250)
        rows.append(f"rqx{i},{'gone' if lost else f'mqx{m}'},{temp},{part},{'yes' if float(temp) > 72 else 'no'}")
        if not lost:
            numbers.append(temp)
            keys.append(f"rqx{i}")
    (folder / "Reading.csv").write_text("\n".join(["id,machine,Temp,Part,Stopped", *rows]) + "\n")
    spec = {
        "tables": {"Machine": {"primary_key": ["id"]}, "Reading": {"primary_key": ["id"]}},
        "foreign_keys": [{"table": "Reading", "columns": ["machine"], "references": "Machine"}],
    }
    (folder / "database.json").write_text(json.dumps(spec))
    return numbers, keys


def test_each_row_has_its_own_cells_also_after_rows_left_out(tmp_path):
    """Two rows in the middle are left out. For the column in groups and the one with *other*, every kept row has the cell
    of its key, and the state that the learner reads is the one of that cell."""
    made_machines(tmp_path / "mine")
    assert cli.main(["check-data", str(tmp_path / "mine"), str(tmp_path / "run")]) == 0
    data = tmp_path / "run/data"
    lines = [r.split(",") for r in (tmp_path / "mine/Reading.csv").read_text().split()[1:]]
    mine = {r[0]: (r[2], r[3]) for r in lines}
    keys = [k for (k,) in json.loads((data / "keys.json").read_text())["Reading"]["keys"]]
    assert len(keys) == 398 and keys[99:101] == ["rqx99", "rqx101"] and keys[-1] == "rqx399"
    cells = json.loads((data / "cells.json").read_text())
    assert list(zip(cells["Reading.Temp"], cells["Reading.Part"], strict=True)) == [mine[k] for k in keys]

    values = read_dataset(data)[3]
    cuts = json.loads((data / "groups.json").read_text())["Reading.Temp"]["cuts"]
    assert [int(np.searchsorted(cuts, float(x))) for x in cells["Reading.Temp"]] == values["Reading.Temp"].tolist()
    names = json.loads((data / "labels.json").read_text())["Reading.Part"]
    other = json.loads((data / "merged.json").read_text())["Reading.Part"]["state"]
    assert set(cells["Reading.Part"]) - set(names) == set(RARE)
    assert [names.index(x) if x in names else other for x in cells["Reading.Part"]] == values["Reading.Part"].tolist()
