"""The headless end-to-end cycle (#2580, E1 of #2578): one command from an MTheory and a population to a comparison report.

``mebn-learning e2e --mtheory X.ubf --population P.json --seed S --out DIR`` runs, in order:

1. **copy** the MTheory into ``DIR`` as ``original.ubf`` (with its ``.owl`` and, if any, ``.plm``);
2. **sample** one world of tables from it (``SampleTables``, #1911) into ``DIR/data``;
3. **import** those tables into the learner's data folder ``DIR/learned/data``;
4. **learn** a theory (``DIR/learned/theory.json``), with only the aggregators that export exactly (``VALUE,ANY``);
5. **export** it as a UBF the GUI opens (``DIR/learned/learned.ubf``, with ``export-report.json``);
6. write ``mapping.json``, ``queries.json`` and ``run.json``; then
7. **compare** the learned MTheory with the original (``mebn-learning compare``, #2581): ``report.json`` and ``report.md``.

A run that failed or was cancelled can go on in its folder (``go_on``, ``--continue``, #3153): the finished steps are kept. See
``steps.py``.

The run folder is the one docs/comparison-report.md describes. Everything in it but ``cost.json``, ``events.jsonl`` and ``logs/`` is
determined by the inputs and the seed: no time, path, host or memory goes into the other files, so a second run with
the same inputs gives the same bytes. See docs/e2e.md.
"""

from __future__ import annotations

import hashlib
import json
import os
import re
import shutil
import subprocess
import sys
import time
from collections.abc import Callable, Mapping
from dataclasses import asdict, dataclass, field
from pathlib import Path
from typing import TextIO

from . import __version__, bridge, estimate, mtheory
from .core import PRIOR_BDEU1
from .jobs import ProcessEndedError
from .progress import (
    BAD_INPUT,
    CANNOT_CONTINUE,
    CANNOT_WRITE,
    JAVA_NOT_FOUND,
    JAVA_SIDE_MISSING,
    OVER_LIMIT,
    STEP_FAILED,
    UNEXPECTED,
    Cancelled,
    Progress,
    cancellable,
    run_program,
)
from .steps import CannotContinueError, Steps, is_new, sha256_file

SCHEMA = "mebn-learning/e2e-run/1"
SAMPLE_CLASS = "unbbayes.learning.mebn.sample.SampleTables"
WORLDS = 1  # mapping.json names entities in the population's spelling, which is unique only within one world
# The aggregators whose families UnBBayes writes as exact tables (docs/aggregators.md): MODE has no exact form there,
# so a learned MODE would make the comparison measure the exporter, not the learner.
DEFAULT_AGGREGATORS = ("VALUE", "ANY")
MAX_QUERIES = 10  # each question costs two JVM starts (original and learned); 10 keeps a run well under a minute

# What each step writes in the run folder, in the order they run (steps.py). ``cost.json`` and ``logs/`` are left out:
# they hold times and differ from run to run.
OUTPUTS = {
    "copy": ["original.*"],
    "sample": ["data"],
    "import": ["learned/data"],
    "learn": ["learned/theory.json", "learned/report.md"],
    "export": ["learned/learned.*", "learned/export-report.json"],
    "record": ["mapping.json", "queries.json", "run.json"],
    "compare": ["report.json", "report.md"],
}
JAVA_STEPS = ("sample", "export", "compare")

EXIT_OK, EXIT_UNEXPECTED, EXIT_INPUT, EXIT_WRITE, EXIT_STEP = 0, 1, 2, 3, 4
EXIT_CANCELLED = 130  # what a shell reports for Ctrl+C

# A step that runs Java: (step name, arguments of the main class, main class, log file) -> exit code.
JavaRunner = Callable[[str, list[str], str, Path], int]


class InputError(ValueError):
    """An input is missing or unreadable, or the output folder is not empty (exit 2)."""

    reason = BAD_INPUT


class StepError(RuntimeError):
    """A step of the cycle failed (exit 4); the message names the step and its log."""


@dataclass(frozen=True)
class LearnOptions:
    """The learner's settings for the run; all of them go into run.json."""

    max_parents: int = 2
    aggregators: tuple[str, ...] = DEFAULT_AGGREGATORS
    prior: str = PRIOR_BDEU1
    search_gates: bool = True
    min_support: int = 20


@dataclass
class _Costs:
    """Times per step; written to cost.json only (never to the seed-determined files)."""

    t0: float = field(default_factory=time.perf_counter)
    steps: dict = field(default_factory=dict)

    def timed(self, name: str, fn, *args, **kwargs):
        t = time.perf_counter()
        out = fn(*args, **kwargs)
        self.steps[name] = {"seconds": round(time.perf_counter() - t, 3)}
        return out


# --- inputs --------------------------------------------------------------------------------------------------------


def read_population(path: Path) -> dict:
    """The population file (docs/sampling.md): ``entities`` by type, and optional given ``relations``."""
    try:
        doc = json.loads(Path(path).read_text(encoding="utf-8"))
    except FileNotFoundError:
        raise InputError(f"{path}: no such population file") from None
    except (OSError, UnicodeDecodeError, json.JSONDecodeError) as e:
        raise InputError(f"{path}: cannot read the population: {e}") from None
    ents = doc.get("entities") if isinstance(doc, dict) else None
    if not isinstance(ents, dict) or not ents or not all(isinstance(v, list) for v in ents.values()):
        raise InputError(f"{path}: the population needs an 'entities' object of type -> list of names")
    seen: dict[str, str] = {}
    for etype, names in ents.items():
        for name in names:
            if name in seen:  # mapping.json keys entities by name alone
                raise InputError(f"{path}: entity {name!r} is listed under both {seen[name]!r} and {etype!r}")
            seen[name] = etype
    return doc


def check_inputs(mtheory_file: Path, population: Path, seed: int, out: Path, go_on: bool = False) -> dict:
    """Refuse a bad run before anything is written; returns the population. With ``go_on`` the folder may hold a run."""
    if not Path(mtheory_file).is_file():
        raise InputError(f"{mtheory_file}: no such MTheory file")
    if Path(mtheory_file).suffix.lower() != ".ubf":
        raise InputError(f"{mtheory_file}: the MTheory must be a .ubf file")
    if seed < 0:
        raise InputError(f"--seed must be 0 or more, got {seed}")
    pop = read_population(population)
    if not is_new(Path(out)) and not (go_on and Path(out).is_dir()):
        raise InputError(f"{out}: the output folder exists and is not empty (a run never overwrites another)")
    return pop


# --- step 1: the original ------------------------------------------------------------------------------------------

_PROWL = re.compile(rb'^(PrOwl=")([^"\r\n]*)(")', re.MULTILINE)


def _read_ubf(src: Path) -> tuple[bytes, re.Match, Path]:
    """The UBF's bytes, the match of its ``PrOwl="..."`` line and the OWL file that line names."""
    data = src.read_bytes()
    m = _PROWL.search(data)
    if not m:
        raise InputError(f'{src}: no PrOwl="..." line: not a UBF file')
    owl = src.parent / m.group(2).decode("utf-8")
    if not owl.is_file():
        raise InputError(f"{owl}: the OWL file the UBF names is missing")
    return data, m, owl


def copy_original(mtheory_file: Path, out: Path) -> Path:
    """Copy the UBF as ``original.ubf``, with its OWL file as ``original.owl`` (and ``.plm`` if there is one).

    A UBF names its OWL file on its ``PrOwl="..."`` header line, so that line is rewritten to the new name; no other
    byte changes, and the line ends are kept.
    """
    src = Path(mtheory_file)
    data, m, owl = _read_ubf(src)
    dst = out / "original.ubf"
    dst.write_bytes(data[: m.start(2)] + b"original.owl" + data[m.end(2) :])
    shutil.copyfile(owl, out / "original.owl")
    plm = src.with_suffix(".plm")
    if plm.is_file():
        shutil.copyfile(plm, out / "original.plm")
    return dst


# --- steps 2 and 5: Java -------------------------------------------------------------------------------------------


def java_runner(classpath: str | None = None, java: str | None = None) -> JavaRunner:
    """Runs a main class of the Java side as ``export`` does (``--classpath``, ``$MEBN_LEARNING_CLASSPATH``, the bridge
    jar), with its stdout and stderr in the step's log file."""
    # fail now, before any step, if there is no Java side or an old one; Java first, as the bridge jar is of no use without it
    mtheory.check_java(java)
    mtheory.check_java_side(classpath, java)

    def run(step: str, args: list[str], main_class: str, log: Path) -> int:
        cmd = mtheory.java_command(args, classpath, java, main_class=main_class)
        log.parent.mkdir(parents=True, exist_ok=True)
        with open(log, "w", encoding="utf-8") as fh:
            return run_program(cmd, stdout=fh, stderr=subprocess.STDOUT).returncode

    return run


def _hide_paths(log: Path, out: Path) -> None:
    """Take this computer's folders out of a step's log, since a run folder is made to be shared (#2712): the run folder becomes ``.``, the
    bridge jar's cache ``<cache>`` and the home folder ``~``. The longest path goes first, as one may hold another."""
    if not log.is_file():
        return
    names = {}
    for folder, name in ((Path.home(), "~"), (bridge.cache_dir(), "<cache>"), (out, ".")):
        for p in (folder.absolute(), folder.resolve()):
            if p != Path(p.anchor):
                names[str(p)] = name
    text = log.read_text(encoding="utf-8", errors="replace")
    clean = text
    for path in sorted(names, key=len, reverse=True):
        clean = clean.replace(path, names[path])
    if clean != text:
        log.write_text(clean, encoding="utf-8")


def _java_step(runner: JavaRunner, step: str, args: list[str], main_class: str, out: Path) -> None:
    log = out / "logs" / f"{step}.log"
    code = runner(step, args, main_class, log)
    _hide_paths(log, out)
    if code != 0:
        tail = ""
        if log.is_file():
            tail = "\n".join(log.read_text(encoding="utf-8", errors="replace").splitlines()[-15:])
        raise StepError(f"step '{step}' failed (exit {code}); its log is {log}\n{tail}")


# --- steps 3 and 4: import and learn -------------------------------------------------------------------------------


def import_and_learn(out: Path, options: LearnOptions, costs: _Costs, steps: Steps) -> None:
    """``import`` data/ into learned/data, then ``learn`` it."""
    from .dataio import read_dataset
    from .importer import import_database
    from .learn import learn_theory
    from .report import render_report

    learned = out / "learned"
    if not steps.kept("import"):
        with steps.step("import") as detail:
            try:
                loaded = costs.timed("import", import_database, out / "data", learned / "data")
            except ValueError as e:
                raise StepError(f"step 'import' failed: {e}") from None
            types = loaded.schema.types
            detail.update(
                tables=len(types), rows=sum(int(loaded.skeleton.n[t]) for t in types), columns=len(loaded.schema.attrs)
            )

    def learn():
        schema, order, skel, values = read_dataset(learned / "data")
        return learn_theory(
            schema,
            order,
            skel,
            values,
            max_parents=options.max_parents,
            search_gates=options.search_gates,
            min_support=options.min_support,
            aggregators=list(options.aggregators),
            prior=options.prior,
        )

    if not steps.kept("learn"):
        with steps.step("learn") as detail:
            theory = costs.timed("learn", learn)
            (learned / "theory.json").write_text(json.dumps(theory, indent=2) + "\n", encoding="utf-8")
            (learned / "report.md").write_text(render_report(theory), encoding="utf-8")
            detail["arcs"] = sum(len(f["map"]["features"]) for f in theory["families"].values())


# --- step 6: mapping, queries, run record --------------------------------------------------------------------------


def _read_ids(csv_file: Path) -> list[str]:
    """The ``id`` column of a sampled table, in file order (the order ``import`` numbers the rows in)."""
    import csv

    with open(csv_file, newline="", encoding="utf-8") as fh:
        return [row["id"] for row in csv.DictReader(fh)]


def _entity_name(sampled_id: str) -> str:
    """``0:o1`` -> ``o1``: the sampler writes an entity's id as ``world:name`` (docs/sampling.md)."""
    return sampled_id.split(":", 1)[1] if ":" in sampled_id else sampled_id


def build_mapping(out: Path, population: Mapping) -> dict:
    """mapping.json (docs/comparison-report.md): the learned names in the original's.

    The sampler names tables after the original's entity types and columns after its residents, and ``import`` names
    a template ``Table.Column``, so the dictionary is read off the two folders:

    - **entity types and relations:** a learned type is the original's type of that name. A learned relation
      ``Table.Column`` is the original's resident ``Column`` when ``Table`` is an entity type of the population; a
      relation of a link table (an argument position, section 2.3) has no resident and is left out.
    - **states:** ``import`` keeps only the states that occur, in its own order (``labels.json``); ``original_states``
      is the resident's full list in the original's order (``data/states.json``).
    - **entities:** each entity of the population, by name, to its learned type and row.
    """
    data, learned = out / "data", out / "learned" / "data"
    schema = json.loads((learned / "schema.json").read_text(encoding="utf-8"))
    labels = json.loads((learned / "labels.json").read_text(encoding="utf-8"))
    states = json.loads((data / "states.json").read_text(encoding="utf-8"))
    etypes = set(population["entities"])
    attributes = {}
    for a in schema["attrs"]:
        resident = a["name"].split(".", 1)[1]
        attributes[a["name"]] = {
            "resident": resident,
            "states": {str(k): s for k, s in enumerate(labels[a["name"]])},
            "original_states": list(states.get(resident, labels[a["name"]])),
        }
    relations = {
        f["name"]: {"resident": f["name"].split(".", 1)[1], "from": f["src"], "to": f["dst"]}
        for f in schema["fks"]
        if f["src"] in etypes
    }
    entities = {}
    for t in schema["types"]:
        if t in etypes and (data / f"{t}.csv").is_file():
            for row, sid in enumerate(_read_ids(data / f"{t}.csv")):
                entities[_entity_name(sid)] = [t, row]
    return {
        "entity_types": {t: t for t in schema["types"]},
        "attributes": dict(sorted(attributes.items())),
        "relations": dict(sorted(relations.items())),
        "entities": entities,
    }


def build_queries(out: Path, population: Mapping, mapping: Mapping, limit: int = MAX_QUERIES) -> dict:
    """queries.json: one question per sampled resident of one argument that the learner modelled, in name order.

    The question is the resident of the first entity the sampler drew it for, with no findings, so both models
    answer with the marginal they imply for it; the entities of the question are the whole population. ``links`` are the
    population's relations, given to both models with every question (#3015): without them the engine reads each as
    unknown and sums over every entity it could point to. At most ``limit`` questions (each costs two JVM starts).
    """
    learned_residents = {m["resident"] for m in mapping["attributes"].values()}
    first: dict[str, list[str]] = {}
    with open(out / "data" / "conditionals.jsonl", encoding="utf-8") as fh:
        for line in fh:
            c = json.loads(line)
            if len(c["arguments"]) == 1 and c["resident"] in learned_residents:
                first.setdefault(c["resident"], c["arguments"])
    entities = {t: list(v) for t, v in population["entities"].items()}
    qs = [
        {"id": f"q{i + 1:03d}", "entities": entities, "findings": [], "question": {"node": r, "arguments": first[r]}}
        for i, r in enumerate(sorted(first)[:limit])
    ]
    links = [
        {"node": r["node"], "arguments": list(r["args"]), "state": r["value"]} for r in population.get("relations", [])
    ]
    return {"links": links, "queries": qs}


def build_run_record(
    mtheory_file: Path, population_file: Path, seed: int, out: Path, options: LearnOptions, max_queries: int
) -> dict:
    """run.json: what determines the run. Files by name and sha256 (no path), no time and no memory."""
    from .dataio import read_dataset

    sample = json.loads((out / "data" / "sample.json").read_text(encoding="utf-8"))
    schema, _order, skel, _values = read_dataset(out / "learned" / "data")
    return {
        "schema": SCHEMA,
        "seed": seed,
        "worlds": WORLDS,
        "mtheory": {"file": Path(mtheory_file).name, "sha256": sha256_file(Path(mtheory_file))},
        "population": {"file": Path(population_file).name, "sha256": sha256_file(Path(population_file))},
        "sample": sample,
        "sizes": {t: int(skel.n[t]) for t in schema.types},
        "learner": {**asdict(options), "aggregators": list(options.aggregators), "noisy_or": False},
        "max_queries": max_queries,
        "versions": {"mebn_learning": __version__},
    }


def continue_record(
    mtheory_file: Path, population_file: Path, seed: int, settings: Mapping, java_side: str | None
) -> dict:
    """What has to be the same for a run to go on (steps.py): everything that goes into its results. ``--java`` isn't in it: another
    Java is what mends a run that stopped for lack of a good one."""
    import numpy

    _data, _m, owl = _read_ubf(mtheory_file)
    files = {
        "mtheory": mtheory_file,
        "owl": owl,
        "plm": mtheory_file.with_suffix(".plm"),
        "population": population_file,
    }
    return {
        "command": "e2e",
        "seed": seed,
        "inputs": {k: {"file": f.name, "sha256": sha256_file(f)} for k, f in files.items() if f.is_file()},
        "settings": dict(settings),
        "versions": {"mebn_learning": __version__, "numpy": numpy.__version__},
        "java_side": java_side,
    }


def java_side_sha256(classpath: str | None) -> str:
    """The sha256 of the Java side: the bridge jar's, or one over all the files of a developer's class path."""
    cp = classpath or os.environ.get(mtheory.CLASSPATH_ENV) or str(bridge.cached_jar())
    if os.pathsep not in cp and Path(cp).is_file():  # a class path can be longer than a file name may be
        return sha256_file(Path(cp))
    h = hashlib.sha256()
    for entry in cp.split(os.pathsep):
        path = Path(entry)
        if path.name == "*":
            files = sorted(path.parent.glob("*.jar"))
        else:
            files = [path] if path.is_file() else sorted(p for p in path.rglob("*") if p.is_file()) if entry else []
        for f in files:
            h.update(f"{f.name} {sha256_file(f)}\n".encode())
    return h.hexdigest()


def _write_json(path: Path, obj) -> None:
    path.write_text(json.dumps(obj, indent=1, sort_keys=False) + "\n", encoding="utf-8")


# --- the cycle -----------------------------------------------------------------------------------------------------


def _peak_mb(children: bool) -> float | None:
    """Peak resident memory in MB of this process (``children=False``) or of the largest child it waited for, or
    ``None`` where the ``resource`` module does not exist (Windows). Imported here, not at module level: ``cli`` imports
    this module, and a module-level import would break every command on Windows."""
    try:
        import resource
    except ImportError:
        return None
    peak = resource.getrusage(resource.RUSAGE_CHILDREN if children else resource.RUSAGE_SELF).ru_maxrss
    return round(peak / 2**20 if sys.platform == "darwin" else peak / 2**10, 1)  # bytes on macOS, KB on Linux


def run(
    mtheory_file: str | Path,
    population: str | Path,
    seed: int,
    out: str | Path,
    classpath: str | None = None,
    java: str | None = None,
    options: LearnOptions = LearnOptions(),
    queries_off: bool = False,
    max_queries: int = MAX_QUERIES,
    max_cells: int | None = None,
    timeout_ms: int | None = None,
    runner: JavaRunner | None = None,
    events: TextIO | None = None,
    go_on: bool = False,
) -> int:
    """Run the whole cycle into ``out``; the exit code (0 done, 2 bad input or no Java, 3 cannot write, 4 a step failed,
    130 cancelled).

    ``runner`` replaces the Java side (tests); by default it is :func:`java_runner`. The comparison is
    :func:`mebn_learning.compare.report` with the same Java side; ``queries_off`` leaves out its part (c). The progress
    events (docs/events.md) go to ``events``, if given, and always to ``events.jsonl`` in the run folder. ``go_on``
    continues the run that stopped in ``out``; with nothing there it starts from the beginning.
    """
    progress = Progress(events)

    def cycle() -> str:
        _cycle(
            Path(mtheory_file),
            Path(population),
            seed,
            Path(out),
            classpath,
            java,
            options,
            queries_off,
            max_queries,
            max_cells,
            timeout_ms,
            runner,
            Steps(progress, OUTPUTS, java=JAVA_STEPS),
            go_on,
        )
        return summary(Path(out))

    return guarded(progress, cycle)


def guarded(progress: Progress, work: Callable[[], str]) -> int:
    """Do ``work`` and print the line it returns. An error becomes a message, an exit code and the last event."""
    code, reason = EXIT_UNEXPECTED, UNEXPECTED
    try:
        with cancellable():
            line = work()
    except Cancelled:
        print("mebn-learning: cancelled", file=sys.stderr)
        progress.cancelled()
        return EXIT_CANCELLED
    except _CompareError as e:  # compare has printed its message
        code, reason = e.code, BAD_INPUT if e.code == EXIT_INPUT else CANNOT_WRITE
    except InputError as e:
        code, reason = _say(EXIT_INPUT, e), e.reason
    except CannotContinueError as e:
        code, reason = _say(EXIT_INPUT, e), CANNOT_CONTINUE
    except mtheory.JavaNotFoundError as e:
        code, reason = _say(EXIT_INPUT, e), JAVA_NOT_FOUND
    except (mtheory.JavaSideError, bridge.BridgeError) as e:
        code, reason = _say(EXIT_INPUT, e), JAVA_SIDE_MISSING
    except (StepError, ProcessEndedError) as e:
        code, reason = _say(EXIT_STEP, e), STEP_FAILED
    except estimate.NotAgreedError:
        code, reason = estimate.EXIT_ASK, OVER_LIMIT
    except OSError as e:
        code, reason = _say(EXIT_WRITE, f"cannot read or write a file of the run: {e}"), CANNOT_WRITE
    except BaseException:
        progress.failed(code, reason)
        raise
    else:
        progress.done()
        _print_line(line)
        return EXIT_OK
    progress.failed(code, reason)
    return code


class _CompareError(Exception):
    def __init__(self, code: int):
        super().__init__(code)
        self.code = code


def _print_line(line: str) -> None:
    """Print the run's one line. If its reader is gone the run is still done: what is left goes nowhere, so that Python
    doesn't fail on it either when it ends."""
    try:
        print(line, flush=True)
    except OSError:
        with open(os.devnull, "w") as nowhere:
            os.dup2(nowhere.fileno(), sys.stdout.fileno())


def _say(code: int, message: object) -> int:
    print(f"mebn-learning: error: {message}", file=sys.stderr)
    return code


def _cycle(
    mtheory_file: Path,
    population: Path,
    seed: int,
    out: Path,
    classpath: str | None,
    java: str | None,
    options: LearnOptions,
    queries_off: bool,
    max_queries: int,
    max_cells: int | None,
    timeout_ms: int | None,
    runner: JavaRunner | None,
    steps: Steps,
    go_on: bool,
) -> None:
    from . import compare

    costs = _Costs()
    with steps.first("check"):
        pop = check_inputs(mtheory_file, population, seed, out, go_on)
        java_side = None
        if runner is None:
            runner = java_runner(classpath, java)
            java_side = java_side_sha256(classpath)
        settings = {
            **asdict(options),
            "queries": not queries_off,
            "max_queries": max_queries,
            "max_cells": max_cells,
            "timeout_ms": timeout_ms,
        }
        steps.open(out, continue_record(mtheory_file, population, seed, settings, java_side), go_on)
        (out / "learned").mkdir(exist_ok=True)
    original = out / "original.ubf"
    if not steps.kept("copy"):
        with steps.step("copy"):
            costs.timed("copy", copy_original, mtheory_file, out)
    if not steps.kept("sample"):
        with steps.step("sample") as detail:
            costs.timed(
                "sample",
                _java_step,
                runner,
                "sample",
                [str(original), str(population.resolve()), str(seed), str(WORLDS), str(out / "data")],
                SAMPLE_CLASS,
                out,
            )
            # The sampler's times are not seed-determined, and data/ is hashed into report.json: they move to cost.json.
            sampler = out / "data" / "cost.json"
            if sampler.is_file():
                costs.steps["sample"]["sampler"] = json.loads(sampler.read_text(encoding="utf-8"))
                sampler.unlink()
            sample = json.loads((out / "data" / "sample.json").read_text(encoding="utf-8"))
            detail.update({k: sample[k] for k in ("ground_nodes", "sampled_nodes") if k in sample})
    import_and_learn(out, options, costs, steps)
    learned = out / "learned"
    if not steps.kept("export"):
        with steps.step("export"):
            costs.timed(
                "export",
                _java_step,
                runner,
                "export",
                mtheory.export_args(
                    learned / "theory.json", learned / "learned.ubf", None, learned / "export-report.json", None
                ),
                mtheory.MAIN_CLASS,
                out,
            )
    if not steps.kept("record"):
        with steps.step("record"):
            mapping = build_mapping(out, pop)
            _write_json(out / "mapping.json", mapping)
            _write_json(out / "queries.json", build_queries(out, pop, mapping, max_queries))
            _write_json(out / "run.json", build_run_record(mtheory_file, population, seed, out, options, max_queries))
    if not steps.kept("compare"):
        with steps.step("compare") as detail:
            _compare(compare, out, classpath, java, max_cells, timeout_ms, queries_off, costs, steps)
            counts = json.loads((out / "report.json").read_text(encoding="utf-8"))["structure"]["counts"]
            detail.update({"recovered": counts["in_both"], "of": _original_arcs(counts)})


def _compare(compare, out, classpath, java, max_cells, timeout_ms, queries_off, costs, steps) -> None:
    """Step 7, and cost.json, which holds the times of all the steps."""
    (out / "cost.json").unlink(missing_ok=True)  # of the run that stopped: its times would be taken for this one's
    t = time.perf_counter()
    code = compare.report(
        out,
        classpath,
        java,
        max_cells,
        timeout_ms,
        queries_off=queries_off,
        on_question=lambda k, n: steps.progress.update(question=k, of=n),
    )
    compare_cost = {"seconds": round(time.perf_counter() - t, 3)}
    if (out / "cost.json").is_file():  # compare writes its own cost.json; it becomes the compare step's entry
        compare_cost = json.loads((out / "cost.json").read_text(encoding="utf-8"))
    costs.steps["compare"] = compare_cost
    cost = {
        "seconds": round(time.perf_counter() - costs.t0, 3),
        "steps": costs.steps,
        "peak_memory_mb": _peak_mb(children=False),
        "peak_child_memory_mb": _peak_mb(children=True),  # the largest JVM this process waited for
        "java_side": classpath_label(classpath),
    }
    if steps.continued:  # the times are those of the last part only
        cost = {"continued": True, **cost}
    _write_json(out / "cost.json", cost)
    if code != EXIT_OK:
        raise _CompareError(code)


def _original_arcs(counts: Mapping) -> int:
    """The original's arcs that the learner can express; an added arc is not one of them."""
    return sum(counts.get(k, 0) for k in ("in_both", "other_path", "reversed", "missing"))


def summary(out: Path) -> str:
    """The one line a finished run prints, so that a reader sees it worked and where the report is; read from
    ``report.json``. For example: ``wrote run/report.md: 6 arcs compared (2 in both, 1 by another path, 3 missing,
    1 added), 5 questions (1 failed)``. A question failed when either model gave an error for it."""
    report = json.loads((out / "report.json").read_text(encoding="utf-8"))
    c = report.get("structure", {}).get("counts", {})
    arcs = _original_arcs(c)
    parts = [f"{c.get('in_both', 0)} in both", f"{c.get('other_path', 0)} by another path"]
    if c.get("reversed"):
        parts.append(f"{c['reversed']} reversed")
    parts += [f"{c.get('missing', 0)} missing", f"{c.get('added', 0)} added"]
    line = f"wrote {out / 'report.md'}: {arcs} arcs compared ({', '.join(parts)})"
    queries = report.get("queries") or {}
    if queries:
        failed = sum(1 for q in queries.values() if "error" in q.get("original", {}) or "error" in q.get("learned", {}))
        line += f", {len(queries)} questions ({failed} failed)"
    return line


def classpath_label(classpath: str | None) -> str:
    """What ran the Java steps, for cost.json: the bridge jar's file name, or ``classpath`` (no path is recorded)."""
    cp = classpath or os.environ.get(mtheory.CLASSPATH_ENV)
    if cp and cp.endswith(".jar") and os.pathsep not in cp:
        return Path(cp).name
    return "classpath" if cp else "bridge jar (cache)"
