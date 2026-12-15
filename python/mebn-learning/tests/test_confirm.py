"""The confirmatory measures H1, H2, H6 A and H6 B, their seeds, bootstrap and verdicts: development seeds only."""

import platform
import subprocess

import numpy as np
import pytest

from mebn_learning import bootstrap as bs
from mebn_learning import cli, confirm
from mebn_learning import measure as h6c_dev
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
    assert f"`{FAKE_COMMIT}`, given with `--freeze`" in "\n".join(seen["plan"].describe(["G-shift/200"]))


def test_freeze_refuses_unregistered_theories_and_resamples_before_generating(monkeypatch, capsys):
    """W1: on the run-freeze commit, --theories and --resamples other than 200 and 10,000 are refused, nothing generated."""
    monkeypatch.setattr(cli, "checked_out_commit", lambda: FAKE_COMMIT)

    def must_not_run(*a, **k):
        raise AssertionError("data were generated although a run size was refused")

    for name in ("h1", "h2", "h6"):
        monkeypatch.setattr(confirm, name, must_not_run)
    for what in ("h1", "h2", "h6a", "h6b"):
        assert cli.main(["measure", what, "--freeze", FAKE_COMMIT, "--theories", "5"]) == 1
        err = capsys.readouterr().err
        assert "--theories 5" in err and "refused" in err
        assert cli.main(["measure", what, "--freeze", FAKE_COMMIT, "--resamples", "100"]) == 1
        err = capsys.readouterr().err
        assert "--resamples 100" in err and "refused" in err


def test_freeze_accepts_the_registered_values_and_dev_runs_stay_free(monkeypatch, tmp_path):
    monkeypatch.setattr(cli, "checked_out_commit", lambda: FAKE_COMMIT)
    seen = {}

    def fake_h1(plan, **kw):
        seen.update(kw)
        raise RuntimeError("stop")

    monkeypatch.setattr(confirm, "h1", fake_h1)
    cli.main(["measure", "h1", "--freeze", FAKE_COMMIT, "--theories", "200", "--resamples", "10000"])
    assert seen["theories"] == 200 and seen["resamples"] == 10_000
    cli.main(["measure", "h1", "--freeze", FAKE_COMMIT])
    assert seen["theories"] == 200 and seen["resamples"] == 10_000
    cli.main(["measure", "h1", "--dev-seed0", "8400000", "--theories", "3", "--resamples", "50"])
    assert seen["theories"] == 3 and seen["resamples"] == 50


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


def test_family_records_name_the_slots_each_arm_chose_in_a_fixed_order_and_agree_with_the_counts():
    """R20: each arm's slots, so that the template-level distance can be computed from the records."""
    rows = [
        r for seed in (8400001, 8400002) for r in confirm.gmain_theory((seed, 40, {"h1", "h2"})) if "world" not in r
    ]
    assert rows
    for r in rows:
        true = set(r["true_slots"])
        assert r["true_slots"] == sorted(true) and len(true) == r["n_true"]
        for arm, key in (("a0", "a0_slots"), ("a0_nogate", "a0_nogate_slots")):
            keys = [slot for slot, _ in r[key]]
            assert keys == sorted(keys) and all(isinstance(agg, list) and agg for _, agg in r[key])
            assert r[arm] == [len(set(keys) & true), len(set(keys) - true), len(true - set(keys))]
        for arm, key in (("one", "one_slots"), ("flat", "flat_slots")):
            assert r[key] == sorted(r[key]) and len(set(r[key])) == len(r[key])
            assert r[arm] == [len(set(r[key]) & true), len(set(r[key]) - true), len(true - set(r[key]))]


def test_a_theory_of_g_main_gives_family_records_with_consistent_counts():
    rows = confirm.gmain_theory((8400001, 30, {"h1", "h2"}))
    rows = [r for r in rows if "world" not in r]  # the worker also returns its worlds
    assert rows and {"a0", "one", "flat", "gate_true", "gate_pred"} <= set(rows[0])
    for r in rows:
        for k in ("a0", "one", "flat"):
            tp, fp, fn = r[k]
            assert min(tp, fp, fn) >= 0 and tp + fn == r["n_true"]
    assert any("ll_gate" in r for r in rows) == any(r["gate_true"] is not None for r in rows)
    # the same seed gives the same records
    assert rows == [r for r in confirm.gmain_theory((8400001, 30, {"h1", "h2"})) if "world" not in r]


def test_h1_reports_each_size_a_verdict_and_the_flat_secondary_and_is_reproducible():
    a = confirm.h1(DEV, theories=3, sizes=(20, 40), resamples=200, test_sizes=(20, 40))
    b = confirm.h1(DEV, theories=3, sizes=(20, 40), resamples=200, test_sizes=(20, 40))
    assert confirm.render(a, DEV) == confirm.render(b, DEV)
    assert [t.name for t in a.tests] == [f"H1: slot F1, A0 minus ONE, {s} root entities" for s in (20, 40)]
    assert all(t.verdict in ("supported", "refuted", "inconclusive") and t.claim == "above" for t in a.tests)
    text = confirm.render(a, DEV)
    assert "DEVELOPMENT RUN" in text and "uncorrected" in text and "against FLAT" in text
    assert "G-main/20" in text and "bootstrap/H1" in text
    other = confirm.h1(SeedPlan(dev_seed0=8500000), theories=3, sizes=(20, 40), resamples=200, test_sizes=(20, 40))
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
    assert rec.lo <= rec.point <= rec.hi  # the interval is of the same pooled statistic as the estimate
    assert rec.verdict == ("supported" if rec.lo >= 0.70 else "refuted")  # rule 5 on the interval, not the point
    for fg in (t for t in res.tests if "false gates" in t.name):
        assert fg.lo <= fg.point <= fg.hi
        assert fg.verdict == ("supported" if fg.hi <= 0.05 else "refuted")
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


def _t(lo, hi, claim, threshold, supported, refuted):
    return confirm._test(
        "x", bs.Interval((lo + hi) / 2, lo, hi, np.array([lo, hi])), claim, threshold, supported, refuted, 3
    )


def test_h2_h6_refute_rules_are_not_supported_plan_section_5():
    """Section 5 says "refuted if any of these fails" for H2 and H6: an interval that straddles its threshold refutes."""
    # H2 (b), gain over no context: supported if lo > 0, refuted otherwise (the interval straddles 0)
    iv = bs.Interval(0.01, -0.004, 0.02, np.array([0.0]))
    assert confirm._test("g", iv, "above", 0.0, iv.lo > 0, iv.lo <= 0, 3).verdict == "refuted"
    # H2 (b), as a parent: lo > -0.005 supports; an interval reaching below -0.005 refutes
    iv = bs.Interval(0.0, -0.01, 0.01, np.array([0.0]))
    assert confirm._test("p", iv, "above", -0.005, iv.lo > -0.005, iv.lo <= -0.005, 3).verdict == "refuted"
    # H6 (A), lead over ONE, straddling 0: refuted (the example the reviewer gave)
    iv = bs.Interval(0.03, -0.004, 0.06, np.array([0.0]))
    assert confirm._test("a", iv, "above", 0.0, iv.lo > 0, iv.lo <= 0, 3).verdict == "refuted"
    # H6 (B), straddling +0.01: refuted
    iv = bs.Interval(0.005, -0.01, 0.02, np.array([0.0]))
    assert confirm._test("b", iv, "below", 0.01, iv.hi < 0.01, iv.hi >= 0.01, 3).verdict == "refuted"


def test_the_measures_never_report_inconclusive_for_h2_and_h6():
    """The tests of H2 and H6 give supported or refuted only; H1 alone can be inconclusive."""
    res = confirm.h2(
        DEV, theories=4, sizes=(20, 40), resamples=200, recovery_size=40, gain_sizes=(20, 40), false_gate_from=20
    )
    assert {t.verdict for t in res.tests} <= {"supported", "refuted"}
    a, b = confirm.h6(DEV, theories=3, size=30, resamples=200)
    assert {t.verdict for t in a.tests + b.tests} <= {"supported", "refuted"}
    for t in a.tests:
        assert t.verdict == ("supported" if t.lo > 0 else "refuted")
    for t in b.tests:
        assert t.verdict == ("supported" if t.hi < 0.01 else "refuted")


def test_ratio_statistic_is_the_pooled_rate():
    x = np.array([[[1, 1], [3, 9]]], dtype=float).reshape(1, 2, 2)  # theory 1: 1 of 1; theory 2: 3 of 9
    assert bs.ratio_stat(x)[0] == pytest.approx(4 / 10)  # not the mean of 1.0 and 1/3


def test_dropped_theories_are_counted_and_reported(monkeypatch):
    """A theory the generator cannot produce is dropped with its reason, and the report says how many."""
    real = confirm.generate_config

    def flaky(seed, cfg):
        if seed % 2 == 0:
            raise ValueError("no template can take the mechanism")
        return real(seed, cfg)

    monkeypatch.setattr(confirm, "generate_config", flaky)
    res = confirm.h1(DEV, theories=4, sizes=(20,), resamples=100, test_sizes=(20,))
    assert len(res.drops["G-main/20"]) == 2
    text = confirm.render(res, DEV)
    assert "## Theories dropped" in text and "| G-main/20 | 4 | 2 |" in text and "the generator failed" in text
    assert res.tests[0].n_clusters == 2


def test_a_run_without_drops_says_none():
    res = confirm.h1(DEV, theories=2, sizes=(20,), resamples=100, test_sizes=(20,))
    assert "| G-main/20 | 2 | 0 | none |" in confirm.render(res, DEV)


def _iv(lo, hi):
    return bs.Interval((lo + hi) / 2, lo, hi, np.array([lo, hi]))


@pytest.mark.parametrize(
    "rule, iv, expected",
    [
        # H1: supported needs lo strictly above 0.05; refuted when lo reaches 0; in between inconclusive
        (confirm.h1_rule, _iv(0.0501, 0.3), "supported"),
        (confirm.h1_rule, _iv(0.05, 0.3), "inconclusive"),
        (confirm.h1_rule, _iv(0.0001, 0.3), "inconclusive"),
        (confirm.h1_rule, _iv(0.0, 0.3), "refuted"),
        # H2 (a): floor 0.70 on the lower end (at the floor still supported), cap 0.05 on the upper end
        (confirm.recovery_rule, _iv(0.70, 0.9), "supported"),
        (confirm.recovery_rule, _iv(0.6999, 0.9), "refuted"),
        (confirm.false_gate_rule, _iv(0.0, 0.05), "supported"),
        (confirm.false_gate_rule, _iv(0.0, 0.0501), "refuted"),
        # H2 (b) gain over no context and H6 (A): lower end strictly above 0; at 0 refuted
        (confirm.gain_rule, _iv(1e-9, 0.1), "supported"),
        (confirm.gain_rule, _iv(0.0, 0.1), "refuted"),
        (confirm.gain_rule, _iv(-0.1, -0.05), "refuted"),
        # H2 (b) against "as a parent": lower end strictly above -0.005
        (confirm.as_parent_rule, _iv(-0.0049, 0.01), "supported"),
        (confirm.as_parent_rule, _iv(-0.005, 0.01), "refuted"),
        # H6 (B): upper end strictly below +0.01; at +0.01 refuted
        (confirm.excess_rule, _iv(-0.02, 0.0099), "supported"),
        (confirm.excess_rule, _iv(-0.02, 0.01), "refuted"),
    ],
)
def test_decision_rule_boundaries(rule, iv, expected):
    """The thresholds of plan section 5, at and next to each boundary, for every hypothesis part."""
    assert bs.rule5(*rule(iv)) == expected


def test_six_gmain_sizes_and_rows_without_a_test():
    """W4: sizes 10, 20 (and 50 for H1) are generated and reported, but only the primary sizes carry a test."""
    assert confirm.GMAIN_SIZES == (10, 20, 50, 100, 200, 500)
    assert confirm.H1_SIZES == confirm.GMAIN_SIZES and confirm.H1_TEST_SIZES == (100, 200, 500)
    res = confirm.h1(DEV, theories=2, sizes=(10, 20, 50), resamples=100, test_sizes=(50,))
    assert [t.name.split(",")[-1].strip() for t in res.tests] == ["50 root entities"]
    text = "\n".join(res.extras)
    assert "Sizes without a test" in text and "| 10 | 2 |" in text and "| 20 | 2 |" in text
    assert set(res.drops) == {"G-main/10", "G-main/20", "G-main/50"}
    h = confirm.h2(DEV, theories=2, sizes=(10, 20, 50), resamples=100, recovery_size=50, gain_sizes=(50,))
    assert all("10 root" not in t.name and "20 root" not in t.name for t in h.tests)
    assert "| 10 |" in "\n".join(h.extras) and "| 20 |" in "\n".join(h.extras)


def test_records_are_written_and_the_report_can_be_checked_against_them(tmp_path):
    """W3: records.jsonl, tests.json and run.json come beside the report, and its numbers follow from the records."""
    import json
    import re

    res = confirm.h1(DEV, theories=3, sizes=(20,), resamples=300, test_sizes=(20,))
    paths = confirm.write_records([res], DEV, tmp_path, "measure h1 --dev-seed0 8400000")
    assert {p.name for p in paths} == {"records.jsonl", "worlds.jsonl", "tests.json", "run.json"}
    run = json.loads((tmp_path / "run.json").read_text())
    assert run["python"] and run["numpy"] and run["scipy"] and run["machine"] and run["time"]
    assert run["platform"] == platform.platform() and run["reference_platform"] is confirm.is_reference_platform()
    assert isinstance(run["reference_platform"], bool)
    assert run["dev_seed0"] == DEV.dev_seed0 and run["theories"] == 3 and run["resamples"] == 300
    lines = [json.loads(x) for x in (tmp_path / "records.jsonl").read_text().splitlines()]
    assert lines and all(r["dataset"] == "G-main/20" for r in lines)
    for r in lines:  # what W5 needs, for every family
        assert {
            "a0",
            "a0_nogate",
            "one",
            "flat",
            "recovered_aggs",
            "planted_to_many",
            "planted_share_outside_mode",
        } <= set(r)
        assert len(r["a0_nogate"]) == 3
        assert all(v is None or 0.0 <= v <= 1.0 for v in r["planted_share_outside_mode"].values())
        for ra in r["recovered_aggs"]:
            assert ra["agg"][0] in ("VALUE", "ANY", "MODE")
    # recompute the test's estimate from the records alone
    by = {}
    for r in lines:
        by.setdefault(r["seed"], []).append(r)
    arr = np.array(
        [[x for k in ("a0", "one") for x in np.sum([r[k] for r in rs], axis=0)] for rs in by.values()], float
    )
    est = bs.f1_difference_stat(arr[None])[0]
    tests = json.loads((tmp_path / "tests.json").read_text())
    assert tests[0]["point"] == pytest.approx(est)
    t = res.tests[0]
    assert tests[0]["k"] == t.k and tests[0]["resamples"] == 300 == t.resamples
    assert t.k / t.resamples == pytest.approx(t.wrong_side)
    row = confirm.render(res, DEV).splitlines()
    shown = next(x for x in row if x.startswith("| H1: slot F1"))
    assert f"{t.point:+.4f}" in shown and re.search(rf"\| {t.wrong_side:.4f} \|", shown)


def test_cli_dev_run_writes_the_records(tmp_path):
    from mebn_learning import cli

    code = cli.main(
        ["measure", "h1", "--dev-seed0", "8400000", "--theories", "2", "--resamples", "100", "--out", str(tmp_path)]
    )
    assert code == 0 and (tmp_path / "records.jsonl").exists() and (tmp_path / "run.json").exists()


@pytest.mark.parametrize(
    "rule, iv, expected",
    [
        # H6 (C) benefit (R1): upper end strictly below -0.10; otherwise refuted
        (confirm.benefit_rule, _iv(-0.3, -0.1001), "supported"),
        (confirm.benefit_rule, _iv(-0.3, -0.10), "refuted"),
        (confirm.benefit_rule, _iv(-0.3, 0.02), "refuted"),
        # H6 (C) false selection (R2): upper end at most 0.05; otherwise refuted
        (confirm.false_selection_rule, _iv(0.0, 0.05), "supported"),
        (confirm.false_selection_rule, _iv(0.0, 0.0501), "refuted"),
    ],
)
def test_h6c_decision_rule_boundaries(rule, iv, expected):
    assert bs.rule5(*rule(iv)) == expected


def test_h6c_confirmatory_form_on_development_seeds(tmp_path):
    """Both tests, from the plan's seeds and the bootstrap/H6 stream, with records, no replacement seeds."""
    res = confirm.h6c(DEV, theories=3, size=40, resamples=200)
    assert [t.claim for t in res.tests] == ["below", "below"]
    assert [t.threshold for t in res.tests] == [-0.10, 0.05]
    assert {t.verdict for t in res.tests} <= {"supported", "refuted"}
    assert res.streams == ["bootstrap/H6", "G-out/noisy-or/40", "G-shift/40"]
    assert [r["seed"] for r in res.records["G-out/noisy-or/40"]] == [
        DEV.base("G-out/noisy-or/40") + i for i in range(3)
    ]
    iv = res.tests[0]
    assert iv.lo <= iv.point <= iv.hi
    confirm.write_records([res], DEV, tmp_path)
    assert (tmp_path / "records.jsonl").read_text().count("G-out/noisy-or/40") == 3


def test_h6c_drops_a_theory_that_cannot_take_the_mechanism_and_uses_no_later_seed(monkeypatch):
    real = h6c_dev.benefit_one
    first = DEV.base("G-out/noisy-or/40")

    def flaky(seed, s):
        return None if seed == first else real(seed, s)

    monkeypatch.setattr(h6c_dev, "benefit_one", flaky)
    res = confirm.h6c(DEV, theories=3, size=40, resamples=100)
    assert [s for s, _ in res.drops["G-out/noisy-or/40"]] == [first]
    assert [r["seed"] for r in res.records["G-out/noisy-or/40"]] == [first + 1, first + 2]  # not first + 3
    assert res.tests[0].n_clusters == 2


def test_h6c_stops_with_an_error_instead_of_a_verdict_when_a_benefit_difference_is_not_finite(monkeypatch):
    """Ruling R21: a non-finite value in the input of a primary test stops the command."""
    real = h6c_dev.benefit_one

    def broken(seed, s):
        r = real(seed, s)
        return {**r, "difference": float("-inf")} if seed == DEV.base("G-out/noisy-or/40") else r

    monkeypatch.setattr(h6c_dev, "benefit_one", broken)
    with pytest.raises(ValueError, match="1 of 3 values .* are not finite; no verdict is printed"):
        confirm.h6c(DEV, theories=3, size=40, resamples=100)


def test_h6c_confirm_is_refused_with_unregistered_sizes_under_freeze(monkeypatch, capsys):
    monkeypatch.setattr(cli, "checked_out_commit", lambda: FAKE_COMMIT)
    monkeypatch.setattr(confirm, "h6c", lambda *a, **k: (_ for _ in ()).throw(AssertionError("generated")))
    assert cli.main(["measure", "h6c-confirm", "--freeze", FAKE_COMMIT, "--theories", "5"]) == 1
    assert "--theories 5" in capsys.readouterr().err
    assert cli.main(["measure", "h6c-confirm"]) == 1  # needs --freeze or --dev-seed0
    assert "--freeze" in capsys.readouterr().err


def test_run_json_has_no_hostname_user_or_absolute_path(tmp_path):
    """Records are published with the report: nothing that names the machine, the user or a folder goes into run.json."""
    import getpass
    import json
    import os

    res = confirm.h1(DEV, theories=2, sizes=(20,), resamples=100, test_sizes=(20,))
    confirm.write_records([res], DEV, tmp_path, f"measure h1 --dev-seed0 1 --out {tmp_path}")
    text = (tmp_path / "run.json").read_text()
    for private in (platform.node(), getpass.getuser(), os.path.expanduser("~"), str(tmp_path)):
        assert private not in text
    run = json.loads(text)
    assert "node" not in run and "<path>" in run["command"]
    assert run["machine"].startswith(platform.system())


def test_planted_share_outside_mode_is_of_the_aggregated_column():
    """Plan 2.1: the share of child groundings whose aggregated column is outside its most frequent value."""
    from mebn_learning.configs import preset
    from mebn_learning.core import Grounder
    from mebn_learning.generate import generate_config

    gs = generate_config(DEV.base("G-main/30"), preset("G-main", root_entities=30))
    g = gs.train
    gr = Grounder(g.schema, g.skeleton)
    checked = 0
    for child in g.theory.order:
        fam = g.theory.families[child]
        if not fam.features:
            continue
        facts = confirm._planted_facts(fam, [], gr, g.schema.attr(child).etype, g.values)
        for f in fam.features:
            col, _ = gr.column(g.schema.attr(child).etype, f, g.values)
            expected = 1 - np.bincount(col).max() / len(col)
            assert facts["planted_share_outside_mode"][confirm._slot_key(f.slot)] == pytest.approx(expected)
            checked += 1
    assert checked > 0


def test_k_counts_ties_by_the_rule_and_the_files_are_valid_json(tmp_path):
    import json

    iv = bs.Interval(0.7, 0.7, 0.8, np.array([0.7, 0.7, 0.8, 0.6]))
    assert iv.wrong_count(0.70, "above", inclusive=True) == 1  # recovery supports at lo >= 0.70: ties are right
    assert iv.wrong_count(0.70, "above") == 3  # a strict rule counts them as wrong
    iv = bs.Interval(0.05, 0.0, 0.05, np.array([0.05, 0.04, 0.06]))
    assert iv.wrong_count(0.05, "below", inclusive=True) == 1  # false gates support at hi <= 0.05
    assert iv.wrong_count(0.05, "below") == 2
    assert iv.wrong_side(0.05, "below", inclusive=True) == pytest.approx(1 / 3)
    # an empty data set gives NaN in the tests; the file holds null, not a bare NaN
    nan = float("nan")
    t = confirm.Test("x", nan, nan, nan, "above", 0.0, "inconclusive", nan, 0)
    res = confirm.Result("H1", [t], [], "inconclusive", [], 0, 0, {}, {})
    confirm.write_records([res], DEV, tmp_path)
    assert (
        json.loads((tmp_path / "tests.json").read_text(), parse_constant=lambda c: pytest.fail(c))[0]["point"] is None
    )


def test_scrub_removes_paths_after_an_equals_sign_too():
    assert (
        confirm._scrub("measure h1 --out=/Users/you/run --dev-seed0 1 --out2 ~/y")
        == "measure h1 --out=<path> --dev-seed0 1 --out2 <path>"
    )
    assert confirm._scrub("measure h1 --theories=200") == "measure h1 --theories=200"


def test_part_c_choice_equals_the_learners_on_development_theories():
    """R12, R13: A0 has gate search and the noisy-or must beat A0's own table: the measure counts what learn_theory does."""
    from mebn_learning import noisy_or
    from mebn_learning.configs import preset
    from mebn_learning.generate import generate_config
    from mebn_learning.learn import learn_theory

    s = h6c_dev.Settings(
        seed0=0, theories=1, root_entities=60, test_root_entities=40, margin=noisy_or.REGISTERED_MARGIN
    )
    compared = 0
    for seed in range(DEV.base("G-out/noisy-or/60"), DEV.base("G-out/noisy-or/60") + 4):
        r = h6c_dev.benefit_one(seed, s)
        if r is None:
            continue
        g = generate_config(seed, preset("G-out", mechanism="noisy-or", root_entities=60, test_fan_ins=())).train
        fam = learn_theory(
            g.schema, g.theory.order, g.skeleton, g.values, noisy_or_candidate=True, noisy_or_margin=s.margin
        )["families"][r["child"]]
        assert r["chosen"] == bool(fam.get("noisy_or", {}).get("chosen"))
        assert r["bic_gain_slots"] is None or r["bic_gain_slots"] >= r["bic_gain"]  # the old gain is the larger one
        compared += 1
    assert compared >= 2
    base = DEV.base("G-shift/60")
    for seed in range(base, base + 3):
        rows = h6c_dev.false_selection_one(seed, s)
        g = generate_config(seed, preset("G-shift", root_entities=60, test_fan_ins=())).train
        fams = learn_theory(
            g.schema, g.theory.order, g.skeleton, g.values, noisy_or_candidate=True, noisy_or_margin=s.margin
        )["families"]
        for row in rows:
            assert row["chosen"] == bool(fams[row["family"]].get("noisy_or", {}).get("chosen"))
            assert row["gain_slots"] >= row["gain"]
            compared += 1
    assert compared >= 4


def test_part_c_a0_runs_gate_search_and_the_learner_disagrees_with_the_old_slot_only_rule():
    """R12: A0 is learned with gate search. R13: one pinned family where the old rule and the learner differ."""
    from mebn_learning import noisy_or
    from mebn_learning.configs import preset
    from mebn_learning.core import Grounder
    from mebn_learning.generate import generate_config

    calls = []
    real = h6c_dev.map_family

    def spy(schema, g, values, child, cand, max_parents=2, search_gates=True):
        calls.append((max_parents, search_gates))
        return real(schema, g, values, child, cand, max_parents, search_gates)

    h6c_dev.map_family, saved = spy, h6c_dev.map_family
    try:
        s = h6c_dev.Settings(seed0=0, theories=1, root_entities=40, test_root_entities=30)
        h6c_dev.benefit_one(DEV.base("G-out/noisy-or/40"), s)
        seed = 8400011  # G-shift, 100 root entities, family A10 (found on development seeds)
        rows = h6c_dev.false_selection_one(seed, h6c_dev.Settings(seed0=0, root_entities=100))
    finally:
        h6c_dev.map_family = saved
    assert calls and all(c == (2, True) for c in calls)  # at most two parents, gate search on
    row = next(r for r in rows if r["family"] == "A10")
    g = generate_config(seed, preset("G-shift", root_entities=100, test_fan_ins=())).train
    slots = h6c_dev._candidates(g, "A10")
    old = noisy_or.best_candidate(g.schema, Grounder(g.schema, g.skeleton), g.values, "A10", slots, None, 5.0)
    assert old["chosen"] and old["bic_gain"] > 5  # the old rule (slots only) would count it as a false selection
    assert (
        not row["chosen"] and row["gain"] < row["gain_slots"]
    )  # A0's own table is better: the learner keeps the table


def test_worlds_are_recorded_for_every_data_set(tmp_path):
    """R14: the realised related instances per relation, per theory and world, for G-main, G-shift and G-out."""
    import json

    r1 = confirm.h1(DEV, theories=2, sizes=(20,), resamples=50, test_sizes=(20,))
    a, _b = confirm.h6(DEV, theories=2, size=30, resamples=50)
    c = confirm.h6c(DEV, theories=2, size=40, resamples=50)
    for res, expected in ((r1, {"G-main/20"}), (a, {"G-shift/30"}), (c, {"G-out/noisy-or/40", "G-shift/40"})):
        out = tmp_path / res.name.replace(" ", "")
        confirm.write_records([res], DEV, out)
        lines = [json.loads(x) for x in (out / "worlds.jsonl").read_text().splitlines()]
        assert {r["dataset"] for r in lines} == expected
        for r in lines:
            assert r["world"] == "train" or r["world"].startswith("test")
            for st in r["stats"].values():
                assert {"mean_related", "min", "max", "share_zero"} <= set(st)
        assert "worlds" not in (out / "records.jsonl").read_text().replace("worlds.jsonl", "")
        assert all("world" not in json.loads(x) for x in (out / "records.jsonl").read_text().splitlines())
    # every theory has its train world and each of its test worlds (G-shift: fan-ins 1, 3, 6, 12)
    gs = confirm._world_rows(
        1,
        30,
        confirm.generate_config(
            DEV.base("G-shift/30"), confirm.preset("G-shift", root_entities=30, test_fan_ins=confirm.FAN_INS)
        ),
    )
    assert [w["world"] for w in gs] == ["train", "test1", "test3", "test6", "test12"]


def test_low_support_part_of_the_excess_partitions_ex_a0(monkeypatch):
    """R14: the part of ex_a0 on rows fitted on fewer than 20 groundings, and the share of groundings there."""
    monkeypatch.setattr(confirm, "LOW_SUPPORT", 10**9)  # every row counts as low: the part is all of ex_a0
    rows = [r for r in confirm.gshift_theory((DEV.base("G-shift/40"), 40)) if "ex_a0" in r]
    assert rows
    for r in rows:
        for k, v in r["low_support"].items():
            assert v["share_low"] == 1.0 and v["excess_low"] == pytest.approx(r["ex_a0"][k])
    monkeypatch.setattr(confirm, "LOW_SUPPORT", 0)  # no row is low
    for r in (r for r in confirm.gshift_theory((DEV.base("G-shift/40"), 40)) if "ex_a0" in r):
        assert all(v == {"excess_low": 0.0, "share_low": 0.0} for v in r["low_support"].values())


def test_experiment_6_checks_are_recorded():
    """R14: the three training-data checks per G-shift family and for the noisy-or child."""
    rows = [r for r in confirm.gshift_theory((DEV.base("G-shift/40"), 40)) if "checks" in r]
    assert rows
    for r in rows:
        c = r["checks"]
        assert set(c) == {
            "cnt4_minus_a0", "cnt4_minus_best_one_parent", "degree_bf", "bic_gain_slots"
        }  # fmt: skip
    out = confirm.gout_theory((DEV.base("G-out/noisy-or/40"), 40, 5.0))
    rec = next((r for r in out if "checks" in r), None)
    if rec is not None:  # a development seed may not take the mechanism
        assert np.isfinite(rec["checks"]["cnt4_minus_a0"]) and rec["bic_gain_slots"] is not None
        assert "world_stats" not in rec


def test_check_one_worked_value():
    """Experiment 6, check (1) on eight groundings by hand: count table minus A0's table (here A0 has no parent).

    y = 0 0 0 1 0 1 1 1, count of the planted parent = 0 0 1 1 2 2 5 5, binned 0 0 1 1 2 2 3 3. BDeu with equivalent sample
    size 1: the count table has log marginal likelihood -7.5885, the table with no parent -6.8419, so check (1) is -0.7466
    (the count table is worse: eight cases do not pay for four rows).
    """
    from types import SimpleNamespace

    from mebn_learning.core import log_ml

    y = np.array([0, 0, 0, 1, 0, 1, 1, 1])
    count = np.array([0, 0, 1, 1, 2, 2, 5, 5])
    m = {"fs": SimpleNamespace(logml=np.array([log_ml(y, 2, [], [])])), "best": 0, "feats": [], "values": {}}
    g = SimpleNamespace(
        schema=None,
        column=lambda et, f, vals: (np.zeros(8, dtype=np.int64), 1),  # one-parent tables: a constant column = no parent
    )
    monkeypatch_variants = [SimpleNamespace(slot="s")]
    import mebn_learning.measure as measure_mod

    real_variants = measure_mod.variants
    measure_mod.variants = lambda schema, slot: monkeypatch_variants
    try:
        out = h6c_dev.training_checks(g, SimpleNamespace(r=2, etype="T"), y, m, [], [("s", count)])
    finally:
        measure_mod.variants = real_variants
    assert out["cnt4_minus_a0"] == pytest.approx(-7.5885 - (-6.8419), abs=1e-3)
    assert out["cnt4_minus_a0"] == pytest.approx(-0.7466, abs=1e-3)
    assert out["cnt4_minus_best_one_parent"] == pytest.approx(
        -0.7466, abs=1e-3
    )  # the best one-parent table here is no parent
    assert out["degree_bf"] is None  # no slot given: nothing to add


def _gshift_world(size=60, seed_offset=0):
    from mebn_learning.configs import preset
    from mebn_learning.core import Grounder
    from mebn_learning.generate import generate_config

    gs = generate_config(
        DEV.base(f"G-shift/{size}") + seed_offset, preset("G-shift", root_entities=size, test_fan_ins=(1, 3))
    )
    return gs, Grounder(gs.train.schema, gs.train.skeleton)


def test_r15_check_one_compares_with_the_best_one_parent_table_on_the_same_slot():
    """The count table minus the best table with one parent on that slot (no gate); null for MODE-only families."""
    from mebn_learning.core import log_ml, variants
    from mebn_learning.learn import map_family

    seen = 0
    for off in range(4):
        gs, gr = _gshift_world(seed_offset=off)
        g = gs.train
        for child, fam in g.theory.families.items():
            if not any(not st.fwd for f in fam.features for st in f.slot.path):
                continue
            a = g.schema.attr(child)
            cand = h6c_dev._candidates(g, child)
            m = map_family(g.schema, gr, g.values, child, cand, 2, True)
            m["values"] = g.values
            parents, deg = h6c_dev.shift_inputs(gr, a, fam, g.values, m)
            out = h6c_dev.training_checks(gr, a, g.values[child], m, deg, parents)
            anys = [f for f in fam.features if f.agg[0] == "ANY" and any(not st.fwd for st in f.slot.path)]
            if not anys:  # MODE-only (or VALUE-only) to-many parents: no single state to count
                assert out["cnt4_minus_best_one_parent"] is None
                continue
            expected = []
            for f in anys:
                c4 = np.minimum(gr.counts(a.etype, f.slot, g.values)[:, f.agg[1]], 3)
                best = max(
                    log_ml(g.values[child], a.r, [c], [cd])
                    for c, cd in (gr.column(a.etype, v, g.values) for v in variants(g.schema, f.slot))
                )
                expected.append(log_ml(g.values[child], a.r, [c4], [4]) - best)
            assert out["cnt4_minus_best_one_parent"] == pytest.approx(max(expected))
            assert np.isfinite(out["cnt4_minus_a0"])  # kept beside it, from the same count tables
            seen += 1
    assert seen > 0


def test_r15_check_two_carries_a0s_gate_on_both_sides():
    from mebn_learning.core import log_ml
    from mebn_learning.learn import map_family

    gs, gr = _gshift_world()
    g = gs.train
    child = next(c for c, f in g.theory.families.items() if any(not st.fwd for x in f.features for st in x.slot.path))
    a = g.schema.attr(child)
    cand = h6c_dev._candidates(g, child)
    m = map_family(g.schema, gr, g.values, child, cand, 2, False)  # no gate found by search: force one
    m["values"] = g.values
    rng = np.random.default_rng(3)
    m["mask"] = rng.random(len(g.values[child])) < 0.6
    slot = next(sl for sl in cand if any(not st.fwd for st in sl.path))
    y = g.values[child]
    cols = [gr.column(a.etype, f, g.values)[0] for f in m["feats"]]
    cards = [gr.column(a.etype, f, g.values)[1] for f in m["feats"]]
    d = gr.counts(a.etype, slot, g.values).sum(axis=1)
    hi = (d > np.median(d)).astype(np.int64)
    with_gate = log_ml(y, a.r, cols + [hi], cards + [2], 1.0, m["mask"]) - log_ml(y, a.r, cols, cards, 1.0, m["mask"])
    no_gate = log_ml(y, a.r, cols + [hi], cards + [2]) - log_ml(y, a.r, cols, cards)
    out = h6c_dev.training_checks(gr, a, y, m, [slot], [])
    assert out["degree_bf"] == pytest.approx(with_gate) and with_gate != pytest.approx(no_gate)
    m["feats"] = []  # and null when A0 chose no to-many parent (shift_inputs gives no slot)
    assert h6c_dev.shift_inputs(gr, a, gs.train.theory.families[child], g.values, m)[1] == []
    assert h6c_dev.training_checks(gr, a, y, m, [], [])["degree_bf"] is None


def test_r16_records_name_the_planted_to_many_parents_and_their_reach():
    rows = [r for r in confirm.gshift_theory((DEV.base("G-shift/40"), 40)) if "planted_parents" in r]
    assert rows
    for r in rows:
        assert r["planted_parents"]
        for pp in r["planted_parents"]:
            assert pp["slot"].startswith("<") or "<" in pp["slot"]  # a backward step: to-many
            assert pp["agg"][0] in ("VALUE", "ANY", "MODE")
            assert set(pp["mean_related"]) == {"train", "test1", "test3", "test6", "test12"}
            assert all(v >= 0 for v in pp["mean_related"].values())
            # the reach grows with the test fan-in (the shift the part is about)
            assert pp["mean_related"]["test12"] > pp["mean_related"]["test1"]
    s = h6c_dev.Settings(seed0=0, theories=1, root_entities=40, test_root_entities=30)
    frows = h6c_dev.false_selection_one(DEV.base("G-shift/40"), s)
    assert all(r["planted_parents"] and set(r["planted_parents"][0]["mean_related"]) == {"train"} for r in frows)
    rec = h6c_dev.benefit_one(DEV.base("G-out/noisy-or/40"), s)
    if rec is not None:
        pp = rec["planted_parents"][0]
        assert "counted_state" in pp and set(pp["mean_related"]) == {"train", "test12"}


def test_cnt4_minus_a0_uses_the_count_tables_of_check_one_not_the_first_parent():
    """R15: with a MODE first parent and an ANY second parent, the check follows the ANY count (the old value differed)."""
    from mebn_learning.core import Feature, log_ml
    from mebn_learning.learn import map_family

    gs, gr = _gshift_world()
    g = gs.train
    child = next(c for c, f in g.theory.families.items() if any(not st.fwd for x in f.features for st in x.slot.path))
    fam = g.theory.families[child]
    a = g.schema.attr(child)
    slot = next(x.slot for x in fam.features if any(not st.fwd for st in x.slot.path))
    stub = type("F", (), {"features": [Feature(slot, ("MODE",)), Feature(slot, ("ANY", 1))]})()
    cand = h6c_dev._candidates(g, child)
    m = map_family(g.schema, gr, g.values, child, cand, 2, True)
    m["values"] = g.values
    parents, deg = h6c_dev.shift_inputs(gr, a, stub, g.values, m)
    assert len(parents) == 1  # the MODE parent has no count state
    out = h6c_dev.training_checks(gr, a, g.values[child], m, deg, parents)
    y = g.values[child]
    any_count = np.minimum(gr.counts(a.etype, slot, g.values)[:, 1], 3)
    total = np.minimum(
        gr.counts(a.etype, slot, g.values).sum(axis=1), 3
    )  # what the old code counted for a MODE first parent
    a0 = m["fs"].logml[m["best"]]
    assert out["cnt4_minus_a0"] == pytest.approx(log_ml(y, a.r, [any_count], [4]) - a0)
    assert out["cnt4_minus_a0"] != pytest.approx(log_ml(y, a.r, [total], [4]) - a0)
    only_mode = type("F", (), {"features": [Feature(slot, ("MODE",))]})()
    none_parents, _ = h6c_dev.shift_inputs(gr, a, only_mode, g.values, m)
    nothing = h6c_dev.training_checks(gr, a, y, m, deg, none_parents)
    assert nothing["cnt4_minus_a0"] is None and nothing["cnt4_minus_best_one_parent"] is None


def test_reference_platform_needs_platform_python_minor_numpy_and_scipy_to_match(monkeypatch):
    import scipy

    ref = (confirm.REFERENCE_PLATFORM, "3.11.18", confirm.REFERENCE_NUMPY, confirm.REFERENCE_SCIPY)
    cases = (
        (ref, True),
        ((ref[0], "3.11.9", ref[2], ref[3]), True),  # the patch version is free
        ((ref[0], "3.13.18", ref[2], ref[3]), False),
        (("macOS-26.0-arm64-arm-64bit", *ref[1:]), False),
        (("Linux-6.8-x86_64", *ref[1:]), False),
        ((ref[0], ref[1], "2.5.5", ref[3]), False),
        ((ref[0], ref[1], ref[2], "1.18.1"), False),
    )
    for (name, python, numpy_v, scipy_v), expected in cases:
        monkeypatch.setattr(platform, "platform", lambda n=name: n)
        monkeypatch.setattr(platform, "python_version_tuple", lambda v=python: tuple(v.split(".")))
        monkeypatch.setattr(np, "__version__", numpy_v)
        monkeypatch.setattr(scipy, "__version__", scipy_v)
        assert confirm.is_reference_platform() is expected
