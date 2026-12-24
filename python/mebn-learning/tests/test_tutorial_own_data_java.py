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


def test_the_second_model_and_the_answers(tmp_path, monkeypatch, capfd):
    """The page's learnings, one after the other as a reader does them, and its questions to the first model."""
    monkeypatch.setenv("UNBBAYES_CONFIG_DIR", str(tmp_path / "settings"))
    shutil.copytree(PACKAGE / "examples" / "flights", tmp_path / "examples" / "flights")
    shutil.copy(PACKAGE / "examples" / "flights-choices.json", tmp_path / "examples")
    pages = [p.read_text(encoding="utf-8") for p in PAGES.values()]
    choices = json.loads((tmp_path / "examples" / "flights-choices.json").read_text(encoding="utf-8"))
    choices |= json.loads(blocks(pages[0], "json", "arcs")[0])
    (tmp_path / "my-choices.json").write_text(json.dumps(choices), encoding="utf-8")

    def printed(command: str) -> str:
        capfd.readouterr()
        assert main(command.removeprefix(RUN).split()) == 0
        return capfd.readouterr().out

    with contextlib.chdir(tmp_path):
        learned = [printed(c) for c in commands("learn-data")]
        answers = [printed(c) for c in commands("ask")]
    assert (tmp_path / "flights-model" / "learned" / "learned.owl").is_file()
    second = (tmp_path / "flights-model-2" / "report.md").read_text(encoding="utf-8").splitlines()
    assert any(line.startswith("| flights.hour | Not clear |") for line in second)
    assert any(line.startswith("| weather.wind_speed → flights.hour,") for line in second)
    for page in pages:
        shown = blocks(page, "text", "Last lines")
        assert len(shown) == len(learned) == 2 and all(o.endswith(s) for o, s in zip(learned, shown, strict=True))
        assert re.findall(r"^> (.+)$", page, re.MULTILINE)[2] in second
        assert blocks(page, "text", "Answer") == answers
