"""The answers of ``check-data`` that the tests of UnBBayes' window play back (#3019) are what the program says today.

After a change of ``check.json`` that is meant, write them again and run the plug-in's tests:
``WRITE_ANSWERS=1 uv run pytest tests/test_window_answers.py``
"""

import csv
import io
import json
import os
from pathlib import Path

from test_owndata import folder, pick

from mebn_learning.owndata import CHECK_FILE, LEFT_OUT_FILE, check_to_folder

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


# Each case: the tables, their links (None: no database.json, so no keys are stated either), and the choices asked for, one list for each answer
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
    "broken": ({"Shop": [*SHOPS[:3], "s2,big,extra", *SHOPS[4:]]}, [], [[]]),
    "empty": ({}, None, [[]]),
}


def _answers(tmp_path: Path) -> dict:
    said = {}
    for name, (tables, links, asked) in CASES.items():
        at = tmp_path / name
        at.mkdir()
        src = folder(at, tables, links=links or [])
        if links is None:
            (src / "database.json").unlink()
        said[name] = {"files": sorted(p.name for p in src.iterdir()), "answers": []}
        for i, choices in enumerate(asked):
            mine = at / "mine.json"
            mine.write_text(json.dumps({"v": 1, "choices": choices}))
            check_to_folder(src, at / str(i), mine)
            check = json.loads((at / str(i) / CHECK_FILE).read_text())
            check["source"] = name
            check["inputs"] = dict.fromkeys(check["inputs"], "")
            left = (at / str(i) / LEFT_OUT_FILE).read_text()
            said[name]["answers"].append({"choices": choices, "check": check, "left_out": left})
    return said


def test_the_windows_tests_play_back_what_the_program_says(tmp_path):
    said = _answers(tmp_path)
    if os.environ.get("WRITE_ANSWERS"):
        ANSWERS.parent.mkdir(parents=True, exist_ok=True)
        ANSWERS.write_text(json.dumps(said, indent=1) + "\n", encoding="utf-8")
    assert said == json.loads(ANSWERS.read_text(encoding="utf-8"))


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
    assert check("broken")["files_not_read"][0]["line"] == 4
