"""``learn-data`` on tables with dates: learning on earlier rows, testing on later ones (#3011)."""

import ast
import csv
import datetime
import json
import re

import numpy as np
import pytest
from test_learn_data import PICTURES, exported, loaded, made_tables, saved_model_arcs, write

from mebn_learning import bytime, cli, heldout, learndata
from mebn_learning.heldout import DATED, NO_DATE, NOT_READ
from mebn_learning.learndata import Dates
from mebn_learning.owndata import check_data, render_check

__all__ = ["made_tables"]  # a fixture of test_learn_data

FIRST = datetime.date(2023, 1, 1)  # 120 days before May


def day(i: int) -> str:
    return (FIRST + datetime.timedelta(int(i))).isoformat()


def orders(folder, days=180, day_of=day, items_date=None, more=None):
    """Two orders a day, by 120 customers, with two items each. An item is broken when its order is rushed. The colour of an order
    says whether another order of its customer, earlier or later, has a red tint, so learning needs those."""
    rng = np.random.default_rng(3)
    customers = [{"id": f"c{i}", "City": "xy"[i % 2]} for i in range(120)]
    who, red = rng.integers(120, size=2 * days), rng.random(2 * days) < 0.3
    rows, items = [], []
    for i in range(2 * days):
        c = who[i]
        rush = str(rng.choice(["yes", "no"]))
        row = {
            "id": f"o{i}",
            "customer": f"c{c}",
            "day": day_of(i // 2),
            "Rush": rush,
            "Weight": int(rng.integers(100)),
        }
        other = bool((red & (who == c) & (np.arange(2 * days) != i)).any()) == (rng.random() < 0.95)
        row |= {"Tint": "red" if red[i] else "blue", "Colour": "dark" if other else "light"}
        rows.append(row | {"Kind": str(rng.choice(list("abcdefgh")))})
        for j in range(2):
            broken = (rush == "yes") == (rng.random() < 0.9)
            item = {"id": f"i{i}-{j}", "order": f"o{i}", "Broken": "yes" if broken else "no"}
            items.append(item | ({"checked": items_date(i // 2)} if items_date else {}))
    tables = {"Customer": customers, "Order": rows, "Item": items} | (more or {})
    links = [("Order", "customer", "Customer"), ("Item", "order", "Order")]
    return write(folder, tables, {t: "id" for t in tables}, links)


def groups_of(tables, **asked):
    days, said = learndata.by_time(tables, Dates(**asked))
    return days, said


# --- dates and periods -----------------------------------------------------------------------------------------------


@pytest.mark.parametrize(
    "cell, there",
    [("2024-02-29", True), (" 2024-01-31 10:15 ", True), ("2024-01-31T10:15:00", True), ("2023-02-29", False)]
    + [(x, False) for x in ("31/01/2024", "2024-01", "soon", 20240131)],
)
def test_what_is_a_date(cell, there):
    assert (bytime.read_day(cell) is not None) == there


def test_periods():
    d = datetime.date(2024, 1, 3).toordinal()  # a Wednesday
    assert [bytime.period_of(d, u) for u in bytime.UNITS] == ["2024-01", "2024-01-01", "2024-01-03"]


def ordinals(*days) -> np.ndarray:
    return np.array([datetime.date.fromisoformat(d).toordinal() for d in days])


def test_the_proposed_periods():
    def unit(first: str, n: int):
        s = bytime.proposed(datetime.date.fromisoformat(first).toordinal() + np.arange(n))
        return s and (s.unit, len(s.periods), s.test)

    assert unit("2023-01-01", 365) == ("month", 12, 4)
    assert unit("2023-01-01", 59) == ("month", 2, 1)
    assert unit("2023-01-28", 31) == ("week", 6, 2)  # as months, there would be 4 days to learn from
    assert unit("2023-01-02", 7) == ("day", 7, 2)
    assert unit("2023-01-02", 1) is None


def test_the_test_is_the_last_periods():
    days = ordinals("2024-01-05", "2024-01-05", "2024-02-01", "2024-04-30")
    s = bytime.split(days, "month")
    assert [(p["period"], p["rows"], p["days"], p["use"]) for p in s.described()["periods"]] == [
        ("2024-01", 2, 1, "learn"),
        ("2024-02", 1, 1, "learn"),
        ("2024-04", 1, 1, "test"),
    ]
    assert s.first == days[3] and bytime.split(days, "month", 2).first == days[2]
    for wrong in (0, 3):
        with pytest.raises(ValueError, match="1 to 2"):
            bytime.split(days, "month", wrong)


# --- the day of each row ---------------------------------------------------------------------------------------------


def test_a_row_takes_the_day_of_the_row_it_points_to(tmp_path):
    tables = loaded(orders(tmp_path / "t"))
    days, said = groups_of(tables)
    skel = tables.whole.skeleton
    assert days.tables == ["Order", "Item"] and said["tables_without"] == ["Customer"]
    assert (days.of["Item"] == days.of["Order"][skel.fk["Item.order"]]).all()
    assert days.of["Order"].tolist() == [DATED + i // 2 for i in range(360)]
    assert len(days.drawn) == 120  # January to April


def test_a_date_in_the_root_table_reaches_every_row(tmp_path):
    parents = [{"id": f"p{i}", "since": day(i), "A": "xy"[i % 2]} for i in range(60)]
    children = [{"id": f"k{i}", "to": f"p{i % 60}", "B": "xy"[i % 2]} for i in range(120)]
    grand = [{"id": f"g{i}", "to": f"k{i % 120}", "C": "xy"[i % 2]} for i in range(120)]
    links = [("G", "to", "K"), ("K", "to", "P")]  # the last table first
    tables = loaded(write(tmp_path / "t", {"P": parents, "K": children, "G": grand}, dict.fromkeys("PKG", "id"), links))
    days, said = groups_of(tables)
    assert not said["tables_without"] and days.of["G"].tolist() == [DATED + i % 60 for i in range(120)]


def test_of_several_rows_the_latest_day_counts(tmp_path):
    a = [{"id": f"a{i}", "on": day(i), "A": "xy"[i % 2]} for i in range(60)]
    pairs = [{"id": f"b{i}", "one": f"a{i}", "two": f"a{59 - i}", "B": "xy"[i % 2]} for i in range(60)]
    links = [("B", "one", "A"), ("B", "two", "A")]
    days, _ = groups_of(loaded(write(tmp_path / "t", {"A": a, "B": pairs}, {"A": "id", "B": "id"}, links)))
    assert days.of["B"].tolist() == [DATED + max(i, 59 - i) for i in range(60)]


def test_a_date_that_cannot_be_read_is_neither_learned_from_nor_scored(tmp_path):
    odd = {3: "", 170: "2023-02-31"}
    tables = loaded(orders(tmp_path / "t", day_of=lambda i: odd.get(i, day(i))))
    days, said = groups_of(tables)
    assert said["not_read"] == {"Order": 4, "Item": 8}
    lost = np.flatnonzero(days.of["Order"] == NOT_READ)
    assert lost.tolist() == [6, 7, 340, 341]
    planned = heldout.plan(tables, days=days)
    for columns, hide in planned.all_rounds():
        assert hide[NOT_READ] and not hide[NO_DATE]
        assert not columns["Order.Rush"][1][lost].any()
    heldout.score_hidden_rows(tables, planned=planned)
    for x in (planned.tested, planned.random_days.tested):
        assert not set(lost) & set(np.concatenate([r.rows for r in x["Order.Rush"].rounds]))
    assert "The date of 4 rows of Order and 8 rows of Item is empty, or can't be read." in " ".join(
        learndata._dates_used(a_report(tables, planned, said))
    )


def test_an_empty_date_is_not_taken_from_a_row_of_the_same_table(tmp_path):
    """Each flight points to the one before. The first flight of the test period has no date, and may not pass as one of the day before."""
    flights = [
        {"id": f"f{i}", "before": f"f{max(i - 1, 0)}", "day": day(i // 2), "Late": "yn"[i % 3 == 0]} for i in range(360)
    ]
    first = 240  # 2023-05-01
    assert flights[first]["day"] == "2023-05-01"
    flights[first]["day"] = ""
    legs = [{"id": f"l{i}", "flight": f"f{i}", "Full": "yn"[i % 2]} for i in range(360)]
    links = [("Flight", "before", "Flight"), ("Leg", "flight", "Flight")]
    tables = loaded(write(tmp_path / "t", {"Flight": flights, "Leg": legs}, {"Flight": "id", "Leg": "id"}, links))
    days, said = groups_of(tables)
    assert said["not_read"] == {"Flight": 1, "Leg": 1}
    for table in ("Flight", "Leg"):
        assert np.flatnonzero(days.of[table] == NOT_READ).tolist() == [first]
    for columns, hide in heldout.plan(tables, days=days).all_rounds():
        assert hide[NOT_READ] and not columns["Flight.Late"][1][first]


@pytest.mark.parametrize(
    ("empty", "before", "learned"),
    [((), lambda i: max(i - 1, 0), 240), ((5,), lambda i: max(i - 1, 0), 5), ((), lambda i: 300 if i == 7 else i, 239)],
    ids=["nothing", "an empty date early in the chain", "an early row that points to a later one"],
)
def test_the_report_counts_the_rows_that_were_learned_from(tmp_path, empty, before, learned):
    """A row that leads to a hidden one is hidden too, and in a chain that can be most of them."""
    flights = [
        {"id": f"f{i}", "before": f"f{before(i)}", "day": "" if i in empty else day(i // 2), "Late": "yn"[i % 3 == 0]}
        for i in range(360)
    ]
    source = write(tmp_path / "t", {"Flight": flights}, {"Flight": "id"}, [("Flight", "before", "Flight")])
    tables = loaded(source)
    days, said = groups_of(tables)
    left_out = 240 - len(empty) - learned
    assert said["learned"]["rows"] == learned and said["links_later"] == ({"Flight": left_out} if left_out else {})
    planned = heldout.plan(tables, days=days)
    heldout.score_hidden_rows(tables, planned=planned)
    assert [x.learned_from for x in planned.tested["Flight.Late"].rounds] == [learned]
    notes = " ".join(learndata._dates_used(a_report(tables, planned, said)))
    assert f"2023-01 to 2023-04: {learned} rows on {said['learned']['days']} days)" in notes
    assert (f"didn't learn from {left_out} row" in notes) == bool(left_out)


def test_codes_that_are_new_in_the_later_months_are_known_and_named(tmp_path):
    """Which values a column can have is known in advance, for the model and the overall frequencies alike, and nothing else of the
    later rows is."""
    learned = {}
    for name, codes in (
        ("one", ["p"] * 40 + ["q"] * 30 + ["r"] * 20 + ["s"] * 10 + ["a"] * 20),
        ("other", list("srqp") * 30),
    ):
        rows = [
            {"id": f"m{i}", "on": day(i // 2), "A": "xy"[i % 2], "Code": "abc"[i % 3] if i < 240 else codes[i - 240]}
            for i in range(360)
        ]
        tables = loaded(write(tmp_path / name, {"M": rows}, {"M": "id"}, []))
        days, said = groups_of(tables)
        planned = heldout.plan(tables, days=days)
        heldout.score_hidden_rows(tables, planned=planned)
        (r,) = planned.tested["M.Code"].rounds
        assert (
            len(r.labels) == r.given_all.shape[1]
            and np.isfinite(r.given_all).all()
            and np.isfinite(r.frequencies).all()
        )
        learned[name] = (r.labels, r.given_all[0], said["new_values"], a_report(tables, planned, said))
    assert (
        learned["one"][0] == learned["other"][0]
    )  # seven values, so the frequent ones are chosen, by the earlier rows alone
    assert learned["one"][1] == pytest.approx(learned["other"][1])
    assert learned["one"][2] == [{"column": "M.Code", "values": 4, "rows": 100, "examples": ["p", "q", "r"]}]
    assert (
        "New in the later months: p, q, r and 1 more of M.Code (100 rows). The model had never seen them."
        in learned["one"][3]["says"]["notes"]
    )


def test_a_new_code_is_a_state_of_the_learned_column(tmp_path):
    rows = [{"id": f"m{i}", "on": day(i // 2), "Code": "abn"[2 if i >= 330 else i % 2]} for i in range(360)]
    tables = loaded(write(tmp_path / "t", {"M": rows}, {"M": "id"}, []))
    days, said = groups_of(tables)
    planned = heldout.plan(tables, days=days)
    heldout.score_hidden_rows(tables, planned=planned)
    (r,) = planned.tested["M.Code"].rounds
    assert r.labels == ["a", "b", "n"]
    assert np.exp(r.given_all[0]).sum() == pytest.approx(1) and np.exp(r.given_all[0])[2] < 0.01
    assert said["new_values"] == [{"column": "M.Code", "values": 1, "rows": 30, "examples": ["n"]}]


def a_report(tables, planned, said) -> dict:
    done = learndata.scores(tables, planned.tested) | {"dates": said}
    done["random_days"] = learndata.scores(tables, planned.random_days.tested)
    return learndata.build_report(done, [], {}, {"rows_left_out": 0, "links_not_used": []}, {"joined": 0, "of": 0})


# --- what learning sees ----------------------------------------------------------------------------------------------


def test_learning_sees_nothing_of_the_test_period(tmp_path, monkeypatch):
    """Every value of the test period changes, and nothing that is learned does: no model of the later rows' round or of the halves,
    no group of numbers, no frequent value and no column that is kept. The orders of one customer are linked across the periods."""
    source = orders(tmp_path / "a")
    with open(source / "Order.csv", newline="", encoding="utf-8") as fh:
        rows = list(csv.DictReader(fh))
    later = [r for r in rows if r["day"] >= "2023-05-01"]
    for r in later[::2]:
        r["Rush"] = "maybe"  # so that both sets have the same states
    for r in rows:
        r["New"] = "a" if r not in later else "ab"[int(r["id"][1:]) % 2]  # one value until the test

    def written(name: str) -> object:
        folder = orders(tmp_path / name)
        with open(folder / "Order.csv", "w", newline="", encoding="utf-8") as fh:
            w = csv.DictWriter(fh, list(rows[0]))
            w.writeheader()
            w.writerows(rows)
        return loaded(folder)

    before = written("before")
    for name in ("Rush", "Tint", "Colour", "Kind", "New"):
        for r, v in zip(later, [r[name] for r in later][::-1], strict=True):
            r[name] = v
    for r in later:
        r["Weight"] = str(1000 + int(r["Weight"]))
        r["Kind"] = "h" if r["Kind"] in "abcd" else r["Kind"]
    after = written("after")

    def learned(tables) -> tuple[list, list]:
        models, groups = [], []
        one, prepared = heldout.learn_column, heldout.Tables.seen_by_learning

        def learn_column(data, g, column, *more):
            m = one(data, g, column, *more)
            models.append((column, [(heldout.links_of(f.slot.path), f.slot.attr) for f in m[0]], m[2].tolist()))
            return m

        def seen_by_learning(self, hidden):
            data = prepared(self, hidden)
            groups.append((data.order, [c.cuts for c in data.columns], data.labels))
            return data

        monkeypatch.setattr(heldout, "learn_column", learn_column)
        monkeypatch.setattr(heldout.Tables, "seen_by_learning", seen_by_learning)
        days, said = groups_of(tables)
        assert said["test_from"] == "2023-05"
        planned = heldout.plan(tables, days=days)
        planned.random_days = None  # those do learn from later days
        found = heldout.score_hidden_rows(tables, planned=planned)
        across = ("Order.Tint", ("Order.customer", "~Order.customer"))
        arcs = {"Order.Colour": [("Order.Tint", ()), across], "Customer.City": [("Order.Tint", ("~Order.customer",))]}
        heldout.count_halves(tables, found, arcs, days=days)
        monkeypatch.undo()
        return models, groups

    a, b = learned(before), learned(after)
    assert a[0] == b[0] and a[1] == b[1]
    assert len(a[1]) >= 1 + 20 + 20  # the test, and the halves of days and of customers
    assert not any("Order.New" in order for order, _, _ in a[1])
    # Or nothing would be read over the links, and this test would pass without checking them
    over = ("Order.Colour", [(("Order.customer", "~Order.customer"), "Order.Tint")])
    assert sum((column, feats) == over for column, feats, _ in a[0]) > 20


# --- the numbers of the design's picture -----------------------------------------------------------------------------


@pytest.fixture(scope="module")
def dated(made_tables, tmp_path_factory):
    """The tables of picture 18: two objects a day, and the date in Object."""
    import importlib.util

    spec = importlib.util.spec_from_file_location("make_tables", PICTURES / "make_tables.py")
    module = importlib.util.module_from_spec(spec)
    spec.loader.exec_module(module)
    out = tmp_path_factory.mktemp("dated") / "dated-360"
    module.cut(360, out, swap_after=240)
    with open(out / "Object.csv", newline="", encoding="utf-8") as fh:
        header, *rows = csv.reader(fh)
    number = [int(r[0].split("|")[0][3:]) for r in rows]
    with open(out / "Object.csv", "w", newline="", encoding="utf-8") as fh:
        csv.writer(fh).writerows(
            [[*header, "Seen"], *([*r, day((n - 1) // 2)] for r, n in zip(rows, number, strict=True))]
        )
    return out


def test_the_numbers_are_those_of_the_picture_with_dates(dated):
    text = (PICTURES / "results/18.txt").read_text()
    later, random = text.split("== random days")
    tables = loaded(dated)
    days, said = groups_of(tables)
    assert (said["unit"], said["test_from"]) == ("month", "2023-05")
    assert said["learned"] == {"rows": 240, "days": 120} and said["links_later"] == {}
    assert said["columns_without"] == ["Region.TerrainType", "Region.Weather"]
    planned = heldout.plan(tables, days=days)
    found, shared = heldout.score_hidden_rows(tables, planned=planned), []
    for part, tested in ((later, planned.tested), (random, planned.random_days.tested)):
        got = learndata.scores(tables, tested)
        assert got["level"] == 99.0
        want = numbers(part)
        assert len(want) == 5 and [c["column"] for c in got["columns"] if c["rows"]] == list(want)
        for c in (c for c in got["columns"] if c["rows"]):
            w = want[c["column"]]
            assert (c["rows"], c["groups"]) == (w["rows"], w["groups"])
            for k in ("given_all", "parents", "over_one_row"):
                assert [c[k]["mean"], c[k]["low"], c[k]["high"]] == pytest.approx(w[k], abs=0.00051), (c["column"], k)
        # The picture's script took equally likely rows in the order of the file, and the report lets them share the places (#3512)
        image = "Report.ImageTypeReport"
        top = re.findall(r"top (\d+) for (\w+): (\d+) hits", part)
        assert len(top) == 3 and in_file_order(tables, image, tested[image].rounds) == {v: int(k) for _, v, k in top}
        shared.append([p["found"] for c in got["columns"] if c["column"] == image for p in c["picks"]])
    assert shared[0] == [11, 2, 2]
    # How often the halves of the learning days find each arc
    counts = ast.literal_eval(re.search(r"halves of learning days (\{.*\})", text)[1])
    saved = {c: [a for a in x if c != "Region.Weather"] for c, x in saved_model_arcs(tables).items()}
    halves = heldout.count_halves(tables, found, saved, days=days)
    of_days = {f"{a[0]}->{c}": x[0].times for (c, a), x in halves.items() if x[0].by_day}
    assert of_days == {k: counts[k] for k in of_days} and len(of_days) >= 5


def in_file_order(tables, column: str, rounds) -> dict[str, int]:
    """How many of the tenth of the rows ranked highest for each value have it."""
    y = np.concatenate([tables.whole.values[column][r.rows] for r in rounds])
    chance = np.concatenate([r.given_all for r in rounds])
    top = {v: np.argsort(-chance[:, k], kind="stable")[: len(y) // 10] for k, v in enumerate(rounds[0].labels)}
    return {v: int((y[rows] == tables.whole.labels[column].index(v)).sum()) for v, rows in top.items()}


def numbers(part: str) -> dict:
    """As ``pictures_numbers``, for a part of a file."""
    found, column = {}, None
    triple = r"\(([-\d.]+), ([-\d.]+), ([-\d.]+)\)"
    for line in part.splitlines():
        if m := re.match(rf"(\S+)\s+rows\s+(\d+) groups\s+(\d+) .*else {triple}.*parents only {triple}", line):
            column, gains = m[1], [float(x) for x in m.groups()[3:]]
            found[column] = {"rows": int(m[2]), "groups": int(m[3]), "given_all": gains[:3], "parents": gains[3:]}
        elif m := re.match(rf"\s+over the one-row method {triple}", line):
            found[column]["over_one_row"] = [float(x) for x in m.groups()]
    return found


# --- the run and its report ------------------------------------------------------------------------------------------


def test_a_whole_run_with_dates(dated, tmp_path):
    out = tmp_path / "run"
    assert learndata.run(dated, out, runner=exported) == 0
    r = json.loads((out / "report.json").read_text())
    head, notes = r["says"]["headline"], " ".join(r["says"]["notes"])
    assert head == "On later months, it predicts 4 of 5 columns better than their overall frequencies."
    assert "learned on the first 4 months (2023-01 to 2023-04: 240 rows on 120 days)" in notes
    assert "tested on the last 2 months (2023-05 and 2023-06: 120 rows on 60 days)" in notes
    assert "On random days, it predicts 5 of 5 columns better." in notes
    assert "On these months, the model did worse than the overall frequencies: Report.ImageTypeReport" in notes
    assert "Better on random days and worse on the later months: Report.ImageTypeReport." in notes
    assert "Not tested on later months: Region.TerrainType, Region.Weather. Region has no date" in notes
    assert "We assume these values were known from the start." in notes
    assert "To test one value, the model may read the other rows of the same months." in notes
    assert "picked at random" not in notes and "separate groups" not in notes
    assert r["dates"]["split"] == "later" and [p["use"] for p in r["dates"]["periods"]] == ["learn"] * 4 + ["test"] * 2
    assert r["dates"]["column"] == "Object.Seen"
    labels = {c["column"]: c["label"] for c in r["columns"]}
    assert labels["Report.ImageTypeReport"] == "worse" and labels["Region.TerrainType"] == "untested"
    assert not any(a["helps"] for a in r["arcs"] if a["child"] == "Report.ImageTypeReport")
    text = (out / "report.md").read_text()
    assert "| Report.ImageTypeReport | Worse | -0.59 (-0.81 to -0.34) | 120 rows, 60 days | 0.15 |" in text
    assert "random halves of the days to learn from" in text
    rounds = [json.loads(x).get("detail", {}) for x in (out / "events.jsonl").read_text().splitlines()]
    assert {d["of"] for d in rounds if "round" in d} == {6}  # the later months, and five of random days
    checked = json.loads((out / "check/check.json").read_text())["dates"]
    assert [(d["column"], d["proposed"], d["by"]["month"]["test_rows"]) for d in checked] == [("Seen", "month", 120)]


def says(tables, **asked) -> tuple[str, str]:
    days, said = learndata.by_time(tables, Dates(**asked))
    planned = heldout.plan(tables, days=days)
    done = learndata.scores(tables, heldout.score_hidden_rows(tables, planned=planned)) | {"dates": said}
    if planned.random_days:
        done["random_days"] = learndata.scores(tables, planned.random_days.tested)
    r = learndata.build_report(done, [], {}, {"rows_left_out": 0, "links_not_used": []}, {"joined": 0, "of": 0})
    learndata.render(r)
    return r["says"]["headline"], " ".join(r["says"]["notes"])


def test_one_period_is_tested_on_random_rows(tmp_path):
    tables = loaded(orders(tmp_path / "t", days=28))
    head, notes = says(tables, period="month")
    assert "later" not in head and "All your rows are from one month, so later data couldn't be tested." in notes
    head, notes = says(tables)
    assert "later weeks" in head and "Too few separate days for a firm answer. The test has 13 days" in notes
    head, notes = says(loaded(orders(tmp_path / "one", day_of=lambda i: day(0))))
    assert "All your rows are from one day" in notes


def test_not_using_the_dates(tmp_path):
    head, notes = says(loaded(orders(tmp_path / "t")), column="none")
    assert head == "Not tested on later rows." and "(Order.day), and you chose not to use them" in notes


def test_a_code_that_is_new_in_the_test_period_is_no_loss(tmp_path):
    """Learning sees one value of the column, so the model says the same as its frequencies: it gains nothing and loses nothing."""
    machines = [{"id": f"m{i}", "on": day(i // 2), "A": "xy"[i % 2]} for i in range(360)]
    for i, m in enumerate(machines):
        m["Code"] = "old" if i < 240 or i % 3 else "new"
    tables = loaded(write(tmp_path / "t", {"M": machines}, {"M": "id"}, []))
    days, said = groups_of(tables)
    planned = heldout.plan(tables, days=days)
    heldout.score_hidden_rows(tables, planned=planned)
    (code,) = [c for c in a_report(tables, planned, said)["columns"] if c["column"] == "M.Code"]
    assert (code["rows"], code["groups"], code["label"]) == (120, 60, "no-better")
    assert code["given_all"] == code["parents"] == {"mean": 0, "low": 0, "high": 0}


def test_no_learned_column_has_a_date(tmp_path):
    source = orders(tmp_path / "t", more={"Log": [{"id": f"l{i}", "at": day(i)} for i in range(60)]})
    head, notes = says(loaded(source), column="Log.at")
    assert head == "Not tested on later rows." and "Log.at is in a table that has none of them" in notes


def test_dates_that_were_not_picked_are_named(tmp_path):
    visits = [{"id": f"v{i}", "at": day(i), "Long": "xy"[i % 2]} for i in range(180)]
    tables = loaded(orders(tmp_path / "t", more={"Visit": visits}))
    with pytest.raises(learndata.DateToPickError, match="Order.day, Visit.at"):
        learndata.by_time(tables)
    _, notes = says(tables, column="Order.day")
    assert "Visit has dates too, in Visit.at, but a test can use only one column of dates." in notes
    assert (
        "the scores can look better" in notes and "Will you know the values of Visit when you use the model?" in notes
    )
    assert "Order the rows by Visit.at only if" in notes and "`--date Visit.at`" in notes


def test_the_options(tmp_path, capsys):
    source, out = str(orders(tmp_path / "t", items_date=day)), str(tmp_path / "run")
    for more, said in (
        ([], "Say which one orders the rows with --date"),
        (["--date", "Order.Rush"], "isn't a column of dates; these are: Order.day, Item.checked"),
        (["--date", "none", "--period", "week"], "need a column of dates"),
        (["--date", "Order.day", "--period", "month", "--test-periods", "6"], "1 to 5 of them"),
    ):
        assert cli.main(["learn-data", source, out, "--classpath", "x", "--progress", "json", *more]) == 2
        err = capsys.readouterr().err
        assert said in err and ('"date-to-pick"' in err) == (not more), more
    days, said = groups_of(loaded(tmp_path / "t"), column="Item.checked", period="week", test=3)
    assert said["unit"] == "week" and [p["use"] for p in said["periods"][-4:]] == ["learn", "test", "test", "test"]
    assert days.tables == ["Item"]


# --- check-data ------------------------------------------------------------------------------------------------------


def test_check_data_lists_the_dates_it_cannot_read(tmp_path):
    odd = {5: "", 6: "31/01/2023", 7: "2023-02-30"}
    r = check_data(orders(tmp_path / "t", day_of=lambda i: odd.get(i, day(i)))).report
    (d,) = r["dates"]
    assert (d["rows"], d["empty"], d["unreadable"]) == (360, 2, 4)
    assert d["examples"] == [{"value": "2023-02-30", "rows": 2}, {"value": "31/01/2023", "rows": 2}]
    assert d["by"]["month"] == {"periods": 6, "test": 2, "test_from": "2023-05", "test_rows": 120, "test_days": 60}
    (column,) = [c for c in r["columns"] if c["column"] == "day"]
    assert (column["treat"], column["learn"]) == ("date", False)
    text = render_check(r)
    assert "Order.day: from 2023-01-01 to 2023-06-29. Empty in 2 rows. Not a date like 2024-01-31 in 4 rows" in text


def test_a_date_in_a_key_orders_the_rows_too(tmp_path):
    weather = [{"day": day(i), "Rain": "xy"[i % 2]} for i in range(180)]
    flights = [{"id": f"f{i}", "day": day(i // 2), "Late": "xy"[i % 2]} for i in range(360)]
    tables = {"Weather": weather, "Flight": flights}
    source = write(tmp_path / "t", tables, {"Weather": "day", "Flight": "id"}, [("Flight", "day", "Weather")])
    days, said = groups_of(loaded(source), column="Weather.day")
    assert days.tables == ["Weather", "Flight"] and said["others"] == ["Flight.day"]


def test_tables_without_dates_say_nothing_new(tmp_path):
    tables = loaded(PICTURES / "vehicle-60")
    assert learndata.by_time(tables) == (None, None) and heldout.plan(tables).days is None
    with pytest.raises(learndata.InputError, match="no column of dates"):
        learndata.by_time(tables, Dates(period="month"))
