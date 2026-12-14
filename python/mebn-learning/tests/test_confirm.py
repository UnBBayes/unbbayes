"""The confirmatory measures H1, H2, H6 A and H6 B, their seeds, bootstrap and verdicts: development seeds only."""

import subprocess

import numpy as np
import pytest

from mebn_learning import bootstrap as bs
from mebn_learning import cli, confirm
from mebn_learning.seeds import SeedPlan, base_seed, checked_out_commit

DEV = SeedPlan(dev_seed0=8400000)  # never a confirmation seed: tests use development seeds only
FAKE_COMMIT = "0123456789abcdef0123456789abcdef01234567"  # an invented commit, for the formula only


# --- seeds ---------------------------------------------------------------------------------------


def test_base_seed_follows_rule_2_of_the_plan():
    """The first eight hex digits of SHA-256("<c>:<S>"); the worked examples of the plan's freeze note for an invented commit."""
    assert base_seed(FAKE_COMMIT, "G-main/200") == 3194605989
    assert base_seed(FAKE_COMMIT, "G-shift/200") == 200889611
    assert base_seed(FAKE_COMMIT, "G-main/200") != base_seed(FAKE_COMMIT, "G-main/100")


@pytest.mark.parametrize("bad", ["", "abc", FAKE_COMMIT.upper(), FAKE_COMMIT[:-1], FAKE_COMMIT + "0"])
def test_a_commit_must_be_a_full_lower_case_sha(bad):
    with pytest.raises(ValueError, match="40 lower-case"):
        base_seed(bad, "G-main/200")


def test_seed_plan_is_a_commit_or_a_development_number_and_says_which():
    with pytest.raises(ValueError):
        SeedPlan()
    with pytest.raises(ValueError):
        SeedPlan(commit=FAKE_COMMIT, dev_seed0=1)
    plan = SeedPlan(commit=FAKE_COMMIT)
    assert plan.base("G-main/200") == 3194605989 and not plan.development
    assert FAKE_COMMIT in "\n".join(plan.describe(["G-main/200"]))
    assert "DEVELOPMENT RUN" in "\n".join(DEV.describe(["G-main/200"]))
    assert DEV.development and DEV.base("G-main/200") != DEV.base("G-main/100")


def _git(where, *args):
    subprocess.run(
        ["git", "-C", str(where), "-c", "user.name=t", "-c", "user.email=t@example.invalid", *args],
        check=True,
        capture_output=True,
    )


def test_clean_tree_gives_its_commit_and_a_dirty_tree_is_refused(tmp_path):
    _git(tmp_path, "init", "-q")
    (tmp_path / "a.txt").write_text("a")
    _git(tmp_path, "add", "a.txt")
    _git(tmp_path, "commit", "-q", "-m", "x")
    sha = checked_out_commit(tmp_path)
    assert len(sha) == 40 and sha == sha.lower()
    (tmp_path / "a.txt").write_text("changed")
    with pytest.raises(RuntimeError, match="working tree has changes"):
        checked_out_commit(tmp_path)
    (tmp_path / "a.txt").write_text("a")
    (tmp_path / "new.txt").write_text("untracked")  # an untracked file is a change too
    with pytest.raises(RuntimeError, match="working tree has changes"):
        checked_out_commit(tmp_path)


def test_the_confirmatory_command_refuses_a_dirty_tree_and_generates_nothing(monkeypatch, capsys):
    def dirty():
        raise RuntimeError("the working tree has changes: a confirmatory run needs a clean checkout")

    def must_not_run(*a, **k):
        raise AssertionError("data were generated although the tree is dirty")

    monkeypatch.setattr(cli, "checked_out_commit", dirty)
    for name in ("h1", "h2", "h6"):
        monkeypatch.setattr(confirm, name, must_not_run)
    for what in ("h1", "h2", "h6a", "h6b"):
        assert cli.main(["measure", what, "--freeze", FAKE_COMMIT]) == 1
        assert "working tree has changes" in capsys.readouterr().err


def test_freeze_is_required_and_must_equal_the_checked_out_commit(monkeypatch, capsys):
    """A run on any commit other than the run-freeze commit is refused before any data are generated."""
    head = "f" * 40

    def must_not_run(*a, **k):
        raise AssertionError("data were generated for a commit that is not the run-freeze commit")

    monkeypatch.setattr(cli, "checked_out_commit", lambda: head)
    for name in ("h1", "h2", "h6"):
        monkeypatch.setattr(confirm, name, must_not_run)
    assert cli.main(["measure", "h1"]) == 1  # no --freeze
    assert "--freeze" in capsys.readouterr().err
    assert cli.main(["measure", "h1", "--freeze", FAKE_COMMIT]) == 1  # a different commit
    err = capsys.readouterr().err
    assert FAKE_COMMIT in err and head in err and "not the checked-out commit" in err


def test_freeze_equal_to_head_runs_and_the_report_header_names_it(monkeypatch, tmp_path):
    """With --freeze equal to HEAD the seeds come from that commit and the report prints it."""
    monkeypatch.setattr(cli, "checked_out_commit", lambda: FAKE_COMMIT)
    seen = {}

    def fake_h6(plan, **kw):
        seen["plan"] = plan
        raise RuntimeError("stop after the plan is made")  # no confirmation data are generated in a test

    monkeypatch.setattr(confirm, "h6", fake_h6)
    assert cli.main(["measure", "h6a", "--freeze", FAKE_COMMIT]) == 1
    assert seen["plan"].commit == FAKE_COMMIT and seen["plan"].base("G-shift/200") == 200889611
    assert f"`{FAKE_COMMIT}` (given with `--freeze`" in "\n".join(seen["plan"].describe(["G-shift/200"]))


# --- bootstrap and verdicts ----------------------------------------------------------------------


def test_cluster_bootstrap_is_reproducible_and_brackets_the_mean():
    x = np.array([0.1, 0.3, 0.2, 0.4, 0.25, 0.15])
    a = bs.cluster_bootstrap(x, bs.mean_stat, seed=5, resamples=2000)
    b = bs.cluster_bootstrap(x, bs.mean_stat, seed=5, resamples=2000)
    c = bs.cluster_bootstrap(x, bs.mean_stat, seed=6, resamples=2000)
    assert (a.lo, a.hi, a.point) == (b.lo, b.hi, b.point) and (a.lo, a.hi) != (c.lo, c.hi)
    assert a.point == pytest.approx(x.mean()) and a.lo < a.point < a.hi
    assert len(a.draws) == 2000
    assert np.isnan(bs.cluster_bootstrap(np.array([]), bs.mean_stat, 1, 10).point)


def test_default_is_ten_thousand_resamples():
    assert bs.RESAMPLES == 10_000
    iv = bs.cluster_bootstrap(np.arange(5.0), bs.mean_stat, seed=1)
    assert len(iv.draws) == 10_000


def test_wrong_side_share():
    iv = bs.Interval(0.0, -1.0, 1.0, np.array([-0.2, 0.1, 0.3, 0.5]))
    assert iv.wrong_side(0.0, "above") == 0.25  # one draw at or below 0
    assert iv.wrong_side(0.2, "below") == 0.5  # two draws at or above 0.2
    with pytest.raises(ValueError):
        iv.wrong_side(0.0, "sideways")


def test_micro_f1_and_the_paired_f1_difference():
    # one theory with tp=3 fp=1 fn=1 (F1 0.75) for A and tp=1 fp=1 fn=3 (F1 0.333) for B
    x = np.array([[[3, 1, 1, 1, 1, 3]]], dtype=float)
    assert bs.f1_difference_stat(x)[0] == pytest.approx(0.75 - 1 / 3)
    assert bs.f1_stat(x[..., :3])[0] == pytest.approx(0.75)
    assert bs.micro_f1(np.array([0.0]), np.array([0.0]), np.array([0.0]))[0] == 0.0


def test_rule_5_and_combining_tests():
    assert bs.rule5(True, False) == "supported"
    assert bs.rule5(False, True) == "refuted"
    assert bs.rule5(False, False) == "inconclusive"
    assert bs.combine(["supported", "supported"]) == "supported"
    assert bs.combine(["supported", "inconclusive"]) == "inconclusive"
    assert bs.combine(["supported", "refuted", "inconclusive"]) == "refuted"
    assert bs.combine([]) == "inconclusive"


# --- the measures --------------------------------------------------------------------------------


def test_one_and_flat_choose_the_planted_parent_on_clear_data():
    rng = np.random.default_rng(0)
    n = 400
    x = rng.integers(0, 2, n)
    y = np.where(rng.random(n) < 0.9, x, 1 - x)
    cols = [x, rng.integers(0, 2, n), rng.integers(0, 2, n)]
    assert confirm._best_one_set(y, 2, cols, [2, 2, 2], np.log(1 / 3)) == (0,)
    assert confirm._best_one_set(rng.integers(0, 2, n), 2, cols, [2, 2, 2], np.log(1 / 3)) == ()


def test_a_theory_of_g_main_gives_family_records_with_consistent_counts():
    rows = confirm.gmain_theory((8400001, 30, {"h1", "h2"}))
    assert rows and {"a0", "one", "flat", "gate_true", "gate_pred"} <= set(rows[0])
    for r in rows:
        for k in ("a0", "one", "flat"):
            tp, fp, fn = r[k]
            assert min(tp, fp, fn) >= 0 and tp + fn == r["n_true"]
    assert any("ll_gate" in r for r in rows) == any(r["gate_true"] is not None for r in rows)
    # the same seed gives the same records
    assert rows == confirm.gmain_theory((8400001, 30, {"h1", "h2"}))


def test_h1_reports_each_size_a_verdict_and_the_flat_secondary_and_is_reproducible():
    a = confirm.h1(DEV, theories=3, sizes=(20, 40), resamples=200)
    b = confirm.h1(DEV, theories=3, sizes=(20, 40), resamples=200)
    assert confirm.render(a, DEV) == confirm.render(b, DEV)
    assert [t.name for t in a.tests] == [f"H1: slot F1, A0 minus ONE, {s} root entities" for s in (20, 40)]
    assert all(t.verdict in ("supported", "refuted", "inconclusive") and t.claim == "above" for t in a.tests)
    text = confirm.render(a, DEV)
    assert "DEVELOPMENT RUN" in text and "uncorrected" in text and "against FLAT" in text
    assert "G-main/20" in text and "bootstrap/H1" in text
    other = confirm.h1(SeedPlan(dev_seed0=8500000), theories=3, sizes=(20, 40), resamples=200)
    assert confirm.render(other, SeedPlan(dev_seed0=8500000)) != text


def test_h1_rule_5_thresholds():
    """Supported needs the lower end above +0.05; refuted when the interval reaches 0."""
    t = confirm._test("x", bs.Interval(0.2, 0.06, 0.3, np.array([0.1, 0.2])), "above", 0.05, True, False, 3)
    assert t.verdict == "supported"
    t = confirm._test("x", bs.Interval(0.1, 0.0, 0.2, np.array([0.1, 0.2])), "above", 0.05, False, True, 3)
    assert t.verdict == "refuted"
    t = confirm._test("x", bs.Interval(0.1, 0.03, 0.2, np.array([0.1, 0.2])), "above", 0.05, False, False, 3)
    assert t.verdict == "inconclusive"


def test_h2_has_the_four_conditions_and_pools_the_as_a_parent_comparison():
    res = confirm.h2(
        DEV, theories=4, sizes=(20, 40), resamples=200, recovery_size=40, gain_sizes=(20, 40), false_gate_from=20
    )
    names = [t.name for t in res.tests]
    assert any("exact gate recovery, 40" in n for n in names)
    assert sum("false gates" in n for n in names) == 2
    assert sum("gate search minus no context" in n for n in names) == 2
    assert sum("as an ordinary parent, pooled" in n for n in names) == 1
    rec = next(t for t in res.tests if "recovery" in t.name)
    assert rec.verdict == ("supported" if rec.point >= 0.70 else "refuted")  # decided on the point estimate
    fg = next(t for t in res.tests if "false gates" in t.name)
    assert fg.verdict == ("supported" if fg.point <= 0.05 else "refuted")
    assert res.verdict in ("supported", "refuted", "inconclusive")


def test_h6_gives_a_at_three_fan_ins_and_b_at_two():
    a, b = confirm.h6(DEV, theories=2, size=30, resamples=200)
    assert [t.name.split("at fan-in ")[1] for t in a.tests] == ["1", "6", "12"]
    assert [t.claim for t in a.tests] == ["above"] * 3 and [t.threshold for t in a.tests] == [0.0] * 3
    assert [t.claim for t in b.tests] == ["below"] * 2 and [t.threshold for t in b.tests] == [0.01] * 2
    assert "fan-in | A0 | ONE" in confirm.render(a, DEV) and "G-shift/30" in confirm.render(b, DEV)
    again, _ = confirm.h6(DEV, theories=2, size=30, resamples=200)
    assert confirm.render(a, DEV) == confirm.render(again, DEV)


def test_cli_runs_a_development_h6a_and_says_so(tmp_path, capsys):
    out = tmp_path / "o"
    code = cli.main(
        ["measure", "h6a", "--dev-seed0", "8400000", "--theories", "1", "--resamples", "50", "--out", str(out)]
    )
    assert code == 0 and "DEVELOPMENT RUN" in (out / "report.md").read_text()
    assert "H6 A" in (out / "report.md").read_text()
