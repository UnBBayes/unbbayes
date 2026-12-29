"""#4121: MEBN reads every row that ``save-data`` writes, and its answers are those of ``ask``.

It skips without ``$MEBN_LEARNING_CLASSPATH``, so it runs in the bridge jar's job. The names and the text are tested in test_savedata.py."""

from __future__ import annotations

import csv
import json
import os
import subprocess

import numpy as np
import pytest

from mebn_learning import cli, mtheory
from mebn_learning.savedata import Saved, symbol

pytestmark = pytest.mark.skipif(
    not os.environ.get("MEBN_LEARNING_CLASSPATH"), reason="needs the Java side ($MEBN_LEARNING_CLASSPATH)"
)

ODD = [
    *["1", "2", "a7", "A7", "type", "Unknown", "NULL", "=", "$", "?x", "Town", "Flat", "Flat__Rent", "assert", "nil"],
    *[
        "ST 5",
        "São Paulo",
        "東京",
        "Łódź",
        "😀",
        "1abc",
        "9.5",
        "-3",
        "1e5",
        "x|y",
        "a\\b",
        'q"r',
        "it's",
        "a/b",
        "x;y",
    ],
    *[
        "O'Hare (ORD)",
        "~U0041~",
        ":kw",
        "#7",
        "no",
        "low",
        "above 5",
        "m1, 2024-05-01 05:00:00",
        "Straße",
        "Town 1",
        "true",
        "a#7",
        "$5",
        "Who?",
    ],
]
# MEBN takes both names for one (the second has the Kelvin sign, the Ohm sign), so without a number they would share a climate
PAIRS = [("vi", "vİ"), ("yk", "y\u212a"), ("zω", "z\u2126"), ("ß", "ẞ")]
ODD += [name for pair in PAIRS for name in pair]


@pytest.fixture(scope="module")
def run(tmp_path_factory):
    """52 towns with odd names, 240 flats in them. Some towns have the name of a flat. Every tenth flat has no year."""
    src = tmp_path_factory.mktemp("save") / "mine"
    src.mkdir()
    rng = np.random.default_rng(4121)
    climate = rng.integers(0, 2, len(ODD))
    climate[-2 * len(PAIRS) :] = [0, 1] * len(PAIRS)

    def table(name, head, rows):
        with open(src / f"{name}.csv", "w", newline="", encoding="utf-8") as fh:
            csv.writer(fh).writerows([head, *rows])

    table("Town", ["id", "Climate"], [(t, ["dry", "wet sea"][c]) for t, c in zip(ODD, climate, strict=True)])
    flats = []
    for i in range(240):
        town = i % len(ODD)
        size = round(rng.uniform(20, 180), 5)
        year = "" if i % 10 == 0 else 1950 + 30 * int(climate[town]) + int(rng.integers(0, 35))
        flats.append((i, ODD[town], size, "high" if size + rng.normal(0, 20) > 100 else "low", year))
    table("Flat", ["id", "town", "Size", "Rent", "Year"], flats)
    keys = {"tables": {t: {"primary_key": ["id"]} for t in ("Town", "Flat")}}
    links = {"foreign_keys": [{"table": "Flat", "columns": ["town"], "references": "Town"}]}
    (src / "database.json").write_text(json.dumps(keys | links))
    out = src.parent / "run"
    assert cli.main(["learn-data", str(src), str(out)]) == 0
    assert cli.main(["save-data", str(out), str(src.parent / "rows.plm")]) == 0
    return out


SAVE_AGAIN = """
import java.io.File;
import unbbayes.controller.mebn.ModelController;
import unbbayes.io.mebn.UbfIO;

public class SaveAgain {
    public static void main(String[] args) throws Exception {
        ModelController editor = new ModelController(UbfIO.getInstance().loadMebn(new File(args[0])));
        if (!editor.loadFindings(new File(args[1])) || !editor.getLeftOut().isEmpty()) {
            throw new IllegalStateException(editor.describeLeftOut());
        }
        editor.saveFindings(new File(args[2]));
        System.exit(0);
    }
}
"""


def _saved_again(run, plm, out):
    """The file after the editor has opened it and saved its findings."""
    source = out.parent / "SaveAgain.java"
    source.write_text(SAVE_AGAIN)
    java = [mtheory.find_java(), "-Djava.awt.headless=true", "-cp", os.environ["MEBN_LEARNING_CLASSPATH"], str(source)]
    argv = [*java, str(run / "learned/learned.ubf"), str(plm), str(out)]
    done = subprocess.run(argv, check=False, capture_output=True, encoding="utf-8", timeout=300)
    assert done.returncode == 0, done.stderr[-2000:]


def _editor(run, plm, queries):
    """What MEBN says about the model and the file."""
    call = plm.with_suffix(".json")
    call.write_text(json.dumps({"queries": [{"node": n, "arguments": [r]} for n, r in queries]}), encoding="utf-8")
    java = [mtheory.find_java(), "-Djava.awt.headless=true", "-cp", os.environ["MEBN_LEARNING_CLASSPATH"]]
    argv = ["unbbayes.prs.mebn.ssbn.HeadlessMebnCli", "--model", str(run / "learned/learned.ubf"), "--kb", str(plm)]
    done = subprocess.run(
        [*java, *argv, "--input", str(call)], check=False, capture_output=True, encoding="utf-8", timeout=300
    )
    assert done.returncode == 0, done.stdout[-2000:] + done.stderr[-2000:]
    said = json.loads(done.stdout[done.stdout.index("{") :])
    return [dict(zip(a["states"], a["marginals"], strict=True)) for a in said["answers"]]


@pytest.mark.parametrize("again", [False, True])
def test_every_row_and_value_arrives(run, tmp_path, again):
    """Also after the editor has saved its findings and opened them again. Each flat's town is a parent of its year, so a link that
    leads to the wrong row shows in the other test."""
    plm = run.parent / "rows.plm"
    if again:
        _saved_again(run, plm, tmp_path / "again.plm")
        plm = tmp_path / "again.plm"
    saved = Saved(run)
    asked, states = [], []
    for a in saved.tables.schema.attrs:
        of = saved.mapping["attributes"][a.name]
        for name, k in zip(saved.names[a.etype], saved.tables.values[a.name], strict=True):
            asked.append((of["number"]["group"] if "number" in of else of["written"], name))
            states.append(of["states"][int(k)]["written"])
    assert len(asked) == len(ODD) + 3 * 240 and "missing" in states
    said = _editor(run, plm, asked)
    wrong = []
    for (node, name), state, answer in zip(asked, states, said, strict=True):
        if answer.get(state) != pytest.approx(1):
            wrong.append((node, name, state, answer))
    assert not wrong, wrong[:3]


@pytest.mark.parametrize("again", [False, True])
def test_a_finding_taken_out_gives_the_answer_of_ask(run, tmp_path, again):
    """A known value, a cell that was empty, a number, and a town with an odd name, all left out at once."""
    saved = Saved(run)
    out = [("Flat.Rent", 17), ("Flat.Year", 20), ("Flat.Size", 5), ("Town.Climate", ODD.index("東京"))]
    lines = (run.parent / "rows.plm").read_text(encoding="utf-8").split("\n")
    asked = []
    for column, i in out:
        of, name = saved.mapping["attributes"][column], saved.names[column.split(".")[0]][i]
        start = f"(ASSERT (= ({of['written']} {symbol(name)}) "
        assert sum(x.startswith(start) for x in lines) == 1
        lines = [x for x in lines if not x.startswith(start)]
        asked.append((of["number"]["group"] if "number" in of else of["written"], name))
    (tmp_path / "rows.plm").write_text("\n".join(lines), encoding="utf-8")
    plm = tmp_path / "rows.plm"
    if again:
        _saved_again(run, plm, tmp_path / "again.plm")
        plm = tmp_path / "again.plm"
    said = _editor(run, plm, asked)

    for (column, i), answer in zip(out, said, strict=True):
        others = [{"node": c, "row": j, "state_number": None} for c, j in out if (c, j) != (column, i)]
        (tmp_path / "known.json").write_text(json.dumps(others))
        argv = ["ask", str(run / "check/data"), str(run / "learned/theory.json"), "--node", column, "--row", str(i)]
        assert cli.main([*argv, "--known", str(tmp_path / "known.json"), "--out", str(tmp_path / "a.json")]) == 0
        want = json.loads((tmp_path / "a.json").read_text())["probabilities"]
        states = [s["written"] for s in saved.mapping["attributes"][column]["states"]]
        assert [answer[s] for s in states] == pytest.approx(want, abs=1e-4), column
