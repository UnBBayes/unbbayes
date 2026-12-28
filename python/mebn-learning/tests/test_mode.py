# SPDX-License-Identifier: GPL-3.0-or-later
"""The most common value of the related rows (``mode.py``, #3684): where it is offered, that every part counts it as the learner does,
and what happens without it. ``test_ask_java.py`` asks UnBBayes itself."""

import io
import json
import sys
import tracemalloc
from itertools import product
from pathlib import Path

import numpy as np
import pytest
from test_given import joint, random_models
from test_learn_data import exported, write
from test_near import _answer, _theory

from mebn_learning import ask, cli, e2e, estimate, heldout, learndata, mode, mtheory, ve
from mebn_learning.core import (
    FK,
    Attr,
    Feature,
    Grounder,
    Schema,
    Skeleton,
    Slot,
    Step,
    config_index,
    random_schema,
    random_skeleton,
)
from mebn_learning.given import log_given_all
from mebn_learning.learn import learn_theory
from mebn_learning.near import Near, NotExact, known_values, most_common
from mebn_learning.owndata import check_data, read_choices

PAINTS = ["blue", "red", "white"]
HOUSES = (Step("House.town", False),)
NEEDS = "\nTo open this model, you need the MEBN plug-in 1.25.0 or later.\n"
KINDS = frozenset({"VALUE", "ANY", "MODE"})


def towns(folder, most: int = 11, n: int = 90, order=("House.Paint", "Town.Style"), more: bool = False):
    """Towns whose style is the paint that most of their houses have. One town has ``most`` houses, the others fewer. With ``more``, a town
    also has a climate and a house a door."""
    rng = np.random.default_rng(3)
    town, house = [], []
    for i in range(n):
        k = most if i == 0 else int(rng.integers(3, 8))
        paint = rng.choice(3, size=k, p=rng.dirichlet(np.ones(3)))
        style = int(np.bincount(paint, minlength=3).argmax()) if rng.random() < 0.95 else int(rng.integers(3))
        town.append({"id": f"t{i}", "Style": PAINTS[style]})
        house += [{"id": f"t{i}h{j}", "town": f"t{i}", "Paint": PAINTS[p]} for j, p in enumerate(paint)]
    if more:
        for i, row in enumerate(town):
            row["Climate"] = ("cold", "hot")[i % 2]
        for j, row in enumerate(house):
            row["Door"] = PAINTS[j % 3]
    write(folder, {"Town": town, "House": house}, {"Town": "id", "House": "id"}, [("House", "town", "Town")])
    choices = folder.parent / f"{folder.name}-choices.json"
    choices.write_text(json.dumps({"v": 1, "choices": [], "order": list(order)}))
    return folder, choices


def tables(folder, choices, most_common=True):
    done = check_data(folder, read_choices(choices))
    assert done.loaded, done.report["to_settle"]
    return heldout.Tables(done.db, done.links, done.loaded, [], most_common)


def learn(source, choices, out, *more) -> tuple[dict, dict, list]:
    """``learn-data`` with a stand-in for Java. Its theory, its report and what Java was asked."""
    calls = []

    def runner(step, args, main_class, log) -> int:
        calls.append(args)
        return exported(step, args, main_class, log)

    assert learndata.run(source, out, choices, runner=runner, limits=learndata.Limits(jobs=1), **dict(more)) == 0
    return *(json.loads((out / x).read_text()) for x in ("learned/theory.json", "report.json")), calls


# --- where it is offered ---------------------------------------------------------------------------------------------


@pytest.mark.parametrize("states, rows", [(2, 18), (3, 11), (4, 8), (5, 7), (10, 4)])
def test_the_limit_is_the_table_that_unbbayes_can_build(states, rows):
    assert mode.rows_that_fit(states) == rows
    assert (states + 1) * states**rows <= 2**20 < (states + 1) * states ** (rows + 1)


def test_the_most_rows_of_a_link_are_counted_as_the_learner_does():
    """Two flights from A to B are one way to B; a row isn't its own sibling; and known or not makes no difference."""
    schema = Schema(["A", "F"], [FK("to", "F", "A"), FK("back", "F", "A")], [Attr("X", "A", 2), Attr("Y", "F", 3)])
    skel = Skeleton({"A": 3, "F": 5}, {"to": np.array([0, 0, 0, 1, 1]), "back": np.array([1, 1, 2, 0, 0])})
    found = {
        (x.table, heldout.links_of(x.slot.path), x.slot.attr): x.most_rows for x in mode.links(Grounder(schema, skel))
    }
    assert found["A", ("~to",), "Y"] == 3 and found["A", ("~back",), "Y"] == 2
    assert found["A", ("~to", "back"), "X"] == 2
    assert found["F", ("to", "~to"), "Y"] == 2
    assert not any(all(not s.startswith("~") for s in links) for _, links, _ in found)


@pytest.mark.parametrize("seed", range(40))
def test_the_most_rows_are_those_of_the_learners_paths(seed):
    rng = np.random.default_rng([7, seed])
    schema = random_schema(rng, 3, extra_fks=3)
    g = Grounder(schema, random_skeleton(rng, schema, {"T0": 3, "T1": 6, "T2": 14}))
    for x in mode.links(g):
        rows = g.path_matrix(x.table, x.slot.path).toarray()
        assert x.most_rows == rows.sum(axis=1).max(initial=0), x


def test_a_large_group_is_counted_without_its_pairs():
    """8,000 flights of 2 carriers have 32 million pairs with the same carrier, which would need about 400 MB."""
    n = 8_000
    schema = Schema(["C", "F"], [FK("carrier", "F", "C")], [Attr("X", "C", 2), Attr("Y", "F", 2)])
    skel = Skeleton({"C": 2, "F": n}, {"carrier": np.arange(n) % 2})
    tracemalloc.start()
    try:
        found = {heldout.links_of(x.slot.path): x.most_rows for x in mode.links(Grounder(schema, skel))}
        most = tracemalloc.get_traced_memory()[1]
    finally:
        tracemalloc.stop()
    assert found == {("~carrier",): n // 2, ("carrier", "~carrier"): n // 2 - 1}
    assert most < 20e6


@pytest.mark.parametrize("most", [11, 12])
def test_one_row_above_the_limit_it_isnt_offered_and_the_report_says_why(tmp_path, most):
    source, choices = towns(tmp_path / "towns", most)
    theory, report, _ = learn(source, choices, tmp_path / "run", ("most_common", True))
    (feature,) = theory["families"]["Town.Style"]["map"]["features"]
    text = (tmp_path / "run/report.md").read_text()
    if most == 11:
        assert feature["agg"] == ["MODE"] and report["most_common"]["too_large"] == []
        assert "most common value wasn't tried" not in text
        assert report["most_common"]["used"] and text.count(NEEDS) == 1
    else:
        assert feature["agg"][0] == "ANY"  # which is still offered there
        assert not report["most_common"]["used"] and NEEDS not in text
        assert report["most_common"]["too_large"] == [
            {
                "child": "Town.Style",
                "parent": "House.Paint",
                "table": "Town",
                "child_column": "Style",
                "to": "House",
                "parent_column": "Paint",
                "links": ["~House.town"],
                "states": 3,
                "grouped": False,
                "most_rows": 12,
                "rows_that_fit": 11,
            }
        ]
        assert (
            "Paint to Style, over House.town: one row of Town has up to 12 linked rows of House. With 3 values, at most 11 fit."
            in text
        )


def test_the_report_names_every_column_and_each_link_once(tmp_path):
    """The other houses of a town are reached over the same link twice, there and back."""
    order = ("House.Paint", "House.Door", "Town.Style", "Town.Climate")
    _, report, _ = learn(*towns(tmp_path / "towns", 13, order=order, more=True), tmp_path / "run")
    assert ["House.town", "~House.town"] in [x["links"] for x in report["most_common"]["too_large"]]
    lines = (tmp_path / "run/report.md").read_text().split("\n")
    assert [x for x in lines if x.endswith("With 3 values, at most 11 fit.")] == [
        "- Paint to Door, over House.town: one row of House has up to 12 linked rows of House. With 3 values, at most 11 fit.",
        "- Paint to Style and Climate, over House.town: one row of Town has up to 13 linked rows of House. With 3 values, at most 11 fit.",
        "- Door to Style and Climate, over House.town: one row of Town has up to 13 linked rows of House. With 3 values, at most 11 fit.",
    ]


@pytest.mark.parametrize("on", [True, False])
@pytest.mark.parametrize(
    "most, order, links",
    [
        (11, ("House.Paint", "Town.Style"), 1),
        (12, ("House.Paint", "Town.Style"), 0),  # its table would be too large
        (11, ("Town.Style", "House.Paint"), 0),  # no column can read it
    ],
)
def test_the_estimate_says_how_many_links_could_use_it(tmp_path, on, most, order, links):
    """The window turns the choice off when there are none, so the number must not depend on the choice."""
    source, choices = towns(tmp_path / "towns", most, order=order)
    events = io.StringIO()
    assert learndata.run(source, None, choices, events=events, most_common=on) == 0
    said = [json.loads(x) for x in events.getvalue().splitlines()]
    assert [x["detail"]["most_common_links"] for x in said if "most_common_links" in x.get("detail", {})] == [links]


def test_the_test_and_the_saved_model_use_the_same_links(tmp_path):
    """The rows that a round hides could bring a link under the limit. It is the whole tables that count."""
    t = tables(*towns(tmp_path / "towns", 12))
    town = np.arange(1, 90)  # without the one with 12 houses
    g = heldout._Cached(t.whole.schema, t.whole.skeleton)
    for slots, kind in ((t.mode_slots, "ANY"), (frozenset({Slot(HOUSES, "House.Paint")}), "MODE")):
        feats, _, _ = heldout.learn_column(t.whole, g, "Town.Style", town, 2, None, slots)
        assert feats[0].agg[0] == kind


def test_every_part_of_a_run_may_use_the_same_links(tmp_path, monkeypatch):
    """The rounds, the arcs' own gains, the reversed order and the halves learn with the links that the saved model has, and the estimate counts them."""
    source, choices = towns(tmp_path / "towns")
    slots, given = tables(source, choices).mode_slots, []
    assert slots
    learn_column, estimated = heldout.learn_column, estimate.estimate

    def learned(data, seen, child, rows, max_parents=2, among=None, mode_slots=frozenset(), prior="BDeu1"):
        given.append((sys._getframe(1).f_code.co_name, mode_slots))
        return learn_column(data, seen, child, rows, max_parents, among, mode_slots, prior)

    def timed(*a, **k):
        given.append(("estimate", k.get("mode_slots")))
        return estimated(*a, **k)

    monkeypatch.setattr(heldout, "learn_column", learned)
    monkeypatch.setattr(estimate, "estimate", timed)
    learn(source, choices, tmp_path / "run", ("most_common", True))
    assert {"estimate", "_reversed", "_half"} <= {where for where, _ in given}
    assert {x for _, x in given} == {slots}


def test_a_java_part_that_cant_write_it_is_refused_before_anything_is_learned(tmp_path, monkeypatch, capsys):
    """The list is written out here: taken from the program, it couldn't show that an option is missing there."""
    source, choices = towns(tmp_path / "towns")
    java = tmp_path / "java"
    java.write_text('#!/bin/sh\nfor a; do :; done\n[ "$a" = --help ] && echo "--labels --mapping --check"\nexit 0\n')
    java.chmod(0o755)
    assert learndata.run(source, tmp_path / "run", choices, classpath="x.jar", java=str(java), most_common=True) != 0
    assert not (tmp_path / "run").exists() and "older than this mebn-learning" in capsys.readouterr().err


def test_the_choice_is_worth_it_on_hidden_rows_and_the_estimate_counts_it(tmp_path):
    source, choices = towns(tmp_path / "towns")
    gain, sets = {}, {}
    for on in (False, True):
        t = tables(source, choices, on)
        r = heldout.score_hidden_rows(t)["Town.Style"].rounds
        gain[on] = np.concatenate([x.parents - x.frequencies for x in r]).mean()
        d = t.whole
        est = estimate.estimate(
            d.schema, d.order, d.skeleton, d.values, aggregators=t.aggregators, mode_slots=t.mode_slots
        )
        sets[on] = est["parents"]["2"]["sets"]
    assert gain[True] > gain[False] + 0.1
    assert sets[True] > sets[False]


# --- on, unless somebody turns it off -----------------------------------------------------------------------------------------


def test_without_the_choice_nothing_changes(tmp_path):
    source, choices = towns(tmp_path / "towns")
    theory, report, (call,) = learn(source, choices, tmp_path / "off", ("most_common", False))
    d = tables(source, choices).whole
    assert theory == json.loads(
        json.dumps(learn_theory(d.schema, d.order, d.skeleton, d.values, aggregators=["VALUE", "ANY"]))
    )
    assert "mode_as" not in theory and "most_common" not in report and report["aggregators"] == ["VALUE", "ANY"]
    assert "--mode-as" not in call
    theory, report, (call,) = learn(source, choices, tmp_path / "on")  # as usual
    assert theory["mode_as"] == "helper" and report["aggregators"] == ["VALUE", "ANY", "MODE"]
    assert call[call.index("--mode-as") + 1] == "helper"


def test_a_model_that_was_saved_before_keeps_its_aggregators(tmp_path):
    """What release 0.3.1 learned from these towns. Today's learner takes the most common value there; the saved file still reads
    whether *any* house is blue, in the export and in *Ask*."""
    source, choices = towns(tmp_path / "towns")
    new = learn(source, choices, tmp_path / "run", ("most_common", True))[0]
    assert new["families"]["Town.Style"]["map"]["features"][0]["agg"] == ["MODE"]
    file = Path(__file__).parent / "fixtures/saved-0.3.1/theory.json"
    saved = json.loads(file.read_text())
    (feature,), table = (saved["families"]["Town.Style"]["map"][k] for k in ("features", "table"))
    assert feature["agg"] == ["ANY", 0]
    assert "--mode-as" not in mtheory.export_args(
        file, tmp_path / "t.ubf", None, None, None, mode_as=saved.get("mode_as")
    )
    t = ask.Tables(tmp_path / "run/check/data", file)
    houses, seen = t.near.skel.fk["House.town"], set()
    for town in range(90):
        q = t.near.question(("Town.Style", town), t.known(["House.Paint"]))
        t.near.check_exact(q)
        blue = int((t.values["House.Paint"][houses == town] == 0).any())
        got = _answer(t.schema, saved, t.near.world(q), "Town.Style", t.near.name("Town", town))
        np.testing.assert_allclose(got, table[blue])
        (style,) = [c for c in t.cases(q, 0) if c["node"] == "Town.Style"]
        assert [(w["is"], w["state"]) for w in style["when"]] == [("some" if blue else "none", "blue")]
        seen.add(blue)
    assert seen == {0, 1}


def test_a_run_goes_on_only_with_the_same_choice(tmp_path):
    source, choices = towns(tmp_path / "towns")
    learn(source, choices, tmp_path / "run", ("most_common", True))
    assert learndata.run(source, tmp_path / "run", choices, runner=exported, go_on=True, most_common=False) == 2


def test_the_registered_studies_keep_their_settings_and_such_a_column_is_not_exported(tmp_path):
    """The L-back study learns with all three, wherever they apply, and counts a column with the most common value as not exported."""
    assert e2e.DEFAULT_AGGREGATORS == ("VALUE", "ANY")
    d = tables(*towns(tmp_path / "towns", 12)).whole
    theory = learn_theory(d.schema, d.order, d.skeleton, d.values, aggregators=["VALUE", "ANY", "MODE"])
    assert theory["families"]["Town.Style"]["map"]["features"][0]["agg"] == ["MODE"]  # also above the limit
    assert "mode_as" not in theory
    assert "--mode-as" not in mtheory.export_args(tmp_path / "t.json", tmp_path / "t.ubf", None, None, None)
    near = Near(d.schema, d.skeleton, theory)
    with pytest.raises(NotExact):
        near.check_exact(near.question(("Town.Style", 0), {}))


def test_with_the_choice_it_is_another_use_of_the_test_rows(tmp_path):
    source, choices = towns(tmp_path / "towns")
    uses = [
        learn(source, choices, tmp_path / f"run{k}", ("most_common", on))[1]["test_uses"]
        for k, on in enumerate((False, True, True, False))
    ]
    assert uses == [1, 2, 2, 2]


def test_the_command_has_the_choice(monkeypatch):
    """As usual it is on, as in the window. What the window passes with its usual settings (``LearnSettings.plan``, compared in ColumnsPageTest) asks
    for the same run as no option at all, so both give the same model."""
    got, all_of_it = [], []
    monkeypatch.setattr(learndata, "run", lambda *a, **k: got.append(k["most_common"]) or all_of_it.append((a, k)) or 0)
    for more in ([], ["--most-common"], ["--no-most-common"]):
        assert cli.main(["learn-data", "tables", "run", *more]) == 0
    assert got == [True, True, False]
    window = ["--max-parents", "2", "--most-common", "--seed", "0", "--min-support", "20"]
    assert cli.main(["learn-data", "tables", "run", *window]) == 0
    assert all_of_it[-1] == all_of_it[0]


# --- counted as the learner counts -------------------------------------------------------------------------------------


@pytest.mark.parametrize("seed", range(30))
def test_a_cells_score_is_the_joint_probability_with_one_cell_changed(seed):
    rng = np.random.default_rng([9, seed])
    schema = random_schema(rng, 3, extra_fks=2)
    skel = random_skeleton(rng, schema, {"T0": 3, "T1": 5, "T2": 12})
    order = [a.name for a in schema.attrs]
    rng.shuffle(order)
    models = random_models(rng, schema, order, KINDS)
    values = {a.name: rng.integers(a.r, size=skel.n[a.etype]) for a in schema.attrs}
    for c in order:
        a = schema.attr(c)
        rows = np.sort(rng.permutation(skel.n[a.etype])[:4])
        found = log_given_all(Grounder(schema, skel), c, rows, models, values)
        for k, row in enumerate(rows):
            scores = np.zeros(a.r)
            for v in range(a.r):
                changed = {**values, c: values[c].copy()}
                changed[c][row] = v
                scores[v] = joint(schema, skel, models, changed)
            assert np.allclose(found[k], scores - np.logaddexp.reduce(scores), atol=1e-9)


def test_the_rows_near_a_question_and_the_line_of_the_table():
    """The near rows give the answer of all rows. The line is the learner's when all is known, and it is open exactly when an unknown
    value could change it."""
    used = opened = 0
    for seed in range(40):
        rng = np.random.default_rng([10, seed])
        schema = random_schema(rng, 3, 1)
        skel = random_skeleton(rng, schema, {"T0": 3, "T1": 5, "T2": 7})
        order = [a.name for a in schema.attrs]
        models = random_models(rng, schema, order, KINDS)
        theory = {**_theory(models), "mode_as": "helper"}
        values = {a.name: rng.integers(a.r, size=skel.n[a.etype]) for a in schema.attrs}
        near, g, everything = Near(schema, skel, theory), Grounder(schema, skel), known_values(schema, values)
        for c, (feats, gate, _) in models.items():
            t = schema.attr(c).etype
            cols = [g.column(t, f, values) for f in feats]
            line, q = config_index([x for x, _ in cols], [k for _, k in cols], skel.n[t])
            if gate is not None:
                line = np.where(g.gate_mask(gate, t), line, q)
            for i in range(skel.n[t]):
                assert near.line((c, i), everything)[0] == line[i]
            used += any(f.agg[0] == "MODE" for f in feats)
        a = schema.attrs[rng.integers(len(schema.attrs))]
        asked = a.name, int(rng.integers(skel.n[a.etype]))
        known = {k: v for k, v in everything.items() if k != asked and rng.random() < 0.6}
        q = near.question(asked, known)
        near.check_exact(q)
        got = _answer(schema, theory, near.world(q), asked[0], near.name(a.etype, asked[1]))
        want = ve.posterior(ve.ground(schema, skel, values, theory, order), asked, known)
        assert got == pytest.approx(want, abs=1e-9)
    assert used > 20
    for r, n in ((2, 5), (3, 4)):
        for found in product([None, *range(r)], repeat=n):
            tops = {
                int(np.bincount(x, minlength=r).argmax())
                for x in product(*[range(r) if v is None else [v] for v in found])
            }
            top, sure = most_common(list(found), r)
            assert sure == (len(tops) == 1) and (not sure or tops == {top})
            opened += not sure
    assert opened > 50
    assert most_common([], 3) == (3, True)


def test_a_line_says_which_value_is_the_most_common_or_that_there_is_no_row():
    schema = Schema(
        ["Town", "House"], [FK("House.town", "House", "Town")], [Attr("P", "House", 3), Attr("S", "Town", 2)]
    )
    skel = Skeleton({"Town": 2, "House": 3}, {"House.town": np.array([0, 0, 0])})
    f = Feature(Slot(HOUSES, "P"), ("MODE",))
    theory = {**_theory({"P": ([], None, [[0.2, 0.3, 0.5]]), "S": ([f], None, [[0.5, 0.5]] * 4)}), "mode_as": "helper"}
    near, known = Near(schema, skel, theory), {("P", 0): 2, ("P", 1): 1, ("P", 2): 2}
    assert near.line(("S", 0), known) == (2, [(HOUSES, "P", "most", 2)])
    assert near.line(("S", 1), known) == (3, [(HOUSES, "P", "empty", None)])
