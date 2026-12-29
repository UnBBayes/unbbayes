"""The rows a question needs (#3015), without Java: the world that ``near.py`` writes for UnBBayes is read back and
answered by the learner's own exact inference (``ve.py``), and compared with the answer from all rows."""

import json
import sys

import numpy as np
import pytest

from mebn_learning import ask, cli, compare, ve
from mebn_learning.core import (
    FK,
    Attr,
    Feature,
    Gate,
    Schema,
    Skeleton,
    Slot,
    Step,
    random_schema,
    random_skeleton,
    random_theory,
    sample,
)
from mebn_learning.dataio import feature_to_dict, gate_to_dict, schema_to_dict, write_dataset
from mebn_learning.mtheory import identifier
from mebn_learning.near import CannotCut, Near, NotExact, known_values


def _theory(families: dict) -> dict:
    """``theory.json``'s part that the ground network reads: attribute -> (features, gate, table)."""
    return {
        "families": {
            a: {
                "map": {
                    "features": [feature_to_dict(f) for f in feats],
                    "gate": gate_to_dict(gate),
                    "table": np.asarray(table).tolist(),
                }
            }
            for a, (feats, gate, table) in families.items()
        }
    }


def _answer(schema: Schema, theory: dict, world: dict, asked: str, entity: str) -> np.ndarray:
    """What the model says in the world of a findings file, with nothing but what the file holds."""
    at = {e: i for names in world["entities"].values() for i, e in enumerate(names)}
    fk = {}
    for f in schema.fks:
        pairs = world["relations"][f.name]
        assert [s for s, _ in pairs] == world["entities"][f.src]  # every relation of every row is given (#2118)
        fk[f.name] = np.array([at[d] for _, d in pairs], dtype=int)
    n = {t: len(world["entities"][t]) for t in schema.types}
    skel = Skeleton(n, fk, {s: np.array(v, dtype=bool) for s, v in world["subclasses"].items()})
    known = {
        (a, i): s for a, states in world["states"]["values"].items() for i, s in enumerate(states) if s is not None
    }
    assert (asked, at[entity]) not in known
    return ve.posterior(ve.ground(schema, skel, {}, theory, list(theory["families"])), (asked, at[entity]), known)


@pytest.fixture(scope="module")
def worlds():
    """Random schemas, links and models with gates, their data, and a question about each with some values known."""
    out = []
    for seed in [*range(40), 85, 999]:  # 85 and 999: a cut once left out a row that a value which stayed depended on
        rng = np.random.default_rng(seed)
        schema = random_schema(rng, 3, 1)
        skel = random_skeleton(rng, schema, {"T0": 3, "T1": 5, "T2": 7})
        truth = random_theory(rng, schema, max_len=2, max_parents=2, p_gate=0.4)
        fams = {}
        for f in truth.families.values():
            feats = [Feature(x.slot, ("ANY", 0)) if x.agg[0] == "MODE" else x for x in f.features]
            f.features = feats
            cards = [2 if x.agg[0] == "ANY" else schema.attr(x.slot.attr).r for x in feats]
            f.table = rng.dirichlet(np.ones(schema.attr(f.child).r), size=int(np.prod(cards)) if cards else 1)
            fams[f.child] = (feats, f.gate, f.table if f.gate is None else np.vstack([f.table, f.default]))
        values = sample(rng, truth, skel)
        theory = _theory(fams)
        net = ve.ground(schema, skel, values, theory, truth.order)
        everything = known_values(schema, values)
        for _ in range(4):
            a = schema.attrs[rng.integers(len(schema.attrs))]
            share = rng.choice([0, 0.4, 0.8, 1])
            known = {k: v for k, v in everything.items() if rng.random() < share}
            asked = a.name, int(rng.integers(skel.n[a.etype]))
            known.pop(asked, None)
            out.append((Near(schema, skel, theory), schema, theory, net, asked, known))
    return out


def test_the_near_rows_give_the_answer_of_all_rows(worlds):
    fewer = 0
    for near, schema, theory, net, asked, known in worlds:
        q = near.question(asked, known)
        assert not q.approximate
        got = _answer(schema, theory, near.world(q), asked[0], near.name(near.type_of[asked[0]], asked[1]))
        assert got == pytest.approx(ve.posterior(net, asked, known), abs=1e-9)
        fewer += len(q.rows) < 15
    assert fewer > len(worlds) / 2


def test_known_rows_that_make_no_difference_to_a_link_are_left_out_and_nothing_changes(worlds):
    """#3230: the answer stays that of all rows. A left-out row that is in the file for another reason keeps its known value:
    without it, the link reads the row as unknown, and answers are wrong."""
    smaller = kept = wrong = 0
    for near, schema, theory, net, asked, known in worlds:
        q = near.question(asked, known)
        assert q.known.items() <= known.items() and not q.settled.keys() & q.used.keys()
        all_read = {near.row(p) for n in q.computed for p in near.parents(n)}
        smaller += not all_read <= q.rows
        world, me = near.world(q), near.name(near.type_of[asked[0]], asked[1])
        without = 0
        for (a, i), v in q.settled.items():
            t = near.type_of[a]
            if near.name(t, i) in world["entities"][t]:
                at = world["entities"][t].index(near.name(t, i))
                assert world["states"]["values"][a][at] == v
                world["states"]["values"][a][at] = None
                without += 1
        if without:
            kept += 1
            got = _answer(schema, theory, world, asked[0], me)
            wrong += abs(got - ve.posterior(net, asked, known)).max() > 1e-6
    assert smaller > 20 and kept > 10 and wrong > 5


def test_a_cut_answers_exactly_with_what_is_still_known(worlds):
    """Leaving rows out may forget something, and never says anything false: the answer is that of all rows with only the
    values that are left. A cut that can't do that is refused."""
    cuts = refused = 0
    for near, schema, theory, net, asked, known in worlds:
        q = near.question(asked, known)
        for most in range(1, len(q.rows)):
            try:
                c = near.cut(q, most)
            except CannotCut as e:
                assert most < e.fewest <= len(q.rows)
                refused += 1
                continue
            assert len(c.rows) <= most and c.approximate and c.rows | c.left_out == q.rows
            assert c.used.items() <= q.used.items() and c.known.items() <= q.known.items()
            got = _answer(schema, theory, near.world(c), asked[0], near.name(near.type_of[asked[0]], asked[1]))
            assert got == pytest.approx(ve.posterior(net, asked, c.known), abs=1e-9)
            cuts += 1
    assert cuts > 100 and refused > 100


# --- an airport, its flights and their bags -----------------------------------------------------------------------

AIRPORT = Schema(
    ["Airport", "Flight", "Bag"],
    [FK("at", "Flight", "Airport"), FK("on", "Bag", "Flight")],
    [Attr("Late", "Flight", 2), Attr("Busy", "Airport", 2), Attr("Lost", "Bag", 2)],
)
ANY_LATE = Feature(Slot((Step("at", False),), "Late"), ("ANY", 1))
FLIGHTS = _theory(
    {
        "Late": ([], None, [[0.7, 0.3]]),
        "Busy": ([ANY_LATE], None, [[0.9, 0.1], [0.2, 0.8]]),
        "Lost": ([Feature(Slot((Step("on", True),), "Late"), ("VALUE",))], None, [[0.95, 0.05], [0.6, 0.4]]),
    }
)


def _airport(n: int) -> tuple[Near, dict]:
    """``n`` flights at one airport, each with a bag. Only the last flight is late."""
    skel = Skeleton({"Airport": 1, "Flight": n, "Bag": n}, {"at": np.zeros(n, dtype=int), "on": np.arange(n)})
    late = np.zeros(n, dtype=int)
    late[-1] = 1
    values = {"Late": late, "Busy": np.zeros(1, dtype=int), "Lost": np.zeros(n, dtype=int)}
    return Near(AIRPORT, skel, FLIGHTS), known_values(AIRPORT, values)


def _engine(limit: int, calls: list):
    """Answers a world of at most ``limit`` rows, and finds a larger one too large, as UnBBayes does."""

    def run(world, attr, entity):
        size = sum(len(v) for v in world["entities"].values())
        calls.append(size)
        if size > limit:
            return {"built": False, "code": "TOO_LARGE", "error": "a table too large"}
        p = list(_answer(AIRPORT, FLIGHTS, world, attr, entity))
        return {"built": True, "exact": p, "states": [f"{attr}_s{k}" for k in range(len(p))], "warnings": []}

    return run


@pytest.mark.parametrize("max_rows", [None, *range(1, 9)])
@pytest.mark.parametrize("limit", [3, 6, 8, 100])
def test_the_one_late_flight_is_never_forgotten(max_rows, limit):
    """#3015: past a limit, the answer is the full one or none, never the one for "no flight is late" (0.9, 0.1)."""
    near, known = _airport(7)
    try:
        answer = ask.ask(near, ("Busy", 0), known, _engine(limit, []), max_rows)
    except ask.NoAnswer:
        assert max_rows is not None or limit < 9  # the airport, its 7 flights, and one row for the type Bag
        return
    assert answer["probabilities"] == pytest.approx([0.2, 0.8])
    assert answer["calculation"] == "exact" and answer["rows"]["left_out"] == 0


def test_an_answer_that_leaves_rows_out_says_so():
    near, known = _airport(6)
    bags = {k: v for k, v in known.items() if k[0] == "Lost"}  # the flights aren't known: their bags say something
    whole = ask.ask(near, ("Busy", 0), bags, _engine(100, []))
    assert whole["rows"] == {"used": 13, "left_out": 0} and "calculated exactly" in ask.line(whole)
    calls = []
    cut = ask.ask(near, ("Busy", 0), bags, _engine(11, calls))
    assert cut["calculation"] == "approximate" and cut["rows"]["left_out"] == len(bags) - len(cut["known"]) > 0
    assert cut["probabilities"] != pytest.approx(whole["probabilities"], abs=1e-4)
    assert "approximate: leaves out" in ask.line(cut) and "exactly" not in ask.line(cut)
    assert len(calls) <= 4
    limited = ask.ask(near, ("Busy", 0), bags, _engine(100, []), max_rows=9)
    assert limited["rows"] == {"used": 9, "left_out": 4} and limited["calculation"] == "approximate"


def test_a_question_that_stays_too_large_names_the_link():
    near, known = _airport(30)
    calls = []
    with pytest.raises(ask.NoAnswer, match=r"Busy of Airportx0 depends on Late in 30 linked rows \(through at\)"):
        ask.ask(near, ("Busy", 0), {k: v for k, v in known.items() if k[0] == "Lost"}, _engine(20, calls))
    assert calls == [61, 32]  # all rows, then those that must stay (a type with none has one row)


@pytest.mark.parametrize("fits", [0, 1])
def test_a_question_not_built_for_another_reason_is_not_asked_with_fewer_rows(fits):
    """#3239: a smaller question might get an answer, and hide the reason. ``fits``: how many calls are too large first."""
    near, known = _airport(6)
    calls = []

    def run(world, attr, entity):
        calls.append(world)
        return {"built": False, "error": "a defect", **({"code": "TOO_LARGE"} if len(calls) <= fits else {})}

    with pytest.raises(ask.NoAnswer, match="^no answer: a defect$"):
        ask.ask(near, ("Busy", 0), {k: v for k, v in known.items() if k[0] == "Lost"}, run)
    assert len(calls) == fits + 1


def test_a_question_that_does_not_fit_with_nothing_to_leave_out_is_asked_once():
    near, _ = _airport(30)
    calls = []
    with pytest.raises(ask.NoAnswer, match="too large"):
        ask.ask(near, ("Busy", 0), {}, _engine(20, calls))  # nothing is known, so every flight counts
    assert len(calls) == 1


@pytest.mark.parametrize("late", [[], [57], [3, 57, 199], range(200)], ids=len)
def test_200_known_flights_are_answered_with_the_tables_numbers(late):
    """#3230: with "is any flight late?", one late flight says it all, and the others say nothing."""
    near, known = _airport(200)
    known = {n: int(n[1] in late) if n[0] == "Late" else v for n, v in known.items()}
    calls = []
    answer = ask.ask(near, ("Busy", 0), known, _engine(4, calls))  # an airport, a late flight; a bag and its flight
    assert len(calls) == 1 and answer["probabilities"] == pytest.approx([0.2, 0.8] if late else [0.9, 0.1])
    assert answer["calculation"] == "exact" and answer["rows"] == {"used": 1 + bool(late), "left_out": 0}
    assert len(answer["known"]) == 200  # the answer rests on all of them: an unknown one would change it
    del known["Late", 60], known["Late", 61]
    assert ("Flight", 60) in near.question(("Busy", 0), known).rows


def test_only_a_link_that_asks_is_any_of_them_leaves_known_rows_out():
    """A value read as it is keeps its row; and with two questions over one link, each value asked for keeps one row."""
    near, _ = _airport(4)
    schema = Schema(AIRPORT.types, AIRPORT.fks, [Attr("Late", "Flight", 3), *AIRPORT.attrs[1:]])
    late = Slot((Step("at", False),), "Late")
    of_flight = Feature(Slot((Step("on", True),), "Late"), ("VALUE",))
    known = {("Late", 0): 0, ("Late", 1): 1, ("Late", 2): 1, ("Late", 3): 2}

    def rows(*features):
        families = {
            "Late": ([], None, [[0.5, 0.3, 0.2]]),
            "Busy": (list(features), None, np.full((2 ** len(features), 2), 0.5)),
            "Lost": ([of_flight], None, np.full((3, 2), 0.5)),
        }
        n = Near(schema, near.skel, _theory(families))
        assert n.question(("Lost", 2), known).rows == {("Bag", 2), ("Flight", 2)}
        return {i for t, i in n.question(("Busy", 0), known).rows if t == "Flight"}

    assert rows(Feature(late, ("ANY", 1))) == {1}
    assert rows(Feature(late, ("ANY", 1)), Feature(late, ("ANY", 2))) == {1, 3}
    assert rows(Feature(late, ("ANY", 1)), Feature(late, ("MODE",))) == {0, 1, 2, 3}


def test_the_asked_value_is_never_given():
    near, known = _airport(3)
    q = near.question(("Late", 2), known)
    assert ("Late", 2) in known and ("Late", 2) not in q.used
    assert q.used == {("Busy", 0): 0, ("Lost", 2): 0} and q.settled == {("Late", 0): 0, ("Late", 1): 0}


def test_a_known_value_ends_the_search_and_a_gate_cuts_the_link():
    near, known = _airport(5)
    q = near.question(("Lost", 0), known)  # the flight is known, so the other flights can't matter
    assert q.rows == {("Bag", 0), ("Flight", 0)} and q.used == {("Late", 0): 0}
    del known["Late", 0]
    # its flight, the airport and the one late flight; the three that are known not to be late make no difference (#3230)
    assert near.question(("Lost", 0), known).rows == {("Bag", 0), ("Flight", 0), ("Airport", 0), ("Flight", 4)}

    schema = Schema(AIRPORT.types, AIRPORT.fks, AIRPORT.attrs, {"Airport": ["Big"]})
    gated = _theory(
        {"Late": ([], None, [[0.7, 0.3]]), "Busy": ([ANY_LATE], Gate("Big"), [[0.9, 0.1], [0.2, 0.8], [0.5, 0.5]])}
    )
    skel = Skeleton({**near.skel.n, "Airport": 2}, near.skel.fk, {"Big": np.array([False, True])})
    q = Near(schema, skel, gated).question(("Busy", 0), {})
    assert q.rows == {("Airport", 0)}


def test_a_most_frequent_value_is_refused():
    mode = Feature(Slot((Step("at", False),), "Late"), ("MODE",))
    near, known = _airport(3)
    theory = _theory({"Late": ([], None, [[0.7, 0.3]]), "Busy": ([mode], None, [[0.9, 0.1], [0.2, 0.8], [0.5, 0.5]])})
    with pytest.raises(NotExact, match="Busy was learned with the most common value"):
        ask.ask(Near(AIRPORT, near.skel, theory), ("Busy", 0), known, _engine(100, []))


@pytest.mark.parametrize(("text", "row"), [("0", 0), ("12", 12), ("Object_TimeStepx3", 3), ("Object.TimeStepx3", None)])
def test_a_row_is_its_number_or_its_name(text, row):
    if row is None:
        with pytest.raises(ValueError, match="has no row"):
            ask.row_number(text, "Object_TimeStep", 20)
    else:
        assert ask.row_number(text, "Object_TimeStep", 20) == row
    with pytest.raises(ValueError, match="from 0 to 2"):
        ask.row_number("3", "Object_TimeStep", 3)


def test_the_answer_file_uses_the_words_of_the_tables_and_only_its_own_theory(tmp_path, monkeypatch, capsys):
    near, known = _airport(3)
    order = [a.name for a in AIRPORT.attrs]
    values = {a.name: np.array([known[a.name, i] for i in range(near.skel.n[a.etype])]) for a in AIRPORT.attrs}
    data, theory, out = tmp_path / "data", tmp_path / "theory.json", tmp_path / "answer.json"
    write_dataset(data, AIRPORT, order, near.skel, values)
    (data / "labels.json").write_text(json.dumps({"Busy": ["No", "Yes"], "Late": ["On time", "Late"]}))
    theory.write_text(json.dumps({**FLIGHTS, "schema": schema_to_dict(AIRPORT, order)}))
    monkeypatch.setattr(ask, "engine", lambda *a: _engine(100, []))
    question = ["ask", str(data), str(theory), "--row", "0", "--out", str(out), "--node"]
    assert cli.main([*question, "Busy"]) == 0
    answer = json.loads(out.read_text())
    assert answer["states"] == ["No", "Yes"] and answer["probabilities"] == pytest.approx([0.2, 0.8])
    assert [k["state"] for k in answer["known"]] == ["On time", "On time", "Late"]
    assert "Busy of Airportx0: No: 0.2000, Yes: 0.8000 (calculated exactly" in capsys.readouterr().out

    out.unlink()
    assert cli.main([*question, "Buzy"]) == 1
    assert "the tables have no 'Buzy': they have Busy, Late, Lost" in capsys.readouterr().err
    assert cli.main([*question, "Busy", "--max-rows", "1"]) == 1
    assert "no answer with at most 1 rows" in capsys.readouterr().err
    other = Schema(AIRPORT.types, AIRPORT.fks[:1], AIRPORT.attrs)
    theory.write_text(json.dumps({**FLIGHTS, "schema": schema_to_dict(other, order)}))
    assert cli.main([*question, "Busy"]) == 1
    assert "was not learned from" in capsys.readouterr().err
    assert not out.exists()  # no answer, no file


def test_a_row_is_found_by_its_own_key_also_when_rows_were_left_out(tmp_path, monkeypatch, capsys):
    """#3239: with rows left out, the numbers of the data folder aren't those of the user's file."""
    src, run, out = tmp_path / "mine", tmp_path / "run", tmp_path / "answer.json"
    src.mkdir()
    (src / "Port.csv").write_text("code,terminal,busy\nJFK,1,no\nJFK,2,yes\nLGA,1,no\n")
    flights = ["3,XXX,1,yes", "7,JFK,2,yes", "1,LGA,1,no", "007,JFK,1,no"]  # the first has no port
    (src / "Flight.csv").write_text("\n".join(["id,port,terminal,late", *flights]) + "\n")
    spec = {
        "tables": {"Port": {"primary_key": ["code", "terminal"]}, "Flight": {"primary_key": ["id"]}},
        "foreign_keys": [{"table": "Flight", "columns": ["port", "terminal"], "references": "Port"}],
    }
    (src / "database.json").write_text(json.dumps(spec))
    assert cli.main(["check-data", str(src), str(run)]) == 0
    capsys.readouterr()
    data, theory = run / "data", tmp_path / "theory.json"
    late = Feature(Slot((Step("Flight.port+terminal", False),), "Flight.late"), ("ANY", 1))
    table = [[0.9, 0.1], [0.2, 0.8], [0.5, 0.5]]
    learned = _theory({"Flight.late": ([], None, [[0.7, 0.3]]), "Port.busy": ([late], None, table)})
    theory.write_text(json.dumps({**learned, "schema": json.loads((data / "schema.json").read_text())}))

    def engine(*_):
        states = {"states": ["s0", "s1"], "warnings": []}
        return lambda world, attr, entity: {"built": True, "exact": [0.25, 0.75], **states}

    monkeypatch.setattr(ask, "engine", engine)

    def asked(node, *which):
        out.unlink(missing_ok=True)
        code = cli.main(["ask", str(data), str(theory), "--node", node, *which, "--out", str(out)])
        said = capsys.readouterr()
        return (json.loads(out.read_text()), said.out) if code == 0 else said.err

    answer, said = asked("Flight.late", "--key", " 7.0 ")  # as check-data compares keys
    assert (answer["entity"], answer["row"], answer["key"]) == ("Flightx0", 0, {"id": "7"})
    assert said.startswith("Flight.late of id 7: no: 0.2500, yes: 0.7500")
    assert {(k["node"], k["key"]["code"], k["key"]["terminal"], k["state"]) for k in answer["known"]} == {
        ("Port.busy", "JFK", "2", "yes")
    }
    assert asked("Flight.late", "--row", "0")[0] == answer
    assert asked("Flight.late", "--key", "007")[0]["row"] == 2
    answer, said = asked("Port.busy", "--key", "JFK", "--key", "2")
    assert answer["row"] == 1 and said.startswith("Port.busy of code JFK, terminal 2: ")
    assert "no row with the key id 3, or the check of the data left it out" in asked("Flight.late", "--key", "3")
    assert "the key of Port is code, terminal: give --key once for each" in asked("Port.busy", "--key", "JFK")
    with pytest.raises(SystemExit):  # one or the other
        asked("Flight.late", "--key", "7", "--row", "0")

    keys = json.loads((data / "keys.json").read_text())
    keys["Flight"]["keys"] = [["7"], None, ["7"]]
    (data / "keys.json").write_text(json.dumps(keys))
    assert "2 rows of Flight have the key id 7: give --row" in asked("Flight.late", "--key", "7")
    answer, said = asked("Flight.late", "--row", "1")
    assert answer["key"] is None and said.startswith("Flight.late of Flightx1: ")
    keys["Flight"]["keys"].pop()
    (data / "keys.json").write_text(json.dumps(keys))
    assert "doesn't fit the tables beside it" in asked("Flight.late", "--row", "1")
    (data / "keys.json").unlink()  # a folder that 0.2.0 wrote
    assert asked("Flight.late", "--row", "1")[0]["key"] is None
    assert "Flight's keys aren't in the data folder (check-data writes them): give --row" in asked(
        "Flight.late", "--key", "7"
    )


def test_a_group_of_numbers_is_named_in_words_with_its_limits():
    tables = ask.Tables.__new__(ask.Tables)  # only the words of the columns
    tables.labels = {
        "T.Size": ["(-inf, 711.123]", "(711.123, 1076]", "(1076, +inf]", "missing"],
        "T.Year": ["(-inf, 1999]", "(1999, +inf]"],
        "T.Kind": ["(1, 2]"],  # a category can be called that
    }
    tables.groups = {
        "T.Size": {"cuts": [711.12345678, 1076.0], "limits": [711.124, 1076.0]},
        "T.Year": {"cuts": [1999.0], "years": True},
    }
    states, limits = tables.names("T.Size")  # as in the report, so a new number is compared with what is shown (#4392)
    assert states == ["up to 711.124", "711.124 to 1,076", "over 1,076", "missing"]
    assert limits == [
        {"over": None, "up_to": 711.124},
        {"over": 711.124, "up_to": 1076.0},
        {"over": 1076.0, "up_to": None},
        None,
    ]
    assert [tables.said((c, 0), k) for c, k in (("T.Year", 1), ("T.Size", 3), ("T.Kind", 0))] == [
        {"state": "over 1999", "state_number": 1, "limits": {"over": 1999.0, "up_to": None}},
        {"state": "missing", "state_number": 3},
        {"state": "(1, 2]", "state_number": 0},
    ]
    answer = {"node": "T.Size", "states": states, "probabilities": [0.1, 0.2, 0.3, 0.4], "key": {"id": "1"}}
    answer["rows"] = {"left_out": 0}
    assert "711.124 to 1,076: 0.2000, over 1,076: 0.3000" in ask.line(answer)
    del tables.groups["T.Size"]["limits"]  # a folder of an older version
    assert tables.names("T.Size")[1][0] == {"over": None, "up_to": 711.12345678}


# --- compare ------------------------------------------------------------------------------------------------------


def _run(folder, links, findings=()):
    near, known = _airport(3)
    values = {a.name: np.array([known[a.name, i] for i in range(near.skel.n[a.etype])]) for a in AIRPORT.attrs}
    write_dataset(folder / "learned" / "data", AIRPORT, [a.name for a in AIRPORT.attrs], near.skel, values)
    states = {"0": "No", "1": "Yes"}
    return compare.Run(
        folder=folder,
        run={},
        mapping={
            "entity_types": {},
            "attributes": {
                a: {"resident": f"is{a}", "states": states, "original_states": ["No", "Yes", "Unknown"]}
                for a in ("Late", "Busy", "Lost")
            },
            "entities": {"JFK": ["Airport", 0], "f1": ["Flight", 0], "f2": ["Flight", 1], "f3": ["Flight", 2]},
        },
        learned=FLIGHTS,
        queries=[
            {
                "id": "q001",
                "entities": {"Airport": ["JFK"], "Flight": ["f1", "f2", "f3"]},
                "findings": list(findings),
                "question": {"node": "isBusy", "arguments": ["JFK"]},
            }
        ],
        original_theory=None,
        conditionals=[],
        links=links,
    )


LINKS = [{"node": "At", "arguments": [f], "state": "JFK"} for f in ("f1", "f2", "f3")]


def test_compare_gives_both_models_the_links(tmp_path):
    calls = []

    def runner(model, call):
        calls.append(call)
        states = ["No", "Yes"] if model.name == "original.ubf" else ["Busy_s0", "Busy_s1"]
        # the check's numbers are the ones compared, not the engine's floats
        return {"answers": [{"states": states, "marginals": [0.5, 0.5], "doubleMarginals": [0.25, 0.75]}]}

    late = {"node": "isLate", "arguments": ["f3"], "state": "Yes"}
    row = compare.queries(_run(tmp_path, LINKS, [late]), runner)["q001"]
    original, learned = calls
    assert original["findings"] == [*LINKS, late]
    assert learned["queries"] == [{"node": "Busy", "arguments": ["JFK"]}]
    assert learned["entities"]["Flight"] == ["f1", "f2", "f3"] and learned["entities"]["Bag"] == ["Bagx0"]
    given = {(f["node"], *f["arguments"]): f["state"] for f in learned["findings"]}
    assert given == {("at", f): "JFK" for f in ("f1", "f2", "f3")} | {("on", "Bagx0"): "f1", ("Late", "f3"): "Late_s1"}
    assert row["original"]["marginals"] == row["learned"]["marginals"] == [0.25, 0.75] and row["tv"] == 0


def test_a_folder_of_0_2_0_is_asked_as_before(tmp_path):
    """#2886: no links in its queries.json, so none are invented: both models get the population and the findings only."""
    calls = []

    def runner(model, call):
        calls.append(call)
        return {"error": {"code": "SSBN_FAILED", "message": "x"}}

    run = _run(tmp_path, None)
    row = compare.queries(run, runner)["q001"]
    assert [c["findings"] for c in calls] == [[], []]
    assert all(c["entities"] == run.queries[0]["entities"] for c in calls)
    assert row["learned"]["error"]["message"] == "x"


def test_compare_never_leaves_rows_out_and_names_the_link(tmp_path):
    calls = []

    def runner(model, call):
        calls.append(model.name)
        return {"error": {"code": "CELL_CAP_EXCEEDED", "message": "too many cells"}}

    row = compare.queries(_run(tmp_path, LINKS), runner)["q001"]
    assert calls == ["original.ubf", "learned.ubf"]
    said = "too many cells. The largest link: Busy of Airportx0 depends on Late in 3 linked rows (through at)"
    assert row["learned"]["error"]["message"] == said and "tv" not in row


@pytest.mark.parametrize(
    ("finding", "why"),
    [
        ({"node": "isLate", "arguments": ["f1"], "state": "Unknown"}, "never Unknown"),
        ({"node": "isLate", "arguments": ["f1", "f2"], "state": "Yes"}, "no row for"),
        ({"node": "isLate", "arguments": ["JFK"], "state": "Yes"}, "no row for"),
        ({"node": "isBig", "arguments": ["f1"], "state": "Yes"}, "has no isBig"),
    ],
)
def test_a_finding_the_learned_model_cannot_hold_is_an_error_and_not_dropped(tmp_path, finding, why):
    runner = lambda model, call: {"answers": [{"states": ["No", "Yes"], "marginals": [0.5, 0.5]}]}
    row = compare.queries(_run(tmp_path, LINKS, [finding]), runner)["q001"]
    assert row["learned"]["error"]["code"] == "NOT_IN_LEARNED_MODEL" and why in row["learned"]["error"]["message"]


def test_names_with_dots_are_written_as_the_export_writes_them(tmp_path):
    schema = Schema(["My Table"], [], [Attr("My Table.Kind", "My Table", 2)])
    theory = _theory({"My Table.Kind": ([], None, [[0.5, 0.5]])})
    near = Near(schema, Skeleton({"My Table": 2}, {}), theory)
    q = near.question(("My Table.Kind", 1), {})
    assert near.world(q)["entities"] == {"My Table": ["My_Tablex1"]}
    call = near.call(q)
    assert call["queries"] == [{"node": identifier("My Table.Kind"), "arguments": ["My_Tablex1"]}]
    json.dumps([near.world(q), call])  # no numpy number in either


@pytest.mark.skipif(sys.platform == "win32", reason="the stand-in for java is a shell script")
def test_an_answer_of_a_java_side_that_cannot_check_is_refused(tmp_path):
    """#3015: the bridge jar of 0.2.0 ignores ``checked`` in a call and doesn't know ``--check``."""
    java = tmp_path / "java"
    answer = {"states": ["a", "b"], "marginals": [0.5, 0.5]}

    def says(line, code=0):
        java.write_text(f"#!/bin/sh\n{line}\nexit {code}\n")
        java.chmod(0o755)

    runner = compare.headless_runner(classpath="old.jar.dir", java=str(java))
    says(f"echo '{json.dumps({'answers': [answer]})}'")
    error = compare._answer(runner(tmp_path / "learned.ubf", {}))["error"]
    assert error["code"] == "OLD_JAVA_SIDE" and "setup-java" in error["message"]
    assert (
        error["code"] not in compare.TOO_LARGE
    )  # else the message would name a link, as if the question were too large
    says(f"echo '{json.dumps({'answers': [{**answer, 'doubleMarginals': [0.25, 0.75]}]})}'")
    assert compare._answer(runner(tmp_path / "learned.ubf", {}))["marginals"] == [0.25, 0.75]

    says("echo 'error: unknown option --check' >&2", 2)
    run = ask.engine(tmp_path / "theory.json", classpath="old.jar.dir", java=str(java))
    with pytest.raises(ask.NoAnswer, match="setup-java"):
        run({"states": {"values": {}}}, "A.x", "Ax0")
