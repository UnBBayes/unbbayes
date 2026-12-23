"""R45 (#2076, #2410) on the real path: the Java sizes pass and H9Query, no stand-in sizer or JVM.

Rommel's "B for H9": the direct form (``h9.hubcounts=false``) is the one H9 judges and the hub form is reported beside it, so the size cap sizes both
forms and redraws a query when either is above L, and the memory run measures both. These tests need the Java side (``MEBN_LEARNING_CLASSPATH``: the
bridge jar, or the module's classes with the core and the MEBN plug-in); the bridge jar check runs them in CI. Development data only: the committed
H9 cases of ``modules/unbbayes.learning.mebn/src/test/resources/h9`` (development seeds 1 to 20).
"""

from __future__ import annotations

import json
import os
from functools import partial
from pathlib import Path

import pytest

from mebn_learning import h9, h9_run, mtheory
from mebn_learning.generate import generate_config

pytestmark = pytest.mark.skipif(
    not os.environ.get(mtheory.CLASSPATH_ENV), reason="needs the Java class path (MEBN_LEARNING_CLASSPATH)"
)

H9DIR = Path(__file__).resolve().parents[3] / "modules/unbbayes.learning.mebn/src/test/resources/h9"
NO_CAP = 10**15
# Where to look for a query whose direct form has the larger clique: h9-02 case-03 query 0 is one on the development runs at 7996f19cc (32 cells against
# 12), but the sizes depend on the core's triangulation (a released core without min-fill, #2109, such as the 4.49.0 the bridge jar was first built on, gives other sizes), so the test finds one with
# the engine on the class path instead of assuming it.
SEARCH = [(2, c) for c in (3, 0, 1, 2, 4, 5, 6, 7, 8, 9)] + [(s, c) for s in (4, 12, 18) for c in range(10)]


def _draw(seed: int, case: int, cap: int) -> dict | None:
    theory = json.loads((H9DIR / f"h9-{seed:02d}" / "theory.json").read_text())
    g = generate_config(seed, h9.training_config()).train
    sizer = partial(h9_run.size_case, theory, name=f"h9-{seed:02d}")
    return h9.draw_case(g, theory, seed, case, h9.new_coverage(theory), sizer, cap)


def _direct_larger_target():
    """A drawn query whose direct form has the larger clique and whose earlier queries in the case all fit under its hub form's size, so an L equal
    to that size redraws it and nothing before it: ``(seed, case, uncapped draw, index)``."""
    for seed, case in SEARCH:
        free = _draw(seed, case, NO_CAP)
        if free is None:
            continue
        qs = free["queries"]
        for k, q in enumerate(qs):
            hub = q["hub_largest_clique_cells"]
            if q["direct_largest_clique_cells"] > hub and all(p["largest_clique_cells"] <= hub for p in qs[:k]):
                return seed, case, free, k
    pytest.fail(f"no query of {SEARCH} has a direct form larger than its hub form on this engine")


def test_the_cap_redraws_a_query_whose_direct_form_alone_is_above_l():
    seed, case, free, k = _direct_larger_target()
    target = free["queries"][k]
    # the first query (every cause observed) is drawn before the family coverage is read, so it is the committed case's first query; the later ones
    # depend on the coverage of the theory's earlier cases, which a draw of one case does not have
    committed = json.loads((H9DIR / f"h9-{seed:02d}" / f"case-{case:02d}.json").read_text())["queries"][0]
    first = free["queries"][0]
    assert (first["kind"], first["attr"], first["entity"]) == (
        committed["kind"],
        committed["attr"],
        committed["entity"],
    )
    direct, hub = target["direct_largest_clique_cells"], target["hub_largest_clique_cells"]
    assert target["largest_clique_cells"] == direct > hub
    # L equal to the hub form's size: the hub form fits, the direct form does not, so the query is redrawn (R45)
    capped = _draw(seed, case, hub)
    assert capped is not None and capped["selection"]["worlds_drawn"] == free["selection"]["worlds_drawn"], (
        "the world is kept"
    )
    assert capped["queries"][:k] == free["queries"][:k], "the queries drawn before it are the same"
    redrawn = capped["selection"]["size_redrawn"][0]
    assert (redrawn["kind"], redrawn["attr"], redrawn["entity"]) == (target["kind"], target["attr"], target["entity"])
    assert redrawn["forms_over_cap"] == ["direct"]
    assert (redrawn["direct_largest_clique_cells"], redrawn["hub_largest_clique_cells"]) == (direct, hub)
    for q in capped["queries"]:  # every kept query has both forms within L
        assert q["direct_largest_clique_cells"] <= hub and q["hub_largest_clique_cells"] <= hub


def test_the_sizes_pass_sizes_both_forms(tmp_path: Path):
    rows = h9_run.run_sizes(H9DIR, tmp_path, prefix="h9-02")
    assert rows and all("error" not in r for r in rows)
    for r in rows:
        d, h = r["direct_largest_clique_cells"], r["hub_largest_clique_cells"]
        assert r["largest_clique_cells"] == max(d, h) and r["larger_form"] == (
            "direct" if d > h else "hub" if h > d else "equal"
        )
    summary = json.loads((tmp_path / "h9-sizes.json").read_text())["summary"]
    assert summary["sized"] == len(rows)
    assert summary["direct_larger"] == sum(1 for r in rows if r["larger_form"] == "direct")
    assert "direct form above L" in (tmp_path / "h9-sizes.md").read_text()


def _passthrough_heavyrun(tmp_path: Path) -> Path:
    """A heavyrun with no lock and no cap: runs the command after ``--`` and prints heavyrun's closing line, so the memory run reads a footprint."""
    script = tmp_path / "heavyrun.py"
    script.write_text(
        "import subprocess, sys\n"
        "cmd = sys.argv[sys.argv.index('--') + 1:]\n"
        "code = subprocess.call(cmd)\n"
        "print('heavyrun: test: exit %d; peak total 0.50 GB, peak of one process 0.50 GB (1 processes at most), 1 s, cap 20.0 GB, jobs limit 1' % code, file=sys.stderr)\n"
        "sys.exit(code)\n"
    )
    return script


def test_the_memory_run_answers_each_query_in_both_forms_and_judges_the_direct_one(tmp_path: Path):
    key = "h9-02:case-03:0"
    out = tmp_path / "out"
    h9_run.run_sizes(
        H9DIR, out, prefix="h9-02"
    )  # the memory run reads each form's size from the sizes pass in the same folder
    sized = next(r for r in json.loads((out / "h9-sizes.json").read_text())["queries"] if r["key"] == key)
    rows = h9_run.run_all(H9DIR, out, _passthrough_heavyrun(tmp_path), only=[key], xmx="1g")
    assert [(r["form"], r["primary"]) for r in rows] == [("direct", True), ("hub", False)]
    assert all(r["status"] == "ok" for r in rows), (
        rows
    )  # each JVM answered in the form it was started for, within the bar
    direct, hub = rows
    # each form's run builds the clique its sizes pass gave (the -Dh9.hubcounts=false switch reached the direct JVM)
    assert (
        direct["largest_clique_cells"]
        == direct["largest_clique_before_inference"]
        == sized["direct_largest_clique_cells"]
    )
    assert hub["largest_clique_cells"] == hub["largest_clique_before_inference"] == sized["hub_largest_clique_cells"]
    data = json.loads((out / "h9-memory.json").read_text())
    assert data["primary_form"] == "direct"
    assert data["both_forms"][0]["largest_clique_cells"] == max(
        direct["largest_clique_cells"], hub["largest_clique_cells"]
    )
    md = (out / "h9-memory.md").read_text()
    assert "**Direct form (judged): 1 queries; 1 ok; 0 R23 rows.**" in md and "hub (secondary)" in md
    assert h9_run.memory_exit(rows) == 0
