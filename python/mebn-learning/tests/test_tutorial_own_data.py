"""The tutorial on learning from your own data (#3540): its commands run, and both pages show what they give.

The commands and the outputs are read from the pages, so a page can't show one that was never run. After a change to what
``check-data`` prints, the failure shows which part of the page is out of date."""

import contextlib
import io
import json
import re
import shutil
from pathlib import Path

import pytest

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
        for command in blocks(PAGES["en"].read_text(encoding="utf-8"), "sh"):
            assert command.startswith(RUN), command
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
    choices["choices"].append(json.loads(blocks(page, "json")[-1]))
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
