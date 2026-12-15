"""W6 (#1824): the H6 report's realised related instances, and the means weighted as the tests are (R3)."""

import csv
import json
import re
from pathlib import Path

from mebn_learning import h6_report as h6

SRC = Path(h6.__file__).parent


def _family(seed, a0, one, parents=()):
    return {
        "dataset": "G-shift/200",
        "seed": seed,
        "child": "A",
        "ex_a0": {str(k): a0 for k in h6.FAN_INS},
        "ex_one": {str(k): one for k in h6.FAN_INS},
        "planted_parents": [{"slot": "<f0.B", "mean_related": dict(zip(h6.WORLDS, p, strict=True))} for p in parents],
    }


def _world(seed, world, mean, lo, hi, zero):
    return {
        "dataset": "G-shift/200",
        "seed": seed,
        "world": world,
        "stats": {
            "f0": {"source": "T1", "target": "T0", "mean_related": mean, "min": lo, "max": hi, "share_zero": zero}
        },
    }


def _run(tmp_path):
    # theory 1 has one family (excess 0.0 / 0.4); theory 2 has three (0.3 / 0.1): the tests' mean and the pooled mean differ
    fams = [_family(1, 0.0, 0.4, [(9, 1, 9, 36, 144)])] + [_family(2, 0.3, 0.1)] * 3
    worlds = [_world(s, w, m, 0, 10, 0.1) for s in (1, 2) for w, m in zip(h6.WORLDS, (9, 1, 9, 36, 144), strict=True)]
    d = tmp_path / "h6a"
    d.mkdir()
    (d / "run.json").write_text(json.dumps({"commit": None, "dev_seed0": 3, "platform": "test", "theories": 2}))
    (d / "records.jsonl").write_text("".join(json.dumps(r) + "\n" for r in fams))
    (d / "worlds.jsonl").write_text("".join(json.dumps(r) + "\n" for r in worlds))
    return d


def test_the_table_of_means_averages_per_theory_then_over_theories(tmp_path):
    _, _, fams, _ = h6.read_run(_run(tmp_path))
    text = "\n".join(h6.means_table(fams, 11, 100))
    # A0: (0.0 + 0.3) / 2 = 0.15 against the pooled (0.0 + 3 * 0.3) / 4 = 0.225; ONE: (0.4 + 0.1) / 2 = 0.25 against 0.175
    assert "| 1 | 0.1500 [" in text and "| 0.2500 [" in text and "| 0.2250 | 0.1750 |" in text
    assert "+0.1000 [" in text  # ONE minus A0 per theory: 0.4 and -0.2, mean 0.1


def test_the_realised_related_instances_are_summarised_per_world(tmp_path):
    _, _, fams, worlds = h6.read_run(_run(tmp_path))
    text = "\n".join(h6.related_tables(fams, worlds))
    assert "| train | 2 | 9.00 | 0 | 10 | 0.1000 |" in text
    assert "| test12 | 2 | 144.00 | 0 | 10 | 0.1000 |" in text
    assert (
        "| test6 | 1 | 36.00 | 36.00 | 36.00 |" in text
    )  # the planted parent of theory 1 in the test world for fan-in 6


def test_the_csv_has_one_line_per_theory_world_and_relation(tmp_path):
    _, _, _, worlds = h6.read_run(_run(tmp_path))
    out = tmp_path / "r.csv"
    assert h6.write_csv(worlds, out) == 10
    rows = list(csv.DictReader(out.open()))
    assert len(rows) == 10 and {r["world"] for r in rows} == set(h6.WORLDS)
    assert rows[0]["relation"] == "f0" and float(rows[0]["mean_related"]) == 9.0


def test_the_report_is_reproducible(tmp_path):
    d = _run(tmp_path)
    assert h6.render(d, 100) == h6.render(d, 100)
    assert "development seed 3" in h6.render(d, 100)


def test_no_other_module_imports_this_one():
    """W6 changes nothing the frozen run executes (#1779)."""
    for p in SRC.glob("*.py"):
        if p.name != "h6_report.py":
            text = p.read_text()
            assert "h6_report" not in text


def test_the_seed_offsets_are_disjoint_from_those_of_the_primary_tests():
    """The primary tests of ``confirm.py`` draw from ``boot + <literal>`` (plus a fan-in or size index of at most 12)."""
    literals = [int(m) for m in re.findall(r"boot \+ (\d+)", (SRC / "confirm.py").read_text())]
    assert max(literals) >= 201  # the part C tests are among them
    assert all(h6.SEED_OFFSET + i > max(literals) + 12 for i in range(len(h6.FAN_INS)))
