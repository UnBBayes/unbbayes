"""The measures of usefulness (plan version 1.2, section 4; #1912), on examples computed by hand."""

from __future__ import annotations

import ast
import math
from pathlib import Path

import numpy as np
import pytest

from mebn_learning import core
from mebn_learning import usefulness as u
from mebn_learning.secondary import slot_distance

SRC = Path(__file__).resolve().parents[1] / "src" / "mebn_learning"


# --- the budget ---------------------------------------------------------------------------------------------------


@pytest.mark.parametrize(
    "n, k",
    [(0, 0), (3, 3), (5, 5), (49, 5), (50, 5), (51, 6), (60, 6), (61, 7), (100, 10), (101, 11), (1000, 100)],
)
def test_the_budget_is_ten_per_cent_rounded_up_and_at_least_five(n, k):
    assert u.budget(n) == k


# --- ties at the budget -------------------------------------------------------------------------------------------

# Ten entities, budget 5. Four are clearly first and all in the state; entities 4, 5 and 6 tie at 0.5 for the fifth
# place, and only entity 5 is in the state. Precision is 5/5 when the drawn order puts 5 first among the three, else 4/5.
TIE_P = [0.9, 0.8, 0.7, 0.6, 0.5, 0.5, 0.5, 0.1, 0.1, 0.1]
TIE_T = [True, True, True, True, False, True, False, False, False, False]


def _first_in_drawn_order(candidates, n, seed):
    perm = np.random.default_rng(seed).permutation(n)  # perm[i] is the entity at place i of the drawn order
    return next(int(e) for e in perm if int(e) in candidates)


def test_a_tie_at_the_budget_is_broken_by_the_order_drawn_by_the_seed():
    for seed in range(40):
        picked = set(u.pick(TIE_P, 5, seed).tolist())
        assert {0, 1, 2, 3} <= picked  # the clear ones are never displaced by a tie
        (tie,) = picked - {0, 1, 2, 3}
        assert tie == _first_in_drawn_order({4, 5, 6}, 10, seed)
        want = 1.0 if tie == 5 else 0.8
        assert u.precision_at_budget(TIE_P, TIE_T, seed) == want


def test_the_same_seed_breaks_ties_the_same_way_and_each_tied_entity_has_its_chance():
    assert u.pick(TIE_P, 5, 7).tolist() == u.pick(TIE_P, 5, 7).tolist()
    share = np.mean([u.precision_at_budget(TIE_P, TIE_T, s) == 1.0 for s in range(3000)])
    assert abs(share - 1 / 3) < 0.03  # one of the three tied entities is in the state


def test_without_ties_the_seed_changes_nothing():
    p = [0.1 * i for i in range(10)]
    assert {tuple(sorted(u.pick(p, 3, s).tolist())) for s in range(20)} == {(7, 8, 9)}


# --- precision, lift recovered, log-loss --------------------------------------------------------------------------

# Twenty entities, budget 5, four in the state (entities 0 to 3): base rate 4/20 = 0.2.
TRUTH = [i < 4 for i in range(20)]


def _scores(picked_true: int, picked_false: int) -> list[float]:
    """Probabilities that put `picked_true` entities in the state and `picked_false` not in it in the top 5."""
    p = [0.01 * (20 - i) / 20 for i in range(20)]  # low, distinct, below every picked one
    for i in range(picked_true):
        p[i] = 0.9 - 0.01 * i
    for j in range(picked_false):
        p[19 - j] = 0.8 - 0.01 * j
    return p


def test_precision_and_lift_recovered_by_hand():
    ref = _scores(3, 2)  # precision 3/5 = 0.6: the reference lifts by 0.6 - 0.2 = 0.4
    res = u.decision_quality(
        u.DecisionQuery("A", "a1"),
        TRUTH,
        {"learned": _scores(2, 3), "ONE": _scores(1, 4), "worse": _scores(0, 5)},
        ref,
        seed=1,
    )
    assert (res.n_entities, res.budget, res.base_rate, res.reference_precision, res.no_lift) == (20, 5, 0.2, 0.6, "")
    got = {k: (s.precision, s.lift_recovered) for k, s in res.systems.items()}
    assert got["learned"] == pytest.approx((0.4, 0.5))  # (0.4 - 0.2) / 0.4
    assert got["ONE"] == pytest.approx((0.2, 0.0))  # no better than the base rate
    assert got["worse"] == pytest.approx((0.0, -0.5))  # below it: negative
    assert got["reference"] == pytest.approx((0.6, 1.0))


def test_the_log_loss_of_the_same_probabilities_by_hand():
    # in the state with 0.8, not in it with 0.25: -(ln 0.8 + ln 0.75) / 2
    assert u.log_loss([0.8, 0.25], [True, False]) == pytest.approx(-(math.log(0.8) + math.log(0.75)) / 2)
    assert u.log_loss([0.8, 0.25], [True, False]) == pytest.approx(0.2554128119)
    assert u.log_loss([0.0, 0.5], [True, False]) == math.inf  # not clipped
    res = u.decision_quality(u.DecisionQuery("A", "a1"), [True, False] * 3, {"s": [0.8, 0.25] * 3}, None, 0)
    assert res.systems["s"].log_loss == pytest.approx(0.2554128119)


def test_a_query_the_reference_cannot_answer_better_than_chance_gives_no_lift():
    # the reference picks 1 of 5 in the state: precision 0.2, the base rate, so its lift is 0 < 0.05
    res = u.decision_quality(u.DecisionQuery("A", "a1"), TRUTH, {"learned": _scores(3, 2)}, _scores(1, 4), 0)
    assert res.no_lift.startswith("the reference lifts the precision by 0.0000")
    assert res.systems["learned"].lift_recovered is None
    assert res.systems["learned"].precision == pytest.approx(0.6)  # precision and log-loss are still reported
    assert "Queries that give no lift" in u.render([res])


def test_a_reference_the_engine_cannot_compute_gives_no_lift():
    res = u.decision_quality(u.DecisionQuery("A", "a1"), TRUTH, {"learned": _scores(3, 2)}, None, 0)
    assert res.no_lift == "the engine cannot compute the reference"
    assert res.reference_precision is None and "reference" not in res.systems
    assert res.systems["learned"].lift_recovered is None


def test_a_reference_lift_of_exactly_five_points_counts():
    # twenty entities, three in the state (base 0.15); the reference picks one (0.2): 0.2 - 0.15 is 0.05 in exact
    # arithmetic and 0.05000000000000002 in floating point, so it is not below 0.05
    truth = [i < 3 for i in range(20)]
    res = u.decision_quality(u.DecisionQuery("A", "a1"), truth, {}, _scores(1, 4), 0)
    assert res.no_lift == "" and res.systems["reference"].lift_recovered == pytest.approx(1.0)


def test_bad_inputs_are_refused():
    with pytest.raises(ValueError):
        u.decision_quality(u.DecisionQuery("A", "a1"), TRUTH, {"s": [0.5] * 19}, None, 0)
    with pytest.raises(ValueError):
        u.decision_quality(u.DecisionQuery("A", "a1"), [], {}, None, 0)
    with pytest.raises(ValueError):
        u.log_loss([1.2], [True])
    with pytest.raises(ValueError):
        u.pick([0.5, float("nan")], 1, 0)


# --- repair effort ------------------------------------------------------------------------------------------------

S, G = u.Slot, u.Gate
REFERENCE = u.Theory(
    [S("A", "", "B"), S("A", "f>", "C"), S("D", "<g", "B")],
    [G("A", "Sub", True)],
)  # three slots and one gate: size 4


def test_repair_effort_by_hand():
    learned = u.Theory(
        [
            S("A", "", "B"),  # equal: 0
            S("A", "<h", "C"),  # same child and parent attribute, another path: 1 correction
            S("D", "", "E"),  # D <- B missed (1 addition) and D <- E extra (1 removal): another attribute, no pairing
        ],
        [
            G("A", "Sub", False),  # the right child, the other sign: 1 correction
            G("D", "T", True),  # no gate on D in the reference: 1 removal
        ],
    )
    r = u.repair_effort(learned, REFERENCE, unstated_arcs=7)
    assert (r.slot_distance, r.gate_distance, r.distance, r.reference_size) == (3, 2, 5, 4)
    assert r.effort_saved == pytest.approx(1 - 5 / 4)  # -0.25: further than a theory without parents
    assert r.unstated_arcs == 7


def test_effort_saved_at_its_ends():
    assert u.repair_effort(REFERENCE, REFERENCE).effort_saved == 1.0
    nothing = u.repair_effort(u.Theory(), REFERENCE)
    assert (nothing.distance, nothing.effort_saved) == (4, 0.0)  # a theory without parents is at the reference's size
    empty = u.repair_effort(u.Theory([S("A", "", "B")]), u.Theory())
    assert (empty.distance, empty.effort_saved) == (1, None)  # no slot and no gate: the distance alone


def test_slots_pair_one_to_one():
    # two reference slots D <- C on two paths, one learned slot D <- C on a third: one correction and one addition
    ref = u.Theory([S("D", "p>", "C"), S("D", "q>", "C")])
    learned = u.Theory([S("D", "r>", "C")])
    assert u.repair_effort(learned, ref).distance == 2
    # the same parent attribute on another child is no correction: one addition and one removal
    assert u.repair_effort(u.Theory([S("E", "p>", "C")]), u.Theory([S("D", "p>", "C")])).distance == 2


def test_the_slot_distance_of_one_family_is_r20s():
    ref = ["f>.C", "g>.C", ".B", "<h.E"]
    learned = ["k>.C", ".B", ".F"]
    mine = u.repair_effort(
        u.Theory(S("X", *k.rsplit(".", 1)) for k in learned), u.Theory(S("X", *k.rsplit(".", 1)) for k in ref)
    )
    assert mine.slot_distance == slot_distance(ref, learned) == 4


def test_a_theory_from_the_learners_families():
    fwd = core.Slot((core.Step("f", True),), "C")
    back = core.Slot((core.Step("g", False),), "B")
    t = u.theory_from_families({"A": ([core.Feature(fwd, ("VALUE",)), back], core.Gate("Sub", False)), "D": ([], None)})
    assert t.slots == {S("A", "f>", "C"), S("A", "<g", "B")}
    assert t.gates == {G("A", "Sub", False)}


# --- the mechanical queries ---------------------------------------------------------------------------------------


def test_the_mechanical_queries_by_hand():
    reference = u.Theory([S("A", "", "B")])  # A has a parent and B a child; C has neither
    schema = [("A", ["a0", "a1", "a2"]), ("B", ["b0", "b1"]), ("C", ["c0", "c1"])]
    worlds = [
        u.TrainingWorld(100, 3, {"A": {"a0": 99, "a1": 1}, "B": {"b0": 1, "b1": 99}}),
        u.TrainingWorld(200, 1, {"A": {"a0": 50, "a1": 0, "a2": 150}, "B": {"b0": 100, "b1": 100}}),
        u.TrainingWorld(200, 2, {"A": {"a0": 150, "a2": 50}, "B": {"b0": 150, "b1": 50}}),
    ]
    # the largest world listed first is size 200, seed 1. A: a1 does not occur, a0 (50) is rarer than a2 (150).
    # B: b0 and b1 tie at 100, so the first in the schema. Every other column is known (known = None).
    assert u.mechanical_queries(reference, schema, worlds) == [
        u.DecisionQuery("A", "a0", None, "mechanical"),
        u.DecisionQuery("B", "b0", None, "mechanical"),
    ]


def test_an_attribute_with_no_state_in_the_largest_world_is_refused():
    with pytest.raises(ValueError, match="no state occurs"):
        u.mechanical_queries(u.Theory([S("A", "", "B")]), [("A", ["a0"]), ("B", ["b0"])], [u.TrainingWorld(1, 1, {})])


# --- cost ---------------------------------------------------------------------------------------------------------


def test_cost_adds_the_times_and_keeps_the_largest_peak():
    c = u.cost([{"seconds": 1.5, "peak_rss_mb": 100.0}, {"seconds": 2.0, "peak_rss_mb": 250.0}, {"seconds": 0.5}])
    assert (c.seconds, c.peak_memory_mb, c.runs) == (4.0, 250.0, 3)
    assert u.cost([{"seconds": 1}]).peak_memory_mb is None
    with pytest.raises(ValueError, match="without seconds"):
        u.cost([{"peak_rss_mb": 1.0}])


# --- isolation ----------------------------------------------------------------------------------------------------


# The comparison report (#2581) uses the measures: a new command, loaded only when it runs. So do the learn-back runs
# (#2567): lback_run and lback_dq are run as their own module (python -m mebn_learning.lback_run), and neither the
# command line nor any frozen command imports them (test_loading_the_command_line_... below checks it at run time).
USES_USEFULNESS = {"usefulness.py", "compare.py", "lback_run.py", "lback_dq.py"}


# askboth.py (#3024) is part (c) of the comparison for one question: a new command, loaded only when it runs
COMPARE_CALLERS = ("askboth.py", "cli.py", "e2e.py", "lback_run.py")


def test_no_module_of_the_package_imports_usefulness():
    """Isolation (#1912): the frozen commands of 0.1.0 do not import the new module; nothing in the package does,
    except the comparison report (#2581), which no frozen command imports (the test below checks it at run time)."""
    for path in SRC.glob("*.py"):
        if path.name in USES_USEFULNESS:
            continue
        for node in ast.walk(ast.parse(path.read_text())):
            names = []
            if isinstance(node, ast.Import):
                names = [a.name for a in node.names]
            elif isinstance(node, ast.ImportFrom):
                names = [node.module or ""] + [a.name for a in node.names]
            assert not any("usefulness" in n for n in names), path.name
            # cli.py dispatches `compare`; e2e.py (#2580) is the headless cycle, whose last step is the comparison. Both import
            # it inside the function that needs it, so no frozen command loads it (the run-time test below checks that).
            assert not any(n.endswith("compare") or n == "compare" for n in names) or path.name in COMPARE_CALLERS, (
                path.name
            )


def test_loading_the_command_line_loads_neither_usefulness_nor_the_comparison_report():
    """At run time: importing the command line (every frozen command) leaves both modules unloaded; ``compare`` is
    imported inside its own branch only."""
    import subprocess
    import sys

    code = (
        "import sys, mebn_learning.cli; "
        "bad = [m for m in sys.modules if m.endswith(('.usefulness', '.compare'))]; "
        "print(bad); raise SystemExit(1 if bad else 0)"
    )
    done = subprocess.run([sys.executable, "-c", code], capture_output=True, text=True, check=False)
    assert done.returncode == 0, done.stdout + done.stderr
