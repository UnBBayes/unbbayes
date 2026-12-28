"""The questions of the tutorial on your own data (#3540), on the real UnBBayes: both pages show what ``ask`` answers. Skips
without ``$MEBN_LEARNING_CLASSPATH``, so it runs in the bridge jar's job."""

import contextlib
import json
import os
import re
import shutil

import pytest
from test_tutorial_own_data import PACKAGE, PAGES, RUN, blocks, commands

from mebn_learning.cli import main

pytestmark = pytest.mark.skipif(
    not os.environ.get("MEBN_LEARNING_CLASSPATH"), reason="needs the Java side ($MEBN_LEARNING_CLASSPATH)"
)


def with_the_arcs(file: str, lines: str) -> str:
    """What step 8 says to do with a copy of the choices: a comma after the last ``]``, then the page's lines before the last ``}``."""
    head, bracket, tail = file.rpartition("]")
    assert bracket and tail.strip() == "}"
    return f"{head}],\n{lines}}}\n"


def test_the_second_model_and_the_answers(tmp_path, monkeypatch, capfd):
    """The page's commands from step 5 on, one after the other as a reader does them: learning, what goes with it, and the
    questions to the first model."""
    monkeypatch.setenv("UNBBAYES_CONFIG_DIR", str(tmp_path / "settings"))
    shutil.copytree(PACKAGE / "examples" / "flights", tmp_path / "examples" / "flights")
    shutil.copy(PACKAGE / "examples" / "flights-choices.json", tmp_path / "examples")
    pages = [p.read_text(encoding="utf-8") for p in PAGES.values()]
    file = (tmp_path / "examples" / "flights-choices.json").read_text(encoding="utf-8")
    mine = with_the_arcs(file, blocks(pages[0], "json", "arcs")[0])
    before, after = json.loads(file), json.loads(mine)
    assert len(after.pop("arcs")) == 2 and after == before
    (tmp_path / "my-choices.json").write_text(mine, encoding="utf-8")
    (tmp_path / "rain.json").write_text(blocks(pages[0], "json", "rain.json")[0], encoding="utf-8")
    report = tmp_path / "flights-model" / "report.md"

    def printed(command: str) -> str:
        capfd.readouterr()
        assert main(command.removeprefix(RUN).split()) == 0
        return capfd.readouterr().out

    with contextlib.chdir(tmp_path):
        first, estimate, again, second_model = commands("learn-data")
        assert "--estimate-only" in estimate and "--continue" in again
        learned = [printed(first)]
        was = report.read_bytes()
        assert printed(estimate).endswith("Nothing was learned or written.\n")
        assert printed(again).endswith(blocks(pages[0], "text", "Last lines")[0]) and report.read_bytes() == was
        learned.append(printed(second_model))
        asked = {c: printed(c) for c in commands("ask")}
    answers = [out for c, out in asked.items() if "--list" not in c]
    # the row and the number that the page puts into rain.json are those of the list
    known = json.loads((tmp_path / "known.json").read_text(encoding="utf-8"))
    rain = next(k for k in known["known"] if k["node"] == "weather.precip")
    changed = json.loads((tmp_path / "rain.json").read_text(encoding="utf-8"))
    assert changed == [{"node": "weather.precip", "row": rain["row"], "state_number": 1}] and rain["state_number"] == 0
    assert known["columns"]["weather.precip"]["states"] == [rain["state"], "over 0"] == ["up to 0", "over 0"]
    assert (tmp_path / "flights-model" / "learned" / "learned.owl").is_file()
    second = (tmp_path / "flights-model-2" / "report.md").read_text(encoding="utf-8").splitlines()
    assert any(line.startswith("| flights.hour | Not clear |") for line in second)
    assert any(line.startswith("| weather.wind_speed → flights.hour,") for line in second)
    for page in pages:
        shown = blocks(page, "text", "Last lines")
        assert len(shown) == len(learned) == 2 and all(o.endswith(s) for o, s in zip(learned, shown, strict=True))
        assert re.findall(r"^> (.+)$", page, re.MULTILINE)[2] in second
        assert blocks(page, "text", "Answer") == answers
