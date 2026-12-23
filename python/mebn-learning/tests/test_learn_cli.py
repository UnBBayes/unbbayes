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


def test_the_theory_records_the_share_of_every_subclass(example_theory):
    schema, _order, skel, _values = read_dataset(EXAMPLE)
    shares = example_theory["subclass_shares"]
    assert set(shares) == {s for subs in schema.subs.values() for s in subs}
    for sub, share in shares.items():
        assert 0.0 <= share <= 1.0
        n, k = len(skel.sub[sub]), int(skel.sub[sub].sum())
        assert share == pytest.approx((k + 0.5) / (n + 1))  # smoothed as a table without parents, never 0 or 1
        assert 0.0 < share < 1.0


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


def test_rows_carry_their_cases_and_low_support_is_marked(example_theory):
    values = read_dataset(EXAMPLE)[3]
    for child, fam in example_theory["families"].items():
        m = fam["map"]
        rows = m["rows"]
        # every grounding of the child's type falls in exactly one row
        assert sum(r["cases"] for r in rows) == len(values[child])
        assert len(rows) == len(m["table"])
        assert all(r["low"] == (r["cases"] < example_theory["min_support"]) for r in rows)
        assert len(m["related"]) == len(m["features"])
        assert all(r["min"] <= r["mean"] <= r["max"] for r in m["related"])


def test_report_marks_low_rows_and_prints_ranges(example_theory):
    text = render_report(example_theory)
    assert "Related instances per grounding in training" in text
    assert "| table row | cases |" in text
    # a threshold above every row count marks every row; a threshold of 0 marks none
    schema, order, skel, values = read_dataset(EXAMPLE)
    big = learn_theory(schema, order, skel, values, min_support=10**9)
    assert "**LOW: under 1000000000 cases**" in render_report(big)
    none = learn_theory(schema, order, skel, values, min_support=0)
    assert "LOW" not in render_report(none)
    assert all(not r["low"] for f in none["families"].values() for r in f["map"]["rows"])


def test_a_gated_family_has_a_default_row():
    import numpy as np

    from mebn_learning.core import Attr, Schema, Skeleton

    # tiny hand-made world: one type with a subclass, one child attribute that depends on the gate only
    schema = Schema(["T"], [], [Attr("A", "T", 2), Attr("B", "T", 2)], {"T": ["T_s"]})
    rng = np.random.default_rng(0)
    n = 200
    sub = rng.random(n) < 0.5
    a = rng.integers(0, 2, n)
    b = np.where(sub, a, rng.integers(0, 2, n))
    skel = Skeleton({"T": n}, {}, {"T_s": sub})
    th = learn_theory(schema, ["A", "B"], skel, {"A": a, "B": b})
    rows = th["families"]["B"]["map"]["rows"]
    assert sum(r["cases"] for r in rows) == n
    if th["families"]["B"]["map"]["gate"]:
        assert rows[-1]["label"].startswith("outside the gate")


# --- the aggregator limit (#1997) ---------------------------------------------------------------------------------------


def _kinds(theory):
    return {f["agg"][0] for fam in theory["families"].values() for f in fam["map"]["features"]}


@pytest.fixture(scope="module")
def mode_world():
    """Generated data whose planted theory has a MODE parent that the unrestricted learner learns as MODE."""
    from mebn_learning.configs import preset
    from mebn_learning.generate import generate_config

    for seed in range(1, 40):
        cfg = preset("G-main", root_entities=60, test_root_entities=6, test_fan_ins=())
        train = generate_config(seed, cfg).train
        planted = {f.agg[0] for fam in train.theory.families.values() for f in fam.features}
        if "MODE" not in planted:
            continue
        theory = learn_theory(train.schema, [a.name for a in train.schema.attrs], train.skeleton, train.values)
        if "MODE" in _kinds(theory):
            return train
    pytest.fail("no seed below 40 plants a MODE parent that the learner finds")


def test_with_the_limit_on_no_family_is_learned_with_mode(mode_world):
    t = mode_world
    order = list(t.theory.order)
    free = learn_theory(t.schema, order, t.skeleton, t.values)
    limited = learn_theory(t.schema, order, t.skeleton, t.values, aggregators=("VALUE", "ANY"))
    assert "MODE" in _kinds(free)  # the data is one where MODE would otherwise win
    assert "MODE" not in _kinds(limited)
    assert limited["aggregators"] == ["ANY", "VALUE"]
    assert all(
        arc["path"] is not None for fam in limited["families"].values() for arc in fam["arcs"]
    )  # candidates are still listed


def test_with_the_limit_off_the_output_is_what_it_was(mode_world):
    t = mode_world
    order = list(t.theory.order)
    default = learn_theory(t.schema, order, t.skeleton, t.values)
    explicit_all = learn_theory(t.schema, order, t.skeleton, t.values, aggregators=("VALUE", "ANY", "MODE"))
    assert "aggregators" not in default
    assert {k: v for k, v in explicit_all.items() if k != "aggregators"} == default  # all three is the same search


def test_the_aggregator_names_are_checked():
    schema, order, skel, values = read_dataset(EXAMPLE)
    for bad in ([], ["MEAN"], ["VALUE", "MEDIAN"]):
        with pytest.raises(ValueError, match="aggregators must be"):
            learn_theory(schema, order, skel, values, aggregators=bad)


def test_the_learn_command_takes_the_limit(tmp_path):
    out = tmp_path / "learned"
    assert main(["learn", str(EXAMPLE), "--out", str(out), "--aggregators", "VALUE,ANY"]) == 0
    theory = json.loads((out / "theory.json").read_text())
    assert theory["aggregators"] == ["ANY", "VALUE"]
    assert "MODE" not in _kinds(theory)
