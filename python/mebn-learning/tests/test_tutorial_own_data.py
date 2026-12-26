"""The tutorial on learning from your own data (#3540): its commands run, and both pages show what they give.

The commands and the outputs are read from the pages, so a page can't show one that was never run. After a change to what
``check-data`` prints, the failure shows which part of the page is out of date."""

import contextlib
import csv
import io
import json
import re
import runpy
import shutil
from collections import Counter
from pathlib import Path

import pytest
from test_learn_data import exported

from mebn_learning import learndata
from mebn_learning.cli import main

PACKAGE = Path(__file__).parents[1]
DOCS = PACKAGE.parents[1] / "docs"
PAGES = {"en": DOCS / "tutorials" / "mebn-learning-own-data.md", "pt": DOCS / "pt" / "mebn-learning-seus-dados.md"}
THOUSANDS = {"en": ",", "pt": "."}
BLOCK = re.compile(r"^```(\w+)([^\n]*)\n(.*?)^```$", re.MULTILINE | re.DOTALL)
RUN = "uv run mebn-learning "
FROM_REPORT = "<!-- from import-report.md -->\n\n"


def blocks(page: str, language: str, title: str = "") -> list[str]:
    return [body for name, rest, body in BLOCK.findall(page) if name == language and title in rest]


def commands(name: str) -> list[str]:
    every = blocks(PAGES["en"].read_text(encoding="utf-8"), "sh")
    assert all(c.startswith(RUN) for c in every)
    return [c for c in every if c.removeprefix(RUN).split()[0] == name]


@pytest.fixture(params=PAGES)
def page(request) -> str:
    return PAGES[request.param].read_text(encoding="utf-8")


@pytest.fixture(scope="module")
def reader(tmp_path_factory):
    """A folder with the example's files, where the English page's commands ran in order; and what each one gave: its exit
    code and everything it printed."""
    folder, done = tmp_path_factory.mktemp("reader"), []
    shutil.copytree(PACKAGE / "examples" / "flights", folder / "examples" / "flights")
    shutil.copy(PACKAGE / "examples" / "flights-choices.json", folder / "examples")
    with contextlib.chdir(folder):
        for command in commands("check-data"):
            printed = io.StringIO()
            with contextlib.redirect_stdout(printed), contextlib.redirect_stderr(printed):
                code = main(command.removeprefix(RUN).split())
            done.append((code, printed.getvalue()))
    return folder, done


def test_both_pages_have_the_same_commands_outputs_and_files():
    en, pt = (BLOCK.findall(p.read_text(encoding="utf-8")) for p in PAGES.values())
    assert en == pt


def test_the_first_check_stops_and_the_second_is_ready(reader):
    assert [code for code, _ in reader[1]] == [2, 0]


def test_the_outputs_are_what_the_commands_print(page, reader):
    assert blocks(page, "text", "Output") == [printed for _, printed in reader[1]]


def test_the_choices_shown_are_the_file(page):
    shown = blocks(page, "json", "flights-choices.json")
    assert shown == [(PACKAGE / "examples" / "flights-choices.json").read_text(encoding="utf-8")]


def test_what_is_quoted_from_the_report_is_in_it(page, reader):
    report = (reader[0] / "flights-check" / "import-report.md").read_text(encoding="utf-8").splitlines()
    quoted = [part.partition("\n\n")[0].splitlines() for part in page.split(FROM_REPORT)[1:]]
    assert len(quoted) == 3 and [line for part in quoted for line in part if line not in report] == []


@pytest.mark.parametrize("language", PAGES)
def test_the_counts_in_the_text(language, reader):
    """The sentences' own numbers, which no output has in the same form."""
    page = PAGES[language].read_text(encoding="utf-8")
    check = json.loads((reader[0] / "flights-check" / "check.json").read_text(encoding="utf-8"))
    flights = next(t for t in check["tables"] if t["table"] == "flights")
    late = next(c for c in check["columns"] if (c["table"], c["column"]) == ("flights", "late"))
    assert late["empty"] == 97 and " 97 " in page
    for count in (flights["left_out"], flights["rows"]):
        assert f"{count:,}".replace(",", THOUSANDS[language]) in page
    header, *rows = (reader[0] / "examples" / "flights" / "flights.csv").read_text(encoding="utf-8").splitlines()
    carrier, key = header.split(",").index("carrier"), header.split(",").index("id")
    envoy = {r.split(",")[key] for r in rows if r.split(",")[carrier] == "MQ"}
    out = {
        r.split(",")[2] for r in (reader[0] / "flights-check" / "left-out.csv").read_text(encoding="utf-8").splitlines()
    }
    assert (len(envoy), len(envoy - out)) == (519, 18) and re.search(r"\b519\b.*\b18\b", page)


def test_the_flights_can_be_kept_without_the_link_to_the_planes(page, reader):
    """The one choice that the page offers instead: it keeps every flight but those without weather."""
    folder = reader[0]
    choices = json.loads((folder / "examples" / "flights-choices.json").read_text(encoding="utf-8"))
    choices["choices"].append(json.loads(next(b for b in blocks(page, "json") if "drop-link" in b)))
    (folder / "kept.json").write_text(json.dumps(choices), encoding="utf-8")
    with contextlib.redirect_stdout(io.StringIO()):
        assert (
            main(
                [
                    "check-data",
                    str(folder / "examples/flights"),
                    str(folder / "k"),
                    "--choices",
                    str(folder / "kept.json"),
                ]
            )
            == 0
        )
    check = json.loads((folder / "k" / "check.json").read_text(encoding="utf-8"))
    assert next(t["left_out"] for t in check["tables"] if t["table"] == "flights") == 33


def test_what_becomes_of_a_proposed_link(reader):
    """What the page says to do with ``choices.json``: accept the keys, then keep one link and delete the other."""
    folder, tables = reader[0], str(reader[0] / "examples" / "flights")

    def check(run: str, *more: str) -> Path:
        with contextlib.redirect_stdout(io.StringIO()), contextlib.redirect_stderr(io.StringIO()):
            main(["check-data", tables, str(folder / run), *more])
        return folder / run

    def learned(run: str, choices: dict) -> dict:
        (folder / f"{run}.json").write_text(json.dumps(choices), encoding="utf-8")
        report = json.loads((check(run, "--choices", str(folder / f"{run}.json")) / "check.json").read_text("utf-8"))
        return {c["column"]: c["learn"] for c in report["columns"] if c["table"] == "flights"}

    choices = json.loads((check("first") / "choices.json").read_text(encoding="utf-8"))
    for entry in choices["choices"]:
        if entry.get("by") == "proposed":
            del entry["by"]
    flights = next(e for e in choices["choices"] if e["table"] == "flights" and "links" in e)
    links = flights.pop("links")
    undecided = learned("undecided", choices)
    assert not undecided["tailnum"] and not undecided["origin"]
    flights["links"] = [k for k in links if k["references"] == "weather"]
    assert (len(links), len(flights["links"])) == (2, 1)
    decided = learned("decided", choices)
    assert decided["tailnum"] and not decided["origin"]


@pytest.fixture(scope="module")
def learned(reader, tmp_path_factory):
    """The page's ``learn-data``, with the usual stand-in for the Java side: the folder, and what it printed."""
    folder = reader[0]
    command = commands("learn-data")[0]
    printed = io.StringIO()
    with pytest.MonkeyPatch.context() as patch, contextlib.chdir(folder):
        patch.setenv("UNBBAYES_CONFIG_DIR", str(tmp_path_factory.mktemp("settings")))
        patch.setattr(learndata, "java_runner", lambda *a: exported)
        with contextlib.redirect_stdout(printed), contextlib.redirect_stderr(printed):
            assert main(command.removeprefix(RUN).split()) == 0
    return folder / "flights-model", printed.getvalue()


def test_the_learning_ends_as_shown(page, learned):
    shown = blocks(page, "text", "Last lines")[0]
    assert learned[1].endswith(shown)


def test_what_is_quoted_from_the_learning_report_is_in_it(page, learned):
    report = (learned[0] / "report.md").read_text(encoding="utf-8").splitlines()
    quoted = [part.partition("\n\n")[0].splitlines() for part in page.split("<!-- from report.md -->\n\n")[1:]]
    assert len(quoted) == 4 and [line for part in quoted for line in part if line not in report] == []
    said = re.findall(r"^> (.+)$", page, re.MULTILINE)
    assert len(said) == 3 and [line for line in said[:2] if line not in report and f"# {line}" not in report] == []


def test_the_late_flights_in_the_text(page, learned):
    """56 of the 188 flights ranked highest were late, 132 weren't, and about 42 would be by chance."""
    columns = json.loads((learned[0] / "report.json").read_text(encoding="utf-8"))["columns"]
    late = next(c for c in columns if c["column"] == "flights.late")
    yes = next(p for p in late["picks"] if p["value"] == "yes")
    assert (yes["rows"], yes["found"], round(yes["at_random"])) == (188, 56, 42)
    assert all(re.search(rf"\b{n}\b", page) for n in (188, 56, 42, 188 - 56))


WINDOW = {
    "en": DOCS / "tutorials" / "mebn-learning-own-data-window.md",
    "pt": DOCS / "pt" / "mebn-learning-seus-dados-na-janela.md",
}
LABELS = {
    "en": {"better": "Better", "not-clear": "Not clear"},
    "pt": {"better": "Melhor", "not-clear": "Incerto"},
}


@pytest.mark.parametrize("language", WINDOW)
def test_the_page_of_the_window_leaves_out_the_same_columns(language):
    rows = re.findall(r"^\| (\w+) \| (`[^|]+`) \|", WINDOW[language].read_text(encoding="utf-8"), re.MULTILINE)
    shown = {f"{table}.{column}" for table, columns in rows for column in re.findall(r"`(\w+)`", columns)}
    file = json.loads((PACKAGE / "examples" / "flights-choices.json").read_text(encoding="utf-8"))
    assert shown == {f"{c['table']}.{c['column']}" for c in file["columns"]} and len(shown) == 16


@pytest.mark.parametrize("language", WINDOW)
def test_the_numbers_on_the_page_of_the_window(language, learned):
    """The window (#3025) runs the same program with the same choices, so its page must have this run's numbers."""
    page = WINDOW[language].read_text(encoding="utf-8")
    report = json.loads((learned[0] / "report.json").read_text(encoding="utf-8"))
    to, of = ("to", "of") if language == "en" else ("a", "de")

    def two(x: float) -> str:
        shown = f"{x:.2f}".replace("-", "−")
        return shown if language == "en" else shown.replace(".", ",")

    tested = [c for c in report["columns"] if c["label"] != "untested"]
    lines = []
    for c in tested:
        gain, low, high = (two(c["given_all"][k]) for k in ("mean", "low", "high"))
        name = c["column"].removeprefix("flights.")
        lines.append(f"| {name} | {LABELS[language][c['label']]} | {gain} ({low} {to} {high}) |")
    assert len(lines) == 5 and [line for line in lines if line not in page] == []
    found = {(a["parent"], a["child"]): a["found"] for a in report["arcs"]}
    for parent, child in (("planes.model", "carrier"), ("flights.hour", "late"), ("weather.precip", "late")):
        row = next(x for x in page.splitlines() if x.startswith(f"| {parent.partition('.')[2]} → {child} |"))
        assert f"| {found[parent, 'flights.' + child]} {of} 20 |" in row
    counts = [f"{n:,}".replace(",", THOUSANDS[language]) for n in (1061, 6736)]
    # 188, 56, 42 and 1,061 come from the same run in the tests above
    assert len(found) == 33 and all(re.search(rf"\b{n}\b", page) for n in (*counts, 188, 56, 42, 33))


# --- part 7 of the window's page: the towns -------------------------------------------------------------------------


@pytest.fixture(scope="module")
def towns(tmp_path_factory):
    """The towns, learned with the most common value of the houses' paint and without it: the report and the table of the style."""
    folder, found = tmp_path_factory.mktemp("towns"), {}
    with pytest.MonkeyPatch.context() as patch:
        patch.setenv("UNBBAYES_CONFIG_DIR", str(folder / "settings"))
        for on in (True, False):
            run, examples = folder / f"run-{on}", PACKAGE / "examples"
            assert (
                learndata.run(examples / "towns", run, examples / "towns-choices.json", runner=exported, most_common=on)
                == 0
            )
            theory = json.loads((run / "learned" / "theory.json").read_text(encoding="utf-8"))
            report = json.loads((run / "report.json").read_text(encoding="utf-8"))
            found[on] = report, theory["families"]["town.style"]["map"]
    return found


def test_the_towns_are_what_their_script_makes():
    make = runpy.run_path(str(PACKAGE / "examples" / "make_towns.py"))["tables"]()
    for name, rows in make.items():
        with (PACKAGE / "examples" / "towns" / f"{name}.csv").open(encoding="utf-8", newline="") as f:
            assert list(csv.DictReader(f)) == rows


@pytest.mark.parametrize("language", WINDOW)
def test_the_numbers_of_the_towns(language, towns):
    page = WINDOW[language].read_text(encoding="utf-8")
    part = page[page.index("\n## 7. ") : page.index("\n## ", page.index("\n## 7. ") + 4)]
    (_, most), (_, some) = towns[True], towns[False]
    assert most["features"][1]["agg"] == ["MODE"] and some["features"][1]["agg"] == ["ANY", 0]  # blue comes first
    cold = [r["probabilities"] for r in most["rows"][:4]]
    gains = [
        next(c["given_all"]["mean"] for c in towns[on][0]["columns"] if c["column"] == "town.style")
        for on in (True, False)
    ]
    assert (f"{cold[1][1]:.0%}", f"{cold[3][0]:.0%}", most["rows"][3]["cases"]) == ("94%", "33%", 0)
    assert (f"{cold[0][0]:.1%}", f"{some['rows'][1]['probabilities'][0]:.0%}") == ("99.8%", "69%")
    assert [f"{g:.2f}" for g in gains] == ["0.83", "0.44"]
    for said in ("94%", "33%", "99.8%", "69%", "0.83", "0.44"):
        assert (said if language == "en" else said.replace(".", ",")) in part
    house = runpy.run_path(str(PACKAGE / "examples" / "make_towns.py"))["tables"]()["house"]
    assert Counter(r["paint"] for r in house if r["town"] == "t12") == {"blue": 3, "white": 3, "red": 1}
