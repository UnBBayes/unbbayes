"""``mebn-learning query`` and ``export`` on the built bridge jar: findings the engine's floats can't hold, and no path in the output (#2712).

It skips without ``$MEBN_LEARNING_CLASSPATH``, so it runs in the bridge jar's job, on the jar just built. The jar of the first 0.2.0 candidate
answered both questions with ``[0, 0]``, ``built: true`` and exit 0.
"""

import json
import os
import zipfile
from pathlib import Path

import pytest

from mebn_learning import cli

pytestmark = pytest.mark.skipif(
    not os.environ.get("MEBN_LEARNING_CLASSPATH"), reason="needs the Java side ($MEBN_LEARNING_CLASSPATH)"
)

THEORY = (
    Path(__file__).resolve().parents[3]
    / "modules/unbbayes.learning.mebn/src/test/resources/improbable-findings/theory.json"
)


def ask(tmp_path: Path, readings: list[int], node: str = "Wet", observed: str = "Reading") -> tuple[int, Path]:
    """The state of the site's ``node``, given what its sensors read. One sensor per reading."""
    sensors = [f"n{i}" for i in range(len(readings))]
    findings = tmp_path / "findings.json"
    findings.write_text(
        json.dumps(
            {
                "entities": {"Site": ["site"], "Sensor": sensors},
                "relations": {"at": [[s, "site"] for s in sensors]},
                "subclasses": {},
                "states": {"order": [observed], "values": {observed: readings}},
            }
        )
    )
    model, out = tmp_path / "sites.ubf", tmp_path / "posteriors.json"
    assert cli.main(["export", str(THEORY), str(model)]) == 0
    question = ["--node", node, "--entity", "site", "--observe", observed, "--out", str(out)]
    return cli.main(["query", str(model), str(findings), *question]), out


def core_repeats_the_calculation():
    """Whether the core under test has the repair of #2923, by a class that came with it: the bridge is built on the core that the module pins."""
    name = "unbbayes/prs/bn/ImpossibleEvidenceException.class"
    for entry in map(Path, os.environ["MEBN_LEARNING_CLASSPATH"].split(os.pathsep)):
        if (entry / name).is_file():  # a folder of classes, as in docs/export-mtheory.md
            return True
        if entry.is_file():
            with zipfile.ZipFile(entry) as jar:
                if name in jar.namelist():
                    return True
    return False


@pytest.mark.parametrize("n", [60, 400])
def test_findings_too_improbable_for_floats_are_answered(tmp_path, n):
    code, out = ask(tmp_path, [0] * n + [1] * (n + 1))  # from n = 165 one state leaves a double's range on the way
    assert code == 0
    dry, wet = 0.75 * 0.89, 0.25 * 0.01  # the pairs cancel; one reading of 1 is left
    answer = json.loads(out.read_text())["queries"][0]
    assert answer["probabilities"] == pytest.approx([dry / (dry + wet), wet / (dry + wet)], abs=1e-6)
    # the output says which pass answered: from core 4.51.1 on, the core itself gets this right (#2923), without the second pass
    assert any("in double precision" in w for w in answer["warnings"]) != core_repeats_the_calculation()


@pytest.mark.parametrize("n", [50, 200])  # at 50 the first candidate answered [0.667, 0, 0.333]
def test_no_state_of_three_is_lost(tmp_path, n):
    """A lost state is easy to miss here: the other two still sum to one. All pairs cancel, so the prior is the answer."""
    code, out = ask(tmp_path, [0] * n + [1] * n, "Soil", "Probe")
    assert code == 0
    assert json.loads(out.read_text())["queries"][0]["probabilities"] == pytest.approx([0.5, 0.25, 0.25], abs=1e-4)


def test_impossible_findings_are_an_error_not_zeros(tmp_path, capfd):
    code, out = ask(tmp_path, [1, 3])
    assert code == 1
    assert "probability zero" in capfd.readouterr().err
    assert not out.exists()


def test_an_export_holds_no_path_of_this_computer(tmp_path):
    ask(tmp_path, [1])
    assert sorted(p.name for p in tmp_path.glob("sites.*")) == ["sites.owl", "sites.ubf"]
    for p in tmp_path.glob("sites.*"):
        text = p.read_text(encoding="utf-8")
        assert str(Path.home()) not in text and str(tmp_path) not in text
