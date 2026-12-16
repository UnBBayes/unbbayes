"""The cases of H9 (#1758): the shape the Java test ``H9Test`` relies on."""

import json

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


def test_a_case_with_a_query_above_the_size_cap_is_drawn_again_and_the_count_is_kept(tmp_path, monkeypatch):
    from mebn_learning import h9_run

    calls = []

    def fake(theory, fixture, name="h9-00", classpath=None, java=None, workdir=None):
        calls.append(name)
        n = len(fixture["queries"])
        return (
            [5_000] * (n - 1) + [10**9] if len(calls) == 1 else [100 + i for i in range(n)]
        )  # the first draw has one query above the cap

    monkeypatch.setattr(h9_run, "size_case", fake)
    assert h9.main([str(tmp_path), "--seeds", "1", "--cap", "400000000"]) == 0
    log = json.loads((tmp_path / "size-cap.json").read_text())
    assert (
        log["cap_cells"] == 400_000_000
        and log["cases"] == h9.CASES
        and log["worlds_redrawn"] == 1
        and log["queries_above_cap"] == 1
    )
    assert log["queries_sized"] == h9.CASES * h9.QUERIES and len(calls) == h9.CASES + 1
    first = json.loads((tmp_path / "h9-01" / "case-00.json").read_text())["selection"]
    assert (
        first["size_cap_cells"] == 400_000_000 and first["worlds_redrawn_for_size"] == 1 and first["worlds_drawn"] == 2
    )
    assert all(c <= 400_000_000 for c in first["largest_clique_cells"])


def test_without_a_cap_nothing_is_sized_and_no_size_file_is_written(tmp_path):
    assert h9.main([str(tmp_path), "--seeds", "1"]) == 0
    assert not (tmp_path / "size-cap.json").exists()
    assert "size_cap_cells" not in json.loads((tmp_path / "h9-01" / "case-00.json").read_text())["selection"]
