"""W5 (#1823): the secondary outputs of H1 and H2 are made from the run records, by hand-checkable rules."""

import json
from pathlib import Path

import numpy as np

from mebn_learning import secondary as sec

SRC = Path(sec.__file__).parent


def test_slot_distance_follows_ruling_r20():
    assert sec.slot_distance(["f0>.A1", "<f1.A2"], ["f0>.A1", "<f1.A2"]) == 0
    # the right attribute over another path is one correction, not an addition and a removal
    assert sec.slot_distance(["f0>.A1"], ["f2>.A1"]) == 1
    # a slot missed is one step, a slot added is one step
    assert sec.slot_distance(["f0>.A1", "<f1.A2"], ["f0>.A1"]) == 1
    assert sec.slot_distance(["f0>.A1"], ["f0>.A1", "<f1.A2"]) == 1
    # two planted slots of one attribute, one learned over another path: one correction, one missed
    assert sec.slot_distance(["f0>.A1", "f1>.A1"], ["f2>.A1"]) == 2
    # another attribute is not a correction: one removal and one addition
    assert sec.slot_distance(["f0>.A1"], ["f0>.A2"]) == 2
    assert sec.slot_distance([], []) == 0


def test_gate_distance_counts_a_missed_added_or_wrong_gate_as_one_step():
    assert sec.gate_distance(None, None) == 0
    assert sec.gate_distance(["s", 1], ["s", 1]) == 0
    assert sec.gate_distance(["s", 1], None) == 1
    assert sec.gate_distance(None, ["s", 1]) == 1
    assert sec.gate_distance(["s", 1], ["t", 1]) == 1


def test_hamming_counts_gates_for_a0_only():
    rec = {
        "true_slots": ["f0>.A1"],
        "a0_slots": [["f0>.A1", ["VALUE"]]],
        "one_slots": [],
        "flat_slots": ["f2>.A1", "f3>.A9"],
        "gate_true": ["s", 1],
        "gate_pred": None,
    }
    assert sec.hamming(rec) == {"a0": 1, "a0_slots": 0, "one": 1, "flat": 2}


def _family(seed, size, child, true, a0, one, flat, share, aggs, to_many, gate=(None, None), nogate=None):
    def counts(pred):
        p, t = {k for k, _ in pred}, set(true)
        return [len(p & t), len(p - t), len(t - p)]

    return {
        "dataset": f"G-main/{size}",
        "seed": seed,
        "size": size,
        "child": child,
        "true_slots": true,
        "a0_slots": a0,
        "a0": counts(a0),
        "a0_nogate": counts(nogate if nogate is not None else a0),
        "a0_nogate_slots": nogate if nogate is not None else a0,
        "one_slots": one,
        "flat_slots": flat,
        "one": counts([(k, 0) for k in one]),
        "flat": counts([(k, 0) for k in flat]),
        "gate_true": gate[0],
        "gate_pred": gate[1],
        "n_true": len(true),
        "planted_share_outside_mode": share,
        "recovered_aggs": aggs,
        "planted_to_many": to_many,
    }


def _write(tmp_path: Path, name: str, rows: list[dict]) -> Path:
    d = tmp_path / name
    d.mkdir()
    (d / "run.json").write_text(
        json.dumps({"commit": None, "dev_seed0": 7, "platform": "test", "theories": 2, "dropped": {"G-main/500": []}})
    )
    (d / "records.jsonl").write_text("".join(json.dumps(r) + "\n" for r in rows))
    return d


def _rows():
    agg = {"agg": ["MODE"], "planted_agg": ["MODE"]}
    bad = {"agg": ["ANY", 1], "planted_agg": ["MODE"]}
    return [
        # theory 1: one family with a to-many parent recovered with the right aggregator, one with a false parent
        _family(1, 500, "A", ["<f0.B"], [("<f0.B", ["MODE"])], ["<f0.B"], ["<f0.B"], {"<f0.B": 0.5}, [{"slot": "<f0.B", **agg}], True),
        _family(1, 500, "C", ["f1>.D"], [("f1>.D", ["VALUE"]), ("f2>.E", ["VALUE"])], [], ["f1>.D"], {"f1>.D": 0.01}, [], False, gate=(["s", 1], None)),
        # theory 2: one slot recovered with the wrong aggregator, one missed
        _family(2, 500, "A", ["<f0.B", "<f3.G"], [("<f0.B", ["ANY", 1])], [], ["<f0.B"], {"<f0.B": 0.1, "<f3.G": 0.3}, [{"slot": "<f0.B", **bad}], True),
    ]  # fmt: skip


def test_h1_tables_match_the_counts_made_by_hand(tmp_path):
    _, _, by_size = sec.read_run(_write(tmp_path, "h1", _rows()))
    assert sorted(by_size) == [500] and sorted(by_size[500]) == [1, 2]
    lines = "\n".join(sec.h1_tables(by_size, 123, 200))
    # false parents: one in three families
    assert "| 500 | 3 | 33.33 |" in lines and "not met" in lines
    # aggregators: one of two recovered slots has the planted aggregator
    assert "| 500 | 2 | 0.500" in lines
    # two families have a to-many planted parent, one has not
    assert "| 500 | with a to-many parent | 2 |" in lines and "| 500 | without | 1 |" in lines
    # recall by variation: 0.01 (under 5%) recovered, 0.1 (5 to 20%) recovered, 0.5 and 0.3 (above 20%): one of two
    assert "| 500 | 1 / 1.000" in lines and " | 2 / 0.500" in lines
    # Hamming of A0: theory 1 is 1 added slot + 1 missed gate = 2; theory 2 is 1 missed slot = 1; the mean is 1.50
    assert "| 500 | 2 | 1.50" in lines


def test_recall_bins_count_the_planted_slots_a0_chose():
    rows = _rows()
    got = sec._recall_bins(rows)
    # (recovered, planted) per bin: under 5%, 5 to 20%, above 20%
    assert got == [1, 1, 1, 1, 1, 2]


def test_h2_table_gives_f1_with_and_without_gate_search(tmp_path):
    rows = _rows()
    rows[1]["a0_nogate"] = [1, 0, 0]  # without gate search the family is perfect
    _, _, by_size = sec.read_run(_write(tmp_path, "h2", rows))
    text = "\n".join(sec.h2_tables(by_size, 5, 200))
    assert "| 500 | 3 |" in text and "with minus without" in text


def test_the_report_is_reproducible_and_reads_only_the_records(tmp_path):
    h1, h2 = _write(tmp_path, "h1", _rows()), _write(tmp_path, "h2", _rows())
    a = sec.render(h1, h2, 200)
    assert a == sec.render(h1, h2, 200)
    assert "development seed 7" in a and "theories dropped: 0" in a
    assert isinstance(np.zeros(1), np.ndarray)


def test_no_module_the_five_commands_import_knows_this_one():
    """W5 changes nothing the frozen run executes (#1779): no other module of the package mentions ``secondary``."""
    for p in SRC.glob("*.py"):
        if p.name != "secondary.py":
            assert "secondary" not in {
                w.strip("\"'.,()") for w in p.read_text().split() if w.startswith(("import", "from"))
            }
            assert "from . import secondary" not in p.read_text() and "from .secondary" not in p.read_text()


def test_a_bar_is_read_in_rule_5s_form_from_the_interval():
    def iv(lo, hi):
        return sec.bs.Interval((lo + hi) / 2, lo, hi, np.array([lo, hi]))

    assert sec._bar_at_most(iv(1, 4), 5) == "met" and sec._bar_at_most(iv(6, 8), 5) == "not met"
    assert sec._bar_at_most(iv(3, 7), 5) == "interval crosses the bar"
    assert sec._bar_at_least(iv(0.96, 0.99), 0.95) == "met" and sec._bar_at_least(iv(0.8, 0.9), 0.95) == "not met"
    assert sec._bar_at_least(iv(0.9, 0.97), 0.95) == "interval crosses the bar"
