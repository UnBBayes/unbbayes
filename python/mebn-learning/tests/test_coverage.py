"""Tests of ``mebn_learning.coverage`` (#1910): each rule of the plan's section 2.6 on a small hand-made PR-OWL file,
and the five published MTheories against the counts of the plan and of their ``.ubf`` files."""

from __future__ import annotations

import os
import re
from pathlib import Path

import pytest
from prowl_builder import Builder

from mebn_learning import coverage as cv


def run(b: Builder, name: str = "t") -> cv.Coverage:
    return cv.analyse(cv.Graph.from_string(b.build()), name)


def arc(c: cv.Coverage, label: str) -> cv.Arc:
    (a,) = [a for a in c.arcs if a.label == label]
    return a


def base() -> Builder:
    """Entities A and B; MFrag F with the ordinary variables a (A) and b (B); the relation Rel(a) = b."""
    b = Builder()
    b.ov("F", "a", "A")
    b.ov("F", "b", "B")
    b.res("Rel", "F", ["a"], "entity:B")
    b.ctx("F", ("equalto", "b", ("Rel", "a")))
    return b


# --- variables: V1 to V4 ----------------------------------------------------------------------------------------


def test_variable_rules_v1_to_v4():
    b = Builder()
    for n, t in [("a", "A"), ("b", "B"), ("t", "TimeStep")]:
        b.ov("F", n, t)
    b.res("Attr", "F", ["a"], "cat")  # V1
    b.res("Rel", "F", ["a"], "entity:B")  # V2: one argument, entity values, no parents
    b.res("Pair", "F", ["a", "b"], "bool")  # V3: two arguments, true-or-false, no parents
    b.res("Timed", "F", ["a", "t"], "cat")  # V4: one argument is a time step
    b.res("Linked", "F", ["a", "b"], "cat")  # V4: a V3 relation of its two arguments is a context node
    b.res("Loose", "G", ["a", "b"], "cat")  # not stated: two arguments, no pairs given
    b.ov("G", "a", "A")
    b.ov("G", "b", "B")
    b.ctx("F", ("Pair", "a", "b"))
    c = run(b)
    assert (c.v1, c.v2, c.v3, c.v4) == (1, 1, 1, 2)
    assert (c.variables_direct, c.variables_linked) == (2, 5)
    assert c.not_stated_vars == ["Loose"]
    assert "no pairs given" in c.var_reasons["Loose"] and "Loose: two arguments" in cv.report(c)


def test_a_variable_with_two_arguments_and_parents_is_not_a_relation_given_as_data():
    b = Builder()
    b.ov("F", "a", "A")
    b.ov("F", "b", "B")
    b.res("Attr", "F", ["a"], "cat")
    i = b.inp("iAttr", "Attr", "F", ["a"])
    b.res("Pair", "F", ["a", "b"], "bool", parents=[i], decl="Pair = T if Attr = hi")
    c = run(b)
    assert c.v3 == 0 and "Pair" in c.not_stated_vars


# --- arcs: A1, A2, A3 -------------------------------------------------------------------------------------------


def test_a1_a_relation_given_as_data_is_no_parent():
    b = base()
    b.res("X", "F", ["a"], "cat", parents=["Rel"], decl="X = hi if Rel = b1")
    c = run(b)
    assert arc(c, "X(a) <- Rel(a)").status == "not stated: the parent is a relation given as data (A1)"


def test_a2_a_variable_on_its_own_instances_is_not_stated():
    b = Builder()
    b.ov("F", "a", "A")
    b.res("X", "F", ["a"], "cat", parents=["iX"], decl="X = hi if X = hi")
    b.inp("iX", "X", "F", ["a"])
    (a,) = run(b).arcs
    assert a.status == "not stated: on its own instances (A2)"


def test_a_variable_listed_as_its_own_direct_parent_is_no_arc_and_one_through_an_input_node_is():
    """#3040: UnBBayes skips a resident node that is listed as its own parent. An earlier step of it is a real parent."""
    b = Builder()
    b.ov("F", "z", "Zone")
    b.ov("F", "t", "TimeStep")
    b.ov("F", "tPrev", "TimeStep")
    b.res("X", "F", ["z", "t"], "cat", parents=["X", "iX"], decl="X = hi if X = hi")
    b.inp("iX", "X", "F", ["z", "tPrev"])
    b.ov("G", "y", "Zone")
    b.res("Alone", "G", ["y"], "bool", parents=["Alone"], decl="true = 1")
    b.res("Y", "G", ["y"], "cat")
    b.ctx("G", ("Alone", "y"))
    c = run(b)
    assert [(a.label, a.status) for a in c.counted] == [
        ("X(z, t) <- X(z, tPrev)", "not stated: on its own instances (A2)")
    ]
    assert c.own_parents == ["Alone", "X"] and len(c.arcs) == c.not_stated == 1
    assert "listed as its own direct parent, which UnBBayes skips: Alone, X\n" in cv.report(c)
    assert ("Y", "Alone", "gate") in c.gates  # it has no parents, so it can be one
    assert "its own direct parent" not in cv.report(run(base()))


def test_a3_one_step_forwards_is_stated_by_value_and_direct():
    b = base()
    b.res("P", "F", ["b"], "cat")
    ip = b.inp("iP", "P", "F", ["b"])
    b.res("X", "F", ["a"], "cat", parents=[ip], decl="X = hi if P = hi")
    a = arc(run(b), "X(a) <- P(b)")
    assert (a.status, a.steps, a.reading, a.use, a.loose) == ("stated", 1, "direct", "by value", "")


def test_a3_two_steps_is_stated_and_three_is_not():
    b = Builder()
    for n, t in [("a", "A"), ("b", "B"), ("c", "C"), ("d", "D")]:
        b.ov("F", n, t)
    b.res("R1", "F", ["a"], "entity:B")
    b.res("R2", "F", ["b"], "entity:C")
    b.res("R3", "F", ["c"], "entity:D")
    b.ctx("F", ("equalto", "b", ("R1", "a")))
    b.ctx("F", ("equalto", "c", ("R2", "b")))
    b.ctx("F", ("equalto", "d", ("R3", "c")))
    b.res("Pc", "F", ["c"], "cat")
    b.res("Pd", "F", ["d"], "cat")
    ic, idd = b.inp("iPc", "Pc", "F", ["c"]), b.inp("iPd", "Pd", "F", ["d"])
    b.res("X", "F", ["a"], "cat", parents=[ic, idd], decl="X = hi if Pc = hi; X = lo if Pd = hi")
    c = run(b)
    assert arc(c, "X(a) <- Pc(c)").status == "stated" and arc(c, "X(a) <- Pc(c)").steps == 2
    assert arc(c, "X(a) <- Pd(d)").status == "not stated: the chain has 3 steps (A3)"


def test_a3_nothing_ties_the_two():
    b = Builder()
    b.ov("F", "a", "A")
    b.ov("F", "b", "B")
    b.res("P", "F", ["b"], "cat")
    ip = b.inp("iP", "P", "F", ["b"])
    b.res("X", "F", ["a"], "cat", parents=[ip], decl="X = hi if P = hi")
    assert arc(run(b), "X(a) <- P(b)").status == "not stated: no relation given as data ties the two (A3)"


def test_a3_two_ties_at_once_is_not_stated():
    b = Builder()
    for n, t in [("a", "A"), ("b", "B"), ("c", "C")]:
        b.ov("F", n, t)
    b.res("R1", "F", ["a"], "entity:B")  # a -> b directly
    b.res("R2", "F", ["a"], "entity:C")  # and a -> c -> b
    b.res("R3", "F", ["c"], "entity:B")
    b.ctx("F", ("equalto", "b", ("R1", "a")))
    b.ctx("F", ("equalto", "c", ("R2", "a")))
    b.ctx("F", ("equalto", "b", ("R3", "c")))
    b.res("P", "F", ["b"], "cat")
    ip = b.inp("iP", "P", "F", ["b"])
    b.res("X", "F", ["a"], "cat", parents=[ip], decl="X = hi if P = hi")
    a = arc(run(b), "X(a) <- P(b)")
    assert a.status.startswith("not stated: tied along 2 chains at once, of [1, 2] steps")


def test_a3_loosely_by_an_inequality_and_by_a_filter_on_an_entity_of_the_path():
    # the parent is an attribute of the child's own entity type, reached through a relation: "own instance" is excluded
    b = Builder()
    b.ov("F", "a", "A")
    b.ov("F", "a2", "A")
    b.res("Friend", "F", ["a"], "entity:A")
    b.ctx("F", ("equalto", "a2", ("Friend", "a")))
    b.ctx("F", ("not", ("equalto", "a", "a2")))
    b.res("P", "F", ["a"], "cat")
    ip = b.inp("iP", "P", "F", ["a2"])
    b.res("X", "F", ["a"], "cat", parents=[ip], decl="X = hi if P = hi")
    a = arc(run(b), "X(a) <- P(a2)")
    assert a.status == "stated" and a.loose == "own instance"

    # a condition on an entity of the path other than the child's
    b = base()
    b.res("Flag", "F", ["b"], "bool")
    b.ctx("F", ("Flag", "b"))
    b.res("P", "F", ["b"], "cat")
    ip = b.inp("iP", "P", "F", ["b"])
    b.res("X", "F", ["a"], "cat", parents=[ip], decl="X = hi if P = hi")
    a = arc(run(b), "X(a) <- P(b)")
    assert a.status == "stated" and a.loose == "filter Flag"


def test_link_tables_reading_through_a_time_step_and_through_a_pair():
    b = Builder()
    for n, t in [("a", "A"), ("t", "TimeStep"), ("b", "B")]:
        b.ov("F", n, t)
    b.res("Attr", "F", ["a"], "cat")
    b.res("Timed", "F", ["a", "t"], "cat")
    ia = b.inp("iAttr", "Attr", "F", ["a"])
    b.res("Timed2", "F", ["a", "t"], "cat", parents=[ia], decl="Timed2 = hi if Attr = hi")
    c = run(b)
    a = arc(c, "Timed2(a, t) <- Attr(a)")
    assert (a.status, a.steps, a.reading) == ("stated", 1, "with link tables")
    assert c.stated_direct == 0 and len(c.stated_arcs) == 1


# --- how the local distribution uses the parent -----------------------------------------------------------------


def test_a_parent_the_local_distribution_never_names_is_left_out():
    b = base()
    b.res("P", "F", ["b"], "cat")
    ip = b.inp("iP", "P", "F", ["b"])
    b.res("X", "F", ["a"], "cat", parents=[ip], decl="X = hi")
    c = run(b)
    assert c.left_out == 1 and len(c.counted) == 0 and c.stated_arcs == []


def many_to_one() -> Builder:
    """Child X(a); the parent P(c) of the related instances c with Owner(c) = a ... needs the relation backwards."""
    b = Builder()
    b.ov("F", "a", "A")
    b.ov("F", "c", "C")
    b.res("Owner", "F", ["c"], "entity:A")
    b.ctx("F", ("equalto", "a", ("Owner", "c")))
    b.res("P", "F", ["c"], "cat")
    b.res("Q", "F", ["c"], "cat")
    return b


def test_use_by_any_one_state_several_states_all_and_a_count():
    def child(decl: str) -> cv.Arc:
        b = many_to_one()
        ip = b.inp("iP", "P", "F", ["c"])
        b.res("X", "F", ["a"], "cat", parents=[ip], decl=decl)
        return arc(run(b), "X(a) <- P(c)")

    assert child("if any c have (P = hi) { hi = 0.9 } else { hi = 0.1 }").use == "any, one state"
    assert child("if any c have (P = hi) { hi = 0.9 } else if any c have (P = lo) { hi = 0.5 } X = hi").use == (
        "any, several states"
    )
    assert child("if all c have (P = hi) { hi = 0.9 } else { hi = 0.1 }").use == "all"
    assert child("if any c have (P = hi) { hi = 0.9 } cardinality(c) X").use == "any, one state + a count"


def test_use_two_parents_on_one_related_instance():
    b = many_to_one()
    ip, iq = b.inp("iP", "P", "F", ["c"]), b.inp("iQ", "Q", "F", ["c"])
    b.res("X", "F", ["a"], "cat", parents=[ip, iq], decl="if any c have (P = hi & Q = hi) { hi = 0.9 } X = hi")
    assert arc(run(b), "X(a) <- P(c)").use == "two parents on one related instance"


# --- gates, the reference, parents beyond two, undecided shapes --------------------------------------------------


def test_a_gate_is_a_true_or_false_variable_of_the_child_without_parents_and_a_negation_of_one():
    b = Builder()
    b.ov("F", "a", "A")
    b.res("Sub", "F", ["a"], "bool")  # a subclass given as data
    b.res("Other", "F", ["a"], "bool")
    b.res("Computed", "F", ["a"], "bool", parents=["iOther"], decl="Computed = T if Other = T")
    b.inp("iOther", "Other", "F", ["a"])
    b.res("X", "F", ["a"], "cat")
    b.res("Y", "F", ["a"], "cat")
    b.res("Z", "F", ["a"], "cat")
    b.ctx("F", ("Sub", "a"))
    b.ctx("F", ("not", ("Computed", "a")))
    c = run(b)
    kinds = {(g[1], g[2]) for g in c.gates}
    assert ("Sub", "gate") in kinds and ("not Computed", "no gate") in kinds
    assert c.n_gates > 0 and c.no_gate > 0


def test_stated_arcs_beyond_two_parents_of_one_variable_are_counted():
    b = Builder()
    b.ov("F", "a", "A")
    ins = []
    for n in "PQR":
        b.res(n, "F", ["a"], "cat")
        ins.append(b.inp(f"i{n}", n, "F", ["a"]))
    b.res("X", "F", ["a"], "cat", parents=ins, decl="X = hi if P = hi; X = lo if Q = hi; R = hi")
    c = run(b)
    assert len(c.stated_arcs) == 3 and c.beyond_two_parents == 1
    assert c.reference_slots == 3 and c.reference_size == 3 + c.n_gates


def test_a_context_node_of_another_shape_is_listed_as_undecided():
    b = base()
    b.ctx("F", ("greaterthan", "a", "b"))
    c = run(b)
    assert any("greaterthan" in u for u in c.undecided)
    assert "UNDECIDED" in cv.report(c)


def test_a_file_that_is_no_prowl_one_mtheory_has_no_resident_nodes():
    c = cv.analyse(cv.Graph.from_string('<rdf:RDF xmlns:rdf="http://www.w3.org/1999/02/22-rdf-syntax-ns#"/>'), "empty")
    assert c.resident == 0 and "not a PR-OWL 1 MTheory" in cv.report(c)


def test_the_table_has_one_row_per_model():
    b = base()
    t = cv.table([run(b, "one"), run(b, "two")])
    assert len(t.splitlines()) == 4 and t.splitlines()[2].startswith("| one |")


# --- the five published MTheories --------------------------------------------------------------------------------

EXAMPLES = Path(__file__).resolve().parents[3] / "examples" / "mebn"
FIVE = {
    # file: variables direct/linked of N, arcs counted, left out, stated direct/linked, loosely, not stated, gates, no gate, beyond two
    "VehicleIdentification/VehicleIdentification": (8, 10, 10, 8, 0, 4, 6, 0, 2, 0, 0, 0),
    "StarTrek/StarTrek": (10, 17, 17, 24, 0, 9, 20, 7, 4, 7, 6, 1),
    "LahoreBombing/LahoreBombing39": (4, 6, 18, 29, 0, 0, 0, 0, 29, 0, 0, 0),
    "PROGNOS/prognos-v02": (13, 16, 18, 18, 0, 10, 11, 1, 7, 0, 0, 0),
    "CGU/FraudInPublicProcurement-v04": (18, 23, 24, 17, 1, 5, 11, 1, 6, 0, 0, 2),
}
# In CI the files must be there: a missing folder fails the tests instead of skipping them.
needs_examples = pytest.mark.skipif(
    not EXAMPLES.is_dir() and not os.environ.get("CI"), reason="examples/mebn is not in this sparse checkout"
)


@needs_examples
@pytest.mark.parametrize("name", sorted(FIVE))
def test_the_five_models_give_the_counts_of_the_plan(name):
    c = cv.analyse_file(EXAMPLES / f"{name}.owl")
    got = (
        c.variables_direct,
        c.variables_linked,
        c.resident,
        len(c.counted),
        c.left_out,
        c.stated_direct,
        len(c.stated_arcs),
        c.loosely,
        c.not_stated,
        c.n_gates,
        c.no_gate,
        c.beyond_two_parents,
    )
    assert got == FIVE[name]


@needs_examples
@pytest.mark.parametrize("name", sorted(FIVE))
def test_the_node_counts_equal_the_type_counts_of_the_ubf_file(name):
    c = cv.analyse_file(EXAMPLES / f"{name}.owl")
    ubf = (EXAMPLES / f"{name}.ubf").read_text(errors="replace")
    count = lambda t: len(re.findall(rf"^Type={t}\s*$", ubf, flags=re.MULTILINE))
    assert (c.resident, c.inputs, c.context, c.ovars) == (
        count("DomainResidentNode"),
        count("GenerativeInputNode"),
        count("ContextNode"),
        count("OrdinalVar"),
    )


@needs_examples
def test_the_committed_table_and_reports_are_what_the_module_prints():
    docs = Path(__file__).resolve().parents[1] / "docs" / "coverage"
    specs = [
        ("Vehicle Identification", "VehicleIdentification/VehicleIdentification"),
        ("StarTrek", "StarTrek/StarTrek"),
        ("Lahore Bombing (39)", "LahoreBombing/LahoreBombing39"),
        ("PROGNOS (v02)", "PROGNOS/prognos-v02"),
        ("Fraud in Public Procurement (v04)", "CGU/FraudInPublicProcurement-v04"),
    ]
    models = []
    for title, rel in specs:
        c = cv.analyse_file(EXAMPLES / f"{rel}.owl")
        c.name = title
        models.append(c)
    assert (docs / "table.md").read_text() == cv.table(models) + "\n"
    assert (docs / "reports.txt").read_text() == "\n\n".join(cv.report(m) for m in models) + "\n"
    assert cv.table(models) in (docs.parent / "coverage.md").read_text()
