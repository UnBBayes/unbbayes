"""#2700: the names a learned theory gets from import (``Table.Column``) as the exported MTheory writes them.

``mtheory.identifier`` is the Python twin of the Java side's ``Identifiers.of``; the cases are the ones of IdentifiersTest.java, so a
change to one rule without the other fails here or there.
"""

from __future__ import annotations

import pytest

from mebn_learning import compare, mtheory


@pytest.mark.parametrize(
    "name, written",
    [
        ("Object.ObjectType", "Object__ObjectType"),
        ("a.b.c", "a__b__c"),
        ("A0", "A0"),
        ("Object_TimeStep", "Object_TimeStep"),
        ("order-line.unit price", "order_line__unit_price"),
        ("2020.sales", "x2020__sales"),
        ("_id", "x_id"),
        ("caf\u00e9", "caf_"),
        ("", "x"),
        ("T.a\U0001f600b", "T__a_b"),  # #2709: a character outside the BMP is one character, as Java now reads it
        ("\U0001f600x", "x_x"),
        ("e\u0301", "e_"),  # a combining mark is a code point of its own
    ],
)
def test_the_rule_is_the_java_sides(name, written):
    assert mtheory.identifier(name) == written
    assert mtheory.identifier(written) == written  # idempotent: either form gives the same node


def test_compare_asks_the_learned_model_in_its_written_names():
    run = compare.Run.__new__(compare.Run)
    run.mapping = {
        "entity_types": {"Object": "Object", "Order.Line": "OrderLine"},
        "attributes": {"Object.ObjectType": {"resident": "ObjectType", "states": {"0": "Tracked"}}},
    }
    q = {
        "entities": {"Object": ["o1"], "OrderLine": ["l1"]},
        "findings": [],
        "question": {"node": "ObjectType", "arguments": ["o1"]},
    }
    call = compare._learned_call(run, q)
    assert call["queries"] == [{"node": "Object__ObjectType", "arguments": ["o1"]}]
    assert call["entities"] == {"Object": ["o1"], "Order__Line": ["l1"]}


def test_a_learned_state_written_with_the_identifier_reads_back_as_the_originals():
    assert compare._state_name("Object__ObjectType_s0", {"0": "Tracked"}) == "Tracked"
