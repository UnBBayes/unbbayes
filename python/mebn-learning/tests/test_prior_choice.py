"""The choice of the prior in ``learn-data`` (#3399, docs/learn-data.md): BDeu1 unless the user asks for CELL1."""

import json
import sys
from pathlib import Path

import numpy as np
import pytest

from mebn_learning import cli, e2e, estimate, heldout, learndata
from mebn_learning.core import PRIOR_BDEU1, PRIOR_CELL1
from mebn_learning.learn import learn_theory

sys.path.insert(0, str(Path(__file__).parent))
from test_golden_records import _equal
from test_learn_data import PICTURES, exported, flights, loaded, write

SOURCE = PICTURES / "vehicle-60"
GOLDEN = Path(__file__).parent / "golden" / "learn-data-0.4.0-vehicle-60.json"
SAFER = "Then BDeu1 is safer"


def learn(source, out, **more) -> int:
    return learndata.run(source, out, runner=exported, limits=learndata.Limits(jobs=1), **more)


def results(out) -> tuple[dict, dict, str]:
    theory, report = (json.loads((out / x).read_text()) for x in ("learned/theory.json", "report.json"))
    return theory, report, (out / "report.md").read_text()


@pytest.fixture(scope="module")
def runs(tmp_path_factory):
    """One run without the option, and one with CELL1."""
    here = tmp_path_factory.mktemp("prior")
    with pytest.MonkeyPatch.context() as m:
        m.setenv("UNBBAYES_CONFIG_DIR", str(here / "settings"))
        assert learn(SOURCE, here / "usual") == 0
        assert learn(SOURCE, here / "cell1", prior=PRIOR_CELL1) == 0
    return here


def test_without_the_choice_the_model_is_the_one_of_0_4_0(runs):
    """The file was written by the code of the tag mebn-learning-v0.4.0. On the computer that wrote it the bytes are equal; the last digits of
    a logarithm differ between systems, so here the numbers may differ by 1e-9."""
    theory, report, text = results(runs / "usual")
    problems: list = []
    _equal(json.loads(GOLDEN.read_text()), theory, "", problems)
    assert not problems, problems[:10]
    assert "prior" not in theory  # as in every model that was learned before there was a choice
    assert report["prior"] == PRIOR_BDEU1 and "**Prior:** BDeu1, the usual one." in text and SAFER not in text


def test_with_cell1_the_saved_model_is_learned_with_it_and_the_report_says_so(runs):
    theory, report, text = results(runs / "cell1")
    data = loaded(SOURCE).whole
    t = heldout.Tables(*(getattr(loaded(SOURCE), x) for x in ("db", "links", "whole")), most_common=True)
    want = learn_theory(
        data.schema,
        data.order,
        data.skeleton,
        data.values,
        aggregators=list(t.aggregators),
        mode_slots=t.mode_slots,
        prior=PRIOR_CELL1,
    )
    assert theory == json.loads(json.dumps(want)) and theory["prior"] == PRIOR_CELL1
    assert theory["families"] != results(runs / "usual")[0]["families"]
    assert report["prior"] == PRIOR_CELL1 and "**Prior: CELL1.**" in text and SAFER in text


def test_every_part_of_a_run_learns_with_the_same_prior(tmp_path, monkeypatch):
    """The rounds, the arcs' own gains, the reversed order and the halves, and the estimate times it."""
    given, learn_column, estimated = [], heldout.learn_column, estimate.estimate

    def learned(data, seen, child, rows, max_parents=2, among=None, mode_slots=frozenset(), prior=PRIOR_BDEU1):
        given.append((sys._getframe(1).f_code.co_name, among is not None, prior))
        return learn_column(data, seen, child, rows, max_parents, among, mode_slots, prior)

    def timed(*a, **k):
        given.append(("estimate", False, k.get("prior")))
        return estimated(*a, **k)

    monkeypatch.setattr(heldout, "learn_column", learned)
    monkeypatch.setattr(estimate, "estimate", timed)
    assert learn(SOURCE, tmp_path / "run", prior=PRIOR_CELL1) == 0
    where = {(name, among) for name, among, _ in given}
    assert {("estimate", False), ("_half", False)} <= where and any(among for _, among in where)
    assert {name for name, _ in where} >= {"estimate", "_reversed", "_half"}
    assert {prior for *_, prior in given} == {PRIOR_CELL1}


def test_a_column_with_and_without_parents_gets_a_table_of_that_prior(tmp_path):
    t = loaded(flights(tmp_path / "flights"))
    data, g = t.whole, heldout._Cached(t.whole.schema, t.whole.skeleton)
    for column in (data.order[0], "Flight.Late"):
        rows = np.arange(data.skeleton.n[data.schema.attr(column).etype])
        tables = [heldout.learn_column(data, g, column, rows, prior=p)[2] for p in (PRIOR_BDEU1, PRIOR_CELL1)]
        assert tables[0].shape == tables[1].shape and not np.allclose(tables[0], tables[1], atol=1e-6)
        assert tables[1].min() > tables[0].min()  # a whole case in every cell


def test_what_a_gain_is_measured_against_does_not_change_with_the_prior(tmp_path):
    folder, scored = flights(tmp_path / "flights"), {}
    for p in (PRIOR_BDEU1, PRIOR_CELL1):
        t = loaded(folder)
        t.prior = p
        scored[p] = heldout.score_hidden_rows(t)["Flight.Late"].rounds
    for a, b in zip(*scored.values(), strict=True):
        assert (a.rows == b.rows).all() and (a.frequencies == b.frequencies).all() and (a.one_row == b.one_row).all()
        assert (a.parents != b.parents).any()


def test_a_run_goes_on_only_with_the_same_prior(tmp_path, capsys):
    assert learn(SOURCE, tmp_path / "run", prior=PRIOR_CELL1) == 0
    assert learn(SOURCE, tmp_path / "run", go_on=True) == 2
    assert 'settings.prior was "CELL1", now "BDeu1"' in capsys.readouterr().err
    assert learn(SOURCE, tmp_path / "run", go_on=True, prior=PRIOR_CELL1) == 0


def test_the_other_prior_is_another_use_of_the_test_rows(tmp_path):
    folder = flights(tmp_path / "flights")
    uses = []
    for k, p in enumerate((PRIOR_BDEU1, PRIOR_CELL1, PRIOR_CELL1, PRIOR_BDEU1)):
        assert learn(folder, tmp_path / f"run{k}", prior=p) == 0
        uses.append(results(tmp_path / f"run{k}")[1]["test_uses"])
    assert uses == [1, 2, 2, 2]


def test_the_command_has_the_choice(monkeypatch, tmp_path, capsys):
    got = []
    monkeypatch.setattr(learndata, "run", lambda *a, **k: got.append(k["prior"]) or 0)
    for more in ([], ["--prior", "BDeu1"], ["--prior", "CELL1"]):
        assert cli.main(["learn-data", "tables", "run", *more]) == 0
    assert got == [PRIOR_BDEU1, PRIOR_BDEU1, PRIOR_CELL1]
    monkeypatch.undo()
    with pytest.raises(SystemExit) as e:
        cli.main(["learn-data", "tables", "run", "--prior", "cell1"])
    assert e.value.code == 2
    assert learn(SOURCE, tmp_path / "run", prior="cell1") == 2 and not (tmp_path / "run").exists()
    assert "--prior must be one of BDeu1, CELL1" in capsys.readouterr().err


def test_the_checks_of_the_learner_keep_their_prior():
    """``e2e`` learns with the prior of the registered tests; their runners are in test_runner_prior.py."""
    assert e2e.LearnOptions().prior == PRIOR_BDEU1


# --- several rows for each person: what the guide says about it --------------------------------------------------------


def ratings(folder: Path, people: int, places: int, person_table: bool = True, cities: int = 0) -> Path:
    """Six ratings for each person, each of a place. With ``cities``, a person lives in one."""
    rng = np.random.default_rng(3)
    rows = [
        {
            "id": f"r{p}-{k}",
            "person": f"p{p}",
            "place": f"q{rng.integers(places)}",
            "Score": rng.choice(["low", "high"]),
        }
        | {"Mood": rng.choice(["good", "bad"])}
        for p in range(people)
        for k in range(6)
    ]
    tables = {"Place": [{"id": f"q{i}", "Price": rng.choice(["cheap", "dear"])} for i in range(places)], "Rating": rows}
    keys, links = {"Place": "id", "Rating": "id"}, [("Rating", "place", "Place")]
    if person_table:
        tables["Person"] = [{"id": f"p{i}", "Colour": rng.choice(["red", "blue"])} for i in range(people)]
        keys["Person"] = "id"
        links.append(("Rating", "person", "Person"))
    if cities:
        tables["City"] = [{"id": f"c{i}", "Size": rng.choice(["small", "large"])} for i in range(cities)]
        tables["Person"] = [x | {"city": f"c{i % cities}"} for i, x in enumerate(tables["Person"])]
        keys["City"] = "id"
        links.append(("Person", "city", "City"))
    return write(folder, tables, keys, links)


def shared_people(t: heldout.Tables, column: str = "Rating.Score") -> tuple[list[str], int]:
    """What makes the groups of ``column``, and how many people have a rating that is learned from and one that is tested, in any round."""
    person = np.array([x.split("-")[0] for x in t.db.tables["Rating"].data["id"]])
    planned, shared = heldout.plan(t), 0
    for columns, hide in planned.all_rounds():
        if column not in columns:
            continue
        way, known = columns[column]
        hidden = heldout.hidden_rows(t.whole.schema, t.whole.skeleton, heldout._groups(columns), hide)["Rating"]
        shared += len(set(person[hide[way.of] & known]) & set(person[~hidden]))
    return planned.tested[column].way.groups.tables, shared


def test_whole_people_are_held_out_when_the_people_make_the_groups(tmp_path):
    assert shared_people(loaded(ratings(tmp_path / "a", people=40, places=60))) == (["Person"], 0)
    assert shared_people(loaded(ratings(tmp_path / "b", people=70, places=60, cities=35))) == (["City"], 0)


def test_whole_people_are_not_held_out_when_another_table_makes_the_groups(tmp_path):
    """The fewest groups that are at least 30 make the test: here the places, so one person's ratings are on both sides."""
    groups, shared = shared_people(loaded(ratings(tmp_path / "a", people=60, places=40)))
    assert groups == ["Place"] and shared > 0


@pytest.mark.parametrize("people, person_table", [(40, False), (9, True)])
def test_whole_people_are_not_held_out_without_a_table_of_people_or_with_fewer_than_ten(tmp_path, people, person_table):
    groups, shared = shared_people(loaded(ratings(tmp_path / "a", people, places=5, person_table=person_table)))
    assert groups == ["Rating"] and shared > 0
