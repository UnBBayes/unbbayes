"""The R27 harness: one JVM per H9 query, peak memory and R23 rows (#2076)."""

from __future__ import annotations

import json
from pathlib import Path

from mebn_learning import h9_run, mtheory

GB = 2**30


def _line(difference: float = 1e-8) -> str:
    data = {
        "key": "h9-01:case-00:0",
        "kind": "all_causes",
        "difference": difference,
        "seconds": 1.5,
        "largest_clique_cells": 1000,
        "total_clique_cells": 5000,
    }
    return "noise\nH9Q " + json.dumps(data) + "\n"


def test_an_answered_query_within_the_bar_and_the_limit_is_ok():
    row = h9_run.classify("k", 0, _line(), "", int(6.004 * GB))
    assert row["status"] == "ok" and row["peak_rss_gb"] == 6.0 and row["largest_clique_cells"] == 1000


def test_a_peak_above_the_limit_is_an_r23_row_with_its_clique_size():
    row = h9_run.classify("k", 0, _line(), "", int(20.2 * GB))
    assert row["status"] == "over_limit" and row["largest_clique_cells"] == 1000


def test_a_difference_above_the_bar_is_reported_as_different():
    assert h9_run.classify("k", 0, _line(2e-6), "", GB)["status"] == "different"


def test_an_out_of_memory_query_is_an_r23_row_not_dropped():
    row = h9_run.classify(
        "k", 1, "", "Exception in thread main java.lang.OutOfMemoryError: Java heap space\n", int(18.82 * GB)
    )
    assert row["status"] == "out_of_memory" and row["peak_rss_gb"] == 18.82 and row["difference"] is None
    md = h9_run.render([row], "19g", 20.0)
    assert "R23 rows" in md and "not measured" in md and "0 ok; 1 R23" in md


def test_another_failure_keeps_its_last_line():
    row = h9_run.classify("k", 1, "", "boom\nIllegalStateException: no theory\n", GB)
    assert row["status"] == "failed" and "no theory" in row["reason"]


def test_render_has_a_row_with_two_decimals(tmp_path: Path):
    md = h9_run.render([h9_run.classify("h9-01:case-00:0", 0, _line(), "", int(8.254 * GB))], "19g", 20.0)
    assert "| h9-01:case-00:0 | all_causes | 1.0e-08 | 2 | 8.25 | 1,000 | 5,000 | ok |" in md


def test_list_queries_orders_by_theory_case_and_index(tmp_path: Path):
    for t in ("h9-02", "h9-01"):
        (tmp_path / t).mkdir()
        for c in ("case-01", "case-00"):
            (tmp_path / t / f"{c}.json").write_text(json.dumps({"queries": [{}, {}]}))
    keys = [f"{t}:{c}:{q}" for t, c, q in h9_run.list_queries(tmp_path)]
    assert keys[0] == "h9-01:case-00:0" and keys[-1] == "h9-02:case-01:1" and len(keys) == 8
    assert h9_run.list_queries(tmp_path, ["h9-02:case-00:1"]) == [("h9-02", "case-00", 1)]


def test_the_java_command_runs_the_query_class_with_the_fixed_heap():
    cmd = mtheory.java_command(
        ["d", "t", "c", "0"], classpath="x.jar", java="java", main_class=h9_run.H9_QUERY_CLASS, jvm_options=("-Xmx19g",)
    )
    assert (
        cmd[:3] == ["java", "-Djava.awt.headless=true", "-Xmx19g"]
        and cmd[-5] == h9_run.H9_QUERY_CLASS
        and h9_run.XMX == "19g"
    )


def test_the_peak_of_a_child_process_is_measured():
    code, out, _err, peak = h9_run.run_measured(
        ["python3", "-c", "x=bytearray(60*2**20); import time; time.sleep(0.5); print('hi')"], 0.05
    )
    assert code == 0 and out.strip() == "hi" and peak > 40 * 2**20


def test_the_heavy_list_has_17_keys_in_the_driver_format():
    keys = h9_run.heavy_queries()
    assert len(keys) == 17 and len(set(keys)) == 17 and "h9-12:case-00:3" in keys
    assert all(k.count(":") == 2 for k in keys)
