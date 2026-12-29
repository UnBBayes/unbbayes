"""What ``own-data.md`` calls safe to give away has no exact number, key or rare category of the user's tables (#4392)."""

import json
import os
import re
from pathlib import Path

import numpy as np
import pytest
from test_learn_data import exported, write

from mebn_learning import cli, learndata

RARE = {7: "onlyonce", 80: "seldom", 81: "seldom"}  # these become *other*, whose values aren't named


def made_parts(folder: Path, close: bool = False) -> tuple[Path, set[float], list[str]]:
    """304 rows: then both limits of a column in three groups are values of single rows. Every number has more digits than a
    limit keeps: five decimals, or seven digits before the point. ``close``: the value after each limit is so close to it that six
    digits can't tell them apart. The folder, the numbers and the keys."""
    rng = np.random.default_rng(4392)
    rows = [
        {
            "id": f"kq{i:04d}",
            "Weight": (int(rng.normal(7 + 2.5 * (i % 3), 0.6) * 1e5) * 10 + 1 + i % 9) / 1e5,
            "Length": (int(rng.integers(100_000, 300_000)) + 300_000 * (i % 3)) * 10 + 1 + i % 9,
            "Kind": RARE.get(i, "abc"[i % 3] + "xy"[i % 2]),
        }
        for i in range(304)
    ]
    if close:
        for column, step in (("Weight", 7e-5), ("Length", 7)):
            by_size = sorted(rows, key=lambda r: r[column])
            for i in (101, 202):  # the limits of three groups of 304 rows
                by_size[i + 1][column] = round(by_size[i][column] + step, 5)
    numbers = {float(r[c]) for r in rows for c in ("Weight", "Length")}
    assert len(numbers) == 608 and all(float(f"{x:.6g}") != x for x in numbers)
    return write(folder, {"Part": rows}, {"Part": "id"}, []), numbers, [r["id"] for r in rows]


def held(text: str, numbers: set[float]) -> set[float]:
    """The numbers of the table that a text has, however it writes them: 5980757.0, 5,980,757 or 5.980757e+06."""
    text = re.sub(r"(?<=\d),(?=\d{3}(?!\d))", "", text)
    return {float(x) for x in re.findall(r"\d+(?:\.\d+)?(?:e[+-]?\d+)?", text)} & numbers


WINDOW = [
    "--max-parents",
    "2",
    "--no-most-common",
    "--seed",
    "0",
    "--min-support",
    "20",
    "--go-ahead",
    "--progress",
    "json",
]


@pytest.mark.parametrize("java", [False, True])
@pytest.mark.parametrize(("window", "close"), [(False, False), (True, False), (False, True)])
def test_nothing_exact_is_in_the_files_that_can_be_shared(window, close, java, tmp_path, monkeypatch):
    """By the command as a person types it, and as UnBBayes' window starts it (``OwnDataRequest``, ``LearnSettings``)."""
    if java and not os.environ.get("MEBN_LEARNING_CLASSPATH"):
        pytest.skip("needs the Java side ($MEBN_LEARNING_CLASSPATH)")
    if not java:
        run_it = learndata.run
        monkeypatch.setattr(learndata, "run", lambda *a, **k: run_it(*a, **(k | {"runner": exported})))
    source, numbers, keys = made_parts(tmp_path / "mine", close)
    run = tmp_path / "run"
    (tmp_path / "choices.json").write_text('{"v": 1, "choices": []}')
    more = ["--choices", str(tmp_path / "choices.json"), *WINDOW] if window else []
    assert cli.main(["learn-data", str(source), str(run), *more]) == 0
    groups = json.loads((run / "check/data/groups.json").read_text())
    assert set(groups) == {"Part.Weight", "Part.Length"}
    assert all(
        len(g["cuts"]) == 2 and set(g["cuts"]) <= numbers for g in groups.values()
    )  # each limit is a row's value
    after = [min(x for x in numbers if x > cut) - cut for g in groups.values() for cut in g["cuts"]]
    assert not close or all(gap < (8 if gap > 1 else 8e-5) for gap in after)
    report = json.loads((run / "report.json").read_text())
    shown = {c["column"]: [p["group"] for p in c["picks"] if "group" in p] for c in report["columns"]}
    assert all(len(shown[c]) == 3 for c in groups)  # all of them are in the report
    everything = (run / "check/data/cells.json").read_text() + (run / "check/data/keys.json").read_text()
    assert held(everything, numbers) == numbers and all(
        k in everything for k in (*keys, *RARE.values())
    )  # they would be found
    # what is beside the report isn't named as safe, but nothing warns about it either
    files = [f for f in run.iterdir() if f.is_file()] + list((run / "learned").iterdir())
    assert {"report.md", "report.json", "scores.json", "theory.json", "learned.ubf"} <= {f.name for f in files}
    for f in files:
        text = f.read_text(encoding="utf-8")
        assert not held(text, numbers), f.name
        assert not [k for k in (*keys, *RARE.values()) if k in text], f.name
