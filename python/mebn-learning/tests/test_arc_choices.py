"""The user removes an arc, or chooses between paths that lead to the same rows, and that column is learned again (#3016)."""

from __future__ import annotations

import json
import shutil
from dataclasses import replace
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
    # Without the most common value: that of the five objects' Kind says nearly the same as the region's terrain here, and would take a part of
    # its support. These tests are about paths that say exactly the same
    assert learndata.run(source, out, runner=exported, most_common=False, **kw, **more) == 0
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


def test_the_report_names_an_arcs_equal_paths_and_adds_up_their_support(source, first, tmp_path):
    ways = [["Report.region"], ["Report.object", "Object.region"]]

    def terrain(r: dict) -> dict:
        return next(a for a in r["report"]["arcs"] if (a["parent"], a["child"]) == ("Region.Terrain", "Report.Seen"))

    arc = terrain(first)
    assert sorted([arc["links"], *arc["same_rows"]]) == sorted(ways)
    each = [a["probability"] for a in first["families"]["Report.Seen"]["arcs"] if a["attr"] == "Region.Terrain"]
    # A set of parents can have both paths, so the two may add up to a little more than 1
    assert max(each) < 0.55 and arc["support"] == pytest.approx(min(sum(each), 1.0), abs=1e-6)
    # An arc within the row has no other path
    (size,) = [a for a in first["report"]["arcs"] if a["child"] == "Object.Size"]
    (own,) = [x for x in first["families"]["Object.Size"]["arcs"] if x["attr"] == size["parent"] and x["path"] == []]
    assert size["same_rows"] == [] and size["support"] == pytest.approx(own["probability"], abs=1e-6)
    text = (first["out"] / "report.md").read_text()
    assert (
        "**More than one path fits equally well.**" in text
        and "- Region.Terrain → Report.Seen: the model has it, over " in text
    )
    # The user can change their mind: after a choice the other path is still named
    for i, links in enumerate(ways):
        r = run(source, tmp_path / f"way{i}", SIZE | {"links": links, "choice": "use"})
        assert (terrain(r)["links"], terrain(r)["same_rows"]) == (links, [ways[1 - i]])
        assert terrain(r)["support"] == pytest.approx(arc["support"], abs=0.01)
    r = run(source, tmp_path / "none", SIZE | {"links": ways[0], "choice": "remove"})
    assert "Region.Terrain → Report.Seen: the model has it" not in (r["out"] / "report.md").read_text()


def test_a_path_to_another_column_of_the_same_rows_is_not_an_equal_path(tmp_path):
    folder = tables(tmp_path / "tables")
    lines = (folder / "Region.csv").read_text().splitlines()
    (folder / "Region.csv").write_text(
        "\n".join([lines[0] + ",Weather", *(f"{x},{'wet' if i % 3 else 'dry'}" for i, x in enumerate(lines[1:]))])
    )
    done = owndata.check_data(folder)
    t = heldout.Tables(done.db, done.links, done.loaded)
    assert "Region.Weather" in t.whole.order
    path = [{"fk": "Report.region", "fwd": True}]
    family = {"arcs": [{"attr": "Region.Terrain", "path": path, "probability": 0.25}]}
    family["map"] = {"features": [{"attr": "Region.Terrain", "path": path}]}
    said = learndata.arc_supports(t, {"families": {"Report.Seen": family}})
    assert said == {
        ("Report.Seen", "Region.Terrain", ("Report.region",)): {
            "support": 0.25,
            "same_rows": [["Report.object", "Object.region"]],
        }
    }


def test_every_other_path_is_named_when_there_are_several(tmp_path):
    folder = tables(tmp_path / "tables")
    lines = (folder / "Report.csv").read_text().splitlines()
    at = lines[0].split(",").index("region")
    # a third way from a report to the same region
    (folder / "Report.csv").write_text(
        "\n".join([lines[0] + ",place", *(f"{x},{x.split(',')[at]}" for x in lines[1:])])
    )
    spec = json.loads((folder / "database.json").read_text())
    spec["foreign_keys"].append({"table": "Report", "columns": ["place"], "references": "Region"})
    (folder / "database.json").write_text(json.dumps(spec))
    done = owndata.check_data(folder)
    path = [{"fk": "Report.region", "fwd": True}]
    family = {"arcs": [{"attr": "Region.Terrain", "path": path, "probability": 0.25}]}
    family["map"] = {"features": [{"attr": "Region.Terrain", "path": path}]}
    t = heldout.Tables(done.db, done.links, done.loaded)
    ((key, said),) = learndata.arc_supports(t, {"families": {"Report.Seen": family}}).items()
    assert sorted(said["same_rows"]) == [["Report.object", "Object.region"], ["Report.place"]]
    line = learndata._equal_paths([{"child": key[0], "parent": key[1], "links": list(key[2]), **said}])[-1]
    assert "the model has it, over Report.region." in line
    other = line.split("It could also go ")[1].rstrip(".").split("; or ")
    assert sorted(other) == ["over Report.object and Object.region", "over Report.place"]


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
        (TERRAIN | {"choice": "remove", "same_rows": ["Object.region"]}, "'same_rows' isn't a list of paths"),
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


WAYS = [["Report.region"], ["Report.object", "Object.region"]]


def another_region(source: Path, folder: Path) -> Path:
    """The same tables, but one report names another region than its object's, so the two ways to a region aren't equal any more."""
    shutil.copytree(source, folder)
    lines = (folder / "Report.csv").read_text().splitlines()
    at, cells = lines[0].split(",").index("region"), lines[1].split(",")
    cells[at] = "r1" if cells[at] != "r1" else "r2"
    (folder / "Report.csv").write_text("\n".join([lines[0], ",".join(cells), *lines[2:]]))
    return folder


def test_a_path_that_has_no_equal_one_any_more_stops_no_run(source, tmp_path):
    """The user chose between equal paths, and then a row changed. The file is the window's, with the paths that were equal."""
    now = another_region(source, tmp_path / "now")
    chosen = SIZE | {"links": WAYS[0], "choice": "use", "same_rows": [WAYS[1]]}
    r, plain = run(now, tmp_path / "run", chosen), run(now, tmp_path / "plain")
    assert r["families"] == plain["families"]
    assert (plain["report"]["test_uses"], r["report"]["test_uses"]) == (1, 1), (
        "a choice that says nothing is no other use"
    )
    assert r["report"]["arc_choices"] == [chosen | {"not_used": "one path"}]
    text = (r["out"] / "report.md").read_text()
    assert "**No longer a choice:** Region.Terrain → Report.Seen, over Report.region." in text
    assert "Path chosen" not in text
    # The rows are corrected, and the run's own file is given back: the choice holds again
    again = tmp_path / "again"
    assert learndata.run(source, again, runner=exported, choices=r["out"] / "check/choices.json") == 0
    assert "**Path chosen:** Region.Terrain → Report.Seen, over Report.region." in (again / "report.md").read_text()


def test_two_removed_paths_that_become_equal_are_one_removal(source, tmp_path):
    each = [SIZE | {"links": x, "choice": "remove", "same_rows": []} for x in WAYS]
    r, one = run(source, tmp_path / "run", *each), run(source, tmp_path / "one", each[0])
    assert not any(parent == "Region.Terrain" for parent, _ in arcs_to(r, "Report.Seen"))
    assert r["families"] == one["families"] and [x["report"]["test_uses"] for x in (r, one)] == [1, 1]
    text = (r["out"] / "report.md").read_text()
    assert text.count("**Removed:** Region.Terrain → Report.Seen") == 2
    twice = choose(tmp_path, arcs=[each[0], each[0]])
    assert learndata.run(source, tmp_path / "twice", runner=exported, choices=twice) == 2, "that isn't the rows' doing"


def test_the_report_says_when_an_equal_path_was_not_removed_too(source, tmp_path):
    now = another_region(source, tmp_path / "now")
    r = run(now, tmp_path / "run", SIZE | {"links": WAYS[0], "choice": "remove", "same_rows": [WAYS[1]]})
    assert ("Region.Terrain", tuple(WAYS[1])) in arcs_to(r, "Report.Seen")
    text = (r["out"] / "report.md").read_text()
    assert "the path over Report.object and Object.region led every row to the same rows. Now it doesn't" in text


@pytest.mark.parametrize(
    "choices, stays, beaten",
    [(("use", "remove"), 0, 1), (("remove", "use"), 1, 0), (("use", "use"), 1, 0)],
)
def test_of_two_choices_that_became_one_arc_a_chosen_path_stays(source, choices, stays, beaten):
    done, gone = owndata.check_data(source), (("Report.other",),)  # what each was equal to when the user decided
    both = [
        heldout.ArcChoice("Report.Seen", "Region.Terrain", tuple(x), c, gone)
        for x, c in zip(WAYS, choices, strict=True)
    ]
    t = heldout.Tables(done.db, done.links, done.loaded, both)
    assert t.arc_choices == [both[stays]]
    assert t.overtaken == {beaten: {"not_used": "other choice", "other": WAYS[stays]}}
    said = learndata._changed(SIZE | {"links": WAYS[beaten], "choice": choices[beaten]} | t.overtaken[beaten])
    assert said.startswith("**Not used:** Region.Terrain → Report.Seen, over ")
    named = [(tuple(way),) for way in reversed(WAYS)]  # each names the other's path
    # One was made when they weren't equal, whatever the other says: the rows did it, not the user (#3878)
    for i, same in ((0, named[0]), (1, named[1]), (0, None), (1, None)):
        mixed = [replace(x, same=same) if i == j else x for j, x in enumerate(both)]
        t = heldout.Tables(done.db, done.links, done.loaded, mixed)
        assert t.arc_choices == [mixed[stays]] and list(t.overtaken) == [beaten]
    # When the user could know both times that they are one arc, the file is wrong
    for sames in ((None, None), named, (None, named[1]), (named[0], None)):
        wrong = [replace(x, same=same) for x, same in zip(both, sames, strict=True)]
        with pytest.raises(ValueError, match="is there twice"):
            heldout.Tables(done.db, done.links, done.loaded, wrong)


def test_a_row_changed_and_changed_back_stops_no_run(source, tmp_path):
    """The window's steps of #3878: a path is chosen while two are equal, a row changes, the other path is removed, and the row is
    corrected."""
    chosen = SIZE | {"links": WAYS[0], "choice": "use", "same_rows": [WAYS[1]]}
    removed = SIZE | {"links": WAYS[1], "choice": "remove", "same_rows": []}
    r, one = run(source, tmp_path / "run", chosen, removed), run(source, tmp_path / "one", chosen)
    assert ("Region.Terrain", tuple(WAYS[0])) in arcs_to(r, "Report.Seen")
    assert r["families"] == one["families"]
    text = (r["out"] / "report.md").read_text()
    assert "**Path chosen:** Region.Terrain → Report.Seen, over Report.region." in text
    assert "**Not used:** Region.Terrain → Report.Seen, over Report.object and Object.region" in text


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
    # In this process, where the functions above are: a slow computer would start others (#3978)
    arc = SIZE | {"links": ["Report.region"], "choice": choice}
    run(source, tmp_path / "run", arc, limits=learndata.Limits(jobs=1))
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
