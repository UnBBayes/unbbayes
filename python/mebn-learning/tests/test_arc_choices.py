"""The user removes an arc, or chooses between paths that lead to the same rows, and that column is learned again (#3016)."""

from __future__ import annotations

import json
from pathlib import Path

import numpy as np
import pytest
from test_learn_data import exported, write
from test_run_again import choose

from mebn_learning import cli, heldout, learn, learndata, owndata

TERRAIN = {"child": "Object.Kind", "parent": "Region.Terrain", "links": ["Object.region"]}
SIZE = {"child": "Report.Seen", "parent": "Region.Terrain"}


def tables(folder: Path, n: int = 40) -> Path:
    """An object's kind follows the terrain of its region, its size follows its kind, and a report sees the terrain. Each report names
    the region that its object is in, so two paths lead from a report to the same region."""
    rng = np.random.default_rng(1)
    regions = [{"id": f"r{i}", "Terrain": ["road", "field"][i % 2]} for i in range(n)]
    objects, reports = [], []
    for i in range(5 * n):
        k = (i % n % 2) ^ int(rng.random() < 0.1)
        size = ["small", "large"][k ^ int(rng.random() < 0.15)]
        objects.append({"id": f"o{i}", "region": f"r{i % n}", "Kind": ["wheels", "tracks"][k], "Size": size})
        seen = ["asphalt", "grass"][(i % n % 2) ^ int(rng.random() < 0.05)]
        reports.append({"id": f"p{i}", "object": f"o{i}", "region": f"r{i % n}", "Seen": seen})
    return write(
        folder,
        {"Region": regions, "Object": objects, "Report": reports},
        {"Region": "id", "Object": "id", "Report": "id"},
        [("Object", "region", "Region"), ("Report", "object", "Object"), ("Report", "region", "Region")],
    )


def run(source: Path, out: Path, *arcs: dict, **more) -> dict:
    kw = {"choices": choose(out.parent, f"{out.name}.json", arcs=list(arcs))} if arcs else {}
    assert learndata.run(source, out, runner=exported, **kw, **more) == 0
    read = {x: json.loads((out / x).read_text()) for x in ("report.json", "learned/theory.json")}
    return {"report": read["report.json"], "families": read["learned/theory.json"]["families"], "out": out}


@pytest.fixture(scope="module")
def source(tmp_path_factory) -> Path:
    return tables(tmp_path_factory.mktemp("arcs") / "tables")


@pytest.fixture(scope="module")
def first(source, tmp_path_factory) -> dict:
    return run(source, tmp_path_factory.mktemp("first") / "run")


def arcs_to(r: dict, child: str) -> list[tuple[str, tuple[str, ...]]]:
    return [(a["parent"], tuple(a["links"])) for a in r["report"]["arcs"] if a["child"] == child]


def column(r: dict, name: str) -> dict:
    return next(c for c in r["report"]["columns"] if c["column"] == name)


def test_a_removed_arc_is_gone_and_no_other_column_is_learned_differently(source, first, tmp_path):
    assert ("Region.Terrain", ("Object.region",)) in arcs_to(first, "Object.Kind")
    r = run(source, tmp_path / "run", TERRAIN | {"choice": "remove"})
    assert ("Region.Terrain", ("Object.region",)) not in arcs_to(r, "Object.Kind")
    for c, family in first["families"].items():
        assert (r["families"][c] == family) == (c != "Object.Kind")
    # Tested again: the column from its parents loses, and the columns that say nothing about it keep every number
    before, now = column(first, "Object.Kind"), column(r, "Object.Kind")
    assert now["parents"]["mean"] < before["parents"]["mean"]
    kept = [c for c in first["families"] if c != "Object.Kind"]
    assert [column(r, c)["parents"] for c in kept] == [column(first, c)["parents"] for c in kept]
    assert [a for a in r["report"]["arcs"] if a["child"] != "Object.Kind"] == [
        a for a in first["report"]["arcs"] if a["child"] != "Object.Kind"
    ]


def test_the_change_is_in_the_report_and_counts_as_a_use(source, tmp_path):
    removed = TERRAIN | {"choice": "remove"}
    runs = [run(source, tmp_path / "a"), run(source, tmp_path / "b", removed), run(source, tmp_path / "c", removed)]
    assert [r["report"]["test_uses"] for r in runs] == [1, 2, 2]
    assert [r["report"].get("arc_choices") for r in runs] == [None, [removed], [removed]]
    text = (tmp_path / "b/report.md").read_text()
    assert "## Your changes" in text and "**Removed:** Region.Terrain → Object.Kind, over Object.region." in text
    assert text.index("With the column order reversed") < text.index("## Your changes")  # it is about the model's arcs
    assert "Your changes" not in (tmp_path / "a/report.md").read_text()
    # The run's own file can be given back
    assert owndata.read_choices(tmp_path / "b/check/choices.json").arcs == [removed]


def test_removing_an_arc_by_either_of_two_equal_paths_is_one_choice(source, tmp_path):
    ways = [["Report.region"], ["Report.object", "Object.region"]]
    for choice, uses in (("remove", [1, 1]), ("use", [2, 3])):
        runs = [
            run(source, tmp_path / f"{choice}{i}", SIZE | {"links": x, "choice": choice}) for i, x in enumerate(ways)
        ]
        assert [r["report"]["test_uses"] for r in runs] == uses


def test_the_learner_does_not_take_the_same_arc_over_an_equal_path(source, first, tmp_path):
    ways = [("Report.region",), ("Report.object", "Object.region")]
    (was,) = [links for parent, links in arcs_to(first, "Report.Seen") if parent == "Region.Terrain"]
    assert was in ways
    r = run(source, tmp_path / "none", SIZE | {"links": list(was), "choice": "remove"})
    assert not any(parent == "Region.Terrain" for parent, _ in arcs_to(r, "Report.Seen"))
    for i, links in enumerate(ways):
        r = run(source, tmp_path / f"way{i}", SIZE | {"links": list(links), "choice": "use"})
        assert [x for parent, x in arcs_to(r, "Report.Seen") if parent == "Region.Terrain"] == [links]
        # The rows are the same, so what the arc says is too
        assert column(r, "Report.Seen")["parents"]["mean"] == pytest.approx(
            column(first, "Report.Seen")["parents"]["mean"]
        )
        assert "**Path chosen:** Region.Terrain → Report.Seen" in (tmp_path / f"way{i}/report.md").read_text()
        (a,) = [a for a in r["families"]["Report.Seen"]["arcs"] if a["attr"] == "Region.Terrain"]
        assert a["probability"] > 0.99  # no longer shared between the two paths


@pytest.mark.parametrize(
    "arc, said",
    [
        (
            {"child": "Region.Terrain", "parent": "Object.Kind", "links": ["~Object.region"], "choice": "remove"},
            "those before it",
        ),
        (
            TERRAIN | {"links": ["Report.region"], "choice": "remove"},
            "there is no path over Report.region. There is: Object.region",
        ),
        (TERRAIN | {"parent": "Region.Soil", "choice": "remove"}, "Region.Soil isn't learned"),
        (
            {"child": "Object.Size", "parent": "Object.Kind", "links": [], "choice": "use"},
            "no other path leads every row to the same rows",
        ),
        (TERRAIN | {"choice": "turn"}, "'choice' is one of remove, use"),
        ({"child": "Object.Kind", "choice": "remove"}, "arc 1 needs 'child', 'parent' and 'links'"),
    ],
)
def test_a_choice_that_fits_no_arc_is_refused(source, tmp_path, capsys, monkeypatch, arc, said):
    monkeypatch.setattr(learndata, "java_runner", lambda *_: exported)
    monkeypatch.setattr(learndata, "java_side_sha256", lambda *_: "java")
    choices = choose(tmp_path, arcs=[arc])
    assert cli.main(["learn-data", str(source), str(tmp_path / "run"), "--choices", str(choices)]) == 2
    assert said in capsys.readouterr().err and not (tmp_path / "run").exists()


def test_two_choices_about_one_arc_are_refused(source, tmp_path):
    ways = (["Report.region"], ["Report.object", "Object.region"])
    choices = choose(tmp_path, arcs=[SIZE | {"links": x, "choice": "use"} for x in ways])
    assert learndata.run(source, tmp_path / "run", runner=exported, choices=choices) == 2


@pytest.mark.parametrize("choice, left", [("remove", set()), ("use", {("Report.region",)})])
def test_every_learning_of_the_column_has_only_the_parents_that_are_left(source, tmp_path, monkeypatch, choice, left):
    """In the rounds, for each arc's own gain, in the one-row method, in the halves, with the order reversed and in the saved model."""
    got, learn_family, saved_family, one_row = {}, heldout.map_family, learn.map_family, heldout._one_columns

    def seen(where: str, slots) -> None:
        paths = {heldout.links_of(s.path) for s in slots if s.attr == "Region.Terrain"}
        got.setdefault(where, []).append(paths)

    def family(real, where):
        def spy(schema, g, values, child, slots, *more):
            if child == "Report.Seen":
                seen(where, slots)
            return real(schema, g, values, child, slots, *more)

        return spy

    def columns(rng, g, etype, slots, values):
        if etype == "Report":  # it has no other column
            seen("one row", slots)
        return one_row(rng, g, etype, slots, values)

    monkeypatch.setattr(heldout, "map_family", family(learn_family, "test"))
    monkeypatch.setattr(learn, "map_family", family(saved_family, "saved"))
    monkeypatch.setattr(heldout, "_one_columns", columns)
    run(source, tmp_path / "run", SIZE | {"links": ["Report.region"], "choice": choice})
    assert set(got) == {"test", "saved", "one row"}
    # A learning for one arc's own gain has fewer parents still
    assert all(paths <= left for x in got.values() for paths in x)
    assert all(left in x for x in got.values())


def test_an_own_gain_is_learned_without_the_path_that_was_not_chosen(source):
    """An arc's own gain learns the column from its other arcs. An equal path that the user didn't choose isn't one of them."""
    done = owndata.check_data(source)
    chosen = heldout.ArcChoice("Report.Seen", "Region.Terrain", ("Report.region",), "use")
    for arcs, left in (([], 2), ([chosen], 1)):
        t = heldout.Tables(done.db, done.links, done.loaded, arcs)
        slots = heldout.candidates(t.whole.schema, t.whole.order, "Report.Seen", 2, frozenset(heldout.AGGREGATORS))
        arc = ("Region.Terrain", t.first_links("Report")[("Report.region",)])
        assert sum(map(t.slots_of("Report.Seen", {arc}), slots)) == left
