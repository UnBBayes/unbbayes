"""The headless end-to-end cycle, ``mebn-learning e2e`` (#2580), without Java.

The two Java steps (the sampler and the export) are replaced by a fake runner: the sampler step copies the sampler's
real output for Vehicle Identification (tests/fixtures/e2e-sample, seed 7), and the export step writes a stand-in UBF
and an export report. Everything else is the real code: copy, import, learn, mapping.json, queries.json, run.json and
the comparison report (parts a and b; part c needs Java). The run with the real Java side is test_e2e_java.py.
"""

from __future__ import annotations

import json
import shutil
import sys
from pathlib import Path

import pytest

from mebn_learning import cli, compare, e2e

HERE = Path(__file__).resolve().parent
REPO = HERE.parents[2]
SAMPLE = HERE / "fixtures" / "e2e-sample"
VI = REPO / "examples" / "mebn" / "VehicleIdentification" / "VehicleIdentification.ubf"
POPULATION = REPO / "modules" / "unbbayes.learning.mebn" / "samples" / "vehicle-identification.population.json"
SEED = 7


class FakeJava:
    """Stands in for the Java side; records each step it was asked for."""

    def __init__(self, fail: str | None = None):
        self.calls: list[tuple[str, list[str], str]] = []
        self.fail = fail

    def __call__(self, step: str, args: list[str], main_class: str, log: Path) -> int:
        self.calls.append((step, args, main_class))
        log.parent.mkdir(parents=True, exist_ok=True)
        if step == self.fail:
            log.write_text("something went wrong\nat the end\n")
            return 1
        log.write_text("")
        if step == "sample":
            shutil.copytree(SAMPLE, args[4], ignore=shutil.ignore_patterns("README.md"))
            (Path(args[4]) / "cost.json").write_text('{"seconds": 1.5, "peak_heap_mb": 100}\n')  # times, as the sampler
        elif step == "export":
            out = Path(args[2])
            out.write_text("% a stand-in UBF\n")
            report = json.loads(Path(args[1]).read_text())
            fams = {a: {"fidelity": "exact"} for a in report["families"]}
            Path(args[args.index("--report") + 1]).write_text(json.dumps({"families": fams}))
        return 0


def _run(out: Path, runner=None, **kw) -> int:
    kw.setdefault("queries_off", True)
    return e2e.run(VI, POPULATION, SEED, out, runner=runner or FakeJava(), **kw)


@pytest.fixture(scope="module")
def run_dir(tmp_path_factory) -> Path:
    out = tmp_path_factory.mktemp("e2e") / "run"
    assert _run(out) == e2e.EXIT_OK
    return out


# --- the run folder ------------------------------------------------------------------------------------------------


def test_the_run_folder_has_every_file_the_comparison_report_reads(run_dir):
    for f in (
        "original.ubf",
        "original.owl",
        "data/database.json",
        "data/conditionals.jsonl",
        "data/states.json",
        "data/sample.json",
        "learned/data/schema.json",
        "learned/theory.json",
        "learned/learned.ubf",
        "learned/export-report.json",
        "mapping.json",
        "queries.json",
        "run.json",
        "report.json",
        "report.md",
        "cost.json",
    ):
        assert (run_dir / f).is_file(), f


def test_the_original_is_the_ubf_with_only_its_owl_name_changed(run_dir):
    got = (run_dir / "original.ubf").read_bytes()
    want = VI.read_bytes().replace(b'PrOwl="VehicleIdentification.owl"', b'PrOwl="original.owl"', 1)
    assert got == want
    assert (run_dir / "original.owl").read_bytes() == VI.with_suffix(".owl").read_bytes()
    assert (run_dir / "original.plm").read_bytes() == VI.with_suffix(".plm").read_bytes()


def test_the_sampler_is_called_on_the_copy_with_the_seed_and_one_world(tmp_path):
    java = FakeJava()
    assert _run(tmp_path / "run", java) == e2e.EXIT_OK
    (step, args, main), (step2, args2, main2) = java.calls
    assert (step, main) == ("sample", e2e.SAMPLE_CLASS)
    assert args == [str(tmp_path / "run" / "original.ubf"), str(POPULATION), "7", "1", str(tmp_path / "run" / "data")]
    assert (step2, main2) == ("export", "unbbayes.learning.mebn.Main")
    assert args2[:3] == ["export", str(tmp_path / "run/learned/theory.json"), str(tmp_path / "run/learned/learned.ubf")]


def test_the_learner_uses_only_the_aggregators_that_export_exactly(run_dir):
    theory = json.loads((run_dir / "learned" / "theory.json").read_text())
    aggs = {f["agg"][0] for fam in theory["families"].values() for f in fam["map"]["features"]}
    assert aggs <= {"VALUE", "ANY"}
    assert json.loads((run_dir / "run.json").read_text())["learner"]["aggregators"] == ["VALUE", "ANY"]


# --- mapping.json --------------------------------------------------------------------------------------------------


def test_mapping_names_each_learned_template_after_the_originals_resident(run_dir):
    m = json.loads((run_dir / "mapping.json").read_text())
    assert m["attributes"]["Object.ObjectType"]["resident"] == "ObjectType"
    assert m["attributes"]["Report_TimeStep.MTI"]["resident"] == "MTI"
    assert m["entity_types"]["Object"] == "Object"


def test_mapping_keeps_the_originals_full_state_list_beside_the_states_that_occurred(run_dir):
    m = json.loads((run_dir / "mapping.json").read_text())["attributes"]["Object.ObjectType"]
    assert m["original_states"] == ["NonVehicle", "Tracked", "Wheeled"]  # VehicleIdentification's order
    assert set(m["states"].values()) <= set(m["original_states"])
    labels = json.loads((run_dir / "learned" / "data" / "labels.json").read_text())["Object.ObjectType"]
    assert [m["states"][str(k)] for k in range(len(labels))] == labels


def test_mapping_relations_are_the_given_relations_and_leave_out_link_table_arguments(run_dir):
    rel = json.loads((run_dir / "mapping.json").read_text())["relations"]
    assert rel["Object.Location"] == {"resident": "Location", "from": "Object", "to": "Region"}
    assert rel["Report.ReportedObject"]["resident"] == "ReportedObject"
    assert not any(k.startswith(("Object_TimeStep.", "Report_TimeStep.")) for k in rel)


def test_mapping_entities_are_the_population_by_name_with_their_learned_row(run_dir):
    ents = json.loads((run_dir / "mapping.json").read_text())["entities"]
    pop = json.loads(POPULATION.read_text())["entities"]
    assert set(ents) == {n for names in pop.values() for n in names}
    assert ents["o1"] == ["Object", 0] and ents["o3"] == ["Object", 2] and ents["r2"] == ["Region", 1]


# --- queries.json --------------------------------------------------------------------------------------------------


def test_queries_ask_each_one_argument_resident_once_in_name_order(run_dir):
    qs = json.loads((run_dir / "queries.json").read_text())["queries"]
    assert [q["question"]["node"] for q in qs] == [
        "GISReport",
        "ImageTypeReport",
        "ObjectType",
        "TerrainType",
        "Weather",
    ]
    assert [q["id"] for q in qs] == ["q001", "q002", "q003", "q004", "q005"]
    pop = json.loads(POPULATION.read_text())["entities"]
    assert all(q["entities"] == pop and q["findings"] == [] for q in qs)
    assert qs[2]["question"]["arguments"] == ["o1"]


def test_max_queries_caps_the_questions(tmp_path):
    assert _run(tmp_path / "run", max_queries=2) == e2e.EXIT_OK
    assert len(json.loads((tmp_path / "run" / "queries.json").read_text())["queries"]) == 2


# --- run.json, cost.json and determinism ---------------------------------------------------------------------------


def test_run_json_records_inputs_by_name_and_sha256_and_no_path_or_time(run_dir):
    run = json.loads((run_dir / "run.json").read_text())
    assert run["schema"] == e2e.SCHEMA and run["seed"] == SEED and run["worlds"] == 1
    assert run["mtheory"] == {"file": VI.name, "sha256": e2e.sha256_file(VI)}
    assert run["population"]["file"] == POPULATION.name
    assert run["sample"]["ground_nodes"] == 34 and run["sample"]["sampled_nodes"] == 25
    assert run["sizes"]["Object"] == 3
    text = (run_dir / "run.json").read_text()
    assert str(run_dir) not in text and str(REPO) not in text and "seconds" not in text


def test_the_samplers_times_move_from_data_to_cost_json(run_dir):
    assert not (run_dir / "data" / "cost.json").exists()  # data/ is hashed into report.json
    cost = json.loads((run_dir / "cost.json").read_text())
    assert cost["steps"]["sample"]["sampler"] == {"seconds": 1.5, "peak_heap_mb": 100}
    assert set(cost["steps"]) == {"copy", "sample", "import", "learn", "export", "compare"}


def test_two_runs_with_the_same_seed_give_the_same_bytes(run_dir, tmp_path):
    assert _run(tmp_path / "again") == e2e.EXIT_OK
    for f in ("report.json", "run.json", "mapping.json", "queries.json", "learned/theory.json"):
        assert (tmp_path / "again" / f).read_bytes() == (run_dir / f).read_bytes(), f


def test_the_report_compares_the_parameters_of_the_one_argument_residents(run_dir):
    rep = json.loads((run_dir / "report.json").read_text())
    assert rep["parameters"]["ObjectType"]["ground_nodes"] == 3
    assert rep["parameters"]["MTI"]["skipped_multi_argument"] > 0
    assert rep["queries_not_run"]


# --- refusals ------------------------------------------------------------------------------------------------------


def test_a_finished_run_prints_one_line_naming_the_report(tmp_path, capsys):
    out = tmp_path / "run"
    assert _run(out) == e2e.EXIT_OK
    printed = capsys.readouterr().out.strip().splitlines()
    assert len(printed) == 1 and printed[0].startswith(f"wrote {out / 'report.md'}: ")
    assert " arcs compared (" in printed[0] and "questions" not in printed[0]  # no questions were asked


def test_the_summary_counts_the_arcs_and_the_failed_questions(tmp_path):
    report = {
        "structure": {"counts": {"in_both": 3, "other_path": 1, "reversed": 0, "missing": 2, "added": 2}},
        "queries": {
            "q001": {"original": {"marginals": [1.0]}, "learned": {"marginals": [1.0]}},
            "q002": {"original": {"marginals": [1.0]}, "learned": {"error": {"code": "SSBN_FAILED"}}},
        },
    }
    (tmp_path / "report.json").write_text(json.dumps(report))
    assert e2e.summary(tmp_path) == (
        f"wrote {tmp_path / 'report.md'}: 6 arcs compared (3 in both, 1 by another path, 2 missing, 2 added), "
        "2 questions (1 failed)"
    )


def test_the_command_line_loads_where_there_is_no_resource_module():
    """Windows has no ``resource`` module; ``cli`` imports ``e2e``, so every command would fail if e2e imported it at
    module level. A fresh interpreter with ``resource`` blocked runs ``--help`` and ``e2e --help``."""
    import subprocess
    import sys

    code = (
        "import sys; sys.modules['resource'] = None; "
        "from mebn_learning import cli; "
        "import contextlib, io\n"
        "for args in (['--help'], ['e2e', '--help']):\n"
        "    with contextlib.redirect_stdout(io.StringIO()):\n"
        "        try: cli.main(args)\n"
        "        except SystemExit as e: assert e.code == 0, (args, e.code)\n"
        "print('ok')"
    )
    done = subprocess.run([sys.executable, "-c", code], capture_output=True, text=True, check=False)
    assert done.returncode == 0 and done.stdout.strip() == "ok", done.stdout + done.stderr


def test_without_the_resource_module_cost_json_records_null_peaks(tmp_path, monkeypatch):
    monkeypatch.setitem(sys.modules, "resource", None)  # an import of it now raises ImportError, as on Windows
    out = tmp_path / "run"
    assert _run(out) == e2e.EXIT_OK
    cost = json.loads((out / "cost.json").read_text())
    assert cost["peak_memory_mb"] is None and cost["peak_child_memory_mb"] is None


def test_a_missing_mtheory_or_population_is_refused_before_anything_is_written(tmp_path, capsys):
    java = FakeJava()
    assert e2e.run(tmp_path / "no.ubf", POPULATION, SEED, tmp_path / "a", runner=java) == e2e.EXIT_INPUT
    assert e2e.run(VI, tmp_path / "no.json", SEED, tmp_path / "b", runner=java) == e2e.EXIT_INPUT
    assert not java.calls and not (tmp_path / "a").exists() and not (tmp_path / "b").exists()
    assert "no.ubf" in capsys.readouterr().err


def test_an_output_folder_that_is_not_empty_is_never_overwritten(tmp_path):
    (tmp_path / "run").mkdir()
    (tmp_path / "run" / "keep.txt").write_text("mine")
    assert _run(tmp_path / "run") == e2e.EXIT_INPUT
    assert sorted(p.name for p in (tmp_path / "run").iterdir()) == ["keep.txt"]


@pytest.mark.parametrize(
    "doc, says",
    [
        ("{not json", "cannot read"),
        ('{"relations": []}', "entities"),
        ('{"entities": {"A": ["x"], "B": ["x"]}}', "both"),
    ],
)
def test_a_bad_population_is_refused(tmp_path, capsys, doc, says):
    pop = tmp_path / "pop.json"
    pop.write_text(doc)
    assert e2e.run(VI, pop, SEED, tmp_path / "run", runner=FakeJava()) == e2e.EXIT_INPUT
    assert says in capsys.readouterr().err


def test_a_negative_seed_or_a_non_ubf_file_is_refused(tmp_path):
    assert e2e.run(VI, POPULATION, -1, tmp_path / "a", runner=FakeJava()) == e2e.EXIT_INPUT
    assert e2e.run(VI.with_suffix(".owl"), POPULATION, SEED, tmp_path / "b", runner=FakeJava()) == e2e.EXIT_INPUT


@pytest.mark.parametrize("step", ["sample", "export"])
def test_a_failed_java_step_names_the_step_and_its_log(tmp_path, capsys, step):
    assert _run(tmp_path / "run", FakeJava(fail=step)) == e2e.EXIT_STEP
    err = capsys.readouterr().err
    assert f"step '{step}' failed" in err and str(tmp_path / "run" / "logs" / f"{step}.log") in err
    assert "at the end" in err  # the log's tail


def test_without_a_java_side_the_run_stops_before_it_starts(tmp_path, monkeypatch, capsys):
    def no_java(*a, **k):
        raise e2e.mtheory.JavaSideError("the Java side is not set up")

    monkeypatch.setattr(e2e.mtheory, "java_command", no_java)
    assert e2e.run(VI, POPULATION, SEED, tmp_path / "run") == e2e.EXIT_INPUT
    assert "not set up" in capsys.readouterr().err and not (tmp_path / "run").exists()


def test_a_ubf_without_its_owl_file_is_refused(tmp_path):
    ubf = tmp_path / "m.ubf"
    ubf.write_bytes(VI.read_bytes())  # names VehicleIdentification.owl, which is not beside it
    assert e2e.run(ubf, POPULATION, SEED, tmp_path / "run", runner=FakeJava()) == e2e.EXIT_INPUT


# --- the command ---------------------------------------------------------------------------------------------------


def test_the_command_passes_its_options_through(tmp_path, monkeypatch):
    seen = {}

    def fake_run(mtheory_file, population, seed, out, classpath, java, options, **kw):
        seen.update(mtheory=mtheory_file, seed=seed, options=options, **kw)
        return 0

    monkeypatch.setattr(e2e, "run", fake_run)
    argv = ["e2e", "--mtheory", str(VI), "--population", str(POPULATION), "--seed", "3", "--out", str(tmp_path / "o")]
    assert cli.main(argv + ["--aggregators", "VALUE", "--max-parents", "1", "--no-queries", "--max-queries", "4"]) == 0
    assert seen["seed"] == 3 and seen["options"].aggregators == ("VALUE",) and seen["options"].max_parents == 1
    assert seen["queries_off"] is True and seen["max_queries"] == 4
    assert cli.main(argv) == 0
    assert seen["options"] == e2e.LearnOptions() and seen["queries_off"] is False


def test_the_report_counts_a_relation_that_was_drawn_as_describe_does(run_dir, tmp_path):
    """A relation that the population leaves out is a column of the data, and so an attribute in mapping.json (#3024)."""
    out = tmp_path / "run"
    shutil.copytree(run_dir, out)
    mapping = json.loads((out / "mapping.json").read_text())
    mapping["attributes"]["Report.ReportedObject"] = {"resident": "ReportedObject", "states": {}, "original_states": []}
    (out / "mapping.json").write_text(json.dumps(mapping))
    s = compare.structure(compare.read_run(out))
    assert s["not_given"] == ["ReportedObject"]
    assert [(a["child"], a["parent"]) for a in s["unstated_arcs"]] == [
        ("ImageTypeReport", "ObjectType"),
        ("ImageTypeReport", "Weather"),
        ("MTI", "Speed"),
        ("Speed", "Speed"),
    ]
    assert compare.structure(compare.read_run(run_dir))["not_given"] == []
