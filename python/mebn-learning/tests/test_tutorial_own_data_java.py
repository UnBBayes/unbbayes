"""The questions of the tutorial on your own data (#3540), on the real UnBBayes: both pages show what ``ask`` answers. Skips
without ``$MEBN_LEARNING_CLASSPATH``, so it runs in the bridge jar's job."""

import contextlib
import os
import shutil

import pytest
from test_tutorial_own_data import PACKAGE, PAGES, RUN, blocks, commands

from mebn_learning.cli import main

pytestmark = pytest.mark.skipif(
    not os.environ.get("MEBN_LEARNING_CLASSPATH"), reason="needs the Java side ($MEBN_LEARNING_CLASSPATH)"
)


def test_the_answers_are_what_unbbayes_calculates(tmp_path, monkeypatch, capfd):
    monkeypatch.setenv("UNBBAYES_CONFIG_DIR", str(tmp_path / "settings"))
    shutil.copytree(PACKAGE / "examples" / "flights", tmp_path / "examples" / "flights")
    shutil.copy(PACKAGE / "examples" / "flights-choices.json", tmp_path / "examples")
    answers = []
    with contextlib.chdir(tmp_path):
        for command in commands("learn-data") + commands("ask"):
            capfd.readouterr()
            assert main(command.removeprefix(RUN).split()) == 0
            answers.append(capfd.readouterr().out)
        assert (tmp_path / "flights-model" / "learned" / "learned.owl").is_file()
    for page in PAGES.values():
        assert blocks(page.read_text(encoding="utf-8"), "text", "Answer") == answers[1:]
