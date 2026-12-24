"""``learn-data``: learning from a user's own tables and testing on hidden rows (#3014)."""

import csv
import importlib.util
import json
import re
from pathlib import Path

import numpy as np
import pytest

from mebn_learning import cli, estimate, heldout, learndata
from mebn_learning.core import Grounder, Skeleton, candidate_slots
from mebn_learning.heldout import BETTER, NO_BETTER, NOT_CLEAR, UNTESTED, WORSE, Gain, Tables
from mebn_learning.owndata import check_data

PICTURES = Path(__file__).resolve().parents[1] / "docs/evidence/design-0.3.0-pictures"


def write(folder: Path, tables: dict[str, list[dict]], keys: dict[str, str], links: list[tuple[str, str, str]]) -> Path:
    folder.mkdir()
    for t, rows in tables.items():
        with open(folder / f"{t}.csv", "w", newline="", encoding="utf-8") as fh:
            w = csv.DictWriter(fh, list(rows[0]))
            w.writeheader()
            w.writerows(rows)
    spec = {"name": folder.name, "tables": {t: {"primary_key": [keys[t]] if t in keys else []} for t in tables}}
    spec["foreign_keys"] = [{"table": t, "columns": [c], "references": to} for t, c, to in links]
    (folder / "database.json").write_text(json.dumps(spec))
    return folder


def loaded(folder: Path) -> Tables:
    done = check_data(folder)
    assert done.loaded, done.report["to_settle"]
    return Tables(done.db, done.links, done.loaded)


def flights(folder: Path, n: int = 240, seed: int = 0) -> Path:
    """Flights between 40 airports, each with a plane. The delay follows the weather where the flight lands."""
    rng = np.random.default_rng(seed)
    airports = [{"id": f"a{i}", "Weather": rng.choice(["fine", "storm"])} for i in range(40)]
    planes = [{"id": f"p{i}", "Size": rng.choice(["small", "large"])} for i in range(70)]
    rows = []
    for i in range(n):
        start, end = rng.choice(40, 2, replace=False)
        late = airports[end]["Weather"] == "storm" and rng.random() < 0.9 or rng.random() < 0.1
        plane = f"p{rng.integers(70)}"
        row = {"id": f"f{i}", "start": f"a{start}", "end": f"a{end}", "plane": plane}
        rows.append(row | {"Late": "yes" if late else "no", "Full": rng.choice(["yes", "no"])})
    links = [("Flight", "plane", "Plane"), ("Flight", "start", "Airport"), ("Flight", "end", "Airport")]
    keys = {"Airport": "id", "Plane": "id", "Flight": "id"}
    return write(folder, {"Airport": airports, "Plane": planes, "Flight": rows}, keys, links)


# --- the numbers of the pictures -------------------------------------------------------------------------------------


def pictures_numbers(name: str) -> dict[str, dict]:
    """Column -> rows, groups and the two gains, as ``picture_numbers.py`` printed them."""
    found, column = {}, None
    text = (PICTURES / "results" / f"{name}.txt").read_text().split("\nhalves")[0]
    triple = r"\(([-\d.]+), ([-\d.]+), ([-\d.]+)\)"
    for line in text.splitlines():
        if m := re.match(rf"(\S+)\s+rows\s+(\d+) groups\s+(\d+) .*parents only {triple}", line):
            column = m[1]
            found[column] = {"rows": int(m[2]), "groups": int(m[3]), "parents": [float(x) for x in m.groups()[3:]]}
        elif m := re.match(rf"\s+over the one-row method {triple}", line):
            found[column]["over_one_row"] = [float(x) for x in m.groups()]
    return found


@pytest.fixture(scope="module")
def made_tables(tmp_path_factory):
    spec = importlib.util.spec_from_file_location("make_tables", PICTURES / "make_tables.py")
    module = importlib.util.module_from_spec(spec)
    spec.loader.exec_module(module)
    out = tmp_path_factory.mktemp("made")
    module.cut(120, out / "shuffled-120", shuffle=True)
    return out


@pytest.mark.parametrize("name, folder", [("08-10", "vehicle-400"), ("09-11", "vehicle-60"), ("19", "shuffled-120")])
def test_the_numbers_are_those_of_the_design_pictures(name, folder, made_tables):
    tables = loaded((made_tables if folder.startswith("shuffled") else PICTURES) / folder)
    got = learndata.scores(tables, heldout.score_hidden_rows(tables))
    want = pictures_numbers(name)
    assert [c["column"] for c in got["columns"]] == list(want)
    assert len(want) == 7
    for c in got["columns"]:
        w = want[c["column"]]
        assert (c["rows"], c["groups"]) == (w["rows"], w["groups"])
        for k in ("parents", "over_one_row"):
            assert [c[k]["mean"], c[k]["low"], c[k]["high"]] == pytest.approx(w[k], abs=0.00051), (c["column"], k)


# --- groups ----------------------------------------------------------------------------------------------------------


def test_two_links_to_the_same_table(tmp_path):
    """Each row is scored exactly once, and no row that is learned from points at a hidden one, by either link."""
    tables = loaded(flights(tmp_path / "flights"))
    schema, skel = tables.whole.schema, tables.whole.skeleton
    found = heldout.score_hidden_rows(tables)["Flight.Late"]
    assert found.way.groups.tables == ["Airport"] and len(found.way.path) == 1
    assert found.other_ways == 2  # the other airport, and the plane
    scored = np.concatenate([r.rows for r in found.rounds])
    assert sorted(scored) == list(range(240))
    for r in found.rounds:
        hide = np.isin(np.arange(40), found.way.of[r.rows])
        hidden = heldout.hidden_rows(schema, skel, found.way.groups, hide)
        shown = np.flatnonzero(~hidden["Flight"])
        assert len(shown)
        for f in schema.fks:
            assert not hidden[f.dst][skel.fk[f.name][shown]].any()


def test_a_tie_takes_the_first_link_and_too_few_groups_are_passed_over():
    few, first, second = (
        heldout.Way(heldout.Groups([t], n, {}), (t,), np.arange(300) % n) for t, n in [("A", 29), ("B", 40), ("C", 40)]
    )
    known = np.ones(300, bool)
    assert heldout.choose([few, first, second], known) is first
    assert heldout.choose([second, first, few], known) is second
    assert heldout.choose([few], known) is few
    # Only groups with a known cell count: B has 40, but here only 20 of them do
    known = np.isin(np.arange(300) % 40, np.arange(20))
    assert heldout.choose([few, first], known) is few


def test_employees_are_grouped_by_their_managers_links_only(tmp_path):
    """45 teams at 3 airports. The airport doesn't join two teams."""
    rng = np.random.default_rng(1)
    airports = [{"id": f"a{i}", "Size": ["small", "large", "large"][i]} for i in range(3)]
    employees = [
        {"id": f"e{i}", "manager": f"e{i % 45}", "airport": f"a{i % 3}", "Shift": rng.choice(["day", "night"])}
        for i in range(180)
    ]
    links = [("Employee", "manager", "Employee"), ("Employee", "airport", "Airport")]
    folder = write(
        tmp_path / "staff", {"Airport": airports, "Employee": employees}, {"Airport": "id", "Employee": "id"}, links
    )
    found = heldout.score_hidden_rows(loaded(folder))["Employee.Shift"]
    assert found.way.groups.tables == ["Employee"] and found.way.groups.n == 45
    assert (found.way.of == found.way.of[np.arange(180) % 45]).all()
    assert sorted(np.concatenate([r.rows for r in found.rounds])) == list(range(180))


def countries(folder: Path, n: int | None, listed: int = 0) -> Path:
    """600 flights that land at 40 airports, in ``n`` countries or without them. The delay follows the airport's weather.
    ``listed``: how many countries the table has, when that is more than ``n``."""
    rng = np.random.default_rng(4)
    airports = [{"id": f"a{i}", "Weather": rng.choice(["fine", "storm"])} for i in range(40)]
    rows = []
    for i in range(600):
        k = int(rng.integers(40))
        late = rng.random() < (0.9 if airports[k]["Weather"] == "storm" else 0.1)
        rows.append({"id": f"f{i}", "airport": f"a{k}", "Late": "yes" if late else "no"})
    tables, links = {"Airport": airports, "Flight": rows}, [("Flight", "airport", "Airport")]
    if n:
        size = [{"id": f"c{i}", "Size": ["small", "large"][i % 2]} for i in range(max(n, listed))]
        airports[:] = [a | {"country": f"c{i % n}"} for i, a in enumerate(airports)]
        tables, links = {"Country": size, **tables}, [*links, ("Airport", "country", "Country")]
    return write(folder, tables, {t: "id" for t in tables}, links)


def test_a_small_lookup_table_does_not_decide_the_groups(tmp_path):
    """40 airports in 3 countries are tested as 40 airports are, and the report says how far that goes."""
    late = {}
    for n in (None, 3):
        out = tmp_path / f"run{n}"
        assert learndata.run(countries(tmp_path / f"tables{n}", n), out, runner=exported) == 0
        r = json.loads((out / "report.json").read_text())
        columns = {c["column"]: c for c in r["columns"]}
        late[n] = columns["Flight.Late"]
        text = (out / "report.md").read_text()
        said = (
            "The tested rows lead to only 3 rows of Country, too few to test on others. So the test is on new rows of Airport within the same 3 rows of "
            "Country. This says nothing about other rows of Country."
        )
        assert (said in text) == (n == 3)
    assert late[None]["label"] == late[3]["label"] == BETTER
    assert [(x["groups"], x["group_of"], x["largest_group"]) for x in late.values()] == [
        (late[None]["groups"], ["Airport"], late[None]["largest_group"])
    ] * 2
    assert late[None]["passed_over"] == [] and late[3]["passed_over"] == [{"table": "Country", "rows": 3}]
    # Its own column is tested on the countries, as before
    assert columns["Country.Size"]["group_of"] == ["Country"] and columns["Country.Size"]["groups"] == 3


@pytest.mark.parametrize("n, group", [(9, "Airport"), (10, "Country")])
def test_fewer_than_ten_rows_are_passed_over(n, group, tmp_path):
    x = heldout.plan(loaded(countries(tmp_path / "tables", n))).tested["Flight.Late"]
    assert x.way.groups.tables == [group] and x.passed_over == ({"Country": 9} if n == 9 else {})


def test_only_the_rows_of_a_lookup_table_that_are_used_count(tmp_path):
    """A list of 200 countries, of which the airports use 3."""
    out = tmp_path / "run"
    assert learndata.run(countries(tmp_path / "tables", 3, listed=200), out, runner=exported) == 0
    r = json.loads((out / "report.json").read_text())
    columns = {c["column"]: c for c in r["columns"]}
    assert columns["Flight.Late"]["passed_over"] == [{"table": "Country", "rows": 3}]
    assert columns["Flight.Late"]["group_of"] == ["Airport"] and columns["Flight.Late"]["label"] == BETTER
    said = " ".join(r["says"]["notes"])
    assert (
        "lead to only 3 rows of Country" in said and "within the same 3 rows of Country" in said and "200" not in said
    )


def test_the_note_has_the_largest_number_and_an_arc_its_own_columns():
    def few(n):
        return {"read": [["C.size", ["T.to"]]], "passed_over": [{"table": "C", "rows": n}]}

    r = report([few(3), few(5), few(4)], parents={"T.c0": "C.size", "T.c1": "C.size"})
    assert "lead to only 5 rows of C," in " ".join(r["says"]["notes"])
    assert [a["within"]["rows"] for a in r["arcs"]] == [3, 5]


def test_lookup_tables_are_passed_over_down_to_the_columns_own_table(tmp_path):
    """Three countries of two continents: the customers themselves are the groups."""
    tables = {
        "Continent": [{"id": f"k{i}", "Size": "sl"[i]} for i in range(2)],
        "Country": [{"id": f"c{i}", "continent": f"k{i % 2}", "Rich": "yn"[i % 2]} for i in range(3)],
        "Customer": [{"id": f"p{i}", "country": f"c{i % 3}", "Buys": "yn"[i // 3 % 2]} for i in range(90)],
    }
    links = [("Customer", "country", "Country"), ("Country", "continent", "Continent")]
    planned = heldout.plan(loaded(write(tmp_path / "shop", tables, {t: "id" for t in tables}, links)))
    x = planned.tested["Customer.Buys"]
    assert (x.way.groups.tables, x.way.path, x.way.groups.n) == (["Customer"], (), 90)
    assert x.passed_over == {"Continent": 2, "Country": 3}
    # The rounds of the countries' own columns and those of the customers are apart, and each group table has one set of rounds
    assert planned.tested["Country.Rich"].way.groups.tables == ["Country"]
    assert len(planned.rounds) == 3 + 5


def test_a_circle_is_never_passed_over(tmp_path):
    """One director is above all 60 employees, at 3 airports. They are one group, so nothing can be hidden, and the report says why."""
    airports = [{"id": f"a{i}", "Size": "sll"[i]} for i in range(3)]
    staff = [
        {"id": f"e{i}", "manager": f"e{i // 4}", "airport": f"a{i % 3}", "Shift": "dn"[i // 2 % 2]} for i in range(60)
    ]
    links = [("Employee", "manager", "Employee"), ("Employee", "airport", "Airport")]
    keys = {"Airport": "id", "Employee": "id"}
    x = heldout.plan(loaded(write(tmp_path / "staff", {"Airport": airports, "Employee": staff}, keys, links)))
    x = x.tested["Employee.Shift"]
    assert x.way.groups.tables == ["Employee"] and x.way.groups.n == 1 and x.passed_over == {"Airport": 3}


def test_an_arc_from_a_lookup_table_says_so():
    few = [{"table": "C", "rows": 3}]
    r = report([{"read": [["C.size", ["T.to"]]], "passed_over": few}], parents={"T.c0": "C.size"})
    assert r["arcs"][0]["within"] == few[0]
    assert "- C.size → T.c0, over T.to: tested only within the same 3 rows of C" in learndata.render(r)
    assert report([{"read": [["T.c1", ["T.to"]]]}, {}], parents={"T.c0": "T.c1"})["arcs"][0]["within"] is None


def test_empty_cells_are_not_scored(tmp_path):
    rows = [{"id": f"r{i}", "A": "" if i % 3 == 0 else "xy"[i % 2], "B": "uv"[i % 2]} for i in range(90)]
    found = heldout.score_hidden_rows(loaded(write(tmp_path / "one", {"T": rows}, {"T": "id"}, [])))
    assert sorted(np.concatenate([r.rows for r in found["T.A"].rounds])) == [i for i in range(90) if i % 3]
    assert len(np.concatenate([r.rows for r in found["T.B"].rounds])) == 90


# --- nothing hidden reaches the learning -----------------------------------------------------------------------------


def test_learning_sees_no_hidden_cell(tmp_path):
    """Every hidden cell gets another value, a number far outside included: what is learned doesn't change at all. Only
    the list of a category's values comes from all rows, so that a hidden one never has probability zero."""
    rng = np.random.default_rng(3)
    source = tmp_path / "numbers"
    regions = [{"id": f"r{i}", "Height": round(float(rng.normal(100, 20)), 1)} for i in range(40)]
    objects = [
        {"id": f"o{i}", "region": f"r{i % 40}", "Weight": round(regions[i % 40]["Height"] * 2 + rng.normal(), 1)}
        for i in range(200)
    ]
    for o in objects:
        o["Kind"] = "heavy" if o["Weight"] > 200 else "light"
    write(
        source,
        {"Region": regions, "Object": objects},
        {"Region": "id", "Object": "id"},
        [("Object", "region", "Region")],
    )
    tables = loaded(source)
    schema, skel = tables.whole.schema, tables.whole.skeleton
    (groups,) = heldout.groupings(schema, skel)
    hidden = heldout.hidden_rows(schema, skel, groups, np.arange(40) % 5 == 0)

    def learned() -> list:
        data = tables.seen_by_learning(hidden)
        seen, out = heldout._Seen(data.schema, skel, hidden), []
        for c in data.order:
            t = data.schema.attr(c).etype
            rows = np.flatnonzero(~hidden[t])
            feats, gate, table = heldout.learn_column(data, seen, c, rows)
            slots = heldout.candidates(data.schema, data.order, c, 2, frozenset(heldout.AGGREGATORS))
            one = heldout._one_columns(np.random.default_rng(0), seen, t, slots, data.values)[0] if slots else []
            out.append((c, data.labels[c], str(feats), str(gate), table.tolist(), [x[rows].tolist() for x in one]))
        return out

    before = learned()
    assert any(x[2] != "()" for x in before)  # it did find arcs
    for t, columns in {"Region": ["Height"], "Object": ["Weight", "Kind"]}.items():
        for c in columns:
            for i in np.flatnonzero(hidden[t]):
                cells = tables.db.tables[t].data[c]
                cells[i] = {"heavy": "light", "light": "heavy"}.get(cells[i], "1000000")
    assert learned() == before


def test_hidden_rows_count_as_if_they_were_not_there(tmp_path):
    """A visible plane has hidden flights. For every path, up or down the links, a visible row reads what it would read in
    tables without the hidden rows."""
    tables = loaded(flights(tmp_path / "flights"))
    schema, skel, values = tables.whole.schema, tables.whole.skeleton, tables.whole.values
    way = heldout.ways(schema, skel, heldout.groupings(schema, skel), "Flight")[1]
    hidden = heldout.hidden_rows(schema, skel, way.groups, np.arange(40) % 5 == 0)
    shown = {t: np.flatnonzero(~h) for t, h in hidden.items()}
    place = {t: np.cumsum(~h) - 1 for t, h in hidden.items()}
    fewer = Skeleton(
        {t: len(x) for t, x in shown.items()}, {f.name: place[f.dst][skel.fk[f.name][shown[f.src]]] for f in schema.fks}
    )
    less = {a.name: values[a.name][shown[a.etype]] for a in schema.attrs}
    seen, whole, removed = heldout._Seen(schema, skel, hidden), Grounder(schema, skel), Grounder(schema, fewer)
    n_paths, differ = 0, set()
    for child in schema.attrs:
        t = child.etype
        for slot in candidate_slots(schema, child.name, 2, allowed={a.name for a in schema.attrs}):
            want = removed.counts(t, slot, less)
            assert (seen.counts(t, slot, values)[shown[t]] == want).all(), slot
            n_paths += 1
            if (whole.counts(t, slot, values)[shown[t]] != want).any():
                differ.add(tuple(step.fwd for step in slot.path))
    assert n_paths >= 10
    assert {(False,), (True, False)} <= differ  # down a link, and up one and down another: there is something to hide


def test_the_rounds_learn_from_what_is_shown(tmp_path, monkeypatch):
    """Every read while learning goes through the links without the hidden rows, in the one-row method too."""
    readers = []

    def kept(name, place):
        real = getattr(heldout, name)
        monkeypatch.setattr(heldout, name, lambda *a, **k: readers.append((name, a[place])) or real(*a, **k))

    kept("map_family", 1)
    kept("_best_one_set", 0)
    kept("_one_columns", 1)
    heldout.score_hidden_rows(loaded(flights(tmp_path / "flights")))
    learners = [g.base for name, g in readers if name == "map_family"]
    assert learners and all(isinstance(g, heldout._Seen) for g in learners)
    rows = [g for name, g in readers if name == "_one_columns"]
    assert [isinstance(g, heldout._Seen) for g in rows] == [True, False] * (len(rows) // 2)


def test_a_column_with_one_value_among_the_learning_rows_gains_nothing(tmp_path):
    """The only rows with B = 'rare' are in one group, so one round learns from none of them."""
    rows = [{"id": f"r{i}", "A": "xy"[i % 2], "B": "rare" if i == 0 else "usual"} for i in range(60)]
    found = heldout.score_hidden_rows(loaded(write(tmp_path / "rare", {"T": rows}, {"T": "id"}, [])))["T.B"]
    r = next(r for r in found.rounds if 0 in r.rows)
    assert not r.parents.any() and not r.frequencies.any() and r.arcs == []


# --- what is said ----------------------------------------------------------------------------------------------------


def test_the_range_leaves_the_sizes_of_the_groups_as_they_are():
    d, groups = np.random.default_rng(0).normal(0.1, 1, 400), np.arange(400) % 40
    g = heldout.gain(d, groups, 95)
    assert g.low < g.mean < g.high and g.mean == pytest.approx(d.mean()) and g.groups == 40
    wider = heldout.gain(d, groups, 100 - 5 / 7)
    assert wider.low < g.low and wider.high > g.high
    assert heldout.gain(d[:9], groups[:9], 95).low is None


def test_many_groups_are_resampled_in_batches():
    """The range of 20,000 groups of unequal size is about the one that the formula for a ratio gives, and as wide."""
    rng = np.random.default_rng(5)
    groups = rng.integers(0, 20_000, 60_000)
    d = rng.normal(0.02, 1, 60_000) + rng.normal(0, 0.5, 20_000)[groups]  # rows of a group are alike
    g, twice = heldout.gains([d, 2 * d], groups, 95)
    sums, rows = np.bincount(groups, weights=d - d.mean()), np.bincount(groups)
    error = np.sqrt((sums**2).sum()) / rows.sum()
    assert (g.high - g.low) / 2 == pytest.approx(1.96 * error, rel=0.08)
    assert (g.high + g.low) / 2 == pytest.approx(d.mean(), abs=0.1 * error)
    assert g.groups == len(np.unique(groups))  # the groups are counted, not the batches
    assert twice.low == pytest.approx(2 * g.low)


@pytest.mark.parametrize(
    "low, high, groups, arcs, said",
    [
        (0.1, 0.5, 30, True, BETTER),
        (0.1, 0.5, 29, True, NOT_CLEAR),
        (0.0, 0.5, 60, True, NOT_CLEAR),
        (-0.5, -0.1, 30, True, WORSE),
        (-0.5, -0.1, 29, True, NOT_CLEAR),
        (None, None, 9, True, NOT_CLEAR),
        (0.0, 0.0, 60, False, NO_BETTER),
    ],
)
def test_labels(low, high, groups, arcs, said):
    assert heldout.label(Gain(0.0, low, high, groups), arcs) == said


def report(columns: list[dict], dates=(), parents=None, left_out=0) -> dict:
    done = {"level": 99.0, "date_columns": list(dates), "columns": []}
    for i, c in enumerate(columns):
        gains = {"mean": 0.2, "low": c.get("low", 0.1), "high": c.get("high", 0.3)}
        base = {
            "column": f"T.c{i}",
            "group_of": ["T"],
            "path": [],
            "other_paths": 0,
            "largest_group": 0.1,
            "passed_over": [],
        }
        base |= {"learned_from": [80] * 5, "rows": 100, "groups": 100, "parents": gains, "over_one_row": gains}
        done["columns"].append(
            base | {"read": [["T.c9", []]]} | {k: v for k, v in c.items() if k not in ("low", "high")}
        )
    theory = {"families": {c["column"]: {"map": {"features": []}} for c in done["columns"]}}
    for child, parent in (parents or {}).items():
        theory["families"][child]["map"]["features"] = [{"attr": parent, "path": [{"fk": "T.to", "fwd": True}]}]
    return learndata.build_report(
        done, theory, {"seed": 0, "max_parents": 2}, {"rows_left_out": left_out, "links_not_used": []}
    )


def test_headlines():
    none = {"read": [], "low": 0.0, "high": 0.0}

    def says(*columns, **more):
        r = report(list(columns), **more)
        return r["says"]["headline"], " ".join(r["says"]["notes"])

    assert (
        says({}, none)[0]
        == "It predicts 1 of your 2 columns better than their overall frequencies, from their parents."
    )
    assert "Evidence about other columns may still help" in says({}, none)[1]
    head, notes = says(none, none)
    assert head == "It doesn't predict any column better than its overall frequencies."
    assert "It found no column that helps predict another." in notes
    assert "The arcs it found didn't help on hidden rows." in says({"low": -0.1}, none)[1]
    assert says({"groups": 12})[0] == "There isn't enough data to say how well it predicts."
    assert "You have 12, and it takes 30" in says({"groups": 12})[1]
    assert says({"rows": 12, "groups": 12})[0].startswith("This model is untested: there are only 12 rows")
    head, notes = says({}, none, dates=["T.day"])
    assert head == "Not tested on later rows."
    assert notes.startswith("On rows hidden at random: it predicts 1 of your 2 columns better")
    assert (
        "less than" not in says({"low": -0.3, "high": -0.1})[1] and "did worse" in says({"low": -0.3, "high": -0.1})[1]
    )
    assert "3 rows of your tables were left out" in says({}, left_out=3)[1] and "left out" not in says({})[1]
    assert "somewhat too narrow" in says({"other_paths": 1})[1] and "too narrow" not in says({})[1]


def test_an_arc_that_no_tested_model_had_is_marked():
    r = report(
        [{"read": [["T.c1", ["T.to"]]]}, {"read": [["T.c2", ["T.other"]]]}], parents={"T.c0": "T.c1", "T.c1": "T.c2"}
    )
    assert [a["tested"] for a in r["arcs"]] == [True, False]
    assert "T.c2 → T.c1, over T.to: **not tested**" in learndata.render(r)
    # No tested model read anything, but the saved one does: the label isn't "no better", which means no arc at all
    r = report([{"read": [], "low": 0.0}, {}], parents={"T.c0": "T.c1"})
    assert r["columns"][0]["label"] == NOT_CLEAR


def test_random_tables_are_seldom_called_better(tmp_path):
    """Nothing to find in 20 sets of random tables: at most 2 of them may have a column that is called better."""
    wrong = 0
    for seed in range(20):
        rng = np.random.default_rng(seed)
        regions = [{"id": f"r{i}", "A": rng.choice(list("xy")), "B": rng.choice(list("uvw"))} for i in range(40)]
        objects = [
            {"id": f"o{i}", "region": f"r{rng.integers(40)}", "C": rng.choice(list("pq")), "D": rng.choice(list("mn"))}
            for i in range(160)
        ]
        folder = write(
            tmp_path / f"random{seed}",
            {"Region": regions, "Object": objects},
            {"Region": "id", "Object": "id"},
            [("Object", "region", "Region")],
        )
        tables = loaded(folder)
        for x in heldout.score_hidden_rows(tables).values():
            who = np.concatenate([r.groups for r in x.rounds])
            g = heldout.gain(np.concatenate([r.parents - r.frequencies for r in x.rounds]), who, 100 - 5 / 4)
            if heldout.label(g, any(r.arcs for r in x.rounds)) == BETTER:
                wrong += 1
                break
    assert wrong <= 2


# --- the command -----------------------------------------------------------------------------------------------------


def exported(step, args, main_class, log) -> int:
    """In place of the Java side: writes the files that ``export`` writes."""
    assert step == "export"
    json.loads(Path(args[args.index("--labels") + 1]).read_text())
    for a in args:
        if a.endswith(".ubf"):
            Path(a).write_text("a model")
    return 0


def test_a_whole_run(tmp_path, capsys):
    out = tmp_path / "run"
    assert learndata.run(PICTURES / "vehicle-60", out, max_parents=3, runner=exported) == 0
    assert "There isn't enough data to say how well it predicts." in capsys.readouterr().out
    r = json.loads((out / "report.json").read_text())
    assert (r["max_parents"], r["score"], r["seed"]) == (3, "from-parents", 0)
    assert all(len(c["learned_from"]) == 5 and c["path"] is not None for c in r["columns"])
    assert (out / "learned/learned.ubf").is_file() and (out / "check/check.json").is_file()
    keys = json.loads((out / "check/data/keys.json").read_text())  # what `ask --key` reads
    assert keys["Region"]["columns"] == ["id"] and len(keys["Region"]["keys"]) == 10
    text = (out / "report.md").read_text()
    assert text.startswith("# There isn't enough data") and "from its parents" in text
    for word in ("supported", "verdict", "correct", "Don't rely"):
        assert word not in text
    events = [json.loads(x) for x in (out / "events.jsonl").read_text().splitlines()]
    steps = [e["step"] for e in events if e.get("state") == "done" and "step" in e]
    assert steps == ["check", "estimate", "import", "test", "learn", "export", "report"]
    est = next(e["detail"] for e in events if e.get("step") == "estimate" and e["state"] == "done")
    assert est["over"] == [] and all(4 < n < 6 for n in est["learnings"].values())  # the last one, and five from 80%
    rounds = [e["detail"] for e in events if e.get("step") == "test" and "round" in e.get("detail", {})]
    assert [r["round"] for r in rounds] == [1, 2, 3, 4, 5] and all(r["seconds_left"] > 0 for r in rounds)
    # The folder has a run now, so it isn't written over
    before = {p: p.read_bytes() for p in out.rglob("*") if p.is_file()}
    assert learndata.run(PICTURES / "vehicle-60", out, runner=exported) == 2
    assert before == {p: p.read_bytes() for p in out.rglob("*") if p.is_file()}


def test_the_same_seed_gives_the_same_report(tmp_path):
    for name in ("a", "b"):
        assert learndata.run(PICTURES / "vehicle-60", tmp_path / name, seed=4, runner=exported) == 0
    assert (tmp_path / "a/report.json").read_bytes() == (tmp_path / "b/report.json").read_bytes()


def test_tables_with_something_to_settle_stop_the_run(tmp_path, capsys):
    rows = [{"id": f"r{i % 39}", "A": "xy"[i % 2]} for i in range(40)]
    source = write(tmp_path / "repeated", {"T": rows}, {"T": "id"}, [])
    out = tmp_path / "run"
    code = cli.main(["learn-data", str(source), str(out), "--progress", "json"])
    said = capsys.readouterr().err
    assert code == 2 and "TO SETTLE" in said and '"not-ready"' in said
    assert not out.exists()


def of_tables(folder: Path) -> list:
    data = loaded(folder).whole
    return [data.schema, data.order, data.skeleton, data.values]


def test_it_asks_before_a_long_run(tmp_path, capsys):
    """Nobody is at a terminal here, so it stops, and leaves no folder behind."""
    source, out = str(PICTURES / "vehicle-60"), tmp_path / "run"
    limits = learndata.Limits(minutes=1e-9)
    assert learndata.run(source, out, runner=exported, limits=limits) == estimate.EXIT_ASK
    said = capsys.readouterr()
    assert "With 3 parents: " in said.out and "add --go-ahead" in said.err and not out.exists()
    # Preparing the tables counts too, so this limit is passed by the cells and not by the learning
    est = estimate.estimate(*of_tables(PICTURES / "vehicle-60"), aggregators=heldout.AGGREGATORS)
    share = (est["parents"]["2"]["bytes"] + 1000) / estimate.computer_memory()
    assert learndata.run(source, out, runner=exported, limits=learndata.Limits(memory=share)) == estimate.EXIT_ASK
    assert "memory" in capsys.readouterr().err and not out.exists()
    limits = learndata.Limits(minutes=1e-9, go_ahead=True)
    assert learndata.run(source, out, runner=exported, limits=limits) == 0


def test_the_estimate_counts_the_learnings_of_the_rounds(tmp_path):
    """Flights are tested on 5 rounds of airports, planes on 5 of their own. More rows are hidden by a second link."""
    tables = loaded(flights(tmp_path / "flights"))
    planned = heldout.plan(tables)
    assert len(planned.rounds) == 10
    n = planned.learnings(tables)
    assert n["Airport.Weather"] == n["Plane.Size"] == pytest.approx(4)
    assert 3 < n["Flight.Late"] == n["Flight.Full"] < 3.5  # 0.8 * 0.8 of the rows, five times
    data = tables.whole
    of = [data.schema, data.order, data.skeleton, data.values]
    est = estimate.estimate(*of, learnings=n)
    want = sum(n[c["column"]] * c["parents"]["2"]["seconds"] for c in est["columns"])
    assert est["parents"]["2"]["seconds"] == pytest.approx(want)
    scored = heldout.score_hidden_rows(tables, planned=planned)
    assert sum(scored["Flight.Late"].rounds[r].learned_from for r in range(5)) / 240 == pytest.approx(n["Flight.Late"])


def test_a_table_where_all_rows_are_linked_is_untested(tmp_path):
    rows = [{"id": f"r{i}", "next": f"r{(i + 1) % 50}", "A": "xy"[i % 2]} for i in range(50)]
    out = tmp_path / "run"
    source = write(tmp_path / "ring", {"T": rows}, {"T": "id"}, [("T", "next", "T")])
    assert learndata.run(source, out, runner=exported) == 0
    r = json.loads((out / "report.json").read_text())
    assert [c["label"] for c in r["columns"]] == [UNTESTED]
    assert r["says"]["headline"] == (
        "This model is untested: all the rows are linked to each other, so none can be hidden."
    )
    assert "at random" not in " ".join(r["says"]["notes"])  # none was hidden
    assert "Untested" in (out / "report.md").read_text()
