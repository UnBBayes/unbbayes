"""The answers of ``check-data`` that the tests of UnBBayes' window play back (#3019) are what the program says today.

After a change of ``check.json`` that is meant, write them again and run the plug-in's tests:
``WRITE_ANSWERS=1 uv run pytest tests/test_window_answers.py``
"""

import csv
import io
import json
import os
from pathlib import Path

import pytest
from test_owndata import folder, pick

from mebn_learning.owndata import CHECK_FILE, LEFT_OUT_FILE, DataCheckError, check_to_folder

ANSWERS = (
    Path(__file__).resolve().parents[3]
    / "modules/unbbayes.learning.mebn/src/test/resources/unbbayes/learning/mebn/gui/check-data.json"
)


def _rows(head: str, n: int, row) -> list[str]:
    return [head, *(",".join(map(str, row(i))) for i in range(n))]


SHOPS = _rows("id,Size", 6, lambda i: (f"s{i}", "big" if i % 2 else "small"))
MACHINES = _rows("id,Age", 6, lambda i: (f"m{i}", "old" if i % 2 else "new"))
READINGS = _rows("Machine,Day,Heat", 18, lambda i: (f"m{i % 6}", f"d{i // 6}", "high" if i % 5 else "low"))


def _sale(i: int) -> tuple:
    """Two sales have no shop, one names a shop that isn't there, and they are the ones paid by card."""
    shop = {3: "", 4: "", 5: "s9"}.get(i, f"s{i % 6}")
    return f"c{i}", shop, "" if i in (7, 8) else "card" if i in (3, 4, 5) or i == 20 else "cash"


GAPS = {
    "Shop": SHOPS,
    "Sale": _rows("id,Shop,Paid", 24, _sale),
    "Line": _rows("id,Sale,Kind", 24, lambda i: (f"l{i}", f"c{i}", "ab"[i % 2])),
}
GAPS_LINKS = [("Sale", "Shop", "Shop"), ("Line", "Sale", "Sale")]
PLAIN = {
    "Shop": SHOPS,
    "Sale": _rows("id,Shop,Paid", 40, lambda i: (f"c{i}", f"s{max(0, i - 34)}", "card" if i % 3 else "cash")),
}

MACHINE = pick("no-key", "Machine", [], "choose-key", key=["id"])


def _reading(key: list[str], *links: list[str], **more) -> dict:
    """Without ``links`` the program proposes them; ``links=[]`` says that there are none."""
    if links:
        more["links"] = [{"columns": c, "references": "Machine"} for c in links]
    return pick("no-key", "Reading", [], "choose-key", key=key, **more)


def _treat(*columns: str) -> dict:
    """Column choices, written as ``Flight.Delay as category``."""
    said = [c.split(" as ") for c in columns]
    return {"columns": [{"table": n.split(".")[0], "column": n.split(".")[1], "treat": t} for n, t in said]}


# Nine airports, so the five most frequent stay; at most six different numbers; a real number; and what isn't learned as it is
FLIGHTS = _rows(
    "id,Plane,From,Crew,Delay,Code,Fleet,Day",
    180,
    lambda i: (
        f"f{i}",
        f"p{i % 12}",
        ["ATL", "BOS", "LAX", "MCO", "ORD"][i % 5] if i % 6 else ["DEN", "JFK", "SEA", "SFO"][i // 6 % 4],
        2 + i % 4,
        round((i * 37 % 180) / 4 + 0.25, 2),
        f"x{i * 7}",
        "one",
        f"2024-{1 + i // 15:02d}-{1 + i % 15:02d}",
    ),
)
PLANES = _rows("id,Maker,Size", 12, lambda i: (f"p{i}", "ab"[i % 2], "" if i == 3 else "large" if i % 3 else "small"))


# An alarm finds its reading by machine and day, so neither is learned (#3313)
ALARMS = _rows("id,Machine,Day,Kind", 24, lambda i: (f"a{i}", f"m{i % 6}", f"d{i % 3}", "ab"[i % 2]))
TO_READING = {"columns": ["Machine", "Day"], "references": "Reading"}
TO_MACHINE = {"columns": ["Machine"], "references": "Machine"}
READING_TO_MACHINE = {"table": "Reading", **TO_MACHINE}
ALARM_KEYS = {"keys": {"Reading": ["Machine", "Day"]}}


def _alarm(*links: dict, key: tuple = ("id",)) -> list[dict]:
    return [pick("no-key", "Alarm", [], "choose-key", key=list(key), links=list(links))]


TO_WEATHER = {"columns": ["Airport", "Day", "Hour"], "references": "Weather"}
TO_STAFF = {"columns": ["Airport", "Hour"], "references": "Staff"}


def _flight(*links: dict) -> dict:
    return pick("no-key", "Flight", [], "choose-key", key=["id"], links=list(links))


HOURS = {
    "Weather": _rows(
        "Airport,Day,Hour,Wind",
        96,
        lambda i: (f"p{i // 24}", f"d{i // 12 % 2}", 6 + i % 12, "strong" if i % 5 == 0 else "weak"),
    ),
    "Staff": _rows("Airport,Hour,People", 48, lambda i: (f"p{i // 12}", 6 + i % 12, "many" if i % 3 else "few")),
    "Flight": _rows(
        "id,Airport,Day,Hour,Late",
        96,
        lambda i: (f"f{i}", f"p{i % 4}", f"d{i // 4 % 2}", 6 + i * 5 % 12, "yes" if i % 7 < 2 else "no"),
    ),
}
WEATHER_KEY = pick("no-key", "Weather", [], "choose-key", key=["Airport", "Day", "Hour"], links=[])
HOURS_KEYS = {
    "keys": {"Weather": ["Airport", "Day", "Hour"], "Staff": ["Airport", "Hour"], "Flight": ["id"]},
    "foreign_keys": [{"table": "Flight", **k} for k in (TO_WEATHER, TO_STAFF)],
}


# Each case: the tables, their links (None: no database.json, so no keys are stated either), and the choices asked for, for each answer: a list for the problems, or
# a dict with the ``columns`` too. A fourth part is more of database.json
CASES: dict[str, tuple] = {
    "plain": (PLAIN, [("Sale", "Shop", "Shop")], [[]]),
    "gaps": (
        GAPS,
        GAPS_LINKS,
        [
            [],
            [
                pick("empty-key", "Sale", ["Shop"], "drop-link", references="Shop"),
                pick("unmatched-key", "Sale", ["Shop"], "drop-link", references="Shop"),
            ],
        ],
    ),
    "nokeys": (
        {"Machine": MACHINES, "Reading": READINGS},
        None,
        [
            [],
            [MACHINE],
            [MACHINE, _reading(["Machine"])],
            [MACHINE, _reading(["Machine", "Day"])],
            [MACHINE, _reading(["Machine", "Day"], ["Machine"])],
            [MACHINE, _reading(["Machine", "Day"], links=[])],
            [MACHINE, _reading(["Machine", "Day"], ["Day"])],
            [MACHINE, pick("no-key", "Reading", [], "leave-table-out")],
        ],
    ),
    # Its keys are stated and no link is, as in many SQLite files: the program proposes them, and learning can start without them
    "unlinked": (
        {
            "Machine": MACHINES,
            "Owner": _rows("id,City", 8, lambda i: (f"o{i}", "xy"[i % 2])),
            "Repair": _rows("id,Machine,Owner,Cost", 16, lambda i: (f"r{i}", f"m{i % 6}", f"o{i % 8}", "ab"[i % 2])),
        },
        [],
        [
            [],
            [
                pick(
                    "no-key",
                    "Repair",
                    [],
                    "choose-key",
                    key=["id"],
                    links=[{"columns": [t], "references": t} for t in ("Machine", "Owner")],
                )
            ],
        ],
    ),
    # Two tables with a link that waits, so *Decide…* goes on to the second one
    "waiting": (
        {
            "Machine": MACHINES,
            "Repair": _rows("id,Machine,Cost", 16, lambda i: (f"r{i}", f"m{i % 6}", "ab"[i % 2])),
            "Visit": _rows("id,Machine,Kind", 16, lambda i: (f"v{i}", f"m{i % 6}", "cd"[i % 2])),
        },
        [],
        [
            [],
            [
                pick(
                    "no-key",
                    "Repair",
                    [],
                    "choose-key",
                    key=["id"],
                    links=[{"columns": ["Machine"], "references": "Machine"}],
                )
            ],
        ],
    ),
    # The machine of a repair is in two proposed links, one of them with the day
    "twolinks": (
        {
            "Machine": MACHINES,
            "Reading": READINGS,
            "Repair": _rows("id,Machine,Day,Cost", 24, lambda i: (f"r{i}", f"m{i % 6}", f"d{i % 3}", "ab"[i % 2])),
        },
        None,
        [
            [
                MACHINE,
                _reading(["Machine", "Day"], links=[]),
                pick("no-key", "Repair", [], "choose-key", key=["id"]),
            ]
        ],
    ),
    "alarms": (
        {"Machine": MACHINES, "Reading": READINGS, "Alarm": ALARMS},
        [],
        [[], _alarm(), _alarm(TO_READING), _alarm(TO_READING, key=("id", "Kind")), _alarm(TO_READING, TO_MACHINE)],
        {**ALARM_KEYS, "foreign_keys": [READING_TO_MACHINE, {"table": "Alarm", **TO_READING}]},
    ),
    # The same tables after the user added a copy of the day to the alarms
    "alarms-copy": (
        {
            "Machine": MACHINES,
            "Reading": READINGS,
            "Alarm": [f"{line},{line.split(',')[2] if i else 'Weekday'}" for i, line in enumerate(ALARMS)],
        },
        [],
        [[], _alarm(), _alarm(TO_READING), _alarm(TO_READING, key=("id", "Kind")), _alarm(TO_READING, TO_MACHINE)],
        {**ALARM_KEYS, "foreign_keys": [READING_TO_MACHINE, {"table": "Alarm", **TO_READING}]},
    ),
    # With a machine that has a cell too many
    "alarms-broken": (
        {"Machine": [*MACHINES[:3], "m2,new,extra", *MACHINES[4:]], "Reading": READINGS, "Alarm": ALARMS},
        [],
        [[]],
        {**ALARM_KEYS, "foreign_keys": [READING_TO_MACHINE, {"table": "Alarm", **TO_READING}]},
    ),
    # And after the day and the kind were taken out of them
    "alarms-less": (
        {
            "Machine": MACHINES,
            "Reading": READINGS,
            "Alarm": _rows("id,Machine,Level", 24, lambda i: (f"a{i}", f"m{i % 6}", "xy"[i % 2])),
        },
        [],
        [[], _alarm()],
        {**ALARM_KEYS, "foreign_keys": [READING_TO_MACHINE]},
    ),
    "columns": (
        {"Plane": PLANES, "Flight": FLIGHTS},
        [("Flight", "Plane", "Plane")],
        [
            [],
            _treat("Plane.Maker as leave-out"),
            _treat("Flight.Delay as category"),
            _treat("Flight.From as number"),
            _treat("Flight.Fleet as category"),
            _treat("Flight.Code as category"),
            _treat("Flight.Code as leave-out"),
            _treat("Flight.Crew as number"),
            _treat("Flight.Day as category"),
            _treat("Flight.Day as date"),
            _treat("Plane.Maker as leave-out", "Flight.Delay as leave-out"),
            _treat("Plane.Maker as leave-out", "Flight.Delay as leave-out", "Plane.Size as leave-out"),
            _treat(*(f"{c} as leave-out" for c in ("Plane.Maker", "Flight.Delay", "Plane.Size", "Flight.From"))),
        ],
    ),
    # The weather of an airport on a day at an hour, and its staff at an hour: the hour is part of both keys, and a flight finds both rows with it (#3315)
    "hours": (
        HOURS,
        [],
        [
            [],
            _treat("Weather.Hour as number"),
            _treat("Staff.Hour as number"),
            _treat("Weather.Hour as category"),
            _treat("Weather.Hour as number", "Weather.Airport as category"),
            _treat("Weather.Airport as category"),
            [_flight(TO_WEATHER, TO_STAFF)],
            {"choices": [_flight(TO_WEATHER, TO_STAFF)], **_treat("Weather.Hour as number")},
            [_flight(TO_WEATHER)],
            {"choices": [_flight(TO_WEATHER)], **_treat("Weather.Hour as number")},
            [_flight(TO_STAFF)],
            {"choices": [_flight(TO_STAFF)], **_treat("Flight.Day as category")},
            {"choices": [_flight(TO_STAFF)], **_treat("Weather.Hour as number")},
            [_flight()],
            {"choices": [_flight()], **_treat("Weather.Hour as number")},
            {"choices": [_flight()], **_treat("Weather.Hour as number", "Staff.Hour as number")},
            [WEATHER_KEY],
            {"choices": [WEATHER_KEY], **_treat("Weather.Hour as number")},
            _treat("Staff.Hour as number", "Weather.Wind as number"),
        ],
        HOURS_KEYS,
    ),
    # The same, with an order in database.json that doesn't name the hours
    "hours-order": (
        HOURS,
        [],
        [[], _treat("Weather.Hour as number")],
        {**HOURS_KEYS, "order": ["Flight.Late", "Staff.People", "Weather.Wind"]},
    ),
    # A key with a column that has only one value, and with a date: neither can be learned
    "hours-dates": (
        {
            "Weather": _rows(
                "Airport,Day,Hour,Wind",
                24,
                lambda i: ("p0", f"2024-01-0{1 + i // 12}", 6 + i % 12, "strong" if i % 5 == 0 else "weak"),
            ),
            "Flight": _rows(
                "id,Airport,Day,Hour,Late",
                48,
                lambda i: (f"f{i}", "p0", f"2024-01-0{1 + i % 2}", 6 + i * 5 % 12, "yes" if i % 7 < 2 else "no"),
            ),
        },
        [],
        [[]],
        {
            "keys": {"Weather": ["Airport", "Day", "Hour"], "Flight": ["id"]},
            "foreign_keys": [{"table": "Flight", **TO_WEATHER}],
        },
    ),
    "dates": (
        {
            "Shop": _rows("id,Size,Opened", 6, lambda i: (f"s{i}", "big" if i % 2 else "small", f"20{10 + i}-03-01")),
            "Sale": _rows(
                "id,Shop,Paid,Day",
                60,
                lambda i: (f"c{i}", f"s{i % 6}", "card" if i % 3 else "cash", f"2024-{1 + i // 5:02d}-{1 + i % 5:02d}"),
            ),
        },
        [("Sale", "Shop", "Shop")],
        [[]],
    ),
    "broken": ({"Shop": [*SHOPS[:3], "s2,big,extra", *SHOPS[4:]]}, [], [[]]),
    "empty": ({}, None, [[]]),
}


def _answers(tmp_path: Path) -> dict:
    said = {}
    for name, (tables, links, asked, *more) in CASES.items():
        at = tmp_path / name
        at.mkdir()
        src = folder(at, tables, links=links or [], **(more[0] if more else {}))
        if links is None:
            (src / "database.json").unlink()
        said[name] = {"files": sorted(p.name for p in src.iterdir()), "answers": []}
        for i, choices in enumerate(asked):
            mine = at / "mine.json"
            asked_for = choices if isinstance(choices, dict) else {"choices": choices}
            asked_for = {"choices": [], **asked_for}
            mine.write_text(json.dumps({"v": 1, **asked_for}))
            try:
                check_to_folder(src, at / str(i), mine)
            except DataCheckError as e:
                said[name]["answers"].append({**asked_for, "error": str(e)})
                continue
            check = json.loads((at / str(i) / CHECK_FILE).read_text())
            check["source"] = name
            check["inputs"] = dict.fromkeys(check["inputs"], "")
            left = (at / str(i) / LEFT_OUT_FILE).read_text()
            said[name]["answers"].append({**asked_for, "check": check, "left_out": left})
    return said


def test_the_windows_tests_play_back_what_the_program_says(tmp_path):
    said = _answers(tmp_path)
    if os.environ.get("WRITE_ANSWERS"):
        ANSWERS.parent.mkdir(parents=True, exist_ok=True)
        ANSWERS.write_text(json.dumps(said, indent=1) + "\n", encoding="utf-8")
    assert said == json.loads(ANSWERS.read_text(encoding="utf-8"))


def test_an_hour_in_two_keys_is_learned_in_only_one_place(tmp_path):
    """What the window relies on when a tick moves from one table to the other (#3315)."""
    (tmp_path / "hours").mkdir()
    tables, _, _, more = CASES["hours"]
    src = folder(tmp_path / "hours", tables, **more)
    mine = tmp_path / "mine.json"
    mine.write_text(json.dumps({"v": 1, "choices": [], **_treat("Weather.Hour as number", "Staff.Hour as number")}))
    with pytest.raises(DataCheckError, match="have the same values, because Flight.Hour finds a row in both"):
        check_to_folder(src, tmp_path / "out", mine)


def test_the_cases_have_what_the_windows_tests_need(tmp_path):
    said = _answers(tmp_path)

    def check(name, i=0):
        return said[name]["answers"][i]["check"]

    assert check("plain")["ready"] and check("plain")["links"][0]["above_limit"] == 1
    assert [p["problem"] for p in check("gaps")["problems"]] == ["empty-key", "unmatched-key", "empty-value"]
    assert check("gaps")["who_is_left_out"][0]["columns"][0]["large"]
    assert (
        len(list(csv.DictReader(io.StringIO(said["gaps"]["answers"][0]["left_out"])))) == 6
    )  # three sales, and the line of each
    assert [check("nokeys", i)["ready"] for i in range(8)] == [False] * 3 + [True] * 3 + [False, True]
    assert check("nokeys", 3)["links"][0]["by"] == "proposed"
    assert check("unlinked")["ready"] and [len(k["if_not_a_link"]) for k in check("unlinked")["links"]] == [1, 1]
    assert [k["used"] for k in check("unlinked", 1)["links"]] == [True, True]
    assert [[("also_in" in c) for c in k["if_not_a_link"]] for k in check("twolinks")["links"]] == [
        [True],
        [True, False],
    ]
    learned = [{c["column"] for c in check(name)["columns"] if c["learn"]} for name in ("alarms", "alarms-copy")]
    assert "Day" not in learned[0] | learned[1] and learned[1] - learned[0] == {"Weekday"}
    assert check("alarms-copy")["links"][1]["used"], "the copy is learned, and the link still works"
    assert check("broken")["files_not_read"][0]["line"] == 4
    columns = {c["column"]: c for c in check("columns")["columns"]}
    assert columns["From"]["other"]["different"] == 4 and len(columns["From"]["states"]) == 6
    assert columns["Crew"]["reason"] == "few-numbers" and len(columns["Delay"]["cuts"]) == 2
    assert [columns[c]["reason"] for c in ("Code", "Fleet", "Day")] == ["identifier", "one-value", "date"]
    refused = [a["error"] for a in said["columns"]["answers"] if "error" in a]
    assert len(refused) == 2 and "can't be a number" in refused[0] and "only one value" in refused[1]
    days = [i for i, a in enumerate(said["columns"]["answers"]) if "Day" in str(a.get("columns"))]
    assert [len(check("columns", i)["dates"]) for i in days] == [0, 1]  # as a category, no column of dates is left
    assert [d["column"] for d in check("dates")["dates"]] == ["Opened", "Day"]
