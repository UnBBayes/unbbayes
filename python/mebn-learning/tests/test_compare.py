"""The comparison report (#2581, docs/comparison-report.md) on known-answer pairs.

The run folder is built here the way the headless pipeline (#2580) builds it: a generated data set, the theory learned
from it as the *original* (so its families can be exported and queried), the original's distribution of every sampled
ground node in ``data/conditionals.jsonl``, and an identity ``mapping.json``. The learned side is the original itself
or a copy with known edits. Development data only: seed 9200000, a base no evaluation run uses.
"""

from __future__ import annotations

import copy
import json
import os
import shutil
import subprocess
from pathlib import Path

import numpy as np
import pytest

from mebn_learning import compare, mtheory
from mebn_learning import usefulness as u
from mebn_learning.cli import main
from mebn_learning.configs import preset
from mebn_learning.core import _card
from mebn_learning.dataio import feature_from_dict, read_dataset
from mebn_learning.generate import generate_to_folder
from mebn_learning.roundtrip import entity_name, expected_rows

SEED = 9200000


@pytest.fixture(scope="module")
def base(tmp_path_factory):
    """A generated data set and the theory learned from it (VALUE and ANY, which the exporter writes exactly)."""
    root = tmp_path_factory.mktemp("compare-base")
    data = root / "data"
    generate_to_folder(data, SEED, preset("G-main", root_entities=12, p_gated_theories=0.0))
    assert main(["learn", str(data), "--out", str(root / "learned"), "--aggregators", "VALUE,ANY"]) == 0
    theory = json.loads((root / "learned" / "theory.json").read_text())
    return data, theory


def make_run(folder: Path, data: Path, original: dict, learned: dict, mapping_edit=None, queries=()) -> Path:
    """A run folder: the original's conditionals on the sample, an identity mapping (optionally edited)."""
    schema, _order, skel, values = read_dataset(data)
    shutil.copytree(data, folder / "data")
    shutil.copytree(data, folder / "learned" / "data")
    (folder / "original").mkdir()
    (folder / "original" / "theory.json").write_text(json.dumps(original))
    (folder / "learned" / "theory.json").write_text(json.dumps(learned))
    (folder / "run.json").write_text(json.dumps({"seed": SEED, "population": "generated", "sizes": {}}))
    with open(folder / "data" / "conditionals.jsonl", "w") as fh:
        for attr in sorted(original["families"]):
            etype = schema.attr(attr).etype
            rows = expected_rows(schema, skel, values, original, attr)
            for i, p in enumerate(rows):
                line = {
                    "world": 0,
                    "resident": attr,
                    "arguments": [entity_name(etype, i)],
                    "state": f"{attr}_s{int(values[attr][i])}",
                    "p": [float(np.float32(x)) for x in p],  # the sampler writes the engine's float32 tables
                }
                fh.write(json.dumps(line) + "\n")
    states = {a.name: [f"{a.name}_s{k}" for k in range(a.r)] for a in schema.attrs}
    mapping = {
        "entity_types": {t: t for t in schema.types},
        "attributes": {
            a: {"resident": a, "states": {str(k): s for k, s in enumerate(states[a])}, "original_states": states[a]}
            for a in learned["families"]
        },
        "relations": {f.name: {"resident": f.name, "from": f.src, "to": f.dst} for f in schema.fks},
        "entities": {entity_name(t, i): [t, i] for t in schema.types for i in range(skel.n[t])},
    }
    if mapping_edit:
        mapping_edit(mapping)
    (folder / "mapping.json").write_text(json.dumps(mapping))
    (folder / "queries.json").write_text(json.dumps({"queries": list(queries)}))
    return folder


# --- known edits of a theory ---------------------------------------------------------------------------------------


def _cards(schema, fam) -> list[int]:
    return [_card(schema, feature_from_dict(f)) for f in fam["map"]["features"]]


def drop_feature(schema, theory: dict, child: str, k: int) -> dict:
    """The theory without the k-th parent of ``child``: its table averaged over that parent's states."""
    t = copy.deepcopy(theory)
    fam = t["families"][child]
    cards = _cards(schema, fam)
    table = np.asarray(fam["map"]["table"], dtype=float).reshape(*cards, -1)
    fam["map"]["table"] = table.mean(axis=k).reshape(-1, table.shape[-1]).tolist()
    del fam["map"]["features"][k]
    return t


def add_feature(schema, theory: dict, child: str, feature: dict) -> dict:
    """The theory with one more parent of ``child`` that changes nothing: each row repeated for its states."""
    t = copy.deepcopy(theory)
    fam = t["families"][child]
    card = _card(schema, feature_from_dict(feature))
    fam["map"]["table"] = np.repeat(np.asarray(fam["map"]["table"], dtype=float), card, axis=0).tolist()
    fam["map"]["features"].append(feature)
    return t


def _reverse_feature(path: list[dict], child: str) -> dict:
    rev = [{"fk": s["fk"], "fwd": not s["fwd"]} for s in reversed(path)]
    to_many = any(not s["fwd"] for s in rev)
    return {"path": rev, "attr": child, "agg": ["ANY", 0] if to_many else ["VALUE"]}


def _with_parents(theory: dict) -> list[str]:
    return sorted(a for a, f in theory["families"].items() if f["map"]["features"])


def _differs_by_parent(schema, theory, child, k) -> bool:
    fam = theory["families"][child]
    cards = _cards(schema, fam)
    table = np.asarray(fam["map"]["table"], dtype=float).reshape(*cards, -1)
    return not np.allclose(table, table.mean(axis=k, keepdims=True))


def _a_removable_arc(schema, theory) -> tuple[str, int]:
    for child in _with_parents(theory):
        for k in range(len(theory["families"][child]["map"]["features"])):
            if _differs_by_parent(schema, theory, child, k):
                return child, k
    raise AssertionError(f"seed {SEED}: no arc whose parent changes its child's table")


def _an_addable_arc(schema, theory, other_than: str) -> tuple[str, dict]:
    """A parent slot one family has that another family of the same entity type has not."""
    for donor in _with_parents(theory):
        for f in theory["families"][donor]["map"]["features"]:
            for child in sorted(theory["families"]):
                fam = theory["families"][child]
                if child in (other_than, donor, f["attr"]) or len(fam["map"]["features"]) >= 2:
                    continue
                if schema.attr(child).etype != schema.attr(donor).etype or f in fam["map"]["features"]:
                    continue
                return child, f
    raise AssertionError(f"seed {SEED}: no slot to add")


def _report(folder: Path, runner=None) -> dict:
    assert compare.report(folder, runner=runner, queries_off=runner is None) == compare.EXIT_OK
    return json.loads((folder / "report.json").read_text())


# --- (1) a theory against itself ----------------------------------------------------------------------------------


def test_a_theory_against_itself_has_every_arc_in_both_and_no_parameter_distance(base, tmp_path):
    data, theory = base
    rep = _report(make_run(tmp_path / "run", data, theory, theory))
    s = rep["structure"]
    assert s["reference"] == "theory"
    assert s["arcs"] and {r["status"] for r in s["arcs"]} == {"in_both"}
    assert s["counts"]["in_both"] == sum(len(f["map"]["features"]) for f in theory["families"].values())
    assert s["repair_effort"]["distance"] == 0
    assert s["repair_effort"]["effort_saved"] == 1.0
    assert rep["parameters"]
    for name, p in rep["parameters"].items():
        assert p["tv_max"] < compare.P_TOLERANCE, name
        assert p["kl_mean"] < compare.P_TOLERANCE, name
        assert p["kl_infinite"] == 0
    assert rep["label"] == "development data"
    assert rep["run"]["seed"] == SEED


# --- (2) one arc removed, one added -------------------------------------------------------------------------------


def test_one_arc_removed_and_one_added_gives_distance_two_and_a_parameter_change_on_one_child(base, tmp_path):
    data, theory = base
    schema = read_dataset(data)[0]
    removed_child, k = _a_removable_arc(schema, theory)
    removed = theory["families"][removed_child]["map"]["features"][k]
    learned = drop_feature(schema, theory, removed_child, k)
    added_child, added = _an_addable_arc(schema, learned, other_than=removed_child)
    learned = add_feature(schema, learned, added_child, added)

    rep = _report(make_run(tmp_path / "run", data, theory, learned))
    s = rep["structure"]
    assert s["counts"]["missing"] == 1 and s["counts"]["added"] == 1
    assert s["counts"]["reversed"] == 0 and s["counts"]["other_path"] == 0
    (miss,) = [r for r in s["arcs"] if r["status"] == "missing"]
    (add,) = [r for r in s["arcs"] if r["status"] == "added"]
    assert (miss["child"], miss["parent"]) == (removed_child, removed["attr"])
    assert (add["child"], add["parent"]) == (added_child, added["attr"])
    e = s["repair_effort"]
    assert e["distance"] == 2
    assert e["effort_saved"] == pytest.approx(1 - 2 / e["reference_size"])
    # the parameters: the dropped parent changes its child's distribution; the added one changes nothing
    changed = {n for n, p in rep["parameters"].items() if p["tv_max"] > compare.P_TOLERANCE}
    assert changed == {removed_child}
    assert rep["parameters"][removed_child]["tv_mean"] > 0


# --- (3) a reversed arc -------------------------------------------------------------------------------------------


def test_a_reversed_arc_is_one_reversed_row_and_counts_as_in_the_repair_effort(base, tmp_path):
    data, theory = base
    schema = read_dataset(data)[0]
    child, k = _a_removable_arc(schema, theory)
    f = theory["families"][child]["map"]["features"][k]
    learned = drop_feature(schema, theory, child, k)
    learned = add_feature(schema, learned, f["attr"], _reverse_feature(f["path"], child))

    rep = _report(make_run(tmp_path / "run", data, theory, learned))
    s = rep["structure"]
    assert s["counts"]["reversed"] == 1
    assert s["counts"]["missing"] == 0 and s["counts"]["added"] == 0
    (row,) = [r for r in s["arcs"] if r["status"] == "reversed"]
    assert (row["child"], row["parent"]) == (child, f["attr"])
    ref = u.theory_from_families(compare._families(theory))
    lt = u.theory_from_families(compare._families(learned))
    assert s["repair_effort"]["distance"] == u.repair_effort(lt, ref, 0).distance


def test_reverse_path_walks_the_steps_back():
    assert compare.reverse_path("f0>") == "<f0"
    assert compare.reverse_path("f0><f2") == "f2><f0"
    assert compare.reverse_path("") == ""


# --- the mapping ---------------------------------------------------------------------------------------------------


def test_learned_states_in_another_order_are_put_back_in_the_original_order(base, tmp_path):
    data, theory = base
    schema = read_dataset(data)[0]
    attr = next(a.name for a in schema.attrs if a.r >= 3 and a.name in theory["families"])
    r = schema.attr(attr).r
    perm = list(reversed(range(r)))  # learned state j is the original's state perm[j]
    learned = copy.deepcopy(theory)
    table = np.asarray(learned["families"][attr]["map"]["table"], dtype=float)
    learned["families"][attr]["map"]["table"] = table[:, perm].tolist()

    def edit(m):
        m["attributes"][attr]["states"] = {str(j): f"{attr}_s{perm[j]}" for j in range(r)}

    rep = _report(make_run(tmp_path / "run", data, theory, learned, mapping_edit=edit))
    assert rep["parameters"][attr]["tv_max"] < compare.P_TOLERANCE


def test_an_original_state_the_sample_never_drew_gets_learned_probability_zero():
    """import keeps only the states that occur, so the original can have a state the learned node lacks (#2580)."""
    m = {"states": {"0": "Road", "1": "OffRoad"}, "original_states": ["OffRoad", "Road", "VeryRough"]}
    got = compare._in_original_order(np.array([0.25, 0.75]), m)
    assert got.tolist() == [0.75, 0.25, 0.0]


def test_a_learned_node_with_no_counterpart_is_listed_as_unmapped(base, tmp_path):
    data, theory = base
    extra = min(theory["families"])

    def edit(m):
        del m["attributes"][extra]

    rep = _report(make_run(tmp_path / "run", data, theory, theory, mapping_edit=edit))
    assert rep["unmapped"]["learned"] == [extra]


def test_a_family_the_export_did_not_write_exactly_is_flagged(base, tmp_path):
    data, theory = base
    attr = min(theory["families"])
    folder = make_run(tmp_path / "run", data, theory, theory)
    families = {a: {"fidelity": "exact"} for a in theory["families"]}
    families[attr] = {"fidelity": "not_exported", "reason": "parent is not exported (not exported yet)"}
    (folder / "learned" / "export-report.json").write_text(json.dumps({"families": families}))
    rep = _report(folder)
    assert rep["parameters"][attr]["export_fidelity"] == "not_exported"
    assert all("export_fidelity" not in p for n, p in rep["parameters"].items() if n != attr)


# --- (c) queries, with a stand-in runner --------------------------------------------------------------------------


def _fake_runner(answers: dict):
    """Answers by model file name; a value that is a dict with "error" is returned as the error."""

    def run(model: Path, call: dict) -> dict:
        a = answers[model.name]
        if "error" in a:
            return a
        q = call["queries"][0]
        return {
            "ssbn": {"largestCliqueCells": 12},
            "answers": [
                {"node": q["node"], "arguments": q["arguments"], "states": a["states"], "marginals": a["marginals"]}
            ],
        }

    return run


QUESTION = {"id": "q001", "entities": {}, "findings": [], "question": {"node": "A0", "arguments": ["T0x0"]}}


def test_query_differences_are_taken_state_by_state(base, tmp_path):
    data, theory = base
    states = [f"A0_s{k}" for k in range(read_dataset(data)[0].attr("A0").r)]
    n = len(states)
    o = [1.0 / n] * n
    lm = [1.0 / n] * n
    lm[0] += 0.1
    lm[-1] -= 0.1
    runner = _fake_runner(
        {"original.ubf": {"states": states, "marginals": o}, "learned.ubf": {"states": states, "marginals": lm}}
    )
    rep = _report(make_run(tmp_path / "run", data, theory, theory, queries=[QUESTION]), runner)
    row = rep["queries"]["q001"]
    assert row["max_abs_difference"] == pytest.approx(0.1)
    assert row["tv"] == pytest.approx(0.1)
    assert "| q001 | A0(T0x0) | 0.1000 | 0.1000 |  |" in compare.render(rep)
    # #4178: the numbers stay, and the note says that they can be wrong
    row["original"]["left_out"] = "MEBN left F1 out."
    assert "| q001 | A0(T0x0) | 0.1000 | 0.1000 | original: MEBN left F1 out. |" in compare.render(rep)


def test_a_state_the_sample_never_drew_is_answered_zero_by_the_learned_model(base, tmp_path):
    """import keeps only the states that occur, so the learned node can lack one of the original's states (#2580)."""
    data, theory = base
    n = read_dataset(data)[0].attr("A0").r
    original = [f"colour{k}" for k in range(n)]  # the original's own names, as a hand-built MTheory has them
    runner = _fake_runner(
        {
            "original.ubf": {"states": original, "marginals": [1.0 / n] * n},
            # the learned node has n - 1 states, written by index; learned state k is the original's state k + 1
            "learned.ubf": {"states": [f"A0_s{k}" for k in range(n - 1)], "marginals": [1.0 / (n - 1)] * (n - 1)},
        }
    )

    def edit(m):
        m["attributes"]["A0"]["states"] = {str(k): original[k + 1] for k in range(n - 1)}
        m["attributes"]["A0"]["original_states"] = original

    rep = _report(make_run(tmp_path / "run", data, theory, theory, mapping_edit=edit, queries=[QUESTION]), runner)
    row = rep["queries"]["q001"]
    assert "state_mismatch" not in row
    assert row["tv"] == pytest.approx(1.0 / n)  # the mass 1/n of the undrawn state, moved to the others
    assert row["max_abs_difference"] == pytest.approx(1.0 / n)


def test_a_query_that_fails_on_one_model_is_a_row_and_the_exit_code_stays_zero(base, tmp_path):
    data, theory = base
    states = [f"A0_s{k}" for k in range(read_dataset(data)[0].attr("A0").r)]
    err = {"error": {"code": "CELL_CAP_EXCEEDED", "message": "more than the cap"}}
    runner = _fake_runner(
        {"original.ubf": {"states": states, "marginals": [1.0 / len(states)] * len(states)}, "learned.ubf": err}
    )
    folder = make_run(tmp_path / "run", data, theory, theory, queries=[QUESTION, {**QUESTION, "id": "q002"}])
    rep = _report(folder, runner)
    for qid in ("q001", "q002"):
        row = rep["queries"][qid]
        assert row["learned"] == err
        assert "max_abs_difference" not in row
        assert "marginals" in row["original"]
    assert "CELL_CAP_EXCEEDED" in (folder / "report.md").read_text()


# --- determinism and inputs ---------------------------------------------------------------------------------------


def test_the_engine_is_asked_on_the_sampled_world_only(tmp_path, monkeypatch):
    """#2886: ``QueryWorld`` answers (it clears the model's own entities and findings), and a ``.plm`` is never passed."""
    commands = []

    def java_command(args, classpath=None, java=None, main_class=None):
        commands.append((main_class, list(args)))
        return ["java", *args]

    class Done:
        stdout, stderr, returncode = '{"answers": []}', "", 0

    monkeypatch.setattr(mtheory, "java_command", java_command)
    monkeypatch.setattr(subprocess, "run", lambda *a, **k: Done())
    model = tmp_path / "original.ubf"
    model.write_text("")
    model.with_suffix(".plm").write_text("(ASSERT (= (TERRAINTYPE RGN1) VERYROUGH))")
    compare.headless_runner(max_cells=5, timeout_ms=6)(model, {"queries": []})
    main_class, args = commands[-1]
    assert main_class == "unbbayes.learning.mebn.sample.QueryWorld"
    assert args[0] == str(model) and args[2:] == ["--max-cells", "5", "--timeout-ms", "6"]
    assert not any("plm" in a or a == "--kb" for a in args)


def test_two_runs_on_the_same_folder_give_the_same_bytes(base, tmp_path):
    data, theory = base
    folder = make_run(tmp_path / "run", data, theory, theory)
    _report(folder)
    first = (folder / "report.json").read_bytes(), (folder / "report.md").read_bytes()
    (folder / "report.json").unlink()
    (folder / "report.md").unlink()
    _report(folder)
    assert ((folder / "report.json").read_bytes(), (folder / "report.md").read_bytes()) == first
    rep = json.loads(first[0])
    assert rep["run"]["run_json_sha256"] == compare.sha256_file(folder / "run.json")
    assert "seconds" in json.loads((folder / "cost.json").read_text())
    assert "seconds" not in first[0].decode()


def test_a_missing_input_is_exit_code_2_naming_the_file(base, tmp_path, capsys):
    data, theory = base
    folder = make_run(tmp_path / "run", data, theory, theory)
    (folder / "mapping.json").unlink()
    assert compare.report(folder, queries_off=True) == compare.EXIT_INPUT
    assert "mapping.json" in capsys.readouterr().err
    assert not (folder / "report.json").exists()


def test_the_command_line_runs_the_report(base, tmp_path):
    data, theory = base
    folder = make_run(tmp_path / "run", data, theory, theory)
    assert main(["compare", str(folder), "--no-queries"]) == 0
    assert "switched off" in (folder / "report.md").read_text()


def test_canonical_json_rounds_floats_and_sorts_keys():
    assert compare.canonical_json({"b": 0.1 + 0.2, "a": [1, 2.0]}) == '{\n "a": [\n  1,\n  2.0\n ],\n "b": 0.3\n}\n'


# --- (c) on the real engine ---------------------------------------------------------------------------------------

java = pytest.mark.skipif(
    not os.environ.get(mtheory.CLASSPATH_ENV), reason="needs the Java class path (MEBN_LEARNING_CLASSPATH)"
)


def _small_query(data: Path, attr: str) -> dict:
    """A question on entity 0 of ``attr``'s type with only entity 0 of each type and the entities their relations lead to
    (forwards, to one each), every such relation given as a finding: a small SSBN. A whole world with every relation is far too large (a clique
    of billions of cells at 12 root entities)."""
    schema, _order, skel, _values = read_dataset(data)
    etype = schema.attr(attr).etype
    start = {(etype, 0)} | {(t, 0) for t in schema.types if skel.n[t]}  # the engine needs an entity of every type
    todo, seen = sorted(start), set(start)
    findings = []
    while todo:
        t, i = todo.pop()
        for f in schema.fks:
            if f.src == t:
                dst = (f.dst, int(skel.fk[f.name][i]))
                findings.append({"node": f.name, "arguments": [entity_name(t, i)], "state": entity_name(*dst)})
                if dst not in seen:
                    seen.add(dst)
                    todo.append(dst)
    entities: dict[str, list[str]] = {}
    for t, i in sorted(seen):
        entities.setdefault(t, []).append(entity_name(t, i))
    findings.sort(key=lambda f: (f["node"], f["arguments"]))
    return {
        "id": "q001",
        "entities": entities,
        "findings": findings,
        "question": {"node": attr, "arguments": [entity_name(etype, 0)]},
    }


def _forward_only(theory: dict) -> list[str]:
    """Children whose parents are all reached forwards (to one), so the small query holds every parent."""
    return [
        a
        for a in _with_parents(theory)
        if all(all(s["fwd"] for s in f["path"]) for f in theory["families"][a]["map"]["features"])
    ]


def _export(theory_json: Path, out: Path) -> None:
    rc = mtheory.run_java(mtheory.export_args(theory_json, out, "m", None, None))
    assert rc == 0 and out.exists()


@java
def test_the_same_model_on_both_sides_gives_the_same_posteriors_through_headless_mebn(base, tmp_path):
    data, theory = base
    attr = _forward_only(theory)[0]
    folder = make_run(tmp_path / "run", data, theory, theory, queries=[_small_query(data, attr)])
    _export(folder / "original" / "theory.json", folder / "original.ubf")
    _export(folder / "learned" / "theory.json", folder / "learned" / "learned.ubf")
    assert compare.report(folder) == compare.EXIT_OK
    rep = json.loads((folder / "report.json").read_text())
    row = rep["queries"]["q001"]
    assert "error" not in row["original"] and "error" not in row["learned"], row
    assert row["max_abs_difference"] < 1e-6
    assert abs(sum(row["original"]["marginals"]) - 1) < 1e-5
    runs = json.loads((folder / "cost.json").read_text())["query_runs"]
    assert len(runs) == 2  # one JVM per question and model


@java
def test_a_cell_cap_of_one_is_an_error_row_on_the_real_engine(base, tmp_path):
    data, theory = base
    attr = _forward_only(theory)[0]
    folder = make_run(tmp_path / "run", data, theory, theory, queries=[_small_query(data, attr)])
    _export(folder / "original" / "theory.json", folder / "original.ubf")
    _export(folder / "learned" / "theory.json", folder / "learned" / "learned.ubf")
    assert compare.report(folder, max_cells=1) == compare.EXIT_OK
    row = json.loads((folder / "report.json").read_text())["queries"]["q001"]
    assert row["original"]["error"]["code"] == "CELL_CAP_EXCEEDED"
    assert row["learned"]["error"]["code"] == "CELL_CAP_EXCEEDED"


@java
def test_a_dropped_parent_shows_in_the_query_with_the_averaged_row_as_the_learned_answer(base, tmp_path):
    data, theory = base
    schema = read_dataset(data)[0]
    attr = _forward_only(theory)[0]
    learned = theory
    while learned["families"][attr]["map"]["features"]:
        learned = drop_feature(schema, learned, attr, 0)
    (row,) = learned["families"][attr]["map"]["table"]  # no parents left: the answer, with no evidence, is this row
    folder = make_run(tmp_path / "run", data, theory, learned, queries=[_small_query(data, attr)])
    _export(folder / "original" / "theory.json", folder / "original.ubf")
    _export(folder / "learned" / "theory.json", folder / "learned" / "learned.ubf")
    assert compare.report(folder) == compare.EXIT_OK
    q = json.loads((folder / "report.json").read_text())["queries"]["q001"]
    assert q["learned"]["marginals"] == pytest.approx(row, abs=1e-6)
    assert q["max_abs_difference"] > 1e-3


def test_a_mapping_that_names_no_attributes_is_refused(base, tmp_path):
    """Else the report would say of every arc that it can't be learned (#3024)."""
    data, theory = base
    folder = make_run(tmp_path / "run", data, theory, theory, mapping_edit=lambda m: m.pop("attributes"))
    with pytest.raises(compare.InputError, match=r"mapping\.json: it has no 'attributes'"):
        compare.read_run(folder)
