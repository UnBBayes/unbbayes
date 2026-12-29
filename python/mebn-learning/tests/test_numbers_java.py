"""#3398 end to end: ``learn-data`` saves a column of numbers as a number, and a number as a finding gives the answer of its group.

It skips without ``$MEBN_LEARNING_CLASSPATH``, so it runs in the bridge jar's job. The exporter itself is tested in Java (NumberNodesTest)."""

from __future__ import annotations

import json
import os

import numpy as np
import pytest

from mebn_learning import cli, mtheory

pytestmark = pytest.mark.skipif(
    not os.environ.get("MEBN_LEARNING_CLASSPATH"), reason="needs the Java side ($MEBN_LEARNING_CLASSPATH)"
)


def _tables(folder, rows=240):
    """The rent grows with the size. Every tenth row has no year."""
    rng = np.random.default_rng(3398)
    size = np.round(rng.uniform(20, 180, rows), 5)
    lines = [
        f"{i},{x:.5f},{'high' if x + rng.normal(0, 15) > 100 else 'low'},{'' if i % 10 == 0 else 1950 + i % 70}"
        for i, x in enumerate(size)
    ]
    folder.mkdir()
    (folder / "Flat.csv").write_text("\n".join(["id,Size,Rent,Year", *lines]) + "\n")
    (folder / "database.json").write_text(json.dumps({"tables": {"Flat": {"primary_key": ["id"]}}}))


def _ask(tmp_path, model, observed):
    findings = {"entities": {"Flat": ["f0"]}, "relations": {}, "subclasses": {}, "states": {"values": {}}} | observed
    (tmp_path / "findings.json").write_text(json.dumps(findings))
    out = tmp_path / "answer.json"
    argv = ["query", str(model / "learned.ubf"), str(tmp_path / "findings.json"), "--node", "Flat.Rent"]
    argv += ["--entity", "f0", "--observe", "Flat.Size", "--mapping", str(model / "mapping.json"), "--out", str(out)]
    assert cli.main(argv) == 0
    return json.loads(out.read_text())["queries"][0]


def test_a_number_as_a_finding_gives_the_answer_of_its_group(tmp_path):
    _tables(tmp_path / "mine")
    run = tmp_path / "run"
    assert cli.main(["learn-data", str(tmp_path / "mine"), str(run)]) == 0
    model = run / "learned"
    report = json.loads((model / "export-report.json").read_text())
    assert report["numbers"] == {"Flat.Size": {"number": "Flat__Size", "group": "Flat__Size_group"}}
    assert "empty cells or a cut that is infinite: Flat.Year." in " ".join(report["notes"])
    number = json.loads((model / "mapping.json").read_text())["attributes"]["Flat.Size"]["number"]
    assert number == {"group": "Flat__Size_group", "whole": False}

    facts = json.loads((run / "check/data/groups.json").read_text())["Flat.Size"]
    low, high = facts["cuts"]
    answers = []
    for group, numbers in enumerate(([low, -5], [low + 1, high], [high + 1, facts["largest"] * 10])):
        want = _ask(tmp_path, model, {"states": {"values": {"Flat.Size": [group]}}})
        assert sorted(want["values"]) == ["high", "low"]
        for x in numbers:
            got = _ask(tmp_path, model, {"states": {"values": {"Flat.Size": [None]}}, "numbers": {"Flat.Size": [x]}})
            assert got["probabilities"] == pytest.approx(want["probabilities"], abs=1e-6), x
        answers.append(want["probabilities"][want["values"].index("high")])
    assert answers[0] < 0.3 and answers[2] > 0.7


def test_only_a_data_folder_of_check_data_has_numbers(tmp_path):
    (tmp_path / "labels.json").write_text("{}")
    args = (tmp_path / "theory.json", tmp_path / "m.ubf", None, None, None, tmp_path, tmp_path / "mapping.json")
    assert "--numbers" not in mtheory.export_args(*args)
    (tmp_path / "groups.json").write_text("{}")
    assert mtheory.export_args(*args)[-2:] == ["--numbers", str(tmp_path / "groups.json")]
