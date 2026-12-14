"""The configurations G-main, G-large, G-shift and G-out: their shapes, mechanisms and reproducibility."""

import hashlib
import json
from pathlib import Path

import numpy as np
import pytest

from mebn_learning.cli import main
from mebn_learning.configs import MECHANISMS, preset
from mebn_learning.dataio import read_dataset, read_mechanism, read_truth
from mebn_learning.generate import generate_config, generate_to_folder

GOLDEN = Path(__file__).with_name("golden_digests.json")


def small(name="G-main", **kw):
    """A configuration of ``name`` with entity counts small enough for a unit test."""
    return preset(name, **{"root_entities": 15, "test_root_entities": 6, **kw})


def digest(folder: Path) -> str:
    """One sha256 over the names and bytes of every file below ``folder`` (sorted)."""
    h = hashlib.sha256()
    for p in sorted(folder.rglob("*")):
        if p.is_file():
            h.update(str(p.relative_to(folder)).encode() + b"\0" + p.read_bytes() + b"\0")
    return h.hexdigest()


# The cases whose output is pinned by golden_digests.json: the same bytes on every machine and operating system.
CASES = {
    "G-main": ("G-main", 101, {}),
    "G-large": ("G-large", 102, {}),
    "G-shift": ("G-shift", 103, {"root_entities": 12, "test_fan_ins": (1, 4)}),
    **{f"G-out/{m}": ("G-out", 104, {"mechanism": m, "test_fan_ins": (1, 4)}) for m in MECHANISMS},
}


def build(tmp_path: Path, key: str) -> Path:
    name, seed, kw = CASES[key]
    out = tmp_path / key.replace("/", "_")
    generate_to_folder(out, seed, small(name, **kw))
    return out


@pytest.mark.parametrize("key", sorted(CASES))
def test_output_matches_the_committed_digest(tmp_path, key):
    """A seed reproduces identical data and truth: CI runs this on Linux and macOS against one digest."""
    golden = json.loads(GOLDEN.read_text())
    assert digest(build(tmp_path, key)) == golden[key], (
        f"{key}: output changed; if on purpose, run `uv run python tests/make_golden.py`"
    )


def test_g_main_shape_over_many_seeds():
    gated, ungated = 0, 0
    for seed in range(300, 340):
        g = generate_config(seed, small()).train
        s = g.schema
        assert len(s.types) == 4 and 4 <= len(s.fks) <= 5
        for t in s.types:
            assert 3 <= sum(a.etype == t for a in s.attrs) <= 4
        assert all(2 <= a.r <= 4 for a in s.attrs)
        assert [g.skeleton.n[t] for t in s.types] == [15, 45, 135, 405]
        for fam in g.theory.families.values():
            assert len(fam.features) <= 2 and all(len(f.slot.path) <= 2 for f in fam.features)
        has_gate = any(f.gate for f in g.theory.families.values())
        gated, ungated = gated + has_gate, ungated + (not has_gate)
    assert gated > 5 and ungated > 5  # a gated theory is about half of the theories


def test_g_large_reaches_three_parents_and_paths_of_length_three():
    parents, length = 0, 0
    for seed in range(400, 440):
        g = generate_config(seed, small("G-large")).train
        for fam in g.theory.families.values():
            parents = max(parents, len(fam.features))
            length = max(length, max((len(f.slot.path) for f in fam.features), default=0))
    assert parents == 3 and length == 3


def test_g_shift_has_no_gates_and_the_requested_fan_ins():
    gs = generate_config(7, small("G-shift", root_entities=40, test_root_entities=30, test_fan_ins=(1, 3, 6)))
    assert not any(f.gate for f in gs.train.theory.families.values())
    for k, t in gs.tests.items():
        assert t.theory is gs.train.theory  # one planted theory, several worlds
        n = [t.skeleton.n[ty] for ty in t.schema.types]
        assert n == [30 * k**i for i in range(4)]
    assert sorted(gs.tests) == [1, 3, 6]


def test_g_shift_preset_trains_at_fan_in_3_with_200_roots():
    cfg = preset("G-shift")
    assert (cfg.root_entities, cfg.fan_in, cfg.test_fan_ins, cfg.p_gated_theories) == (200, 3, (1, 3, 6, 12), 0.0)


def test_noisy_or_probability_grows_with_the_count():
    g = generate_config(11, preset("G-out", mechanism="noisy-or", root_entities=300)).train
    p = g.mechanism.params
    from mebn_learning.core import Grounder, Slot, Step

    slot = Slot((Step(p["slot"]["path"][0]["fk"], False),), p["slot"]["attr"])
    count = Grounder(g.schema, g.skeleton).counts(g.schema.attr(p["child"]).etype, slot, g.values)[:, p["on_state"]]
    on = g.values[p["child"]] == 1
    assert count.max() >= 3
    assert on[count >= 3].mean() > on[count == 0].mean() + 0.1  # outside the VALUE/ANY/MODE vocabulary


def test_noisy_or_family_is_a_placeholder_in_the_truth():
    g = generate_config(11, small(mechanism="noisy-or")).train
    fam = g.theory.families[g.mechanism.params["child"]]
    assert fam.features == [] and fam.gate is None and fam.table.shape == (1, g.schema.attr(fam.child).r)


def test_hidden_attribute_is_not_in_the_data_and_replaces_two_families(tmp_path):
    g = generate_config(12, small(mechanism="hidden")).train
    p = g.mechanism.params
    assert g.mechanism.replaced == (p["parent_template"], p["child_template"])
    assert "L" not in g.values and set(g.values) == {a.name for a in g.schema.attrs}


def test_gaussian_bins_has_three_states_and_fixed_cutpoints():
    gs = generate_config(
        13, preset("G-out", mechanism="gaussian-bins", root_entities=300, test_fan_ins=(1,), test_root_entities=100)
    )
    child = gs.train.mechanism.params["child"]
    assert gs.train.schema.attr(child).r == 3
    share = np.bincount(gs.train.values[child], minlength=3) / len(gs.train.values[child])
    assert np.allclose(share, 1 / 3, atol=0.01)  # terciles in the training world
    assert gs.train.mechanism is gs.tests[1].mechanism and len(gs.train.mechanism.params["cutpoints"]) == 2


def test_rewire_changes_about_five_percent_of_relation_ends():
    g = generate_config(14, preset("G-out", mechanism="rewire", root_entities=200)).train
    changed = np.concatenate([g.skeleton.fk[k] != g.planted_skeleton.fk[k] for k in g.skeleton.fk])
    assert 0.03 < changed.mean() < 0.07
    assert all(np.array_equal(g.values[k], g.planted_values[k]) for k in g.values)  # values keep the true relations


def test_missing_adds_a_state_and_hits_ten_percent(tmp_path):
    g = generate_to_folder(tmp_path, 15, preset("G-out", mechanism="missing", root_entities=200)).train
    for a in g.schema.attrs:
        planted = g.theory.schema.attr(a.name)
        assert a.r == planted.r + 1
        assert 0.06 < (g.values[a.name] == planted.r).mean() < 0.14
    schema, _, _, _ = read_dataset(tmp_path)
    assert schema.attrs[0].r == g.schema.attrs[0].r
    truth = read_truth(tmp_path, schema)  # read against the planted schema stored in truth.json
    assert truth.schema.attrs[0].r == g.theory.schema.attrs[0].r
    assert read_mechanism(tmp_path)["kind"] == "missing"


@pytest.mark.parametrize("kind", MECHANISMS)
def test_every_mechanism_is_recorded_in_truth_json(tmp_path, kind):
    generate_to_folder(tmp_path, 16, small("G-out", mechanism=kind))
    assert read_mechanism(tmp_path)["kind"] == kind


def test_mechanism_choice_works_for_most_seeds():
    failures = 0
    for seed in range(500, 530):
        for m in MECHANISMS:
            try:
                generate_config(seed, small("G-out", mechanism=m))
            except ValueError:
                failures += 1  # a seed whose theory has no template to attach to says so, never silently
    assert failures <= 3


def test_noisy_or_slot_is_a_many_valued_backward_step():
    g = generate_config(11, small("G-out", mechanism="noisy-or")).train
    step = g.mechanism.params["slot"]["path"][0]
    f = g.schema.fk(step["fk"])
    assert not step["fwd"] and f.dst == g.schema.attr(g.mechanism.params["child"]).etype


def test_cli_generate_g_out_with_tests_and_config_json(tmp_path):
    out = tmp_path / "o"
    args = ["generate", str(out), "--seed", "21", "--config", "G-out", "--mechanism", "hidden", "--root-entities", "10"]
    assert main([*args, "--test-fan-ins", "1,2", "--set", "test_root_entities=5"]) == 0
    meta = json.loads((out / "config.json").read_text())
    assert meta["seed"] == 21 and meta["config"]["mechanism"] == "hidden" and meta["config"]["test_fan_ins"] == [1, 2]
    assert (out / "test-fan-in-2" / "T0.csv").exists()
    assert main(["learn", str(out), "--out", str(tmp_path / "learned")]) == 0  # the root folder is a data set


def test_cli_rejects_a_bad_set_option(tmp_path, capsys):
    assert main(["generate", str(tmp_path / "x"), "--seed", "1", "--set", "oops"]) == 1
    assert main(["generate", str(tmp_path / "x"), "--seed", "1", "--set", "n_types=not-json"]) == 1
    assert main(["generate", str(tmp_path / "x"), "--seed", "1", "--set", "n_types=1"]) == 1
    assert "error" in capsys.readouterr().err


def test_stats_are_written_reproducible_and_match_the_data(tmp_path):
    """stats.json holds the realised related instances per relation, and the same seed gives the same file."""
    a, b = tmp_path / "a", tmp_path / "b"
    gs = generate_to_folder(a, 5, small(test_fan_ins=(2,)))
    generate_to_folder(b, 5, small(test_fan_ins=(2,)))
    for rel in ("stats.json", "test-fan-in-2/stats.json"):
        assert (a / rel).read_bytes() == (b / rel).read_bytes()
    stats = json.loads((a / "stats.json").read_text())
    assert set(stats) == {f.name for f in gs.train.schema.fks}
    for f in gs.train.schema.fks:
        n_src, n_dst = gs.train.skeleton.n[f.src], gs.train.skeleton.n[f.dst]
        st = stats[f.name]
        assert st["mean_related"] == pytest.approx(n_src / n_dst, abs=1e-8)  # every source points at exactly one target
        assert st["min"] <= st["mean_related"] <= st["max"] and 0.0 <= st["share_zero"] <= 1.0
    # the test set at fan-in 2 has its own, different statistics
    assert json.loads((a / "test-fan-in-2" / "stats.json").read_text()) != stats


def test_new_settings_change_the_data_and_are_validated(tmp_path):
    base = generate_config(11, small()).train
    sharp = generate_config(11, small(dirichlet_concentration=0.1)).train
    assert any(
        not np.allclose(base.theory.families[n].table, sharp.theory.families[n].table) for n in base.theory.order
    )
    none = generate_config(11, small(subclass_probability=0.0)).train
    allin = generate_config(11, small(subclass_probability=1.0)).train
    assert all(not m.any() for m in none.skeleton.sub.values()) and all(m.all() for m in allin.skeleton.sub.values())
    for bad in ({"dirichlet_concentration": 0.0}, {"subclass_probability": 1.5}, {"gaussian_beta": (0.0, 1.0)}):
        with pytest.raises(ValueError):
            small(**bad)
    out = tmp_path / "c"
    generate_to_folder(out, 11, small(subclass_probability=0.3))
    assert json.loads((out / "config.json").read_text())["config"]["subclass_probability"] == 0.3


def test_hidden_truth_names_its_two_templates(tmp_path):
    for seed in range(40, 60):
        try:
            gs = generate_to_folder(tmp_path / str(seed), seed, small("G-out", mechanism="hidden"))
        except ValueError:  # no relation to hang the hidden attribute on
            continue
        mech = read_mechanism(tmp_path / str(seed))
        assert mech["drives"] == [mech["parent_template"], mech["child_template"]] == list(gs.train.mechanism.replaced)
        return
    pytest.fail("no seed could take the hidden mechanism")


def test_gaussian_bins_standardises_with_the_training_world_and_draws_beta_once():
    ok = 0
    for seed in range(70, 100):
        try:
            gs = generate_config(seed, small("G-out", mechanism="gaussian-bins", test_fan_ins=(1, 4)))
        except ValueError:
            continue
        p = gs.train.mechanism.params
        assert 0.8 <= p["beta"] <= 1.5 and p["sd"] > 0 and len(p["cutpoints"]) == 2
        # the same mechanism object (same beta, mean, sd, cut points) serves every test world
        assert all(t.mechanism is gs.train.mechanism for t in gs.tests.values())
        ok += 1
    assert ok >= 20


def test_zero_variance_means_the_gaussian_cannot_attach():
    """Related instances that all sit in state 0 give a mean index with zero variance: no latent to standardise."""
    from mebn_learning.core import FK, Attr, Family, Schema, Skeleton, Theory
    from mebn_learning.mechanisms import CannotAttach, Mechanism, sample_world

    schema = Schema(["P", "C"], [FK("f", "C", "P")], [Attr("X", "C", 2), Attr("Y", "P", 3)], {})
    # X is the placeholder (uniform) family; force every X to state 0 by a one-state-mass table
    fam = {
        "X": Family("X", [], None, np.array([[1.0, 0.0]]), None),
        "Y": Family("Y", [], None, np.full((1, 3), 1 / 3), None),
    }
    theory = Theory(schema, ["X", "Y"], fam)
    skel = Skeleton({"P": 20, "C": 60}, {"f": np.arange(60) % 20}, {})
    mech = Mechanism(
        "gaussian-bins",
        {
            "child": "Y",
            "slot": {"path": [{"fk": "f", "fwd": False}], "attr": "X"},
            "noise": 1.0,
            "beta": 1.0,
            "mean": None,
            "sd": None,
            "cutpoints": None,
        },
        ("Y",),
    )
    with pytest.raises(CannotAttach, match="zero variance"):
        sample_world(np.random.default_rng(0), theory, skel, mech)
    assert issubclass(CannotAttach, ValueError)
