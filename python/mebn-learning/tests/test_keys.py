"""Keys of several columns, proposed keys and links, and the user's own (#3010)."""

import json
import sqlite3
from pathlib import Path

import numpy as np
import pytest
from test_owndata import HOURS, by_table, counts, facts, folder, pick

from mebn_learning import keys, owndata
from mebn_learning.cli import main
from mebn_learning.dataio import read_dataset
from mebn_learning.owndata import CHOICES, DataCheckError, NotOurFolder, check_data, check_to_folder
from mebn_learning.relational import ForeignKey, RawTable

PICTURES = Path(__file__).parent.parent / "docs" / "evidence" / "design-0.3.0-pictures"

WEATHER = ["airport,day,hour,rain", "JFK,1,6,yes", "JFK,1,7,no", "LGA,1,6,no", "LGA,2,6,yes"]
FLIGHT = [
    "id,airport,day,hour,late",
    "1,JFK,1,6,yes",
    "2,JFK,1.0,7,no",
    "3,LGA,2,6,yes",
    "4,LGA,1,6,no",
    "5,JFK,1,6,yes",
]
PARTS = ["airport", "day", "hour"]


def link(table, columns, references, **more):
    return {"table": table, "columns": columns, "references": references, **more}


def flights(tmp_path, flight=FLIGHT, weather=WEATHER, **more):
    links = [link("Flight", PARTS, "Weather", **more)]
    return folder(tmp_path, {"Weather": weather, "Flight": flight}, keys={"Weather": PARTS}, foreign_keys=links)


def sqlite(tmp_path, flight=FLIGHT, weather=WEATHER, target=""):
    db = tmp_path / "mine.sqlite"
    con = sqlite3.connect(db)
    con.execute(
        "CREATE TABLE Weather (airport TEXT, day INTEGER, hour INTEGER, rain TEXT, PRIMARY KEY (airport, day, hour))"
    )
    con.execute(
        "CREATE TABLE Flight (id INTEGER PRIMARY KEY, airport TEXT, day INTEGER, hour INTEGER, late TEXT, "
        f"FOREIGN KEY (airport, day, hour) REFERENCES Weather{target})"
    )
    for t, lines in (("Weather", weather), ("Flight", flight)):
        for line in lines[1:]:
            cells = [c or None for c in line.split(",")]
            con.execute(f"INSERT INTO {t} VALUES ({','.join('?' * len(cells))})", cells)
    con.commit()
    con.close()
    return db


# --- links with a key of several columns


@pytest.mark.parametrize("made", [flights, sqlite])
def test_a_link_with_a_key_of_several_columns_is_matched(tmp_path, made):
    c = check_data(made(tmp_path))
    assert c.report["ready"] and c.report["problems"] == []
    (k,) = c.report["links"]
    assert (k["used"], k["by"], k["match"], k["rows"], k["ref_columns"]) == (True, "stated", 5, 5, PARTS)
    assert c.loaded.skeleton.fk["Flight.airport+day+hour"].tolist() == [0, 1, 3, 2, 0]
    assert c.loaded.order == ["Weather.rain", "Flight.late"]  # no part of a key is learned


@pytest.mark.parametrize("made", [flights, sqlite])
def test_a_key_with_one_empty_part_is_empty_and_one_with_a_wrong_part_is_unmatched(tmp_path, made):
    src = made(tmp_path, flight=[*FLIGHT, "6,JFK,,6,no", "7,JFK,3,6,no", "8,na,1,6,no"])
    c = check_data(src)
    assert counts(c.report) == {("empty-key", "Flight", *PARTS): 2, ("unmatched-key", "Flight", *PARTS): 1}
    (unmatched,) = (p for p in c.report["problems"] if p["problem"] == "unmatched-key")
    assert unmatched["examples"] == [{"value": "JFK + 3 + 6", "rows": 1}]
    assert by_table(c.report)["Flight"] == (5, 3)
    assert [x["reason"] for x in c.left_out] == [
        "day is empty",
        "airport + day + hour names JFK + 3 + 6, which isn't in Weather",
        "airport is empty",
    ]
    keep = [pick(p, "Flight", PARTS, "drop-link", "Weather") for p in ("empty-key", "unmatched-key")]
    kept = check_data(src, keep)
    assert by_table(kept.report)["Flight"] == (8, 0) and kept.loaded.schema.fks == []


def test_a_country_called_na_is_a_part_like_any_other(tmp_path):
    place = ["country,no,z", "NA,1,a", "NA,2,b", "BR,1,a"]
    visit = ["id,country,no,y", "1,NA,1,u", "2,NA,99,v", "3,NA,NA,u", "4,BR,1,v", "5,null,1,v"]
    links = [link("Visit", ["country", "no"], "Place")]
    keys_of = {"Place": ["country", "no"], "Visit": ["id"]}
    c = check_data(folder(tmp_path, {"Place": place, "Visit": visit}, keys=keys_of, foreign_keys=links))
    assert [(x["row"], x["reason"]) for x in c.left_out] == [
        (2, "country + no names NA + 99, which isn't in Place"),
        (3, "no is empty"),
        (5, "country is empty"),
    ]
    (empty,) = (p for p in c.report["problems"] if p["problem"] == "empty-key")
    assert {(w["value"], w["rows"]) for w in empty["written_as"]} == {("NA", 1), ("null", 1)}


def test_a_link_of_several_columns_and_a_group_that_no_row_is_in(tmp_path):
    """The last group of ``hours`` has no row (#3250). Two rows are left out for their link, one of them over the cap."""
    where = [w.rsplit(",", 1)[0] for w in WEATHER[1:]]
    flight = ["id,airport,day,hour,hours", *(f"{i},{where[i % 4]},{h}" for i, h in enumerate(HOURS))]
    src, run = flights(tmp_path, flight=[*flight, "98,JFK,9,9,60", "99,LGA,,6,12"]), tmp_path / "run"
    c = check_to_folder(src, run)
    assert counts(c.report) == {("empty-key", "Flight", *PARTS): 1, ("unmatched-key", "Flight", *PARTS): 1}
    (k,) = c.report["links"]
    assert (k["used"], k["match"], by_table(c.report)["Flight"]) == (True, 20, (20, 2))
    assert [(s["is"], s["rows"]) for s in facts(c.report)["Flight", "hours"]["states"]] == [("group", 7), ("group", 13)]
    (gone,) = (t for t in c.report["who_is_left_out"] if t["table"] == "Flight")
    (hours,) = (x for x in gone["columns"] if x["column"] == "hours")
    assert [s["state"] for s in hours["states"]] == c.loaded.labels["Flight.hours"]
    assert [(s["left_out"], s["kept"]) for s in hours["states"]] == [(50, 35), (50, 65)]
    assert main(["learn", str(run / "data"), "--out", str(tmp_path / "out")]) == 0
    learned = json.loads((tmp_path / "out" / "theory.json").read_text())["families"]["Flight.hours"]
    assert [len(row) for row in learned["map"]["table"]] == [2] * len(learned["map"]["table"])
    assert [a["attr"] for a in learned["arcs"]] == ["Weather.rain"]


def test_the_parts_go_by_the_order_of_the_named_columns(tmp_path):
    flight = [",".join(np.array(line.split(","))[[0, 3, 1, 2, 4]]) for line in FLIGHT]
    links = [link("Flight", ["hour", "airport", "day"], "Weather", ref_columns=["hour", "airport", "day"])]
    src = folder(tmp_path, {"Weather": WEATHER, "Flight": flight}, keys={"Weather": PARTS}, foreign_keys=links)
    assert check_data(src).loaded.skeleton.fk["Flight.hour+airport+day"].tolist() == [0, 1, 3, 2, 0]


def test_a_link_with_too_few_columns_is_not_used_and_says_why(tmp_path):
    links = [link("Flight", ["airport", "day"], "Weather")]
    src = folder(tmp_path, {"Weather": WEATHER, "Flight": FLIGHT}, keys={"Weather": PARTS}, foreign_keys=links)
    (k,) = check_data(src).report["links"]
    assert (k["used"], k["reason"]) == (False, "it has 2 columns, and the key airport + day + hour has 3")


def test_parts_that_would_match_as_numbers_are_said(tmp_path):
    (p,) = check_data(flights(tmp_path, flight=[*FLIGHT, "6,JFK,01,07,no"])).report["problems"]
    assert p["as_numbers"] == {"rows": 1, "value": "JFK + 01 + 07", "key": "JFK + 1 + 7"}


def test_it_can_be_learned_and_the_arc_goes_through_the_link(tmp_path):
    rng = np.random.default_rng(2)
    weather = ["airport,day,hour,rain"] + [
        f"A{a},{d},{h},{'yn'[rng.integers(2)]}" for a in range(5) for d in range(5) for h in range(2)
    ]
    flight = ["id,airport,day,hour,late"]
    for i in range(400):
        *at, rain = weather[1 + rng.integers(50)].split(",")
        flight.append(f"{i},{','.join(at)},{rain if rng.random() < 0.9 else 'yn'[rng.integers(2)]}")
    src = flights(tmp_path, flight=flight, weather=weather)
    assert main(["check-data", str(src), str(tmp_path / "run")]) == 0
    data = tmp_path / "run" / "data"
    assert main(["learn", str(data), "--aggregators", "VALUE,ANY"]) == 0
    (feature,) = json.loads((data / "learned" / "theory.json").read_text())["families"]["Flight.late"]["map"][
        "features"
    ]
    assert feature["attr"] == "Weather.rain" and feature["path"] == [{"fk": "Flight.airport+day+hour", "fwd": True}]


# --- proposed keys and links


def bare(tmp_path, tables):
    src = folder(tmp_path, tables)
    (src / "database.json").unlink()
    return src


def proposals(report):
    return {p["table"]: p.get("proposed") for p in report["problems"] if p["problem"] == "no-key"}


def as_link(k):
    return (*k["columns"], "->", k["references"], *k["ref_columns"])


def test_the_tables_of_the_design_page_get_their_keys_back(tmp_path):
    """Picture 17: Object and TimeStep together name a row, and each is a link."""
    tables = {
        "Object": ["id,Type", "o1,Car", "o2,Van", "o3,Car"],
        "TimeStep": ["id", "T0", "T1"],
        "Object_TimeStep": ["Object,TimeStep,Speed"]
        + [f"o{o},T{t},{'fs'[(o + t) % 2]}" for o in (1, 2, 3) for t in (0, 1)],
    }
    src = bare(tmp_path, tables)
    c = check_data(src)
    guess = proposals(c.report)
    assert {t: g["key"] for t, g in guess.items()} == {
        "Object": ["id"],
        "TimeStep": ["id"],
        "Object_TimeStep": ["Object", "TimeStep"],
    }
    assert [as_link(k) for k in guess["Object_TimeStep"]["links"]] == [
        ("Object", "->", "Object", "id"),
        ("TimeStep", "->", "TimeStep", "id"),
    ]
    assert not c.report["ready"] and c.loaded is None  # a proposal is never learned from
    assert "Object_TimeStep: no key is stated (Object + TimeStep is proposed)" in c.report["to_settle"][1]
    (t,) = (t for t in c.report["tables"] if t["table"] == "Object_TimeStep")
    assert (t["key_by"], t["rows"], t["different_keys"]) == ("proposed", 6, 6)
    assert t["columns"][0] == {"column": "Object", "different": 3, "example": "o1"}
    assert [(k["by"], k["match"], k["rows"]) for k in c.report["links"]] == [("proposed", 6, 6)] * 2
    text = owndata.render_check(c.report)
    assert "Proposed key: Object + TimeStep. Proposed links: Object to Object and TimeStep to TimeStep." in text
    assert "| Object_TimeStep.Object | Object.id | 6 of 6 | once you confirm it |" in text


def test_the_report_says_that_a_links_columns_are_not_learned(tmp_path):
    """Only for a link of several columns that is used, or that waits to be confirmed (#3313)."""
    said = (
        "**The columns airport, day and hour are used to find the row in Weather, so they aren't learned themselves.** If one of "
        "them matters, add a copy of the matching column to Weather under another name, then check the tables again. Columns of "
        "Flight can then depend on the copy. It isn't learned if it is a date, or if it is used as a link itself. If a link is "
        "proposed for the copy, say that it isn't one."
    )
    for at in ("stated", "proposed", "dropped", "one"):
        (tmp_path / at).mkdir()
    assert owndata.render_check(check_data(flights(tmp_path / "stated")).report).count(said) == 1
    proposed = check_data(bare(tmp_path / "proposed", {"Weather": WEATHER, "Flight": FLIGHT})).report
    assert not proposed["ready"] and owndata.render_check(proposed).count(said) == 1
    links = [link("Flight", ["airport", "day"], "Weather")]  # not used: the key has three columns
    src = folder(
        tmp_path / "dropped", {"Weather": WEATHER, "Flight": FLIGHT}, keys={"Weather": PARTS}, foreign_keys=links
    )
    assert "aren't learned" not in owndata.render_check(check_data(src).report)
    tables = {"Region": ["id,z", "1,a", "2,b"], "Report": ["id,region_id,y", "1,1,u", "2,2,v", "3,1,u"]}
    assert "aren't learned" not in owndata.render_check(check_data(bare(tmp_path / "one", tables)).report)


def test_a_copy_of_the_matching_column_is_learned(tmp_path):
    """The way around it that the report gives: the copy goes into the table that the link points at (#4008)."""
    head, *lines = WEATHER
    weather = [f"hour_of_day,{head}"] + [f"{x.split(',')[2]},{x}" for x in lines]
    flight = [FLIGHT[0].replace("hour", "dep_hour"), *FLIGHT[1:]]
    links = [link("Flight", ["airport", "day", "dep_hour"], "Weather", ref_columns=PARTS)]
    src = folder(tmp_path, {"Weather": weather, "Flight": flight}, keys={"Weather": PARTS}, foreign_keys=links)
    c = check_data(src)
    learned = {(x["table"], x["column"]): x["learn"] for x in c.report["columns"]}
    assert learned["Weather", "hour_of_day"] and not learned["Weather", "hour"] and not learned["Flight", "dep_hour"]
    assert c.loaded.order == ["Weather.hour_of_day", "Weather.rain", "Flight.late"]
    (k,) = c.report["links"]
    assert k["used"] and k["ref_columns"] == PARTS and k["match"] == k["rows"] == 5


def test_a_copy_in_the_table_that_has_the_link_is_a_column_too(tmp_path):
    """The advice of 0.3.0 (#3313): it is learned, but over the other flights with the same weather, too (#4008)."""
    head, *lines = FLIGHT
    flight = [f"{head},hour_of_day"] + [f"{x},{x.split(',')[3]}" for x in lines]
    c = check_data(flights(tmp_path, flight=flight))
    learned = {(x["table"], x["column"]): x["learn"] for x in c.report["columns"]}
    assert learned["Flight", "hour_of_day"] and not learned["Flight", "hour"]
    assert "Flight.hour_of_day" in c.loaded.order
    (k,) = c.report["links"]
    assert k["used"] and k["columns"] == PARTS and k["match"] == k["rows"] == 5


def test_weather_is_found_by_the_columns_it_shares(tmp_path):
    guess = proposals(check_data(bare(tmp_path, {"Weather": WEATHER, "Flight": FLIGHT})).report)
    assert guess["Weather"] == {"key": PARTS, "links": []}
    assert guess["Flight"]["key"] == ["id"]
    assert [as_link(k) for k in guess["Flight"]["links"]] == [(*PARTS, "->", "Weather", *PARTS)]


def test_problems_behind_a_proposal_are_listed_at_once(tmp_path):
    tables = {"Region": ["id,z", "1,a", "2,b"], "Report": ["id,region_id,y", "1,1,u", "2,,v", "3,9,u", "4,2,v"]}
    r = check_data(bare(tmp_path, tables)).report
    assert {p["problem"] for p in r["problems"]} == {"no-key", "empty-key", "unmatched-key"}


def test_the_proposals_are_confirmed_by_giving_choices_json_back(tmp_path):
    src, run = bare(tmp_path, {"Weather": WEATHER, "Flight": FLIGHT}), tmp_path / "run"
    assert main(["check-data", str(src), str(run)]) == 2 and not (run / "data").exists()
    assert (
        main(["check-data", str(src), str(run), "--choices", str(run / "choices.json")]) == 2
    )  # nobody confirmed them
    saved = json.loads((run / "choices.json").read_text())
    assert [c["by"] for c in saved["choices"]] == ["proposed"] * 2
    for c in saved["choices"]:
        del c["by"]
    (tmp_path / "mine.json").write_text(json.dumps(saved))
    assert main(["check-data", str(src), str(run), "--choices", str(tmp_path / "mine.json")]) == 0
    schema, *_ = read_dataset(run / "data")
    assert [f.name for f in schema.fks] == ["Flight.airport+day+hour"]
    # and the run's own file now says that the user chose
    assert main(["check-data", str(src), str(run), "--choices", str(run / "choices.json")]) == 0


def test_a_key_confirmed_without_links_still_lists_what_was_proposed(tmp_path):
    src = bare(tmp_path, {"Weather": WEATHER, "Flight": FLIGHT})
    chosen = [
        pick("no-key", "Weather", [], "choose-key", key=PARTS),
        pick("no-key", "Flight", [], "choose-key", key=["id"]),
    ]
    c = check_data(src, chosen)
    (k,) = c.report["links"]
    assert c.report["ready"] and (k["by"], k["used"]) == ("proposed", False) and "only proposed" in k["reason"]


REPORTS = {"Region": ["id,z", "1,a", "2,b"], "Report": ["id,region_id,y", "1,1,u", "2,2,v", "3,1,v"]}


def test_a_source_that_states_no_link_at_all_says_which_it_seems_to_have(tmp_path, capsys):
    """Many SQLite files have primary keys and no foreign keys. Their tables would be learned without any connection."""
    db = tmp_path / "mine.sqlite"
    con = sqlite3.connect(db)
    con.execute("CREATE TABLE Region (id INTEGER PRIMARY KEY, z TEXT)")
    con.execute("CREATE TABLE Report (id INTEGER PRIMARY KEY, region_id INTEGER, y TEXT)")
    con.executemany("INSERT INTO Region VALUES (?, ?)", [(1, "a"), (2, "b")])
    con.executemany("INSERT INTO Report VALUES (?, ?, ?)", [(1, 1, "u"), (2, 2, "v"), (3, 1, "v")])
    con.commit()
    con.close()
    assert main(["check-data", str(db), str(tmp_path / "run")]) == 0  # still ready
    assert (
        "TO DECIDE We think Report.region_id names a row of Region. Until you decide, the link isn't used and region_id isn't learned."
        in capsys.readouterr().err
    )
    c = check_data(db)
    (k,) = c.report["links"]
    assert (k["by"], k["used"], k["references"]) == ("proposed", False, "Region") and "only proposed" in k["reason"]
    assert c.report["problems"] == [] and c.loaded.schema.fks == []
    named = [{"columns": ["region_id"], "references": "Region"}]
    used = check_data(db, [pick("no-key", "Report", [], "choose-key", key=["id"], links=named)])
    assert [(k["by"], k["used"], k["match"]) for k in used.report["links"]] == [("user", True, 3)]


def test_a_source_that_states_some_links_is_not_second_guessed(tmp_path):
    tables = {**REPORTS, "Note": ["id,report_id,w", "1,1,p", "2,3,q"]}
    r = check_data(folder(tmp_path, tables, [("Note", "report_id", "Report")])).report
    assert r["ready"] and [(k["table"], k["by"]) for k in r["links"]] == [("Note", "stated")] and proposals(r) == {}


def raw(name, /, **columns):
    return RawTable(name, list(columns), {c: list(v) for c, v in columns.items()})


@pytest.mark.parametrize(
    ("column", "table", "says"),
    [
        ("airport", "Airports", True),
        ("airport_code", "airport", True),
        ("homeTeamID", "Teams", True),
        ("ReportedObject", "Object", True),
        ("city_id", "Cities", True),
        ("OBJECT", "object", True),
        ("subject", "Object", False),
        ("airport", "Port", False),
        ("id", "Object", False),
        ("class", "Clas", False),
    ],
)
def test_when_a_columns_name_says_a_table(column, table, says):
    assert bool(keys._names(column, table)) is says


# --- a link that is only proposed: decided one by one (#3560)

PLANE = ["tailnum,Engines", *(f"N{i},{1 + i % 3}" for i in range(9))]
PORT = ["faa,Size", *(f"P{i},{'ab'[i % 2]}" for i in range(4))]
RIDE = ["id,tailnum,origin,Late", *(f"{i},N{i * i % 9 if i > 9 else i % 9},P{i % 4},{'yn'[i % 2]}" for i in range(40))]


def trips(tmp_path):
    src = bare(tmp_path, {"Plane": PLANE, "Port": PORT, "Trip": RIDE})
    keyed = [("Plane", "tailnum"), ("Port", "faa"), ("Trip", "id")]
    return src, [pick("no-key", t, [], "choose-key", key=[k]) for t, k in keyed]


def learned(report):
    return {c["column"]: c["learn"] for c in report["columns"] if c["table"] == "Trip"}


def test_a_proposed_link_says_what_waits_and_both_ways_out(tmp_path):
    src, keyed = trips(tmp_path)
    r = check_data(src, keyed).report
    assert r["ready"] and learned(r) == {"id": False, "tailnum": False, "origin": False, "Late": True}
    plane, port = owndata.to_decide(r)
    assert plane["if_not_a_link"] == [
        {"column": "tailnum", "treat": "category", "reason": "values", "learn": True, "different": 9, "other": 4}
    ]
    assert owndata.proposed_text(plane) == (
        "We think Trip.tailnum names a row of Plane. Until you decide, the link isn't used and tailnum isn't learned. Confirm the "
        "link, or say that it isn't one to learn tailnum as an ordinary column. If it isn't a link: tailnum is learned with its "
        '5 most frequent values. The 4 others become "other".'
    )
    assert owndata.proposed_text(port).endswith("If it isn't a link: origin is learned with its 4 values.")
    text = owndata.render_check(r)
    assert "## Proposed links" in text and "## Links not used" not in text
    # The lines that the report gives do what it says
    lines = [json.loads(x) for x in text.splitlines() if x.startswith('{"problem"')]
    assert lines == [owndata.link_choices(r)[0][way] for way in ("confirm", "give_up")]
    for line, used in zip(lines, (True, False), strict=True):
        after = check_data(src, [*keyed[:2], line]).report
        assert not owndata.to_decide(after) and "## Proposed links" not in owndata.render_check(after)
        assert [k["used"] for k in after["links"]] == [True] * 2 * used
        assert (learned(after)["tailnum"], learned(after)["origin"]) == (not used, not used)


def test_one_proposed_link_is_confirmed_and_the_other_given_up(tmp_path):
    src, keyed = trips(tmp_path)
    keyed[2]["links"] = [{"columns": ["tailnum"], "references": "Plane"}]
    r = check_data(src, keyed).report
    assert [(k["columns"], k["used"]) for k in r["links"]] == [(["tailnum"], True)] and not owndata.to_decide(r)
    assert learned(r) == {"id": False, "tailnum": False, "origin": True, "Late": True}


def test_what_giving_up_a_link_frees(tmp_path):
    """A column of the key stays one, one that the user left out stays out, and one that looks like an identifier isn't learned."""
    plane = ["tailnum,Engines", *(f"N{i},{1 + i % 3}" for i in range(9))]
    seat = ["tailnum,seat,Class", *(f"N{i % 9},{i // 9},{'ab'[i % 2]}" for i in range(18))]
    pilot = ["id,tailnum,Hired", *(f"{i},N{i},{'yn'[i % 2]}" for i in range(9))]
    src = bare(tmp_path, {"Plane": plane, "Seat": seat, "Pilot": pilot})
    keyed = [("Plane", ["tailnum"]), ("Seat", ["tailnum", "seat"]), ("Pilot", ["id"])]
    choices = [pick("no-key", t, [], "choose-key", key=k) for t, k in keyed]
    said = {k["table"]: k for k in owndata.to_decide(check_data(src, choices).report)}
    assert said["Seat"]["if_not_a_link"] == []
    assert owndata.proposed_text(said["Seat"]) == (
        "We think Seat.tailnum names a row of Plane. Until you decide, the link isn't used. Confirm it, or say that it isn't one."
    )
    assert owndata.proposed_text(said["Pilot"]).endswith(
        "If it isn't a link: tailnum still isn't learned. Looks like an identifier: every row has a different value."
    )
    left = owndata.Choices(choices, {("Pilot", "tailnum"): "leave-out"})
    said = {k["table"]: k for k in owndata.to_decide(check_data(src, left).report)}
    assert said["Pilot"]["if_not_a_link"] == []


def test_a_column_in_two_proposed_links_is_free_only_without_both(tmp_path):
    port = ["faa,Size", *(f"P{i},{'ab'[i % 2]}" for i in range(4))]
    weather = ["faa,day,Wind", *(f"P{i % 4},D{i // 4},{'xyz'[i % 3]}" for i in range(12))]
    ride = ["id,faa,day,Late", *(f"{i},P{i % 4},D{i % 3},{'yn'[i % 2]}" for i in range(24))]
    src = bare(tmp_path, {"Port": port, "Weather": weather, "Ride": ride})
    keyed = [("Port", ["faa"]), ("Weather", ["faa", "day"]), ("Ride", ["id"])]
    choices = [pick("no-key", t, [], "choose-key", key=k) for t, k in keyed]
    r = check_data(src, choices).report
    to_port, to_weather = (k for k in owndata.to_decide(r) if k["table"] == "Ride")
    assert (to_port["columns"], to_weather["columns"]) == (["faa"], ["faa", "day"])
    (faa,) = to_port["if_not_a_link"]
    assert faa["also_in"] == [{"columns": ["faa", "day"], "references": "Weather"}]
    both = "faa is also in the proposed link to Weather, so it is learned only if you give up both. Then faa is learned with its 4 values."
    assert owndata.proposed_text(to_port) == (
        "We think Ride.faa names a row of Port. Until you decide, the link isn't used and faa isn't learned. Confirm the link, or "
        f"say that it isn't one. If it isn't a link: {both}"
    )
    said = owndata.proposed_text(to_weather)
    assert (
        "faa and day aren't learned. Confirm the link, or say that it isn't one to learn day as an ordinary column."
        in said
    )
    assert "faa is also in the proposed link to Port" in said and said.endswith("day is learned with its 3 values.")
    # Under the columns too, whichever of the two links is named there
    assert "learned only if you give up both." in next(
        x for x in owndata.render_check(r).splitlines() if x.startswith("| Ride | faa |")
    )

    def free(*links):
        choices[2]["links"] = [{"columns": c, "references": to} for c, to in links]
        found = check_data(src, choices).report["columns"]
        return {c["column"] for c in found if c["table"] == "Ride" and c["learn"]} - {"Late"}

    assert free((["faa", "day"], "Weather")) == set()  # one given up, and faa still isn't free
    assert free((["faa"], "Port")) == {"day"}
    assert free() == {"faa", "day"}


def test_a_column_in_three_proposed_links_is_free_without_all_of_them(tmp_path):
    port = ["faa,Size", *(f"P{i},{'ab'[i % 2]}" for i in range(4))]
    two = {t: [f"faa,{c},{w}", *(f"P{i % 4},{c}{i // 4},{'xyz'[i % 3]}" for i in range(12))] for t, c, w in [("Weather", "day", "Wind"), ("Crew", "shift", "Rank")]}  # fmt: skip
    ride = ["id,faa,day,shift,Late", *(f"{i},P{i % 4},day{i % 3},shift{i // 4 % 3},{'yn'[i % 2]}" for i in range(24))]
    src = bare(tmp_path, {"Port": port, **two, "Ride": ride})
    keyed = [("Port", ["faa"]), ("Weather", ["faa", "day"]), ("Crew", ["faa", "shift"]), ("Ride", ["id"])]
    r = check_data(src, [pick("no-key", t, [], "choose-key", key=k) for t, k in keyed]).report
    (to_port,) = (k for k in owndata.to_decide(r) if (k["table"], k["references"]) == ("Ride", "Port"))
    assert (
        "faa is also in the proposed links to Crew and Weather, so it is learned only if you give up all of them. Then faa"
        in owndata.proposed_text(to_port)
    )


def test_a_link_the_user_dropped_no_longer_holds_its_column(tmp_path):
    """Only links that still wait are named in also_in."""
    port = ["faa,Size", *(f"P{i},{'ab'[i % 2]}" for i in range(4))]
    weather = ["faa,day,Wind", *(f"P{i % 4},D{i // 4},{'xyz'[i % 3]}" for i in range(12))]
    ride = ["id,faa,day,Late", *(f"{i},{'P9' if i == 5 else f'P{i % 4}'},D{i % 3},{'yn'[i % 2]}" for i in range(24))]
    src = bare(tmp_path, {"Port": port, "Weather": weather, "Ride": ride})

    def faa(*more):
        links = check_data(src, list(more)).report["links"]
        (k,) = (k for k in links if (k["table"], k["references"]) == ("Ride", "Weather"))
        return next(x for x in k["if_not_a_link"] if x["column"] == "faa")

    assert faa()["also_in"] == [{"columns": ["faa"], "references": "Port"}]
    assert "also_in" not in faa(pick("unmatched-key", "Ride", ["faa"], "drop-link", "Port"))


def test_what_giving_up_a_link_means_is_judged_on_the_rows_kept(tmp_path):
    ride = ["id,Late", *(f"{i},{'yn'[i % 2]}" for i in range(40))]
    port = ["faa,Size", *(f"P{i},{'ab'[i % 2]}" for i in range(9))]
    stop = ["id,faa,ride_id,Long", *(f"{i},P{i},{i if i < 8 else 99},{'yn'[i % 2]}" for i in range(9))]
    stop += [f"{i},P{i % 8},{i},{'yn'[i % 2]}" for i in range(9, 40)]
    src = bare(tmp_path, {"Ride": ride, "Port": port, "Stop": stop})
    keyed = [("Ride", "id"), ("Port", "faa"), ("Stop", "id")]
    r = check_data(src).report  # the keys are only proposed, so the links count, and the row with ride 99 is left out
    assert {t["table"]: t["key"] for t in r["tables"]} == {t: [k] for t, k in keyed}
    assert [t["left_out"] for t in r["tables"] if t["table"] == "Stop"] == [1]
    (faa,) = next(k for k in owndata.to_decide(r) if k["columns"] == ["faa"])["if_not_a_link"]
    assert faa["different"] == 8  # P8 is only in that row


def test_no_key_is_proposed_when_none_tells_the_rows_apart():
    t = raw("T", a="xxyy", b="uuvv")
    assert keys.propose_key(t, {"T": t}) is None
    empty = raw("E", id="")
    assert keys.propose_key(empty, {"E": empty}) is None


def test_a_key_is_looked_for_in_all_rows_and_each_column_is_converted_once(monkeypatch):
    n = 6000  # the last row repeats the first: only a look at all rows shows it
    cols = {f"p{i}_id": [(r // 20**i) % 20 for r in range(n - 1)] + [0] for i in range(4)}
    tables = {"T": raw("T", **cols), **{f"P{i}": raw(f"P{i}", id=range(20)) for i in range(4)}}
    calls = []
    real = keys.key_part
    monkeypatch.setattr(keys, "key_part", lambda v: calls.append(1) or real(v))
    assert keys.propose_key(tables["T"], tables) is None
    assert len(calls) < 4 * n + 11 * 4 * keys._FIRST  # once for each column, and the first rows for each key tried
    tables["T"].data["p3_id"][-1] = 5
    assert keys.propose_key(tables["T"], tables) == ["p0_id", "p1_id", "p2_id", "p3_id"]


CARRIER = ["carrier_id,country", "AA,US", "BB,BR", "CC,US"]
TRIP = ["trip_id,carrier_id,late", "1,AA,yes", "2,,no", "3,BB,yes", "4,CC,no", "5,,yes", "6,AA,no"]
ITS_KEY = {"problem": "no-key", "columns": [], "choice": "choose-key"}
CONFIRMED = [{**ITS_KEY, "table": "Carrier", "key": ["carrier_id"]}, {**ITS_KEY, "table": "Trip", "key": ["trip_id"]}]
TO_CARRIER = {"links": [{"columns": ["carrier_id"], "references": "Carrier"}]}


@pytest.mark.parametrize(
    ("choices", "listed"),
    [
        ([], ["empty-key"]),  # the key and the link are proposed
        (CONFIRMED, []),  # the link is listed and not used
        ([CONFIRMED[0], {**CONFIRMED[1], **TO_CARRIER}], ["empty-key"]),
        ([CONFIRMED[0], {**CONFIRMED[1], "links": []}], ["empty-value"]),  # the user says that it is no link
    ],
)
def test_a_link_is_never_listed_as_a_column_to_learn(tmp_path, choices, listed):
    done = check_data(bare(tmp_path, {"Carrier": CARRIER, "Trip": TRIP}), choices)
    assert [p["problem"] for p in done.report["problems"] if p["columns"] == ["carrier_id"]] == listed
    learned = [c["column"] for c in done.report["columns"] if c["learn"]]
    assert ("carrier_id" in learned) == (listed == ["empty-value"])


def test_a_table_without_a_key_says_that_its_links_come_next(tmp_path):
    trip = ["day,carrier_id,late", "1,AA,yes", "1,,no", "2,BB,yes", "2,CC,no", "2,AA,yes"]
    src = bare(tmp_path, {"Carrier": CARRIER, "Trip": trip})
    r = check_data(src).report
    [carrier, said] = [p for p in r["problems"] if p["problem"] == "no-key"]
    assert "links_later" not in carrier
    assert owndata.problem_text(said) == (
        "Trip: no key is stated. Links between it and other tables can only be proposed once it has a key."
    )
    assert "carrier_id" not in [
        c for p in r["problems"] for c in p["columns"]
    ]  # a link to be, so not a column to learn
    for t in ("Carrier", "Trip"):  # and they do follow
        lines = (src / f"{t}.csv").read_text(encoding="utf-8").splitlines()
        lines = [f"{i or 'id'},{line}" for i, line in enumerate(lines)] if t == "Trip" else lines
        (src / f"{t}.csv").write_text("\n".join(lines) + "\n", encoding="utf-8")
    [_, trips] = [p for p in check_data(src).report["problems"] if p["problem"] == "no-key"]
    assert trips["proposed"] == {
        "key": ["id"],
        "links": [owndata._link_json(ForeignKey("Trip", ("carrier_id",), "Carrier", ("carrier_id",)))],
    }


def test_links_are_not_announced_where_none_can_be_proposed(tmp_path):
    [alone] = check_data(bare(tmp_path, {"Trip": ["day,late", "1,yes", "1,no"]})).report["problems"]
    assert alone["links_later"] is False
    assert owndata.problem_text(alone) == "Trip: no key is stated."


HOURLY = [f"{a},{d}-{h},{'yes' if (d + h) % 3 else 'no'}" for a in ("JFK", "LGA") for d in range(5) for h in range(10)]
LATER = [f"{i},{a},{d}-{h}" for i, (a, d, h) in enumerate([("JFK", 0, 1), ("LGA", 3, 2), ("JFK", 4, 9)])]


def test_a_key_that_almost_works_says_how_close_it_is(tmp_path):
    weather = ["origin,time,rain", *HOURLY, HOURLY[7], HOURLY[30]]  # two of the hours are there twice
    r = check_data(bare(tmp_path, {"Weather": weather, "Flight": ["id,origin,time", *LATER]})).report
    [p] = [p for p in r["problems"] if (p["problem"], p["table"]) == ("no-key", "Weather")]
    assert p["closest"] == {"key": ["origin", "time"], "repeats": 4, "empty": 0, "example": ["JFK", "0-7"]}
    assert "proposed" not in p
    assert owndata.problem_text(p) == (
        "Weather: no key is stated. origin + time comes closest: of 102 rows, it is the same in 4 (such as JFK + 0-7). "
        "Links between it and other tables can only be proposed once it has a key."
    )


def test_empty_cells_count_as_in_the_way_of_a_key(tmp_path):
    lines = ["trip_id,late", *(f"{i},{'yes' if i % 2 else 'no'}" for i in range(39)), ",no"]
    [p] = check_data(bare(tmp_path, {"Trip": lines})).report["problems"]
    assert owndata.problem_text(p) == "Trip: no key is stated. trip_id comes closest: of 40 rows, it is empty in 1."


@pytest.mark.parametrize(("same", "close"), [(5, True), (6, False)])
def test_only_columns_that_nearly_name_the_rows_are_close(same, close):
    t = raw("T", t_id=[*range(100 - same), *[1000] * same])
    assert bool(keys.closest_key(t, {"T": t})) is close


def test_a_proposed_key_beside_a_stated_link_is_said_without_links(tmp_path):
    trip = ["trip_id,carrier_id,late", "1,AA,yes", "2,BB,no", "3,AA,no"]
    links = [("Trip", "carrier_id", "Carrier")]
    src = folder(tmp_path, {"Carrier": CARRIER, "Trip": trip}, links, keys={"Carrier": ["carrier_id"], "Trip": []})
    [p] = check_data(src).report["problems"]
    assert p["proposed"] == {"key": ["trip_id"]}
    assert owndata.problem_text(p) == "Trip: no key is stated. Proposed key: trip_id."


def test_the_closest_of_the_close_ones_is_named():
    near, nearer = [*range(98), 0, 1], [*range(99), 0]
    t = raw("T", t_id=near, t_code=nearer)
    assert keys.closest_key(raw("T", t_id=near), {})["repeats"] == 4  # close too
    assert keys.closest_key(t, {"T": t})["key"] == ["t_code"]


def test_a_long_table_has_a_closest_key_too_and_few_are_counted_on_all_rows(monkeypatch):
    n = 6000  # the last row repeats the first
    cols = {f"p{i}_id": [(r // 20**i) % 20 for r in range(n - 1)] + [0] for i in range(4)}
    cols |= {f"q{i}_id": [r % 1000 for r in range(n - 1)] + [0] for i in range(4)}
    tables = {"T": raw("T", **cols), **{f"{x}{i}": raw(f"{x}{i}", id=range(20)) for i in range(4) for x in "PQ"}}
    whole = []
    real = keys.row_keys
    monkeypatch.setattr(
        keys, "row_keys", lambda t, c, rows=None: (whole.append(c) if rows is None else None, real(t, c, rows))[1]
    )
    close = keys.closest_key(tables["T"], tables)
    assert (len(close["key"]), close["repeats"], close["empty"]) == (2, 2, 0)
    assert len(whole) <= keys._COUNTED


def test_only_the_best_five_sets_of_columns_are_counted_on_all_rows(monkeypatch):
    n = 6000
    ends = sorted(keys._ENDINGS)  # seven names for a key of T, and all of them come close
    several = {f"t_{end}": [*range(n - 1 - i), *[0] * (i + 1)] for i, end in enumerate(ends)}
    t, whole, real = raw("T", **several), [], keys.row_keys
    monkeypatch.setattr(
        keys, "row_keys", lambda t, c, rows=None: (whole.append(c) if rows is None else None, real(t, c, rows))[1]
    )
    assert keys.closest_key(t, {"T": t})["key"] == ["t_code"]
    assert len(whole) == 5 < len(ends)


def test_the_closest_key_has_the_fewest_columns():
    a, b = zip(*[(i, j) for i in range(10) for j in range(10)] + [(0, 0)], strict=True)
    tables = {"T": raw("T", a_id=a, b_id=b, c_id=[*[1] * 100, 1]), **{x: raw(x, id=range(10)) for x in "abc"}}
    assert keys.closest_key(tables["T"], tables) == {
        "key": ["a_id", "b_id"],
        "repeats": 2,
        "empty": 0,
        "example": ["0", "0"],
    }


def test_a_measurement_in_the_first_column_is_not_a_key():
    t = raw("T", price=["1.5", "2.25", "3.75"], x="aba")
    assert keys.propose_key(t, {"T": t}) is None


def test_a_column_with_the_right_name_and_other_values_is_not_a_link():
    a, b = raw("Region", id="123", z="aba"), raw("Report", id="123", region="xyz")
    assert keys.propose_links(b, {"Region": a, "Report": b}, {"Region": ["id"], "Report": ["id"]}) == []


def test_a_column_whose_values_are_all_keys_of_one_table_is_a_link():
    region, thing = raw("Region", id=["r1", "r2", "r3"], z="aba"), raw("Object", id="123", Location=["r1", "r2", "r1"])
    tables, key = {"Region": region, "Object": thing}, {"Region": ["id"], "Object": ["id"]}
    assert keys.propose_links(thing, tables, key) == [ForeignKey("Object", ("Location",), "Region", ("id",))]
    thing.data["Location"][2] = "r9"  # one value that is no key: nothing but the name could say it
    assert keys.propose_links(thing, tables, key) == []


def test_values_that_fit_two_tables_or_are_numbers_propose_nothing():
    a, b, c = raw("A", id=["p", "q"]), raw("B", id=["p", "q"]), raw("C", id="123", x=["p", "q", "p"], n="121")
    tables, key = {"A": a, "B": b, "C": c, "D": raw("D", id="12")}, {"A": ["id"], "B": ["id"], "C": ["id"], "D": ["id"]}
    assert keys.propose_links(c, tables, key) == []


def test_the_example_gets_its_own_keys_and_links_back(tmp_path):
    """vehicle-400 without its database.json: Object.Location is found by its values, the other links by their names."""
    src = tmp_path / "bare"
    src.mkdir()
    for f in (PICTURES / "vehicle-400").glob("*.csv"):
        (src / f.name).write_bytes(f.read_bytes())
    stated = json.loads((PICTURES / "vehicle-400" / "database.json").read_text())
    guess = proposals(check_data(src).report)
    assert {t: g["key"] for t, g in guess.items()} == {t: v["primary_key"] for t, v in stated["tables"].items()}
    found = {(t, *k["columns"], k["references"]) for t, g in guess.items() for k in g["links"]}
    assert found == {(k["table"], *k["columns"], k["references"]) for k in stated["foreign_keys"]}


def test_two_tables_with_one_key_get_one_link():
    a, b = raw("Airline", carrier="UDA", name="xyx"), raw("Fleet", carrier="UDA", size="121")
    tables, key = {"Airline": a, "Fleet": b}, {"Airline": ["carrier"], "Fleet": ["carrier"]}
    assert keys.propose_links(a, tables, key) == []
    assert [f.references for f in keys.propose_links(b, tables, key)] == ["Airline"]


# --- the user's own key and links


def test_a_stated_key_can_be_changed_and_its_links_too(tmp_path):
    tables = {"A": ["id,code,x", "1,p,u", "2,q,v", "3,r,u"], "B": ["id,a,y", "1,p,u", "2,q,v", "3,p,u"]}
    src = folder(tmp_path, tables)
    mine = [
        pick("no-key", "A", [], "choose-key", key=["code"]),
        pick("no-key", "B", [], "choose-key", key=["id"], links=[{"columns": ["a"], "references": "A"}]),
    ]
    c = check_data(src, mine)
    assert c.report["ready"] and c.report["problems"] == [] and c.report["choices_not_used"] == []
    assert {t["table"]: (t["key"], t["key_by"]) for t in c.report["tables"]} == {
        "A": (["code"], "user"),
        "B": (["id"], "user"),
    }
    assert [(k["by"], k["used"], k["match"]) for k in c.report["links"]] == [("user", True, 3)]
    again = check_data(src, owndata.check_choices(c.choices))
    assert again.report == c.report and again.choices == c.choices


def test_a_changed_key_that_repeats_has_to_be_settled(tmp_path):
    src = folder(tmp_path, {"A": ["id,x", "1,u", "2,v", "3,u"]})
    c = check_data(src, [pick("no-key", "A", [], "choose-key", key=["x"])])
    assert not c.report["ready"] and c.report["to_settle"] == ["A: the key x is the same in 2 rows"]
    (p,) = c.report["problems"]
    assert (p["by"], p["repeats"], p["choices"]) == ("user", 2, list(CHOICES["no-key"]))


@pytest.mark.parametrize(
    ("links", "says"),
    [
        ([{"columns": ["a"], "references": "C"}], "names no table 'C'"),
        ([{"columns": ["b"], "references": "A"}], "no column 'b'"),
        ([{"columns": ["a"], "references": "A", "ref_columns": ["z"]}], "no column 'z'"),
    ],
)
def test_a_link_to_nowhere_is_an_error(tmp_path, links, says):
    src = folder(tmp_path, {"A": ["id,x", "1,u", "2,v"], "B": ["id,a", "1,1", "2,2"]})
    with pytest.raises(DataCheckError, match=says):
        check_data(src, [pick("no-key", "B", [], "choose-key", key=["id"], links=links)])


@pytest.mark.parametrize(
    "links", ["a", [{"references": "A"}], [{"columns": [], "references": "A"}], [{"columns": ["a"]}]]
)
def test_links_that_are_not_links_are_an_error(links):
    with pytest.raises(DataCheckError, match="'links' needs"):
        owndata.check_choices([pick("no-key", "B", [], "choose-key", key=["id"], links=links)])


# --- how many rows Ask can take


def test_the_limit_is_the_design_pages():
    assert [owndata.ask_limit(r) for r in (2, 3, 4, 6)] == [18, 12, 9, 7]


def test_a_parent_with_many_rows_is_said_with_the_limit_for_these_tables(tmp_path):
    rows = [f"{i},{1 if i < 13 else 2},{'abc'[i % 3]},{'uv'[i % 2]}" for i in range(20)]
    src = folder(tmp_path, {"P": ["id,z", "1,a", "2,b", "3,a"], "C": ["id,p,x,y", *rows]}, [("C", "p", "P")])
    (k,) = check_data(src).report["links"]
    assert (k["most_rows"], k["ask_limit"], k["ask_limit_column"], k["above_limit"]) == (13, 12, "x", 1)
    text = owndata.render_check(check_data(src).report)
    assert "one row of P has 13 rows of C" in text and "Above about 12" in text


def test_a_learned_column_with_one_state_sets_no_limit(tmp_path):
    """``database.json`` can declare a column with one value as a category."""
    tables = {"P": ["id,z", "1,a", "2,b", "3,a"], "C": ["id,p,x", "1,1,u", "2,1,u", "3,2,u"]}
    src = folder(tmp_path, tables, [("C", "p", "P")])
    spec = json.loads((src / "database.json").read_text())
    spec["tables"]["C"]["columns"] = {"x": "categorical"}
    (src / "database.json").write_text(json.dumps(spec))
    (k,) = check_data(src).report["links"]
    assert k["most_rows"] == 2 and "ask_limit" not in k


def test_picture_03_has_one_region_with_thirteen_reports():
    r = check_data(PICTURES / "vehicle-400").report
    (k,) = (k for k in r["links"] if k["columns"] == ["ReportedRegion"])
    assert (k["most_rows"], k["ask_limit"], k["above_limit"]) == (13, 12, 1)


# --- left from the review of #3150


def test_a_choices_file_that_is_not_there_is_a_wrong_choice(tmp_path, capsys):
    src = folder(tmp_path, {"A": ["id,x", "1,u", "2,v"]})
    assert main(["check-data", str(src), str(tmp_path / "run"), "--choices", str(tmp_path / "no.json")]) == 2
    assert "no.json: the choices can't be read" in capsys.readouterr().err


@pytest.mark.parametrize("text", ["{", "[]", "{}"])
def test_a_damaged_earlier_run_is_named_and_left_alone(tmp_path, text):
    src, run = folder(tmp_path, {"A": ["id,x", "1,u", "2,v", "3,u"]}), tmp_path / "run"
    check_to_folder(src, run)
    (run / "data" / "schema.json").write_text(text)
    before = {f: f.read_bytes() for f in run.rglob("*") if f.is_file()}
    with pytest.raises(NotOurFolder, match=r"data/schema.json is damaged"):
        check_to_folder(src, run)
    assert {f: f.read_bytes() for f in run.rglob("*") if f.is_file()} == before


def test_who_is_left_out_tells_a_value_called_missing_from_an_empty_one(tmp_path):
    values = ["missing", "", "a", "a", "missing", ""]
    b = ["id,a,y"] + [f"{i},{1 if i < 4 else ''},{v}" for i, v in enumerate(values)]
    src = folder(tmp_path, {"A": ["id,x", "1,u", "2,v"], "B": b}, [("B", "a", "A")])
    (who,) = check_data(src).report["who_is_left_out"]
    (y,) = who["columns"]
    assert [(s["state"], s["is"]) for s in y["states"]] == [
        ("a", "value"),
        ("missing", "value"),
        ("missing", "missing"),
    ]
