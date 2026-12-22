"""The cases of H9 (#1758): the shape the Java test ``H9Test`` relies on."""

import json

import pytest

from mebn_learning import h9


def test_one_theory_has_ten_cases_of_five_queries_within_the_limits(tmp_path, capsys):
    assert h9.main([str(tmp_path), "--seeds", "1"]) == 0
    assert (
        "h9-01: 10 cases of 5 queries; references left out: 0" in capsys.readouterr().out
    )  # plan 2.3, asserted in the harness too
    d = tmp_path / "h9-01"
    assert (d / "theory.json").exists()
    refs = json.loads((d / "references.json").read_text())
    assert refs["training_world"]["references_left_out"] == 0 and refs["training_world"]["relation_rows_checked"] > 0
    assert refs["all_worlds"]["relation_rows_checked"] > refs["training_world"]["relation_rows_checked"]
    cases = sorted(d.glob("case-*.json"))
    assert len(cases) == h9.CASES == 10
    for c in cases:
        fx = json.loads(c.read_text())
        assert len(fx["queries"]) == h9.QUERIES == 5
        assert "dropped_too_big" in fx["selection"] and "dropped_zero_probability_evidence" in fx["selection"]
        sel = fx["selection"]
        assert sel["candidates"] >= 5 and sel["excluded_over_2^20_cells"] >= 0 and sel["worlds_drawn"] >= 1
        kinds = [q["kind"] for q in fx["queries"]]
        assert kinds.count("all_causes") <= 1 and kinds.count("hidden_cause") >= 3 and kinds.count("descendant") >= 1
        for q in fx["queries"]:
            assert h9.cells(q) <= h9.MAX_CELLS
            assert all(r["count"] <= h9.MAX_RELATED for r in q["related"])
            assert abs(sum(q["expected"]) - 1.0) < 1e-9
    cov = json.loads((d / "coverage.json").read_text())
    assert cov, "the theory has families with a parent"
    for fam, c in cov.items():
        assert c["hidden"] >= 1, f"{fam} has no hidden-cause query"
        if c["to_many_family"]:
            assert c["many"] >= 1, f"{fam} has no query with a hidden instance of a to-many slot"


def test_a_world_with_a_relation_row_without_a_target_is_counted():
    import numpy as np

    from mebn_learning.core import FK, Schema, Skeleton
    from mebn_learning.learn import reference_rows

    schema = Schema(["A", "B"], [FK("f", "B", "A")], [], {})
    ok = Skeleton({"A": 2, "B": 3}, {"f": np.array([0, 1, 1])})
    assert reference_rows(schema, ok) == (3, 0)
    outside = Skeleton({"A": 2, "B": 3}, {"f": np.array([0, -1, 2])})  # one null, one past the end
    assert reference_rows(schema, outside) == (3, 2)
    short = Skeleton({"A": 2, "B": 3}, {"f": np.array([0, 1])})  # a source row with no entry at all
    assert reference_rows(schema, short) == (3, 1)


def _first_all_causes(out) -> set:
    """The (attribute, entity) of the all-causes query that each case of an uncapped run drew first."""
    cases = [json.loads(f.read_text()) for f in sorted((out / "h9-01").glob("case-*.json"))]
    return {(q["attr"], q["entity"]) for fx in cases for q in fx["queries"] if q["kind"] == "all_causes"}


asked: list = []  # the require_citable the cap passed to check_engine


def _both(cells: int) -> dict:
    """The sizes of a query that has ``cells`` cells in both forms, as the two-form sizes pass gives them."""
    return {
        "largest_clique_cells": cells,
        "direct_largest_clique_cells": cells,
        "hub_largest_clique_cells": cells,
        "larger_form": "equal",
    }


def _sizer(monkeypatch, too_big):
    """A stand-in for the Java sizes pass: the size of a one-query fixture is 10**9 cells in both forms when ``too_big(query)``, else 100."""
    from mebn_learning import h9_run

    def fake(theory, fixture, name="h9-00", classpath=None, java=None, workdir=None):
        return [_both(10**9 if too_big(q) else 100) for q in fixture["queries"]]

    monkeypatch.setattr(h9_run, "size_case", fake)
    engine = {
        "core_source": "/repo/target/classes/",
        "core_commit": "abc",
        "plugin_source": "/repo/p/",
        "plugin_commit": "abc",
        "harness_source": "/repo/h/",
        "harness_commit": "abc",
        "core_has_2124_tolerance": True,
        "core_has_2109_min_fill": True,
        "core_has_2151_restarts": True,
        "plugin_has_2093": True,
        "java": "21",
    }
    asked.clear()

    def check(classpath=None, java=None, allow_old_core=False, require_citable=False):
        asked.append(require_citable)
        return engine, 0

    monkeypatch.setattr(h9_run, "check_engine", check)


def test_a_forced_small_cap_redraws_only_the_big_query_and_keeps_its_kind_and_the_world(tmp_path, monkeypatch):
    base = tmp_path / "base"
    assert h9.main([str(base), "--seeds", "1"]) == 0
    big = _first_all_causes(base)
    _sizer(monkeypatch, lambda q: q["kind"] == "all_causes" and (q["attr"], q["entity"]) in big)
    capped = tmp_path / "capped"
    assert h9.main([str(capped), "--seeds", "1", "--cap", "1000"]) == 0
    for case in range(h9.CASES):
        a = json.loads((base / "h9-01" / f"case-{case:02d}.json").read_text())
        b = json.loads((capped / "h9-01" / f"case-{case:02d}.json").read_text())
        assert b["selection"]["worlds_drawn"] == a["selection"]["worlds_drawn"], "the world is kept, not drawn again"
        kinds = [q["kind"] for q in b["queries"]]
        assert kinds.count("all_causes") == 1 and kinds.count("hidden_cause") == 3 and kinds.count("descendant") == 1
        assert [q for q in b["queries"] if q["kind"] != "all_causes"] == [
            q | {"largest_clique_cells": 100, "direct_largest_clique_cells": 100, "hub_largest_clique_cells": 100}
            for q in a["queries"]
            if q["kind"] != "all_causes"
        ], "the queries that fit are the ones drawn without a cap"
        assert all((q["attr"], q["entity"]) not in big for q in b["queries"] if q["kind"] == "all_causes")
    rep = json.loads((capped / "size-cap.json").read_text())
    assert rep["cap_cells"] == 1000 and rep["not_drawn"] == [] and rep["queries_kept"] == h9.CASES * h9.QUERIES
    assert rep["redrawn"] == len(rep["redrawn_queries"]) == sum(rep["redrawn_by_kind"].values()) > 0
    assert set(rep["redrawn_by_kind"]) == {"all_causes"} and all(
        r["largest_clique_cells"] == 10**9 for r in rep["redrawn_queries"]
    )
    assert abs(rep["redrawn_share"] - rep["redrawn"] / rep["queries_sized"]) < 1e-12
    md = (capped / "size-cap.md").read_text()
    assert (
        "L = 1,000 cells" in md
        and "| all_causes |" in md
        and "1,000,000,000" in md
        and "None: every query was drawn" in md
    )


def _two_form_sizer(monkeypatch, big_form, too_big):
    """A stand-in for the two-form sizes pass (R45): ``big_form`` of a query for which ``too_big(query)`` has 10**9 cells, the other form 10; any other
    query has 100 cells in both forms. ``largest_clique_cells`` is the larger, as the Java side gives it."""
    from mebn_learning import h9_run

    _sizer(monkeypatch, lambda q: False)  # the engine check

    def fake(theory, fixture, name="h9-00", classpath=None, java=None, workdir=None):
        out = []
        for q in fixture["queries"]:
            if too_big(q):
                sizes = {"direct": 10, "hub": 10, big_form: 10**9}
            else:
                sizes = {"direct": 100, "hub": 100}
            out.append(
                {
                    "largest_clique_cells": max(sizes.values()),
                    "direct_largest_clique_cells": sizes["direct"],
                    "hub_largest_clique_cells": sizes["hub"],
                }
            )
        return out

    monkeypatch.setattr(h9_run, "size_case", fake)


def test_the_cap_redraws_a_query_whose_direct_form_alone_is_above_l(tmp_path, monkeypatch):
    # R45: the hub form of these queries is far under L (10 cells); only the direct form, the one H9 judges, is above it, and that is enough
    base = tmp_path / "base"
    assert h9.main([str(base), "--seeds", "1"]) == 0
    big = _first_all_causes(base)
    _two_form_sizer(monkeypatch, "direct", lambda q: q["kind"] == "all_causes" and (q["attr"], q["entity"]) in big)
    capped = tmp_path / "capped"
    assert h9.main([str(capped), "--seeds", "1", "--cap", "1000"]) == 0
    rep = json.loads((capped / "size-cap.json").read_text())
    assert rep["redrawn"] > 0 and rep["redrawn_by_form"] == {
        "direct_only": rep["redrawn"],
        "hub_only": 0,
        "both": 0,
        "unknown": 0,
    }
    for r in rep["redrawn_queries"]:
        assert (r["attr"], r["entity"]) in big and r["forms_over_cap"] == ["direct"]
        assert (
            r["direct_largest_clique_cells"] == r["largest_clique_cells"] == 10**9
            and r["hub_largest_clique_cells"] == 10
        )
    for case in range(h9.CASES):
        b = json.loads((capped / "h9-01" / f"case-{case:02d}.json").read_text())
        assert all((q["attr"], q["entity"]) not in big for q in b["queries"] if q["kind"] == "all_causes")
        # every kept query carries both forms' sizes, each within L
        assert all(
            q["direct_largest_clique_cells"] <= 1000 and q["hub_largest_clique_cells"] <= 1000 for q in b["queries"]
        )
    md = (capped / "size-cap.md").read_text()
    assert "either** form's largest clique is above L" in md
    assert f"| the direct form only (the hub form within L) | {rep['redrawn']} |" in md
    assert "| 1,000,000,000 | 1,000,000,000 | 10 | direct |" in md


def test_the_cap_redraws_a_query_whose_hub_form_alone_is_above_l(tmp_path, monkeypatch):
    base = tmp_path / "base"
    assert h9.main([str(base), "--seeds", "1"]) == 0
    big = _first_all_causes(base)
    _two_form_sizer(monkeypatch, "hub", lambda q: q["kind"] == "all_causes" and (q["attr"], q["entity"]) in big)
    capped = tmp_path / "capped"
    assert h9.main([str(capped), "--seeds", "1", "--cap", "1000"]) == 0
    rep = json.loads((capped / "size-cap.json").read_text())
    assert rep["redrawn"] > 0 and rep["redrawn_by_form"]["hub_only"] == rep["redrawn"]
    assert all(r["forms_over_cap"] == ["hub"] for r in rep["redrawn_queries"])


@pytest.mark.parametrize(
    "size",
    [100, {"largest_clique_cells": 100}, {"largest_clique_cells": 100, "direct_largest_clique_cells": 100}],
    ids=["plain number", "no form", "direct form only"],
)
def test_the_cap_refuses_a_size_without_both_forms(tmp_path, monkeypatch, size):
    """Review of #2418: with --cap, a sizer that sizes one form (or none) is refused, never taken as the size of a single form."""
    from mebn_learning import h9_run

    _sizer(monkeypatch, lambda q: False)
    monkeypatch.setattr(h9_run, "size_case", lambda theory, fixture, **kw: [size for _ in fixture["queries"]])
    with pytest.raises(ValueError, match="both forms"):
        h9.main([str(tmp_path), "--seeds", "1", "--cap", "1000"])


def test_the_same_seed_gives_the_same_draw_with_a_cap(tmp_path, monkeypatch):
    base = tmp_path / "base"
    assert h9.main([str(base), "--seeds", "1"]) == 0
    big = _first_all_causes(base)
    _sizer(monkeypatch, lambda q: (q["attr"], q["entity"]) in big)
    for name in ("one", "two"):
        assert h9.main([str(tmp_path / name), "--seeds", "1", "--cap", "1000"]) == 0
    for f in sorted((tmp_path / "one").rglob("*.json")):
        assert f.read_text() == (tmp_path / "two" / f.relative_to(tmp_path / "one")).read_text(), f.name


def test_a_kind_that_reaches_the_maximum_attempts_is_reported_as_not_drawn(tmp_path, monkeypatch):
    monkeypatch.setattr(h9, "MAX_ATTEMPTS", 3)
    _sizer(monkeypatch, lambda q: q["kind"] == "all_causes")
    assert h9.main([str(tmp_path), "--seeds", "1", "--cap", "1000"]) == 0
    rep = json.loads((tmp_path / "size-cap.json").read_text())
    assert (
        rep["max_attempts"] == 3
        and len(rep["not_drawn"]) == h9.CASES
        and rep["queries_kept"] == h9.CASES * (h9.QUERIES - 1)
    )
    assert all(r["kind"] == "all_causes" and r["redrawn_for_size"] == 3 and r["missing"] == 1 for r in rep["not_drawn"])
    assert all(r["not_drawn_reason"] == "max_attempts" for r in rep["not_drawn"])
    assert rep["not_drawn_by_kind_and_reason"] == {"all_causes: max_attempts": h9.CASES}
    case = json.loads((tmp_path / "h9-01" / "case-00.json").read_text())
    assert [q["kind"] for q in case["queries"]].count("all_causes") == 0 and len(
        case["selection"]["size_not_drawn"]
    ) == 1
    assert (
        "## Not drawn" in (tmp_path / "size-cap.md").read_text()
        and "| h9-01 | 0 | all_causes | 1 | 3 | 3 |" in (tmp_path / "size-cap.md").read_text()
    )


def test_the_cap_constant_is_the_frozen_l():
    """Entry 53 (R39, R44, R45): L = 530,000 cells, the largest clique over both forms (531,441) rounded down to two significant figures;
    ``--cap`` without a value uses it."""
    assert h9.SIZE_CAP_CELLS == 530000 and h9.resolve_cap(-1) == 530000 and h9.resolve_cap(1000) == 1000


def test_the_cap_constant_fails_while_it_is_unset(tmp_path, monkeypatch):
    import pytest

    monkeypatch.setattr(h9, "SIZE_CAP_CELLS", None)
    with pytest.raises(SystemExit, match="not fixed"):
        h9.main([str(tmp_path), "--seeds", "1", "--cap"])


def test_without_a_cap_nothing_is_sized_and_no_size_file_is_written(tmp_path):
    assert h9.main([str(tmp_path), "--seeds", "1"]) == 0
    assert not (tmp_path / "size-cap.json").exists()
    assert "size_cap_cells" not in json.loads((tmp_path / "h9-01" / "case-00.json").read_text())["selection"]


def test_the_cap_refuses_an_engine_that_cannot_run_h9_and_the_report_names_the_engine(tmp_path, monkeypatch, capsys):
    from mebn_learning import h9_run

    monkeypatch.setattr(
        h9_run,
        "engine_info",
        lambda classpath=None, java=None: {"core_has_2124_tolerance": True, "core_source": "a", "plugin_source": "b"},
    )
    assert h9.main([str(tmp_path), "--seeds", "1", "--cap", "1000"]) == 4
    assert h9_run.ENGINE_REFUSAL in capsys.readouterr().err
    assert not (tmp_path / "h9-01").exists()  # refused before anything was drawn
    _sizer(monkeypatch, lambda q: False)
    assert h9.main([str(tmp_path), "--seeds", "1", "--cap", "1000"]) == 0
    report = json.loads((tmp_path / "size-cap.json").read_text())
    assert report["engine"]["core_has_2151_restarts"] is True
    assert "## Engine used" in (tmp_path / "size-cap.md").read_text()


def test_a_size_pass_that_hit_the_safety_net_stops_the_draw(monkeypatch):
    import pytest

    from mebn_learning import h9_run, mtheory

    class Done:
        returncode = 0
        stdout = 'H9S {"key":"h9-00:case-00:0","largest_clique_cells":5,"triangulation":{"safety_net_fired":true}}\n'
        stderr = ""

    monkeypatch.setattr(h9_run.subprocess, "run", lambda *a, **k: Done())
    monkeypatch.setattr(h9_run.mtheory, "java_command", lambda *a, **k: ["java"])
    with pytest.raises(mtheory.JavaSideError, match="safety net"):
        h9_run.size_case({}, {"queries": [{}]}, "h9-00")


def test_a_kind_with_no_more_candidates_before_the_maximum_is_reported_with_its_own_reason():
    log = {
        "cases": 1,
        "queries_kept": 4,
        "redrawn": [],
        "not_drawn": [
            {
                "theory": "t",
                "case": 0,
                "kind": "descendant",
                "missing": 1,
                "redrawn_for_size": 2,
                "max_attempts": 20,
                "not_drawn_reason": "no_candidates",
            },
            {
                "theory": "t",
                "case": 1,
                "kind": "descendant",
                "missing": 1,
                "redrawn_for_size": 20,
                "max_attempts": 20,
                "not_drawn_reason": "max_attempts",
            },
        ],
    }
    rep = h9.size_report(1000, 20, log)
    assert rep["not_drawn_by_kind_and_reason"] == {"descendant: no_candidates": 1, "descendant: max_attempts": 1}
    md = h9.render_size_report(rep)
    assert "| no_candidates |" in md and "descendant: max_attempts = 1" in md


def test_a_family_left_without_its_class_b_check_by_a_not_drawn_query_is_listed_and_nothing_is_moved():
    cov = {
        "A": {"hidden": 2, "many": 0, "to_many_family": True},
        "B": {"hidden": 0, "many": 0, "to_many_family": False},
        "C": {"hidden": 3, "many": 1, "to_many_family": True},
    }
    gaps = h9.coverage_gaps("h9-01", cov)
    assert [g["family"] for g in gaps] == ["A", "B"]
    log = {"cases": 1, "queries_kept": 4, "redrawn": [], "not_drawn": [], "coverage_gaps": gaps}
    md = h9.render_size_report(h9.size_report(1000, 20, log))
    assert "## Coverage: families left without their class B check" in md and "| h9-01 | A | 2 | 0 | True |" in md


def test_a_family_left_without_its_class_b_check_is_marked_in_coverage_json_and_listed(tmp_path, monkeypatch):
    monkeypatch.setattr(h9, "MAX_ATTEMPTS", 2)
    _sizer(monkeypatch, lambda q: q["kind"] == "hidden_cause")  # every hidden-cause query is above the cap
    assert h9.main([str(tmp_path), "--seeds", "1", "--cap", "1000"]) == 0
    rep = json.loads((tmp_path / "size-cap.json").read_text())
    assert {r["kind"] for r in rep["not_drawn"]} == {"hidden_cause"}
    cov = json.loads((tmp_path / "h9-01" / "coverage.json").read_text())
    marked = {a for a, c in cov.items() if c.get("unchecked_reason") == "size_cap"}
    assert marked and marked == {g["family"] for g in rep["coverage_gaps"]}
    md = (tmp_path / "size-cap.md").read_text()
    assert "## Coverage: families left without their class B check" in md
    assert all(f"| h9-01 | {a} |" in md for a in marked)


def test_the_freeze_cap_refuses_the_old_core_flag(tmp_path, capsys):
    import pytest

    with pytest.raises(SystemExit) as e:
        h9.main([str(tmp_path), "--seeds", "1", "--cap", "--allow-old-core"])
    assert e.value.code == 2 and "--allow-old-core" in capsys.readouterr().err


def test_an_all_causes_not_drawn_row_leaves_an_unchecked_family_unmarked(tmp_path, monkeypatch):
    monkeypatch.setattr(h9, "MAX_ATTEMPTS", 2)
    _sizer(monkeypatch, lambda q: q["kind"] == "all_causes")  # only the all-causes queries are above the cap
    new_coverage = h9.new_coverage
    monkeypatch.setattr(
        h9,
        "new_coverage",
        lambda theory: {**new_coverage(theory), "ZZ": {"hidden": 0, "many": 0, "to_many_family": False}},
    )
    assert h9.main([str(tmp_path), "--seeds", "1", "--cap", "1000"]) == 0
    rep = json.loads((tmp_path / "size-cap.json").read_text())
    assert {r["kind"] for r in rep["not_drawn"]} == {"all_causes"} and rep["coverage_gaps"] == []
    cov = json.loads((tmp_path / "h9-01" / "coverage.json").read_text())
    # the fixture must really contain a family without its class B check (hidden == 0), left unstamped because no hidden-cause query was removed; the learned theories
    # of the development seeds never have one, so the test adds it to the coverage table and fails if it is not there
    assert cov["ZZ"]["hidden"] == 0
    assert not any("unchecked_reason" in c for c in cov.values())
    assert "## Coverage: families left" not in (tmp_path / "size-cap.md").read_text()


def test_only_a_family_whose_hidden_cause_query_the_cap_removed_is_stamped():
    cov = {
        "A": {"hidden": 0, "many": 0, "to_many_family": True},
        "B": {"hidden": 0, "many": 0, "to_many_family": False},
    }
    assert [g["family"] for g in h9.coverage_gaps("h9-01", cov, {"A"})] == [
        "A"
    ]  # B was never covered for another reason: not stamped
    assert h9.coverage_gaps("h9-01", cov, set()) == []


def test_the_confirmatory_cap_requires_a_citable_engine_and_a_value_cap_does_not(tmp_path, monkeypatch):
    _sizer(monkeypatch, lambda q: False)
    monkeypatch.setattr(h9, "SIZE_CAP_CELLS", 1700000)
    assert h9.main([str(tmp_path / "a"), "--seeds", "1", "--cap"]) == 0
    assert asked == [True]
    asked.clear()
    assert h9.main([str(tmp_path / "b"), "--seeds", "1", "--cap", "1000"]) == 0
    assert asked == [False]


def test_h9_builds_the_registered_worlds(tmp_path):
    """R24, R25, R41: training on G-main/200 (fan-in 3); query worlds of 2 root entities at fan-in 2, rejection to at most 8 related instances."""
    import inspect

    from mebn_learning.configs import preset
    from mebn_learning.generate import generate_config

    cfg = h9.training_config()
    assert cfg == preset("G-main", root_entities=200)  # nothing else overridden
    assert cfg.root_entities == h9.TRAIN_ROOTS == 200 and cfg.fan_in == h9.TRAIN_FAN_IN == 3
    train = generate_config(1, cfg).train
    t0, t1 = train.schema.types[0], train.schema.types[1]
    assert (
        train.skeleton.n[t0] == 200 and train.skeleton.n[t1] == 600
    )  # root entities and fan-in, read back from the drawn training world
    assert h9.QUERY_ROOTS == 2 and h9.QUERY_FAN_IN == 2 and h9.MAX_RELATED == 8 and h9.WORLD_ATTEMPTS == 1000
    assert (
        h9.P_SUBCLASS == cfg.subclass_probability == 0.5
    )  # the query worlds get G-main's subclass probability, as the training world does
    # the query worlds: read the root entities and the fan-in of drawn cases back from their findings files
    assert h9.main([str(tmp_path), "--seeds", "1"]) == 0
    for c in sorted((tmp_path / "h9-01").glob("case-*.json")):
        fx = json.loads(c.read_text())
        assert len(fx["entities"][t0]) == 2 and len(fx["entities"][t1]) == 4, c.name
        assert all(r["count"] <= 8 for q in fx["queries"] for r in q["related"])
    # rejection, not truncation: the world is the generator's own draw from [seed, case, attempt]
    assert fx["selection"]["worlds_drawn"] >= 1
    assert "np.random.default_rng([seed, case, attempt])" in inspect.getsource(h9.draw_case)
    # R25's report: the share of worlds accepted and the attempts per case, per theory and in total
    w = json.loads((tmp_path / "worlds.json").read_text())
    assert (
        [r["theory"] for r in w["per_theory"]] == ["h9-01"]
        and w["total"]["cases_drawn"] == 10
        and w["total"]["cases_not_drawn"] == 0
    )
    assert (
        w["total"]["worlds_drawn"] >= 10
        and 0 < w["total"]["accepted_share"] <= 1
        and w["total"]["attempts_max"] >= w["total"]["attempts_mean"] >= 1
    )
    assert "| total |" in (tmp_path / "worlds.md").read_text()


def test_a_case_that_reaches_the_world_attempt_bound_is_reported_as_not_drawn(tmp_path, monkeypatch, capsys):
    """R25: a case at the maximum is reported as not drawn (an R23 outcome), no case file is written, and the run goes on."""
    monkeypatch.setattr(h9, "WORLD_ATTEMPTS", 0)  # a tiny bound: no world can be drawn
    assert h9.main([str(tmp_path), "--seeds", "1"]) == 0
    assert not list((tmp_path / "h9-01").glob("case-*.json"))
    w = json.loads((tmp_path / "worlds.json").read_text())
    assert w["total"]["cases_not_drawn"] == 10 and w["total"]["cases_drawn"] == 0 and w["total"]["accepted_share"] == 0
    assert "10 not drawn" in capsys.readouterr().out
    assert (
        "| h9-01 | 0 | 10 |" in (tmp_path / "worlds.md").read_text()
    )  # the row, not the header, which says "not drawn" anyway


def test_h9_parameters_are_the_registered_ones():
    """Every constant of h9.py against the freeze record (entries 31 to 50): see the audit in the pull request of #2372."""
    import hashlib
    import inspect

    assert (h9.CASES, h9.QUERIES, h9.MAX_RELATED, h9.MAX_CELLS) == (
        10,
        5,
        8,
        1 << 20,
    )  # R24 (10 x 5), 8 related instances, the exporter's guard
    assert (
        h9.TRAIN_FAN_IN == 3 and h9.QUERY_FAN_IN == 2 and h9.MAX_ATTEMPTS == 20 and h9.EVIDENCE_DRAWS == 2
    )  # amendment 4 (#2138): attempts per kind, fixed in the code before the run
    assert list(h9.SEEDS) == list(range(1, 21))  # development seeds (R24); a confirmatory run passes --seeds
    assert inspect.signature(h9.draw_queries).parameters["max_attempts"].default == h9.MAX_ATTEMPTS
    assert h9.SIZE_CAP_CELLS is None or isinstance(
        h9.SIZE_CAP_CELLS, int
    )  # set to L by the run freeze (entry 45), in its own line

    def seed_base(run_freeze_commit: str, data_set: str) -> int:  # plan 1, rule 2: the formula of entry 50, as recorded
        return int(hashlib.sha256(f"{run_freeze_commit}:{data_set}".encode()).hexdigest()[:8], 16)

    base = seed_base("9f8e15b6edff677264c057b1878773aafb67aca9", "H9/theories")
    assert (
        base == 3822548701
    )  # entry 50: S = H9/theories (the formula as recorded; part 4 lists the seeds it skips, no code here does)
