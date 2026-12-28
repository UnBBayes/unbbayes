"""A column that is part of a key or a link of several columns can be learned as well (#3315)."""

import json

import numpy as np
import pytest
from test_keys import FLIGHT, PARTS, WEATHER, flights, link
from test_learn_data import saved_model_arcs
from test_owndata import facts, folder, pick

from mebn_learning import owndata
from mebn_learning.heldout import Tables
from mebn_learning.owndata import Choices, DataCheckError, check_data, check_to_folder, read_choices

KEY = {"Weather": PARTS}


def ticked(**columns) -> dict:
    """``Weather_hour="category"`` as the treatments of a choice."""
    return {tuple(name.split("_", 1)): treat for name, treat in columns.items()}


def check(src, problems=(), order=None, **columns):
    return check_data(src, Choices(problems, ticked(**columns), order))


def at(*names: str) -> list[dict]:
    return [dict(zip(("table", "column"), n.split("."), strict=True)) for n in names]


def listed(report) -> dict[str, tuple]:
    """The columns of keys and links that can be ticked: what they are part of, and which columns point there."""
    return {
        f"{c['table']}.{c['column']}": (
            c["part"]["of"],
            [f"{x['table']}.{x['column']}" for x in c["part"]["points_here"]],
        )
        for c in report["columns"]
        if "part" in c
    }


def arcs(src, order=None, **columns) -> dict[str, list]:
    done = check(src, order=order, **columns)
    return saved_model_arcs(Tables(done.db, done.links, done.loaded))


def test_it_is_listed_once_and_starts_unticked(tmp_path):
    c = check(flights(tmp_path))
    assert listed(c.report) == {f"Weather.{x}": ("key", [f"Flight.{x}"]) for x in PARTS}
    f = facts(c.report)
    assert not f["Weather", "hour"]["learn"] and f["Weather", "hour"]["treat"] == "leave-out"
    assert f["Weather", "hour"]["part"]["usual"] == "category" and f["Flight", "hour"]["learned_as"] == at(
        "Weather.hour"
    )
    assert c.loaded.order == ["Weather.rain", "Flight.late"]
    text = owndata.render_check(c.report)
    assert (
        "| Weather | hour | leave out | no | Part of the key. Flight.hour points here. It is learned only if you choose it, "
        "as a category. |"
    ) in text
    assert (
        "| Flight | hour | leave out | no | It finds the row in Weather. It can be learned as Weather.hour. |" in text
    )


def test_the_import_report_says_it_too(tmp_path):
    out = tmp_path / "run"
    check_to_folder(flights(tmp_path), out)
    text = (out / "import-report.md").read_text()
    assert "| Flight | hour | dropped | It finds the row in Weather. It can be learned as Weather.hour. |" in text
    assert "| Weather | hour | dropped | Part of the key. Flight.hour points here. It is learned only if" in text


def test_ticked_it_is_a_column_like_any_other_and_the_link_works_as_before(tmp_path):
    src = flights(tmp_path)
    before, c = check(src), check(src, Weather_hour="category")
    assert c.loaded.order == ["Weather.hour", "Weather.rain", "Flight.late"]
    f = facts(c.report)["Weather", "hour"]
    assert f["learn"] and [(s["state"], s["rows"]) for s in f["states"]] == [("6", 3), ("7", 1)]
    assert f["part"]["points_here"] == at("Flight.hour")  # for the panel beside the list
    name = "Flight.airport+day+hour"
    assert c.loaded.skeleton.fk[name].tolist() == before.loaded.skeleton.fk[name].tolist()
    assert "Weather.hour" in facts(c.report)["Flight", "late"]["can_depend_on"]
    assert c.loaded.keys == before.loaded.keys


def test_the_column_that_points_there_is_refused_and_names_the_other(tmp_path):
    said = r"Flight.hour finds the row in Weather, so it is learned as Weather.hour. Name that one"
    with pytest.raises(DataCheckError, match=said):
        check(flights(tmp_path), Flight_hour="number")


@pytest.mark.parametrize(
    ("weather", "why"),
    [
        (["airport,day,hour,rain", "JFK,2024-01-01,6,yes", "JFK,2024-01-02,6,no", "LGA,2024-01-01,6,no"], "date"),
        (["airport,day,hour,rain", "JFK,1,6,yes", "LGA,1,6,no", "EWR,1,6,no"], "one-value"),
    ],
)
def test_one_that_cant_be_learned_as_usual_says_why(tmp_path, weather, why):
    day = weather[1].split(",")[1]
    flight = ["id,airport,day,hour,late", f"1,JFK,{day},6,yes", f"2,LGA,{day},6,no", f"3,JFK,{day},6,no"]
    c = check(flights(tmp_path, flight=flight, weather=weather))
    f = facts(c.report)["Weather", "day"]
    treat = "date" if why == "date" else "leave-out"
    assert f["part"]["why"] == why and f["part"]["usual"] == f["treat"] == treat and not f["learn"]
    assert owndata.column_text(f) == f"Part of the key. Flight.day points here. {owndata._WHY[why]}"
    assert "learned_as" not in facts(c.report)["Flight", "day"]
    if why == "date":
        assert [(d["table"], d["column"]) for d in c.report["dates"]] == [("Weather", "day"), ("Flight", "day")]
    else:
        with pytest.raises(DataCheckError, match="Weather.day has only one value"):
            check(tmp_path / "mine", Weather_day="category")


def test_a_date_in_a_key_is_learned_only_as_a_category(tmp_path):
    weather = ["airport,day,hour,rain", "JFK,2024-01-01,6,yes", "JFK,2024-01-02,6,no", "LGA,2024-01-01,6,no"]
    flight = ["id,airport,day,hour,late", "1,JFK,2024-01-01,6,yes", "2,JFK,2024-01-02,6,no", "3,LGA,2024-01-01,6,no"]
    src = flights(tmp_path, flight=flight, weather=weather)
    for treat, learn in (("date", False), ("category", True)):
        f = facts(check(src, Weather_day=treat).report)["Weather", "day"]
        assert (f["treat"], f["learn"]) == (treat, learn)


def test_a_key_or_a_link_by_itself_is_never_listed(tmp_path):
    """The airport also names a row of Airport, so only the day and the hour can be learned."""
    tables = {"Airport": ["id,city", "JFK,NY", "LGA,NY"], "Weather": WEATHER, "Flight": FLIGHT}
    links = [link("Flight", PARTS, "Weather"), link("Weather", ["airport"], "Airport")]
    src = folder(tmp_path, tables, keys=KEY, foreign_keys=links)
    c = check(src)
    assert list(listed(c.report)) == ["Weather.day", "Weather.hour"]
    assert "learned_as" not in facts(c.report)["Flight", "airport"]
    for name in ("Weather_airport", "Flight_airport", "Flight_id"):
        with pytest.raises(DataCheckError, match="is part of a key or a link, so it can't be learned"):
            check(src, **{name: "category"})


def test_a_link_that_waits_for_the_user_lists_nothing_of_its_own(tmp_path):
    tables = {"Weather": WEATHER, "Flight": FLIGHT}
    src = folder(tmp_path, tables, keys=KEY, foreign_keys=[])
    c = check(src)
    assert [(k["used"], k["by"]) for k in c.report["links"]] == [(False, "proposed")]
    assert listed(c.report) == {f"Weather.{x}": ("key", []) for x in PARTS}
    assert "part" not in facts(c.report)["Flight", "hour"] and "learned_as" not in facts(c.report)["Flight", "hour"]


@pytest.mark.parametrize("how", ["drop-link", "leave-table-out", "without the link"])
def test_when_the_link_isnt_used_the_column_is_learned_in_its_own_table(tmp_path, how):
    src = flights(tmp_path, flight=[*FLIGHT, "9,JFK,3,6,yes", "10,,1,6,no"])
    problems = {
        "drop-link": [
            pick("unmatched-key", "Flight", PARTS, "drop-link", references="Weather"),
            pick("empty-key", "Flight", PARTS, "drop-link", references="Weather"),
        ],
        "leave-table-out": [pick("no-key", "Weather", [], "leave-table-out")],
        "without the link": [pick("no-key", "Flight", [], "choose-key", key=["id"], links=[])],
    }[how]
    c = check(src, problems)
    assert {n: of for n, (of, _) in listed(c.report).items() if n.startswith("Flight")} == {
        f"Flight.{x}": "link" for x in PARTS
    }
    said = "Part of a link that isn't used. It is learned only if you choose it, as a category."
    assert owndata.column_text(facts(c.report)["Flight", "hour"]) == said
    c = check(src, problems, Flight_hour="category", Flight_airport="category")
    assert [a for a in c.loaded.order if a.startswith("Flight")] == ["Flight.airport", "Flight.hour", "Flight.late"]
    # The row without an airport is kept, so its empty cell is a problem like that of any other column
    empty = [p for p in c.report["problems"] if p["problem"] == "empty-value"]
    assert [(p["table"], p["columns"], p["rows"]) for p in empty] == [("Flight", ["airport"], 1)]
    assert facts(c.report)["Flight", "airport"]["states"][-1]["is"] == "missing"


def test_a_row_with_an_empty_key_is_left_out_and_not_counted_twice(tmp_path):
    src = flights(tmp_path, weather=[*WEATHER, "EWR,1,,yes"])
    c = check(src, Weather_hour="category")
    assert [p["problem"] for p in c.report["problems"] if p["table"] == "Weather"] == ["empty-row-key"]
    assert [s["state"] for s in facts(c.report)["Weather", "hour"]["states"]] == ["6", "7"]


# --- several tables and links ---------------------------------------------------------------------------------------


def staffed(tmp_path):
    """A flight finds its weather by airport, day and hour, and its staff by airport and hour."""
    staff = ["airport,hour,people", "JFK,6,few", "JFK,7,many", "LGA,6,many"]
    tables = {
        "Weather": WEATHER,
        "Staff": staff,
        "Flight": FLIGHT[:1] + ["1,JFK,1,6,yes", "2,JFK,1,7,no", "3,LGA,1,6,no"],
    }
    links = [link("Flight", PARTS, "Weather"), link("Flight", ["airport", "hour"], "Staff")]
    return folder(tmp_path, tables, keys={**KEY, "Staff": ["airport", "hour"]}, foreign_keys=links)


def test_of_one_column_in_links_to_two_tables_only_one_is_learned(tmp_path):
    src = staffed(tmp_path)
    f = facts(check(src).report)
    assert f["Weather", "hour"]["part"]["same_values"] == at("Staff.hour")
    assert f["Staff", "hour"]["part"]["same_values"] == at("Weather.hour")
    assert f["Weather", "day"]["part"]["same_values"] == []
    assert f["Flight", "hour"]["learned_as"] == at("Weather.hour", "Staff.hour")
    said = "Weather.hour and Staff.hour have the same values, because Flight.hour finds a row in both. Learn only one of them"
    with pytest.raises(DataCheckError, match=said):
        check(src, Weather_hour="category", Staff_hour="category")
    with pytest.raises(DataCheckError, match="learned as Weather.hour or Staff.hour. Name one of those"):
        check(src, Flight_hour="category")
    assert "Staff.hour" in check(src, Staff_hour="category", Weather_day="category").loaded.order


def test_also_when_the_column_is_a_link_by_itself(tmp_path):
    """Flight.airport finds the airport alone, and with others the weather and the staff. Its values are still learned only once."""
    tables = {
        "Airport": ["id,city", "JFK,New York", "LGA,New York"],
        "Weather": WEATHER,
        "Staff": ["airport,hour,people", "JFK,6,few", "JFK,7,many", "LGA,6,many"],
        "Flight": FLIGHT[:1] + ["1,JFK,1,6,yes", "2,JFK,1,7,no", "3,LGA,1,6,no"],
    }
    links = [
        link("Flight", ["airport"], "Airport"),
        link("Flight", PARTS, "Weather"),
        link("Flight", ["airport", "hour"], "Staff"),
    ]
    src = folder(tmp_path, tables, keys={**KEY, "Staff": ["airport", "hour"]}, foreign_keys=links)
    f = facts(check(src).report)
    assert all(k["used"] for k in check(src).report["links"])
    for one, other in (("Weather", "Staff"), ("Staff", "Weather")):
        part = f[one, "airport"]["part"]
        assert part["points_here"] == at("Flight.airport") and part["same_values"] == at(f"{other}.airport")
    assert "part" not in f["Flight", "airport"] and "part" not in f["Airport", "id"]
    said = "Weather.airport and Staff.airport have the same values, because Flight.airport finds a row in both"
    with pytest.raises(DataCheckError, match=said):
        check(src, Weather_airport="category", Staff_airport="category")
    with pytest.raises(DataCheckError, match="learned as Weather.airport or Staff.airport. Name one of those"):
        check(src, Flight_airport="category")
    assert "Staff.airport" in check(src, Staff_airport="category").loaded.order


def test_a_part_of_a_key_that_database_json_calls_text_can_be_treated_as_a_date(tmp_path):
    """A date can order the rows, also one that isn't learned."""
    weather = ["airport,day,hour,rain", "JFK,2024-01-01,6,yes", "JFK,2024-01-02,6,no", "LGA,2024-01-01,6,no"]
    flight = FLIGHT[:1] + ["1,JFK,2024-01-01,6,yes", "2,JFK,2024-01-02,6,no", "3,LGA,2024-01-01,6,no"]
    tables = {"Weather": {"primary_key": PARTS, "columns": {"day": "text"}}, "Flight": {"primary_key": ["id"]}}
    src = flights(tmp_path, flight, weather)
    spec = json.loads((src / "database.json").read_text())
    (src / "database.json").write_text(json.dumps(spec | {"tables": tables}))
    assert facts(check(src).report)["Weather", "day"]["treat"] == "leave-out"
    c = check(src, Weather_day="date")
    assert facts(c.report)["Weather", "day"]["treat"] == "date"
    assert "Weather.day" not in c.loaded.order


def test_two_links_to_one_table_share_one_row(tmp_path):
    flight = ["id,start,end,day,dep,arr,late", "1,JFK,LGA,1,6,6,yes", "2,JFK,JFK,1,7,6,no", "3,LGA,JFK,1,6,7,no"]
    links = [
        link("Flight", ["start", "day", "dep"], "Weather"),
        link("Flight", ["end", "day", "arr"], "Weather"),
    ]
    src = folder(tmp_path, {"Weather": WEATHER, "Flight": flight}, keys=KEY, foreign_keys=links)
    c = check(src)
    assert listed(c.report)["Weather.hour"] == ("key", ["Flight.dep", "Flight.arr"])
    assert "Part of the key. Flight.dep and Flight.arr point here." in owndata.render_check(c.report)
    assert "Weather.hour" in check(src, Weather_hour="category").loaded.order


def test_in_a_chain_only_the_last_table_has_it(tmp_path):
    tables = {
        "Shift": ["day,hour,boss", "1,6,a", "1,7,b", "2,6,a"],
        "Weather": WEATHER,
        "Flight": ["id,airport,day,hour,late", "1,JFK,1,6,yes", "2,JFK,1,7,no", "3,LGA,2,6,no"],
    }
    links = [link("Flight", PARTS, "Weather"), link("Weather", ["day", "hour"], "Shift")]
    src = folder(tmp_path, tables, keys={**KEY, "Shift": ["day", "hour"]}, foreign_keys=links)
    assert listed(check(src).report) == {
        "Shift.day": ("key", ["Weather.day", "Flight.day"]),
        "Shift.hour": ("key", ["Weather.hour", "Flight.hour"]),
        "Weather.airport": ("key", ["Flight.airport"]),
    }
    with pytest.raises(DataCheckError, match="Weather.hour finds the row in Shift, so it is learned as Shift.hour"):
        check(src, Weather_hour="category")


def test_a_table_that_points_at_itself(tmp_path):
    """Each hour finds the one before it. The airport points at itself, so it is listed; the hour before is another value."""
    weather = ["airport,hour,previous_hour,rain", "JFK,6,6,no", "JFK,7,6,yes", "JFK,8,7,no", "LGA,6,6,yes"]
    links = [link("Weather", ["airport", "previous_hour"], "Weather")]
    src = folder(tmp_path, {"Weather": weather}, keys={"Weather": ["airport", "hour"]}, foreign_keys=links)
    c = check(src)
    assert listed(c.report) == {"Weather.airport": ("key", []), "Weather.hour": ("key", ["Weather.previous_hour"])}
    c = check(src, Weather_airport="category", Weather_hour="category")
    assert c.loaded.order == ["Weather.airport", "Weather.hour", "Weather.rain"]


def test_in_a_circle_the_first_table_has_it(tmp_path):
    rows = ["a,b,x", "1,1,u", "1,2,v", "2,1,v"]
    links = [link("One", ["a", "b"], "Two"), link("Two", ["a", "b"], "One")]
    keys = {"One": ["a", "b"], "Two": ["a", "b"]}
    src = folder(tmp_path, {"Two": rows, "One": rows}, keys=keys, foreign_keys=links)
    assert listed(check(src).report) == {"Two.a": ("key", ["One.a"]), "Two.b": ("key", ["One.b"])}


# --- the order ------------------------------------------------------------------------------------------------------

LAST = ["rain,airport,day,hour", "yes,JFK,1,6", "no,JFK,1,7", "no,LGA,1,6", "yes,LGA,2,6"]


def test_it_starts_before_the_other_columns_of_its_table(tmp_path):
    c = check(flights(tmp_path, weather=LAST), Weather_hour="category", Weather_day="category")
    assert c.loaded.order == ["Weather.day", "Weather.hour", "Weather.rain", "Flight.late"]
    assert [x["column"] for x in c.report["columns"] if x["table"] == "Weather"] == ["airport", "day", "hour", "rain"]


@pytest.mark.parametrize(
    ("order", "then"),
    [
        (["Weather.rain", "Flight.late"], ["Weather.day", "Weather.hour", "Weather.rain", "Flight.late"]),
        (["Flight.late", "Weather.rain"], ["Flight.late", "Weather.day", "Weather.hour", "Weather.rain"]),
        (
            ["Weather.rain", "Weather.hour", "Flight.late"],
            ["Weather.day", "Weather.rain", "Weather.hour", "Flight.late"],
        ),
    ],
)
def test_an_order_in_database_json_that_leaves_it_out(tmp_path, order, then):
    src = flights(tmp_path)
    spec = json.loads((src / "database.json").read_text())
    (src / "database.json").write_text(json.dumps(spec | {"order": order}))
    assert check(src, Weather_hour="category", Weather_day="category").loaded.order == then


def test_the_users_own_order_is_taken_as_written(tmp_path):
    src, order = flights(tmp_path), ["Weather.rain", "Weather.hour", "Flight.late"]
    assert check(src, order=order, Weather_hour="category").loaded.order == order
    with pytest.raises(DataCheckError, match="choices: 'order' doesn't list Weather.day"):
        check(src, order=order, Weather_hour="category", Weather_day="category")


def test_the_mark_of_an_order_survives_a_check(tmp_path):
    """Without it, the window would move up a column that the user had put last."""
    src, mine, out = flights(tmp_path), tmp_path / "mine.json", tmp_path / "run"
    given = {"v": 1, "choices": [], "order": ["Weather.rain", "Flight.late", "Weather.hour"]}
    for mark in ({}, {"order_v": 2}):
        mine.write_text(json.dumps(given | mark))
        check_to_folder(src, out, mine)
        kept = json.loads((out / "choices.json").read_text())
        assert kept["order"] == given["order"] and kept.get("order_v") == mark.get("order_v")
    for wrong in (1, True, "2"):
        mine.write_text(json.dumps(given | {"order_v": wrong}))
        with pytest.raises(DataCheckError, match="'order_v' can only be 2"):
            read_choices(mine)


# --- what is learned ------------------------------------------------------------------------------------------------


def hourly(tmp_path, seed=0, two=False, n=600):
    """The hour of the day causes the delay: the hour of departure, and with ``two`` also that of the arrival."""
    rng = np.random.default_rng(seed)
    where = [(a, d, h) for a in ("JFK", "LGA") for d in range(1, 16) for h in (6, 18)]
    weather = ["rain,airport,day,hour", *(f"{rng.choice(['yes', 'no'])},{a},{d},{h}" for a, d, h in where)]
    flight = ["id,start,day,dep,end,arr_day,arr,late"]
    for i in range(n):
        (a, d, h), (b, e, k) = (where[rng.integers(len(where))] for _ in range(2))
        p = 0.1 + 0.4 * (h == 18) + 0.4 * (k == 18) if two else 0.1 + 0.75 * (h == 18)
        flight.append(f"{i},{a},{d},{h},{b},{e},{k},{'yes' if rng.random() < p else 'no'}")
    links = [link("Flight", ["start", "day", "dep"], "Weather")]
    links += [link("Flight", ["end", "arr_day", "arr"], "Weather")] if two else []
    return folder(tmp_path, {"Weather": weather, "Flight": flight}, keys=KEY, foreign_keys=links)


def test_the_hour_explains_the_delay_when_it_is_ticked(tmp_path):
    src = hourly(tmp_path)
    given = {f"Flight_{c}": "leave-out" for c in ("end", "arr_day", "arr")}
    assert arcs(src, **given) == {"Weather.rain": [], "Flight.late": []}
    assert arcs(src, Weather_hour="category", **given)["Flight.late"] == [("Weather.hour", ("Flight.start+day+dep",))]


def test_both_hours_of_a_flight_are_found_through_one_column(tmp_path):
    found = arcs(hourly(tmp_path, two=True), Weather_hour="category")
    assert found["Flight.late"] == [
        ("Weather.hour", ("Flight.end+arr_day+arr",)),
        ("Weather.hour", ("Flight.start+day+dep",)),
    ]
    assert found["Weather.hour"] == []  # nothing between the two hours


def test_with_nothing_ticked_the_tables_to_learn_from_are_the_same(tmp_path):
    """Naming a part of a key as left out is what happens anyway."""
    src = flights(tmp_path, weather=LAST)
    a, b = check(src), check(src, Weather_hour="leave-out", Flight_hour="leave-out")
    assert a.loaded.order == b.loaded.order == ["Weather.rain", "Flight.late"]
    assert a.loaded.schema == b.loaded.schema and a.report["columns"] == b.report["columns"]
