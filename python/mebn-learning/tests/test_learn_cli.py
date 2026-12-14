"""Learning, the report and the command line, on the bundled example and on small generated data."""

import json
from pathlib import Path

import pytest

from mebn_learning.cli import main
from mebn_learning.dataio import read_dataset, read_truth
from mebn_learning.learn import learn_theory
from mebn_learning.report import render_report

EXAMPLE = Path(__file__).resolve().parent.parent / "examples" / "example"


@pytest.fixture(scope="module")
def example_theory():
    """The theory learned from the bundled example, computed once for the module."""
    schema, order, skel, values = read_dataset(EXAMPLE)
    return learn_theory(schema, order, skel, values)


def _planted_slots(folder):
    schema, *_ = read_dataset(folder)
    truth = read_truth(folder, schema)
    return {
        (c, f.slot.attr, tuple((s.fk, s.fwd) for s in f.slot.path))
        for c, fam in truth.families.items()
        for f in fam.features
    }


def test_learn_recovers_the_planted_arcs_of_the_example(example_theory):
    theory = example_theory
    prob = {
        (c, a["attr"], tuple((s["fk"], s["fwd"]) for s in a["path"])): a["probability"]
        for c, fam in theory["families"].items()
        for a in fam["arcs"]
    }
    planted = _planted_slots(EXAMPLE)
    assert planted
    found = [p for p in planted if prob.get(p, 0.0) > 0.5]
    # A regression threshold for this one example (12 of 22 planted arcs found when it was made), not a
    # result: recall on small data is partial because weak planted tables are not detectable.
    assert len(found) >= 0.45 * len(planted), (len(found), len(planted))
    # arcs that are not planted stay improbable (none above 0.5 when the example was made)
    false = [k for k, v in prob.items() if k not in planted and v > 0.5]
    assert len(false) <= 0.2 * len(prob)


def test_every_arc_has_a_probability_and_a_source(example_theory):
    theory = example_theory
    for fam in theory["families"].values():
        for a in fam["arcs"]:
            assert 0.0 <= a["probability"] <= 1.0 and a["source"] == "data"
        # the fitted table's rows are distributions
        assert all(abs(sum(row) - 1) < 1e-9 for row in fam["map"]["table"])


def test_first_template_has_no_arcs_and_a_marginal(example_theory):
    order = example_theory["schema"]["order"]
    fam = example_theory["families"][order[0]]
    assert fam["arcs"] == [] and len(fam["map"]["table"]) == 1


def test_report_lists_every_arc(example_theory):
    theory = example_theory
    md = render_report(theory)
    n_arcs = sum(len(f["arcs"]) for f in theory["families"].values())
    assert md.count("| data |") == n_arcs and "| arc | probability | source |" in md


def test_cli_learn_writes_json_and_markdown(tmp_path, capsys):
    out = tmp_path / "out"
    assert main(["learn", str(EXAMPLE), "--out", str(out)]) == 0
    theory = json.loads((out / "theory.json").read_text())
    assert theory["format"] == "mebn-learning-theory/1"
    assert (out / "report.md").read_text() == render_report(theory)


def test_cli_generate_then_learn_then_report(tmp_path):
    d = tmp_path / "d"
    assert (
        main(
            [
                "generate",
                str(d),
                "--seed",
                "9",
                "--root-entities",
                "30",
                "--set",
                "n_types=3",
                "--set",
                "relations=[3,3]",
            ]
        )
        == 0
    )
    assert main(["learn", str(d)]) == 0
    (d / "learned" / "report.md").unlink()
    assert main(["report", str(d / "learned" / "theory.json")]) == 0
    assert (d / "learned" / "report.md").exists()


def test_cli_generate_requires_a_seed(tmp_path):
    with pytest.raises(SystemExit):
        main(["generate", str(tmp_path / "x")])


def test_cli_reports_a_missing_folder_with_exit_code_1(tmp_path, capsys):
    assert main(["learn", str(tmp_path / "nope")]) == 1
    assert "error" in capsys.readouterr().err


def test_bundled_example_is_what_its_command_generates(tmp_path):
    """The README's command regenerates the committed example byte for byte."""
    out = tmp_path / "example"
    cmd = ["generate", str(out), "--seed", "7342103", "--config", "G-main", "--root-entities", "60"]
    assert main([*cmd, "--set", "p_gated_theories=0"]) == 0
    for f in sorted(p.name for p in out.iterdir()):
        assert (out / f).read_bytes() == (EXAMPLE / f).read_bytes(), f
