"""``learn-data``: learning from a user's own tables and testing on hidden rows (#3014)."""

import ast
import csv
import importlib.util
import json
import re
import shutil
from pathlib import Path
from types import SimpleNamespace

import numpy as np
import pytest

from mebn_learning import cli, estimate, heldout, learndata, owndata
from mebn_learning.core import Feature, Grounder, Skeleton, candidate_slots
from mebn_learning.heldout import BETTER, NO_BETTER, NOT_CLEAR, UNTESTED, WORSE, Gain, Passed, Tables
from mebn_learning.owndata import check_data
from mebn_learning.relational import Column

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


def test_a_copy_of_a_links_column_in_the_other_table_explains_the_delay(tmp_path):
    """The advice about the columns of a link, followed to its end (#4008): the hour of the day causes the delay."""
    rng = np.random.default_rng(0)
    weather = [
        {"hour_of_day": h, "airport": a, "day": d, "hour": h, "rain": rng.choice(["yes", "no"])}
        for a in ("JFK", "LGA")
        for d in range(1, 16)
        for h in ("6", "18")
    ]
    flight = []
    for i in range(400):
        w = weather[rng.integers(len(weather))]
        late = rng.random() < (0.85 if w["hour"] == "18" else 0.1)
        row = {"id": i, "airport": w["airport"], "day": w["day"], "dep_hour": w["hour"]}
        flight.append(row | {"late": "yes" if late else "no"})
    src = write(tmp_path / "f", {"Weather": weather, "Flight": flight}, {"Flight": "id"}, [])
    spec = json.loads((src / "database.json").read_text())
    parts = ["airport", "day", "hour"]
    spec["tables"]["Weather"]["primary_key"] = parts
    spec["foreign_keys"] = [
        {"table": "Flight", "columns": ["airport", "day", "dep_hour"], "references": "Weather", "ref_columns": parts}
    ]
    (src / "database.json").write_text(json.dumps(spec))
    arcs = saved_model_arcs(loaded(src))
    assert [a[0] for a in arcs["Flight.late"]] == ["Weather.hour_of_day"]


# --- the numbers of the pictures -------------------------------------------------------------------------------------


def pictures_numbers(name: str) -> dict[str, dict]:
    """Column -> rows, groups and the two gains, as ``picture_numbers.py`` printed them."""
    found, column = {}, None
    text = (PICTURES / "results" / f"{name}.txt").read_text().split("\nhalves")[0]
    triple = r"\(([-\d.]+), ([-\d.]+), ([-\d.]+)\)"
    for line in text.splitlines():
        if m := re.match(
            rf"(\S+)\s+rows\s+(\d+) groups\s+(\d+) .*everything else {triple} .*parents only {triple}", line
        ):
            column = m[1]
            found[column] = {
                "rows": int(m[2]),
                "groups": int(m[3]),
                "given_all": [float(x) for x in m.groups()[3:6]],
                "parents": [float(x) for x in m.groups()[6:]],
            }
        elif m := re.match(rf"\s+over the one-row method {triple}", line):
            found[column]["over_one_row"] = [float(x) for x in m.groups()]
    return found


def saved_model_arcs(tables: Tables) -> dict[str, list]:
    """The arcs learned from all the rows, by column."""
    data = tables.whole
    g = heldout._Cached(data.schema, data.skeleton)
    rows = {c: np.arange(data.skeleton.n[data.schema.attr(c).etype]) for c in data.order}
    return {c: tables.arcs_of(c, heldout.learn_column(data, g, c, rows[c])[0]) for c in data.order}


@pytest.mark.parametrize("name, folder, n", [("08-10", "vehicle-400", 6), ("09-11", "vehicle-60", 5)])
def test_the_arcs_numbers_are_those_of_the_design_pictures(name, folder, n):
    """Each arc's own gain, its mark, and the lowest count of the random halves."""
    text = (PICTURES / "results" / f"{name}.txt").read_text()
    number = r"([-\d.]+)"
    lines = re.findall(rf"arc (\S+) -> (\S+): own gain \({number}, {number}, {number}\) (TICK|\?)", text)
    counts = [ast.literal_eval(x) for x in re.findall(r"halves of [^{]*(\{.*\})", text)]
    want = {(p, c): ([float(x) for x in own], mark == "TICK") for p, c, *own, mark in lines}
    assert len(want) == n and len(counts) == 2

    tables = loaded(PICTURES / folder)
    tested = heldout.score_hidden_rows(tables)
    level = 100 - 5 / 7
    saved = saved_model_arcs(tables)
    halves = heldout.count_halves(tables, tested, saved)
    assert {(a[0], c) for c, x in saved.items() for a in x} == set(want)
    for c, arcs in saved.items():
        for arc in arcs:
            rounds = tested[c].rounds
            d = np.concatenate([r.arcs.get(arc, np.zeros(len(r.rows))) for r in rounds])
            g = heldout.gain(d, np.concatenate([r.groups for r in rounds]), level)
            own, ticked = want[arc[0], c]
            assert [g.mean, g.low, g.high] == pytest.approx(own, abs=0.00051), (arc, c)
            assert heldout.helps(g) == ticked
            assert min(f.times for f in halves[c, arc]) == min(x[f"{arc[0]}->{c}"] for x in counts)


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
    tested = heldout.score_hidden_rows(tables)
    got = learndata.scores(tables, tested)
    want = pictures_numbers(name)
    assert [c["column"] for c in got["columns"]] == list(want)
    assert len(want) == 7
    for c in got["columns"]:
        w = want[c["column"]]
        assert (c["rows"], c["groups"]) == (w["rows"], w["groups"])
        for k in ("parents", "over_one_row"):
            assert [c[k]["mean"], c[k]["low"], c[k]["high"]] == pytest.approx(w[k], abs=0.00051), (c["column"], k)
        rounds = tested[c["column"]].rounds
        gained = [x.given_all[np.arange(len(x.rows)), x.values] - x.frequencies for x in rounds]
        g = heldout.gain(np.concatenate(gained), np.concatenate([x.groups for x in rounds]), got["level"])
        assert [g.mean, g.low, g.high] == pytest.approx(w["given_all"], abs=0.00051), c["column"]


def test_a_column_that_depends_on_a_hidden_one_is_learned_from_the_same_rows(tmp_path, monkeypatch):
    """Planes and flights are hidden in different rounds. When a plane's size is asked for, its flights say something about it, with a
    table that was learned without the flights of the hidden planes."""
    tables = loaded(flights(tmp_path / "flights"))
    assert tables.depending(["Plane.Size"]) == ["Flight.Late", "Flight.Full"]
    planned, learned, real = heldout.plan(tables), [], heldout.learn_column
    columns, hide = next(x for x in planned.rounds if "Plane.Size" in x[0])

    def learn(data, g, column, rows, *more):
        learned.append((column, rows))
        return real(data, g, column, rows, *more)

    monkeypatch.setattr(heldout, "learn_column", learn)
    found = heldout.one_round(tables, columns, hide, 0, 2)
    assert list(found) == ["Plane.Size"] and {c for c, _ in learned} == {"Plane.Size", "Flight.Late", "Flight.Full"}
    plane = tables.whole.skeleton.fk["Flight.plane"]
    assert all(not hide[plane[rows]].any() for c, rows in learned if c.startswith("Flight."))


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
    assert late[None]["passed_over"] == [] and late[3]["passed_over"] == [
        {"table": "Country", "rows": 3, "groups": None}
    ]
    # Its own column is tested on the countries, as before
    assert columns["Country.Size"]["group_of"] == ["Country"] and columns["Country.Size"]["groups"] == 3


@pytest.mark.parametrize("n, group", [(9, "Airport"), (10, "Country")])
def test_fewer_than_ten_rows_are_passed_over(n, group, tmp_path):
    x = heldout.plan(loaded(countries(tmp_path / "tables", n))).tested["Flight.Late"]
    assert x.way.groups.tables == [group] and x.passed_over == ({"Country": Passed(9)} if n == 9 else {})


def test_only_the_rows_of_a_lookup_table_that_are_used_count(tmp_path):
    """A list of 200 countries, of which the airports use 3."""
    out = tmp_path / "run"
    assert learndata.run(countries(tmp_path / "tables", 3, listed=200), out, runner=exported) == 0
    r = json.loads((out / "report.json").read_text())
    columns = {c["column"]: c for c in r["columns"]}
    assert columns["Flight.Late"]["passed_over"] == [{"table": "Country", "rows": 3, "groups": None}]
    assert columns["Flight.Late"]["group_of"] == ["Airport"] and columns["Flight.Late"]["label"] == BETTER
    said = " ".join(r["says"]["notes"])
    assert (
        "lead to only 3 rows of Country" in said and "within the same 3 rows of Country" in said and "200" not in said
    )


def test_the_note_has_the_largest_number_and_an_arc_its_own_columns():
    def few(n):
        return {"read": [["C.size", ["T.to"]]], "passed_over": [{"table": "C", "rows": n, "groups": None}]}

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
    assert x.passed_over == {"Continent": Passed(2), "Country": Passed(3)}
    # The rounds of the countries' own columns and those of the customers are apart, and each group table has one set of rounds
    assert planned.tested["Country.Rich"].way.groups.tables == ["Country"]
    assert len(planned.rounds) == 3 + 5


def test_a_circle_is_not_passed_over_for_its_own_columns(tmp_path):
    """One director is above all 60 employees, at 3 airports. They are one group, so nothing of theirs can be hidden. The sales that
    point to them are tested, on new sales."""
    rng = np.random.default_rng(6)
    airports = [{"id": f"a{i}", "Size": "sll"[i]} for i in range(3)]
    staff = [
        {"id": f"e{i}", "manager": f"e{i // 4}", "airport": f"a{i % 3}", "Shift": "dn"[i // 2 % 2]} for i in range(60)
    ]
    # Employees 0 to 29 sell. Those above them are among them
    sales = [{"id": f"s{i}", "seller": f"e{rng.integers(30)}", "Big": rng.choice(["y", "n"])} for i in range(300)]
    links = [("Employee", "manager", "Employee"), ("Employee", "airport", "Airport"), ("Sale", "seller", "Employee")]
    tables = {"Airport": airports, "Employee": staff, "Sale": sales}
    tested = heldout.plan(loaded(write(tmp_path / "staff", tables, {t: "id" for t in tables}, links))).tested
    x = tested["Employee.Shift"]
    assert x.way.groups.tables == ["Employee"] and x.way.groups.n == 1 and x.passed_over == {"Airport": Passed(3)}
    x = tested["Sale.Big"]
    assert x.way.groups.tables == ["Sale"] and x.passed_over == {"Airport": Passed(3), "Employee": Passed(30, 1)}


def test_categories_in_one_tree_do_not_make_all_untested(tmp_path):
    """40 categories in one tree, 200 products, 800 sales. The products make the groups, and the report says how far that goes."""
    rng = np.random.default_rng(3)
    tables = {
        "Category": [{"id": f"c{i}", "parent": f"c{(i - 1) // 3 if i else 0}", "Kind": "xy"[i % 2]} for i in range(40)],
        "Product": [{"id": f"p{i}", "cat": f"c{i % 40}", "Price": rng.choice(["low", "high"])} for i in range(200)],
    }
    tables["Sale"] = []
    for i in range(800):
        k = int(rng.integers(200))
        big = rng.random() < (0.8 if tables["Product"][k]["Price"] == "low" else 0.2)
        tables["Sale"].append({"id": f"s{i}", "product": f"p{k}", "Big": "yes" if big else "no"})
    links = [("Category", "parent", "Category"), ("Product", "cat", "Category"), ("Sale", "product", "Product")]
    out = tmp_path / "run"
    source = write(tmp_path / "shop", tables, {t: "id" for t in tables}, links)
    assert learndata.run(source, out, runner=exported) == 0
    r = json.loads((out / "report.json").read_text())
    columns = {c["column"]: c for c in r["columns"]}
    assert columns["Category.Kind"]["label"] == UNTESTED and columns["Category.Kind"]["passed_over"] == []
    big = columns["Sale.Big"]
    assert (big["label"], big["group_of"]) == (BETTER, ["Product"])
    assert big["passed_over"] == [{"table": "Category", "rows": 40, "groups": 1}]
    assert (
        "All rows of Category that are used are linked to each other, so none can be hidden. The test is on new rows of Product within "
        "the same 40 rows of Category. This says nothing about other rows of Category."
    ) in r["says"]["notes"]
    # An arc through the tree isn't looked for in halves of a single group
    whole = loaded(source)
    of = [whole.whole.schema, whole.whole.skeleton]
    arc = ("Category.Kind", ("Sale.product", "Product.cat"))
    halved = heldout.shared_tables(
        *of, heldout.groupings(*of), heldout.plan(whole).tested["Sale.Big"].way.groups, "Sale.Big", arc
    )
    assert halved == []


def test_the_note_when_a_circle_has_a_few_groups():
    few = [{"table": "C", "rows": 40, "groups": 3}]
    r = report([{"read": [["C.size", ["T.to"]]], "passed_over": few}], parents={"T.c0": "C.size"})
    assert (
        "The rows of C that are used make only 3 separate groups, too few to test on others. The test is on new rows of T"
        in " ".join(r["says"]["notes"])
    )
    assert "tested only within the same 40 rows of C |" in learndata.render(r)


def test_an_arc_from_a_lookup_table_says_so():
    few = [{"table": "C", "rows": 3, "groups": None}]
    r = report([{"read": [["C.size", ["T.to"]]], "passed_over": few}], parents={"T.c0": "C.size"})
    assert r["arcs"][0]["within"] == few[0]
    assert "| C.size → T.c0, over T.to | ✓ Helps, tested only within the same 3 rows of C |" in learndata.render(r)
    assert report([{"read": [["T.c1", ["T.to"]]]}, {}], parents={"T.c0": "T.c1"})["arcs"][0]["within"] is None


def test_an_arc_through_a_lookup_table_says_so(tmp_path):
    """Large airports are in the countries where at least one has a long runway. The arc comes from other airports, but all rests on
    5 countries."""
    rng, airports = np.random.default_rng(1), []
    for i in range(200):
        rich = i % 5 % 2
        runway, size = int(rich and rng.random() < 0.15), int(rng.random() < (0.9 if rich else 0.1))
        airports.append({"id": f"a{i}", "country": f"c{i % 5}", "Runway": "sl"[runway], "Size": "sl"[size]})
    tables = {"Country": [{"id": f"c{i}"} for i in range(5)], "Airport": airports}
    out, links = tmp_path / "run", [("Airport", "country", "Country")]
    assert learndata.run(write(tmp_path / "a", tables, {t: "id" for t in tables}, links), out, runner=exported) == 0
    r = json.loads((out / "report.json").read_text())
    (arc,) = [a for a in r["arcs"] if a["child"] == "Airport.Size"]
    assert (arc["parent"], arc["links"]) == ("Airport.Runway", ["Airport.country", "~Airport.country"])
    assert arc["helps"] and [h["of"] for h in arc["halves"]] == [["Airport"]]
    assert arc["within"] == {"table": "Country", "rows": 5, "groups": None}
    assert "✓ Helps, tested only within the same 5 rows of Country |" in learndata.render(r)


def test_an_arc_through_two_lookup_tables_names_the_smaller():
    few = [{"table": "C", "rows": 6, "groups": None}, {"table": "D", "rows": 2, "groups": None}]
    c = [{"read": [["E.x", ["T.to"]]], "passed_over": few}]
    assert report(c, parents={"T.c0": "E.x"}, through=["C", "D", "E"])["arcs"][0]["within"] == few[1]
    assert report(c, parents={"T.c0": "E.x"}, through=["C", "E"])["arcs"][0]["within"] == few[0]
    assert report(c, parents={"T.c0": "E.x"}, through=["E"])["arcs"][0]["within"] is None


@pytest.mark.parametrize("known, halves", [(9, []), (10, [["Country"]])])
def test_fewer_than_ten_groups_have_no_halves(known, halves, tmp_path):
    """The groups that count are those with a known value, here of 12 countries."""
    rows = [{"id": f"c{i}", "A": "xy"[i % 2], "B": "uv"[i % 2] if i < known else ""} for i in range(12)]
    tables = loaded(write(tmp_path / "few", {"Country": rows}, {"Country": "id"}, []))
    arcs = {"Country.B": [("Country.A", ())]}
    (arc,) = learndata.count_halves(tables, heldout.plan(tables).tested, arcs)
    assert [h["of"] for h in arc["halves"]] == halves
    done = {
        "level": 99.0,
        "columns": learndata.scores(tables, heldout.score_hidden_rows(tables))["columns"],
    }
    said = learndata.render(
        learndata.build_report(
            done, [arc | NO_THEORY], {}, {"rows_left_out": 0, "links_not_used": []}, {"joined": 0, "of": 0}
        )
    )
    (line,) = [x for x in said.splitlines() if x.startswith("| Country.A → Country.B")]
    assert line.endswith("| – |") == (not halves)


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
    before = len(readers)
    # A column with two arcs, which is learned again from each of them alone
    tested = heldout.score_hidden_rows(loaded(PICTURES / "vehicle-400"))
    assert any(len(x.arcs) == 2 for x in tested["Object_TimeStep.Speed"].rounds) and len(readers) > before
    learners = [g.base for name, g in readers if name == "map_family"]
    assert learners and all(isinstance(g, heldout._Seen) for g in learners)
    rows = [g for name, g in readers if name == "_one_columns"]
    assert [isinstance(g, heldout._Seen) for g in rows] == [True, False] * (len(rows) // 2)


def test_a_column_with_one_value_among_the_learning_rows_gains_nothing(tmp_path):
    """The only rows with B = 'rare' are in one group, so one round learns from none of them."""
    rows = [{"id": f"r{i}", "A": "xy"[i % 2], "B": "rare" if i == 0 else "usual"} for i in range(60)]
    found = heldout.score_hidden_rows(loaded(write(tmp_path / "rare", {"T": rows}, {"T": "id"}, [])))["T.B"]
    r = next(r for r in found.rounds if 0 in r.rows)
    given_all = r.given_all[np.arange(len(r.rows)), r.values]
    assert not (r.parents - r.frequencies).any() and not (given_all - r.frequencies).any() and r.arcs == {}


# --- arcs ------------------------------------------------------------------------------------------------------------


def copied(folder: Path) -> Path:
    """Objects whose kind follows the terrain of their region. ``Copy`` always equals ``Terrain``."""
    rng = np.random.default_rng(2)
    regions = [{"id": f"r{i}", "Terrain": x, "Copy": x} for i, x in enumerate(rng.choice(["road", "field"], 40))]
    objects = []
    for i in range(400):
        k = int(rng.integers(40))
        same = rng.random() < 0.85
        kind = "wheels" if (regions[k]["Terrain"] == "road") == same else "tracks"
        objects.append({"id": f"o{i}", "region": f"r{k}", "Kind": kind})
    keys = {"Region": "id", "Object": "id"}
    return write(folder, {"Region": regions, "Object": objects}, keys, [("Object", "region", "Region")])


def test_a_parent_that_is_a_copy_of_the_other_gets_no_tick(tmp_path, monkeypatch):
    """The learner would take only one of them, so both arcs are put in by hand."""
    real = heldout.learn_column

    def both(data, g, column, rows, max_parents=2, among=None, *more):
        if column != "Object.Kind" or among is not None:
            return real(data, g, column, rows, max_parents, among, *more)
        slots = heldout.candidates(data.schema, data.order, column, 2, frozenset(heldout.AGGREGATORS))
        feats = [Feature(x, ("VALUE",)) for x in slots if x.attr.startswith("Region.") and len(x.path) == 1]
        assert len(feats) == 2
        cols, cards = zip(*[heldout._Rows(g, "Object", rows).column("Object", f, data.values) for f in feats])
        return feats, None, heldout.fitted_table(data.values[column][rows], 2, list(cols), list(cards))

    tables = loaded(copied(tmp_path / "copied"))
    assert len(saved_model_arcs(tables)["Object.Kind"]) == 1
    monkeypatch.setattr(heldout, "learn_column", both)
    tested = heldout.score_hidden_rows(tables)
    done = learndata.scores(tables, tested)
    arcs = saved_model_arcs(tables)
    assert len(arcs["Object.Kind"]) == 2
    halves = [a | NO_THEORY for a in learndata.count_halves(tables, tested, arcs)]
    r = learndata.build_report(done, halves, {}, {"rows_left_out": 0, "links_not_used": []}, {"joined": 0, "of": 0})
    mine = [a for a in r["arcs"] if a["child"] == "Object.Kind"]
    assert next(c["label"] for c in r["columns"] if c["column"] == "Object.Kind") == BETTER
    assert [(a["tested"], a["helps"]) for a in mine] == [(True, False)] * 2
    assert all(abs(a["own_gain"]["mean"]) < 0.01 for a in mine)
    assert r["same_information"] == ["Object.Kind"] and r["only_together"] == []
    assert (
        "to Object.Kind say much the same thing: together they help, and either one may be enough."
        in learndata.render(r)
    )


def test_one_arc_that_helps_is_not_the_same_information(tmp_path):
    out = tmp_path / "run"
    assert learndata.run(copied(tmp_path / "copied"), out, runner=exported) == 0
    r = json.loads((out / "report.json").read_text())
    (arc,) = [a for a in r["arcs"] if a["child"] == "Object.Kind"]
    kind = next(c for c in r["columns"] if c["column"] == "Object.Kind")
    assert arc["helps"] and arc["own_gain"] == kind["parents"]  # its only arc is all that it has
    assert r["same_information"] == [] and "| ✓ Helps |" in (out / "report.md").read_text()


def test_two_weak_parents_do_not_say_the_same_thing(tmp_path):
    """A and B are independent, and C follows both. With 200 rows, neither is seen to help beyond the other."""
    rng, rows = np.random.default_rng(2), []
    for i in range(200):
        a, b = rng.integers(2, size=2)
        c = rng.random() < 1 / (1 + np.exp(-0.7 * (2 * a + 2 * b - 2)))
        rows.append({"id": f"t{i}", "A": "xy"[a], "B": "uv"[b], "C": "yes" if c else "no"})
    out = tmp_path / "run"
    assert learndata.run(write(tmp_path / "weak", {"T": rows}, {"T": "id"}, []), out, runner=exported) == 0
    r = json.loads((out / "report.json").read_text())
    assert next(c["label"] for c in r["columns"] if c["column"] == "T.C") == BETTER
    assert [(a["parent"], a["tested"], a["helps"]) for a in r["arcs"]] == [("T.A", True, False), ("T.B", True, False)]
    assert r["same_information"] == [] and r["only_together"] == ["T.C"]
    said = "The arcs from T.A and T.B to T.C help together, but it isn't clear how much each one adds."
    assert said in r["says"]["notes"] and "same thing" not in learndata.render(r)


@pytest.mark.parametrize("own, same", [(0.24, True), (0.25, False)])
def test_arcs_say_the_same_thing_below_half_of_the_columns_gain(own, same):
    gain = {"mean": own, "low": -0.1, "high": 0.6}
    arcs = [{"child": "T.C", "tested": True, "helps": False, "own_gain": gain}] * 2
    column = {
        "column": "T.C",
        "label": BETTER,
        "label_from_parents": BETTER,
        "parents": {"mean": 1.0, "low": 0.5, "high": 1.5},
    }
    assert learndata._no_arc_alone([column], arcs) == ((["T.C"], []) if same else ([], ["T.C"]))


@pytest.mark.parametrize(
    "parents, same, said",
    [
        (
            "AB",
            True,
            "The arcs from A and B to C say much the same thing: together they help, and either one may be enough.",
        ),
        (
            "ABD",
            True,
            "The arcs from A, B and D to C say much the same thing: together they help, and fewer of them may be enough.",
        ),
        (
            "AA",
            True,
            "The two arcs from A to C say much the same thing: together they help, and either one may be enough.",
        ),
        ("AAB", False, "The arcs from A and B to C help together, but it isn't clear how much each one adds."),
        ("AA", False, "The two arcs from A to C help together, but it isn't clear how much each one adds."),
    ],
)
def test_the_words_when_no_arc_helps_alone(parents, same, said):
    assert learndata._together({"arcs": [{"parent": p, "child": "C"} for p in parents]}, "C", same) == said


def test_two_paths_to_the_same_rows_are_one_arc():
    """Every report names the region that its object is in, so the learner may take either path to the region."""
    tables = loaded(PICTURES / "vehicle-60")
    first = tables.first_links("Object")
    assert first["~Report.ReportedObject", "Report.ReportedRegion"] == ("Object.Location",)
    assert first["Object.Location",] == ("Object.Location",)
    # One report that names another region, and they are two arcs
    skel = tables.whole.skeleton
    skel.fk["Report.ReportedRegion"] = skel.fk["Report.ReportedRegion"].copy()
    skel.fk["Report.ReportedRegion"][0] = (skel.fk["Report.ReportedRegion"][0] + 1) % 10
    links = ("~Report.ReportedObject", "Report.ReportedRegion")
    assert Tables(tables.db, tables.links, tables.whole).first_links("Object")[links] == links


def test_a_manager_and_those_they_manage_are_two_arcs(tmp_path):
    rows = [{"id": f"e{i}", "manager": f"e{i // 3}", "A": "xy"[i % 2], "B": "uv"[i % 2]} for i in range(60)]
    folder = write(tmp_path / "staff", {"T": rows}, {"T": "id"}, [("T", "manager", "T")])
    first = loaded(folder).first_links("T")
    assert first["T.manager",] == ("T.manager",) and first["~T.manager",] == ("~T.manager",)


def test_a_shared_table_is_halved_too(tmp_path):
    """240 flights of 70 planes, tested on airports: an arc from the plane also needs halves of the planes."""
    tables = loaded(flights(tmp_path / "flights"))
    schema, skel = tables.whole.schema, tables.whole.skeleton
    made = heldout.groupings(schema, skel)
    airports = next(g for g in made if g.tables == ["Airport"])

    def halved(column, arc):
        return [g.tables for g in heldout.shared_tables(schema, skel, made, airports, column, arc)]

    assert halved("Flight.Late", ("Plane.Size", ("Flight.plane",))) == [["Plane"]]
    assert halved("Flight.Late", ("Airport.Weather", ("Flight.end",))) == []  # the groups themselves
    assert halved("Flight.Late", ("Flight.Full", ())) == []
    assert halved("Airport.Weather", ("Plane.Size", ("~Flight.end", "Flight.plane"))) == [["Plane"]]
    few = loaded(countries(tmp_path / "countries", 3, listed=200))  # 3 are used, and they have no halves to speak of
    of = [few.whole.schema, few.whole.skeleton]
    made = heldout.groupings(*of)
    airports = heldout.plan(few).tested["Flight.Late"].way.groups
    country = ("Country.Size", ("Flight.airport", "Airport.country"))
    assert airports.tables == ["Airport"] and heldout.shared_tables(*of, made, airports, "Flight.Late", country) == []
    arc = ("Plane.Size", ("Flight.plane",))
    arcs, calls = {"Flight.Late": [arc], "Flight.Full": [("Airport.Weather", ("Flight.end",))]}, []
    found = heldout.count_halves(tables, heldout.plan(tables).tested, arcs, on_half=lambda *x: calls.append(x))
    assert [f.tables for f in found["Flight.Late", arc]] == [["Airport"], ["Plane"]]
    # The planes count from the first message on, by columns: 20 halves with two columns, then 20 with one
    assert len(calls) == 40 and calls[:2] == [(1, 40, 0, 60), (2, 40, 2, 60)] and calls[-1] == (40, 40, 59, 60)


def test_the_report_says_when_a_half_keeps_few_rows(tmp_path):
    """A flight stays only when both of its airports are in the half, and halves of the planes keep about half of the flights."""
    tables = loaded(flights(tmp_path / "flights"))
    arcs = {"Flight.Late": [("Airport.Weather", ("Flight.end",)), ("Plane.Size", ("Flight.plane",))]}
    weather, plane = learndata.count_halves(tables, heldout.plan(tables).tested, arcs)
    (of_airports,) = weather["halves"]
    # By hand: the flights with both ends among the airports of each half
    fk = tables.whole.skeleton.fk
    halves = list(heldout.random_halves(40, 0))
    both = np.mean([(x[fk["Flight.start"]] & x[fk["Flight.end"]]).mean() for x in halves])
    assert of_airports["kept"] == round(both, 4) and 0.2 < both < 0.3
    assert [h["of"] for h in plane["halves"]] == [["Airport"], ["Plane"]]
    assert plane["halves"][0]["kept"] == of_airports["kept"] and 0.45 < plane["halves"][1]["kept"] < 0.55


@pytest.mark.parametrize(
    "airports, planes, said",
    [
        ((13, 0.25), (15, 0.5), "| 13 of 20 random halves of Airport, each with about 25% of the rows |"),
        ((13, 0.25), (9, 0.5), "| 9 of 20 random halves of Plane |"),  # the lowest count, with its own share
        ((13, 0.4), (15, 0.5), "| 13 of 20 random halves of Airport |"),
    ],
)
def test_the_lowest_count_is_shown_with_its_own_share(airports, planes, said):
    halves = [
        {"unit": "group", "of": [t], "found": n, "kept": k} for t, (n, k) in (("Airport", airports), ("Plane", planes))
    ]
    assert said in learndata.render(report([{}], parents={"T.c0": "C.size"}, halves=halves))


def test_a_half_is_learned_without_the_other_half(tmp_path, monkeypatch):
    """No row that a half learns from points at a row outside it, and all reads go through the links without the others."""
    tables = loaded(flights(tmp_path / "flights"))
    fks, seen, prepared = tables.whole.skeleton.fk, [], []
    real, prepare = heldout.learn_column, tables.seen_by_learning

    def kept(hidden):
        prepared.append((prepare(hidden), hidden))
        return prepared[-1][0]

    def learn(data, g, column, rows, *more):
        assert isinstance(g, heldout._Seen) and not g.hidden["Flight"][rows].any()
        assert (
            data is prepared[-1][0] and g.hidden is prepared[-1][1]
        )  # cut points and frequent values from the half too
        assert not g.hidden["Airport"][fks["Flight.end"][rows]].any()
        assert not g.hidden["Airport"][fks["Flight.start"][rows]].any()
        seen.append(tuple(np.flatnonzero(~g.hidden["Airport"])))
        return real(data, g, column, rows, *more)

    monkeypatch.setattr(heldout, "learn_column", learn)
    monkeypatch.setattr(tables, "seen_by_learning", kept)
    arcs = {"Flight.Late": [("Airport.Weather", ("Flight.end",))]}
    heldout.count_halves(tables, heldout.plan(tables).tested, arcs)
    assert len(set(seen)) == 20 and all(len(x) == 20 for x in seen)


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


NO_THEORY = {"same_rows": [], "support": 0.9}  # what arc_supports adds from the saved model


def report(columns: list[dict], dates=None, parents=None, left_out=0, through=("C",), halves=None) -> dict:
    done = {"level": 99.0, "dates": dates, "columns": []}
    for i, c in enumerate(columns):
        gains = {"mean": 0.2, "low": c.get("low", 0.1), "high": c.get("high", 0.3)}
        base = {
            "column": f"T.c{i}",
            "unit": "group",
            "group_of": ["T"],
            "path": [],
            "other_paths": 0,
            "largest_group": 0.1,
            "passed_over": [],
        }
        base |= {"learned_from": [80] * 5, "rows": 100, "groups": 100, "parents": gains, "over_one_row": gains}
        base |= {"given_all": c.get("given", gains), "read_by": [], "picks": []}
        base["arcs"] = [{"parent": p, "links": x, "own_gain": gains} for p, x in c.get("read", [["T.c9", []]])]
        if c.get("rows") == 0:  # it has no scores then
            base = {k: v for k, v in base.items() if k not in ("given_all", "parents", "over_one_row")}
        done["columns"].append(base | {k: v for k, v in c.items() if k not in ("low", "high", "read", "given")})
    halves = [
        {
            "parent": p,
            "links": ["T.to"],
            "child": c,
            "same_as": ["T.to"],
            "through": through,
            **NO_THEORY,
            "halves": [{"unit": "group", "of": ["T"], "found": 14, "kept": 0.5}] if halves is None else halves,
        }
        for c, p in (parents or {}).items()
    ]
    return learndata.build_report(
        done,
        halves,
        {"seed": 0, "max_parents": 2},
        {"rows_left_out": left_out, "links_not_used": []},
        {"joined": 3, "of": 6},
    )


def test_headlines():
    none = {"read": [], "low": 0.0, "high": 0.0}

    def says(*columns, **more):
        r = report(list(columns), **more)
        return r["says"]["headline"], " ".join(r["says"]["notes"])

    assert says({}, none)[0] == "It predicts 1 of your 2 columns better than their overall frequencies."
    assert (
        "Don't rely on this model to predict T.c1. It found nothing that goes with T.c1, so there it can only repeat how often each value occurs."
        in says({}, none)[1]
    )
    notes = says({}, none, {"low": -0.1}, {"low": -0.3, "high": -0.1})[1]
    assert "Don't rely on this model to predict T.c1, T.c2 and T.c3. It found nothing that goes with T.c1," in notes
    assert "For T.c2, the test doesn't show that it does better than the column's overall frequencies." in notes
    assert "On these rows, the model did worse than the overall frequencies: T.c3." in notes
    notes = says({}, {"low": -0.1}, {"low": -0.2})[1]
    assert (
        "Don't rely on this model to predict T.c1 and T.c2. For T.c1 and T.c2, the test doesn't show that it does better than their overall "
        "frequencies." in notes
    )
    assert "rely" not in says({})[1] and "rely" not in says({"groups": 12}, none)[1]
    head, notes = says(none, none)
    assert head == "It doesn't predict any column better than its overall frequencies."
    assert "It found no column that helps predict another." in notes
    assert "The arcs it found didn't help on hidden rows." in says({"low": -0.1}, none)[1]
    assert says({"groups": 12})[0] == "There isn't enough data to say how well it predicts."
    assert "You have 12, and it takes 30" in says({"groups": 12})[1]
    assert says({"rows": 12, "groups": 12})[0].startswith("This model is untested: there are only 12 rows")
    head, notes = says({}, none, dates={"split": "not-used", "column": None, "others": ["T.day"]})
    assert head == "Not tested on later rows."
    assert notes.startswith("On rows hidden at random: it predicts 1 of your 2 columns better")
    assert (
        "less than" not in says({"low": -0.3, "high": -0.1})[1] and "did worse" in says({"low": -0.3, "high": -0.1})[1]
    )
    assert "3 rows of your tables were left out" in says({}, left_out=3)[1] and "left out" not in says({})[1]
    assert "somewhat too narrow" in says({"other_paths": 1})[1] and "too narrow" not in says({})[1]


def test_a_column_without_parents_can_be_better():
    """Nothing points at the terrain, but the reports about it say a lot."""
    g = {"mean": 1.1, "low": 1.0, "high": 1.2}
    r = report([{"read": [], "low": 0.0, "high": 0.0, "given": g, "read_by": ["R.x"]}, {}])
    c = r["columns"][0]
    assert (c["label"], c["label_from_parents"]) == (BETTER, "no-better") and "read_by" not in c
    assert "| T.c0 | Better | 1.10 (1.00 to 1.20) |" in learndata.render(r)
    assert "| T.c0 | No better | none | none |" in learndata.render(r)
    assert r["says"]["headline"] == "It predicts 2 of your 2 columns better than their overall frequencies."
    # Only the saved model has an arc from it: not "no better", which means no arc at all
    r = report([{"read": [], "low": 0.0, "high": 0.0}, {}], parents={"T.c1": "T.c0"})
    assert r["columns"][0]["label"] == NOT_CLEAR


def test_the_top_tenth_and_the_reversed_order_equal_the_pictures():
    tables = loaded(PICTURES / "vehicle-400")
    column = "Report.ImageTypeReport"
    tested = heldout.score_hidden_rows(tables)
    got = [(p.value, p.rows, p.found, round(p.at_random, 1)) for p in heldout.picks(tables, column, tested[column])]
    text = (PICTURES / "results" / "08-10.txt").read_text()
    want = re.findall(r"top (\d+) for (\w+): (\d+) hits, at random ([\d.]+)", text)
    assert got == [(v, int(n), int(k), float(x)) for n, v, k, x in want] and len(got) == 3
    pairs = heldout.reversed_pairs(tables)
    joined = [frozenset({p, c}) in pairs for c, arcs in saved_model_arcs(tables).items() for p, _ in arcs]
    assert (sum(joined), len(joined)) == (3, 6)


def test_the_ranges_are_those_of_adding_up_the_groups_drawn():
    """Counting how often each group is drawn is only a faster way to do the same."""
    rng = np.random.default_rng(4)
    groups, d = rng.integers(0, 50, 700), rng.normal(size=700)
    draws = np.random.default_rng(0)
    rows = [np.flatnonzero(groups == k) for k in range(50)]
    means = []
    for _ in range(heldout.RESAMPLES // 500):
        for units in draws.integers(0, 50, size=(500, 50)):
            means.append(d[np.concatenate([rows[u] for u in units])].mean())
    g = heldout.gain(d, groups, 95)
    assert (g.low, g.high) == pytest.approx(tuple(np.percentile(means, [2.5, 97.5])), abs=1e-12)


def test_a_round_that_sees_one_value_neither_gains_nor_loses(tmp_path):
    """One group has all the rows with *yes*, so the round that hides it learns from *no* alone (#3512)."""
    rng = np.random.default_rng(3)
    regions = [{"id": f"r{i}", "Kind": rng.choice(["a", "b"])} for i in range(40)]
    rows = [{"id": f"x{i}", "region": f"r{i % 40}", "Rare": "yes" if i % 40 == 7 else "no"} for i in range(800)]
    tables = loaded(write(tmp_path / "t", {"R": regions, "X": rows}, {"R": "id", "X": "id"}, [("X", "region", "R")]))
    found = heldout.score_hidden_rows(tables)
    alone = [r for r in found["X.Rare"].rounds if (tables.whole.values["X.Rare"][r.rows] == 1).any()]
    assert len(alone) == 1 and np.isfinite(alone[0].given_all).all()
    r = alone[0]
    assert not (r.given_all[np.arange(len(r.rows)), r.values] - r.frequencies).any()
    assert not (r.parents - r.frequencies).any() and not (r.parents - r.one_row).any()
    column = {c["column"]: c for c in learndata.scores(tables, found)["columns"]}["X.Rare"]
    assert column["given_all"]["high"] > 0 > column["given_all"]["low"]
    # All 800 rows count, and 20 of them have it: 2 of a random 80. The round that sees only "no" ranks its rows last for "yes"
    assert [(p["value"], p["rows"], p["at_random"]) for p in column["picks"]] == [("no", 80, 78.0), ("yes", 80, 2.0)]


def test_rows_that_are_equally_likely_share_the_places():
    """In a file with the rows of one value first or last, the top tenth would have all of them or none."""
    whole = SimpleNamespace(
        columns=[Column("T", "A", "categorical", "values", True)], labels={"T.A": ["a", "b"]}, values={}
    )
    rng, found = np.random.default_rng(0), []
    has = np.arange(1000) < 330  # a third have the value a
    p = np.where(np.arange(1000) % 20 == 0, 0.6, 0.4)  # 50 rows are more likely to have it, and 17 of them do
    for order in (np.arange(1000), np.arange(1000)[::-1], rng.permutation(1000)):
        whole.values["T.A"] = np.where(has[order], 0, 1)
        q = p[order] + rng.uniform(0, 1e-12, 1000)  # equal but for the last digits
        n = np.zeros(1000)
        r = heldout.Scored(
            np.arange(1000), n, n, n, n, np.log(np.stack([q, 1 - q], 1)), whole.values["T.A"], ["a", "b"], [], {}, 1
        )
        found.append([x.found for x in heldout.picks(SimpleNamespace(whole=whole), "T.A", SimpleNamespace(rounds=[r]))])
    # 17, and 50 places for 950 rows of which 313 have it. For b: 100 places for 950 rows of which 637 have it
    assert found == [[17 + round(50 * 313 / 950), round(100 * 637 / 950)]] * 3


def test_a_column_that_is_no_better_ranks_nothing(tmp_path):
    out = tmp_path / "run"
    assert learndata.run(PICTURES / "vehicle-400", out, runner=exported) == 0
    columns = {c["column"]: c for c in json.loads((out / "report.json").read_text())["columns"]}
    assert columns["Region.Weather"]["label"] == NO_BETTER and columns["Region.Weather"]["picks"] == []
    assert [p["found"] for p in columns["Report.ImageTypeReport"]["picks"]] == [33, 24, 25]
    assert "| Region.Weather | Clear |" not in (out / "report.md").read_text()


def test_the_top_tenth_when_the_rounds_have_other_values_and_cut_points():
    """A round may not keep a value that is frequent in the whole, and cuts numbers elsewhere."""
    kinds = [Column("T", "Kind", "categorical", "values", True), Column("T", "Size", "numeric", "numbers", True)]
    whole = SimpleNamespace(
        columns=kinds,
        labels={"T.Kind": ["a", "b", "other", "missing"], "T.Size": ["(-inf, 1]", "(1, 2]", "(2, +inf]"]},
        values={"T.Kind": np.array([0, 1] * 10), "T.Size": np.array([0] * 17 + [1, 2, 2])},
    )

    def scored(rows, values, labels, given_all):
        n = np.zeros(len(rows))
        return heldout.Scored(rows, rows, n, n, n, np.log(given_all), values, labels, [], {}, 1)

    first, last = np.arange(10), np.arange(10, 20)
    # Kind: in the second round b is among the others. Its best rows are 13 and 15
    a = scored(first, first % 2, ["a", "b", "other"], np.tile([0.5, 0.3, 0.2], (10, 1)))
    chance = np.full((10, 2), 0.5)
    chance[[3, 5]] = [0.1, 0.9]
    b = scored(last, last % 2, ["a", "other"], chance)
    tested = SimpleNamespace(rounds=[a, b])
    found = {p.value: p for p in heldout.picks(SimpleNamespace(whole=whole), "T.Kind", tested)}
    assert list(found) == ["a", "b", "other"]
    assert (found["b"].rows, found["b"].found, found["b"].at_random) == (2, 2, 1.0)
    # Size: the second round has two groups, and puts row 17 in its highest one too. The saved limits say which rows have a value
    a = scored(first, np.full(10, 0), ["l", "m", "h"], np.tile([0.4, 0.4, 0.2], (10, 1)))
    high = np.where(last >= 18, 0.8, np.where(last == 17, 0.9, 0.1))
    b = scored(last, (last >= 17).astype(int), ["l", "h"], np.stack([1 - high, high], 1))
    low, middle, top = heldout.picks(SimpleNamespace(whole=whole), "T.Size", SimpleNamespace(rounds=[a, b]))
    assert (top.rows, top.found, top.at_random) == (2, 1, 0.2) and (low.found, low.at_random) == (2, 1.7)
    assert middle.found is None and middle.at_random == 0.1
    said = learndata._pick_table([{"column": "T.Size", "picks": [vars(middle)]}])[-1]
    assert "Not available for this group: the test rounds cut the numbers into different groups" in said
    # With three groups in both, the middle one is there
    b = scored(last, np.zeros(10, int), ["l", "m", "h"], np.stack([1 - high, high / 2, high / 2], 1))
    middle = heldout.picks(SimpleNamespace(whole=whole), "T.Size", SimpleNamespace(rounds=[a, b]))[1]
    assert middle.found == 1


def rows_of(text: str, heading: str) -> list[str]:
    """The first cells of the table under a heading of the report."""
    table = [x for x in text.split(f"## {heading}")[1].split("\n## ")[0].splitlines() if x.startswith("| ")]
    return [x.split(" | ")[0].removeprefix("| ") for x in table[1:]]


def test_what_was_tested_comes_first_with_the_largest_gain_on_top():
    """The order and the words that the designer gave in #3575."""

    def gain(x: float) -> dict:
        return {"mean": x, "low": x - 0.01, "high": x + 0.01}

    untested = {"rows": 0, "groups": 0, "read": []}
    pick = [{"value": "a", "rows": 10, "found": 5, "at_random": 1.0}]
    columns = [
        untested,
        {"given": gain(-0.3)},
        {"given": gain(0.1), "picks": pick},
        {"given": gain(0.0), "read": []},  # no arc: No better
        {"given": gain(0.4), "picks": pick, "read": [["T.c1", ["T.to"]]]},
        untested,
        {"given": gain(0.1), "read": [["T.c2", ["T.to"]]]},  # as good as T.c2, which comes before it
    ]
    parents = {"T.c0": "T.c1", "T.c1": "T.c2", "T.c4": "T.c1", "T.c6": "T.c2"}
    r = report(columns, parents=parents)
    assert [c["label"] for c in r["columns"]] == [UNTESTED, WORSE, BETTER, NO_BETTER, BETTER, UNTESTED, BETTER]
    text = learndata.render(r)
    order = ["T.c4", "T.c2", "T.c6", "T.c3", "T.c1", "T.c0", "T.c5"]
    assert rows_of(text, "Each column, given everything") == order == rows_of(text, "Each column, from its parents")
    assert rows_of(text, "Would it help you pick?") == ["T.c4", "T.c2"]
    assert "The largest gain comes first. 2 columns weren't tested, and are at the end.\n\n| Column" in text
    assert "| T.c0 | Not tested | – | no rows |" in text and "| T.c0 | Not tested | – | – |" in text
    assert "2 arcs weren't tested, and are at the end.\n\n| Arc" in text
    assert "| T.c1 → T.c0, over T.to | **Not tested**, because T.c0 wasn't | – |" in text
    assert "| T.c2 → T.c1, over T.to | **Not tested**: only the saved model has it | – |" in text
    children = [x.split(" → ")[1].split(",")[0] for x in rows_of(text, "The arcs of the saved model")]
    assert children == ["T.c4", "T.c6", "T.c0", "T.c1"]  # the tested ones first
    assert [c["column"] for c in r["columns"]] == [f"T.c{i}" for i in range(7)]  # report.json keeps the user's order
    # One of them, and none
    assert "1 column wasn't tested, and is at the end." in learndata.render(report([untested, {}]))
    assert "at the end" not in learndata.render(report([{}, {}])) + learndata.render(report([untested, untested]))


def test_arcs_that_help_come_first_then_the_unclear_ones_by_their_own_gain():
    def arc(name: str, gain: float | None, helps: bool = False) -> dict:
        own = None if gain is None else {"mean": gain}
        return {"parent": name, "tested": gain is not None, "helps": helps, "own_gain": own}

    arcs = [
        arc("n1", None),
        arc("u1", 0.1),
        arc("h1", 0.2, True),
        arc("n2", None),
        arc("u2", 0.5),
        arc("h2", 0.3, True),
    ]
    assert [a["parent"] for a in learndata.arcs_in_order(arcs)] == ["h2", "h1", "u2", "u1", "n1", "n2"]


def test_a_zero_has_no_minus():
    tiny = {"mean": -0.001, "low": -0.004, "high": 0.004}
    assert learndata._range(tiny) == "0.00 (0.00 to 0.00)" and learndata._two(-0.006) == "-0.01"
    random = {"rows": 9, "label": NOT_CLEAR, "given_all": tiny}
    assert learndata._mean(random) == "0.00"


def test_groups_of_numbers_are_in_words_in_the_report_and_rounded_in_its_json(tmp_path):
    rng = np.random.default_rng(0)
    rows = [
        {
            "id": i,
            "Kind": "xy"[i % 2],
            "Size": round(float(rng.normal(1000 * (i % 2), 300)), 2),
            "Year": 1980 + 20 * (i % 2) + i % 25,
        }
        for i in range(300)
    ]
    source = write(tmp_path / "t", {"T": rows}, {"T": "id"}, [])
    assert learndata.run(source, tmp_path / "run", runner=exported) == 0
    text = (tmp_path / "run/report.md").read_text()
    columns = {c["column"]: c for c in json.loads((tmp_path / "run/report.json").read_text())["columns"]}
    low, middle, top = columns["T.Size"]["picks"]
    cuts = json.loads((tmp_path / "run/check/data/groups.json").read_text())
    sizes = [r["Size"] for r in rows]
    a, b = owndata.shared_limits(
        cuts["T.Size"]["cuts"], sizes, False
    )  # the exact ones are in the data folder only (#4392)
    assert [a, b] != cuts["T.Size"]["cuts"] and [a, b] == [float(f"{x:.6g}") for x in (a, b)]
    assert all(
        (x > exact) == (x > limit) for exact, limit in zip(cuts["T.Size"]["cuts"], (a, b), strict=True) for x in sizes
    )
    assert [p["group"] for p in (low, middle, top)] == [
        {"over": None, "up_to": a},
        {"over": a, "up_to": b},
        {"over": b, "up_to": None},
    ]
    assert low["value"].startswith("(-inf, ")  # as the saved model calls it
    names = owndata.group_names([a, b])
    assert names[0].startswith("up to ") and all(f"| T.Size | {x} | " in text for x in names) and "inf" not in text
    assert text.count("A number that is exactly a limit belongs to the lower group.") == 1
    # Other tables in the same folder leave none of these limits behind, by either command
    data = tmp_path / "check/data"
    few = write(tmp_path / "few", {"T": [{"id": i, "Kind": "xy"[i % 2]} for i in range(40)]}, {"T": "id"}, [])
    for command in ("check-data", "import"):
        owndata.check_to_folder(source, tmp_path / "check")
        assert (data / "groups.json").is_file()
        assert cli.main([command, str(few), str(data.parent if command == "check-data" else data)]) == 0
        assert not (data / "groups.json").exists()
    assert cuts["T.Year"]["years"] is True and "group" not in columns["T.Kind"]["picks"][0]
    # Years have no comma, as in check-data (#3561), also in the picks of a whole run
    years = columns["T.Year"]["picks"]
    assert len(years) == 3 and all(p["group"]["years"] is True for p in years)
    assert all(f"| T.Year | {x} | " in text for x in owndata.group_names(cuts["T.Year"]["cuts"], True))
    assert not any("," in line.split("|")[2] for line in text.splitlines() if line.startswith("| T.Year | "))
    year = [
        {"value": "v", "rows": 1, "found": 1, "at_random": 1.0, "group": g | {"years": True}}
        for g in owndata.group_limits([1999.0, 2004.0])
    ]
    said = "\n".join(learndata._pick_table([{"column": "T.Year", "picks": year}]))
    assert "| up to 1999 |" in said and "| 1999 to 2004 |" in said and "| over 2004 |" in said


def test_an_arc_that_no_tested_model_had_is_marked():
    r = report(
        [{"read": [["T.c1", ["T.to"]]]}, {"read": [["T.c2", ["T.other"]]]}], parents={"T.c0": "T.c1", "T.c1": "T.c2"}
    )
    assert [a["tested"] for a in r["arcs"]] == [True, False]
    assert [a["helps"] for a in r["arcs"]] == [True, False] and r["arcs"][1]["own_gain"] is None
    assert "| T.c2 → T.c1, over T.to | **Not tested**: only the saved model has it | – |" in learndata.render(r)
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
    assert (r["max_parents"], r["score"], r["seed"]) == (3, "given-all-known", 0)
    assert all(len(c["learned_from"]) == 5 and c["path"] is not None for c in r["columns"])
    assert (out / "learned/learned.ubf").is_file() and (out / "check/check.json").is_file()
    # a run folder is made to be shared, and the first rows have the columns that the user left out
    assert all("first" not in t for t in json.loads((out / "check/check.json").read_text())["tables"])
    keys = json.loads((out / "check/data/keys.json").read_text())  # what `ask --key` reads
    assert keys["Region"]["columns"] == ["id"] and len(keys["Region"]["keys"]) == 10
    text = (out / "report.md").read_text()
    assert text.startswith("# There isn't enough data") and "from its parents" in text
    for word in ("supported", "verdict", "correct", "Don't rely"):
        assert word not in text
    events = [json.loads(x) for x in (out / "events.jsonl").read_text().splitlines()]
    steps = [e["step"] for e in events if e.get("state") == "done" and "step" in e]
    assert steps == ["check", "estimate", "import", "test", "learn", "export", "halves", "report"]
    est = next(e["detail"] for e in events if e.get("step") == "estimate" and e["state"] == "done")
    # Two from all the rows, five from 80% of them and twenty from about half, which with so few rows takes nearly as long
    assert est["over"] == [] and all(26 < n < 27 for n in est["learnings"].values())
    rounds = [e["detail"] for e in events if e.get("step") == "test" and "round" in e.get("detail", {})]
    assert [r["round"] for r in rounds] == [1, 2, 3, 4, 5] and all(r["seconds_left"] > 0 for r in rounds)
    halves = [e["detail"] for e in events if e.get("step") == "halves" and "half" in e.get("detail", {})]
    assert [h["half"] for h in halves] == list(range(1, halves[0]["of"] + 1)) and halves[0]["of"] % 20 == 0
    assert all(h["seconds_left"] >= 0 for h in halves)
    assert "random halves of Region" in text and all(a["found"] is not None for a in r["arcs"])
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


def test_the_estimate_alone_needs_no_folder_and_no_java(tmp_path, monkeypatch, capsys):
    """For the window's page of columns (#3019): the time with 2 and with 3 parents, and the limits that each would pass."""
    monkeypatch.setattr(learndata, "java_runner", lambda *a: pytest.fail("it looked for Java"))
    source = shutil.copytree(PICTURES / "vehicle-60", tmp_path / "tables")
    monkeypatch.chdir(tmp_path)
    before = sorted(p.relative_to(tmp_path) for p in tmp_path.rglob("*"))

    def said(*more) -> list[dict]:
        # One process: on a slow computer several would be worth it, and need more memory
        args = ["learn-data", str(source), "--estimate-only", "--jobs", "1", "--progress", "json", *more]
        assert cli.main(args) == 0
        return [json.loads(x) for x in capsys.readouterr().err.splitlines() if x.startswith("{")]

    events = said()
    assert [(e.get("step"), e["state"]) for e in events if e["state"] == "done"] == [
        ("check", "done"),
        ("estimate", "done"),
        (None, "done"),
    ]
    found = next(e["detail"] for e in events if e.get("step") == "estimate" and e["state"] == "done")
    assert found["max_parents"] == 2 and found["computer_memory"] == estimate.computer_memory()
    assert 0 < found["parents"]["2"]["seconds"] and set(found["parents"]) == {"2", "3"}
    assert (found["over"], found["over_with"]) == ([], {"2": [], "3": []})
    # A limit between the two: only 3 parents would pass it, whichever number is chosen
    bytes_ = [found["parents"][k]["bytes"] for k in "23"]
    assert bytes_[0] < bytes_[1]
    share = str(sum(bytes_) / 2 / estimate.computer_memory())
    for chosen, over in (("2", []), ("3", ["memory"])):
        events = said("--limit-memory", share, "--max-parents", chosen)
        found = next(e["detail"] for e in events if e.get("step") == "estimate" and e["state"] == "done")
        assert (found["over"], found["over_with"]) == (over, {"2": [], "3": ["memory"]})
    assert sorted(p.relative_to(tmp_path) for p in tmp_path.rglob("*")) == before
    for wrong in ([], [str(tmp_path / "run"), "--estimate-only"], ["--estimate-only", "--continue"]):
        with pytest.raises(SystemExit) as e:
            cli.main(["learn-data", str(source), *wrong])
        assert e.value.code == 2
    assert not (tmp_path / "run").exists()


def test_the_estimate_counts_the_learnings_of_the_rounds(tmp_path, monkeypatch):
    """Flights are tested on 5 rounds of airports, planes on 5 of their own. More rows are hidden by a second link."""
    tables = loaded(flights(tmp_path / "flights"))
    planned = heldout.plan(tables)
    assert len(planned.rounds) == 10
    # With few rows, a learning takes about as long from a part of them
    assert 4.9 < planned.learnings(tables)["Airport.Weather"] < 5 and planned.halves(tables)["Airport.Weather"] > 19.9
    monkeypatch.setattr(heldout, "FIXED_ROWS", 0)  # below, by the rows alone
    n = planned.learnings(tables)
    # A column is also learned in the rounds of those that it may depend on. The planes come after the airports, and none are hidden there
    assert n["Airport.Weather"] == pytest.approx(4) and n["Plane.Size"] == pytest.approx(4 + 5)
    own = n["Flight.Late"] - 4  # 0.8 of the flights, in the five rounds of the planes
    assert 3 < own < 3.5 and n["Flight.Full"] == n["Flight.Late"]  # 0.8 * 0.8 of the rows, five times
    data = tables.whole
    of = [data.schema, data.order, data.skeleton, data.values]
    est = estimate.estimate(*of, learnings=n)
    halves = planned.halves(tables)
    assert halves["Airport.Weather"] == pytest.approx(10)  # 20 halves
    assert 3 < halves["Flight.Late"] < 7  # both airports of a flight must be in the half
    want = sum(n[c["column"]] * c["parents"]["2"]["seconds"] for c in est["columns"])
    assert est["parents"]["2"]["seconds"] == pytest.approx(want)
    scored = heldout.score_hidden_rows(tables, planned=planned)
    assert sum(scored["Flight.Late"].rounds[r].learned_from for r in range(5)) / 240 == pytest.approx(own)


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
    assert "| T.A | Not tested | – | no rows |" in (out / "report.md").read_text()
