"""The answers of ``describe`` that the tests of UnBBayes' window play back (#3024) are what the program says today.

After a change of them that is meant, write them again and run the plug-in's tests:
``WRITE_ANSWERS=1 uv run pytest tests/test_window_descriptions.py``
"""

from __future__ import annotations

import json
import os
from pathlib import Path

from mebn_learning import describe

REPO = Path(__file__).resolve().parents[3]
VI = REPO / "examples" / "mebn" / "VehicleIdentification" / "VehicleIdentification.ubf"
VI_60 = REPO / "modules" / "unbbayes.learning.mebn" / "samples" / "vehicle-identification-60.population.json"
ANSWERS = (
    REPO / "modules" / "unbbayes.learning.mebn" / "src/test/resources/unbbayes/learning/mebn/gui" / "describe.json"
)


def _populations() -> dict[str, dict]:
    all_of_it = json.loads(VI_60.read_text(encoding="utf-8"))
    entities, relations = all_of_it["entities"], all_of_it["relations"]
    objects = set(entities["Object"])
    location = next(r for r in relations if r["node"] == "Location")
    return {
        "p60": all_of_it,
        "VehicleIdentification.population": all_of_it,  # the name that is proposed when it is beside the model
        "no-links": {"entities": entities, "relations": []},
        "one-link-missing": {"entities": entities, "relations": [r for r in relations if r is not location]},
        "no-objects": {
            "entities": {**entities, "Object": []},
            "relations": [r for r in relations if not objects & {*r["args"], r["value"]}],
        },
        "nothing": {"entities": {"Region": []}},
        "wrong-type": {"entities": {"Planet": ["mars"]}},
    }


def _said(tmp_path: Path, mtheory: Path, population: Path | None) -> dict:
    try:
        return {"described": describe.describe(mtheory, population)}
    except describe.InputError as e:
        return {"error": str(e).replace(f"{tmp_path}{os.sep}", "")}


def _answers(tmp_path: Path) -> dict[str, dict]:
    broken = tmp_path / "Broken.ubf"
    broken.write_text("no model", encoding="utf-8")
    said = {"Broken": _said(tmp_path, broken, None), VI.stem: _said(tmp_path, VI, None)}
    for name, doc in _populations().items():
        p = tmp_path / f"{name}.json"
        p.write_text(json.dumps(doc), encoding="utf-8")
        said[f"{VI.stem} {name}"] = _said(tmp_path, VI, p)
    return said


def test_the_windows_tests_play_back_what_the_program_says(tmp_path):
    said = _answers(tmp_path)
    if os.environ.get("WRITE_ANSWERS"):
        ANSWERS.write_text(json.dumps(said, indent=1) + "\n", encoding="utf-8")
    assert said == json.loads(ANSWERS.read_text(encoding="utf-8"))


def test_the_cases_have_what_the_windows_tests_need(tmp_path):
    said = _answers(tmp_path)

    def of(name):
        return said[f"{VI.stem} {name}"]["described"]

    assert (of("p60")["learnable"], of("p60")["arcs"], len(of("no-links")["not_given"])) == (6, 8, 3)
    assert of("one-link-missing")["partly_given"] and of("no-objects")["no_values"]
    assert of("nothing")["attributes"] == []
    assert "Planet" in said[f"{VI.stem} wrong-type"]["error"] and "error" in said["Broken"]
