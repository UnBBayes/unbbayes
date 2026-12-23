"""The runs of the learn-back demonstration (#2567, evaluation plan 2.6), against its run record.

The run record (``docs/l-back/run-record.md``) fixes the models, populations, sizes, seeds, the learner and the
measures before any learner runs. This module runs one world of it through the cycle of ``mebn-learning e2e``
(``docs/e2e.md``), with two differences that the record asks for:

- **the learner is the frozen one**, A0 of the first run freeze of the generated-data part
  (``c34e46425635ed5321d8b09e946bdc58cc632d2a``), unchanged. It runs from a checkout of that commit (``--frozen``),
  in a child process, so nothing of this package's own learner is mixed in. Primary settings: the frozen ``learn``
  command with its defaults (paths of at most two steps, at most two parents). Secondary: G-large's limits (paths of
  at most three steps, at most three parents) through the frozen ``learn_theory``; the frozen learner has no greedy
  search, so those limits are searched in full.
- **the template order** given to the learner is the record's (``lback.template_order``), written into the
  imported data folder's ``schema.json`` before learning, in the learner's ``Table.Column`` names.

Everything else (the sampler, ``import``, ``export``, ``compare``) is this package's, at the commit that runs it.
Nothing here changes a frozen command, and no frozen command imports this module.
"""

from __future__ import annotations

import json
import subprocess
import sys
from dataclasses import dataclass
from pathlib import Path

from . import e2e, lback, mtheory

FROZEN_COMMIT = "c34e46425635ed5321d8b09e946bdc58cc632d2a"
#: The two learner settings of the record (section 3): the primary runs' and G-large's limits.
SETTINGS = {"A0": {"max_len": 2, "max_parents": 2}, "G-large": {"max_len": 3, "max_parents": 3}}

# Runs in the child process, with only the frozen checkout's package on the path. Its argv: the data folder, the output
# folder, max_len, max_parents. It writes theory.json and report.md as the frozen ``learn`` command does.
_FROZEN_LEARN = """
import json, sys
from pathlib import Path
src, data, out, max_len, max_parents = sys.argv[1], Path(sys.argv[2]), Path(sys.argv[3]), int(sys.argv[4]), int(sys.argv[5])
sys.path.insert(0, src)
import mebn_learning
assert Path(mebn_learning.__file__).resolve().is_relative_to(Path(src).resolve()), mebn_learning.__file__
from mebn_learning.dataio import read_dataset
from mebn_learning.learn import learn_theory
from mebn_learning.report import render_report
schema, order, skel, values = read_dataset(data)
theory = learn_theory(schema, order, skel, values, max_len=max_len, max_parents=max_parents)
out.mkdir(parents=True, exist_ok=True)
(out / "theory.json").write_text(json.dumps(theory, indent=2) + "\\n")
(out / "report.md").write_text(render_report(theory))
"""


def environment(python: str = sys.executable) -> dict:
    """What the frozen learner ran on, recorded beside its commit (the Uber TL's note on #2747): the interpreter that
    ran it (its version and platform) and the sha256 of this package's ``uv.lock`` (``None`` outside a checkout)."""
    import hashlib

    version = subprocess.run(
        [python, "-I", "-c", "import platform, sys; print(sys.version.split()[0], platform.platform())"],
        capture_output=True,
        text=True,
        check=False,
    ).stdout.strip()
    lock = Path(__file__).resolve().parents[2] / "uv.lock"
    return {
        "interpreter": version or None,
        "uv_lock_sha256": hashlib.sha256(lock.read_bytes()).hexdigest() if lock.is_file() else None,
    }


class FrozenCheckoutError(ValueError):
    """The ``--frozen`` folder is not a checkout of the frozen learner's commit."""


def frozen_source(checkout: Path) -> Path:
    """The frozen learner's package source in ``checkout``, after checking that its HEAD is :data:`FROZEN_COMMIT` and
    that the package's files are unchanged there (``git status`` on that folder is clean)."""
    checkout = Path(checkout)

    def git(*args: str) -> str:
        return subprocess.run(
            ["git", "-C", str(checkout), *args], capture_output=True, text=True, check=True
        ).stdout.strip()

    try:
        head = git("rev-parse", "HEAD")
        dirty = git("status", "--porcelain", "--", "python/mebn-learning/src")
    except (OSError, subprocess.CalledProcessError) as e:
        raise FrozenCheckoutError(f"{checkout}: not a git checkout ({e})") from None
    if head != FROZEN_COMMIT:
        raise FrozenCheckoutError(f"{checkout}: HEAD is {head}, not the frozen learner {FROZEN_COMMIT}")
    if dirty:
        raise FrozenCheckoutError(f"{checkout}: the frozen package has local changes:\n{dirty}")
    return checkout / "python" / "mebn-learning" / "src"


def set_template_order(data: Path, order: list[str]) -> tuple[list[str], list[str]]:
    """Write the record's template order into the imported folder's ``schema.json``, in its ``Table.Column`` names.

    ``order`` names the MTheory's residents. Each maps to the one template whose column has its name; a resident that
    was not imported (no sampled value) is skipped. The learner needs every template in its order, and ``import`` also
    makes templates of variables outside the reference inside the language: a relation the population gives as an
    attribute column (``isProcurementFinished``) or a variable none of whose arcs the language states
    (``Person_Person.isRelated``). Those go **first, by name**, so that none of them can have a parent: the record
    does not place them (a choice of this run, reported with it). Returns ``(order, unnamed)``."""
    path = data / "schema.json"
    schema = json.loads(path.read_text(encoding="utf-8"))
    by_resident: dict[str, str] = {}
    for name in schema["order"]:
        resident = name.split(".", 1)[1]
        if resident in by_resident:
            raise ValueError(f"two templates for the resident {resident}: {by_resident[resident]}, {name}")
        by_resident[resident] = name
    named = [by_resident[r] for r in order if r in by_resident]
    unnamed = sorted(set(schema["order"]) - set(named))
    schema["order"] = unnamed + named
    path.write_text(json.dumps(schema, indent=2) + "\n", encoding="utf-8")
    return schema["order"], unnamed


@dataclass(frozen=True)
class World:
    """One world of the record: a model, a scale, an item, whether it is the smoke run, and the setting."""

    model: lback.Model
    scale: int
    item: int
    smoke: bool = False
    setting: str = "A0"

    @property
    def tag(self) -> str:
        return f"{self.model.id}-x{self.scale}{'-smoke' if self.smoke else ''}-{self.item}-{self.setting}"

    def seed(self, role: str) -> int:
        return lback.seed(self.model.id, self.scale, role, self.item, self.smoke)

    def population(self, role: str) -> dict:
        return lback.population(self.model, self.scale, self.seed(role))


def run_world(
    world: World,
    examples: Path,
    frozen: Path,
    out: Path,
    classpath: str | None = None,
    java: str | None = None,
    python: str = sys.executable,
) -> Path:
    """Run one world into ``out``: the training world through the cycle, and the test world sampled beside it.

    ``out/train`` is an ``e2e`` run folder (``docs/e2e.md``) whose learner is the frozen one; ``out/test/data`` holds
    the test world's tables. Part (c) of the comparison (marginal questions) is left out: decision quality replaces
    it. Returns ``out``. Raises ``e2e.StepError`` naming the step that failed.
    """
    src = frozen_source(frozen)
    out = Path(out)
    if out.exists() and any(out.iterdir()):
        raise e2e.InputError(f"{out} is not empty: a run never overwrites another")
    runner = e2e.java_runner(classpath, java)
    mfile = examples / world.model.mtheory
    pops = {}
    for role in lback.ROLES:
        pops[role] = out / f"{role}.population.json"
        pops[role].parent.mkdir(parents=True, exist_ok=True)
        pops[role].write_bytes(lback.canonical(world.population(role)))

    train = out / "train"
    (train / "learned").mkdir(parents=True)
    costs = e2e._Costs()
    original = costs.timed("copy", e2e.copy_original, mfile, train)
    for role, folder in (("train", train), ("test", out / "test")):
        args = [str(original), str(pops[role].resolve()), str(world.seed(role)), str(e2e.WORLDS), str(folder / "data")]
        costs.timed(f"sample-{role}", e2e._java_step, runner, "sample", args, e2e.SAMPLE_CLASS, folder)
        sampler = folder / "data" / "cost.json"
        if sampler.is_file():
            costs.steps[f"sample-{role}"]["sampler"] = json.loads(sampler.read_text(encoding="utf-8"))
            sampler.unlink()

    from .importer import import_database

    learned = train / "learned"
    try:
        costs.timed("import", import_database, train / "data", learned / "data")
    except ValueError as e:
        raise e2e.StepError(f"step 'import' failed: {e}") from None
    order, unnamed = set_template_order(learned / "data", lback.template_order(world.model, examples))
    limits = SETTINGS[world.setting]
    log = train / "logs" / "learn.log"
    log.parent.mkdir(parents=True, exist_ok=True)

    def learn() -> None:
        cmd = [python, "-I", "-c", _FROZEN_LEARN, str(src), str(learned / "data"), str(learned)]
        cmd += [str(limits["max_len"]), str(limits["max_parents"])]
        with open(log, "w", encoding="utf-8") as fh:
            code = subprocess.run(cmd, stdout=fh, stderr=subprocess.STDOUT, check=False).returncode
        if code != 0:
            raise e2e.StepError(f"step 'learn' (frozen learner) failed (exit {code}); its log is {log}")

    costs.timed("learn", learn)
    export_args = mtheory.export_args(
        learned / "theory.json", learned / "learned.ubf", None, learned / "export-report.json", None
    )
    costs.timed("export", e2e._java_step, runner, "export", export_args, mtheory.MAIN_CLASS, train)
    pop = json.loads(pops["train"].read_text(encoding="utf-8"))
    mapping = e2e.build_mapping(train, pop)
    e2e._write_json(train / "mapping.json", mapping)
    e2e._write_json(train / "queries.json", {"queries": []})
    options = e2e.LearnOptions(max_parents=limits["max_parents"], aggregators=("VALUE", "ANY", "MODE"))
    record = e2e.build_run_record(mfile, pops["train"], world.seed("train"), train, options, 0)
    record["learner"] = {
        "commit": FROZEN_COMMIT,
        "setting": world.setting,
        **limits,
        "aggregators": ["VALUE", "ANY", "MODE"],
        "template_order": order,
        "templates_outside_the_order": unnamed,
        **environment(python),
    }
    record["lback"] = {
        "model": world.model.id,
        "scale": world.scale,
        "item": world.item,
        "counted": not world.smoke,
        "seeds": {role: world.seed(role) for role in lback.ROLES},
    }
    e2e._write_json(train / "run.json", record)

    from . import compare

    code = compare.report(train, classpath, java, queries_off=True)
    if code != e2e.EXIT_OK:
        raise e2e.StepError(f"step 'compare' failed (exit {code})")
    e2e._write_json(out / "cost.json", {"steps": costs.steps, "java_side": e2e.classpath_label(classpath)})
    return out


# --- the decision queries, fixed before learning -------------------------------------------------------------------


def fixed_queries(
    model: lback.Model, examples: Path, work: Path, classpath: str | None = None, java: str | None = None
) -> dict:
    """The decision queries of a model (plan section 4, record sections 6 and 7), fixed before any learner runs.

    Mechanical: one per variable of the reference inside the language with a stated parent or child; its state is the
    rarest that occurs in the largest training world, which is the first listed of the largest scale (item 0). This
    samples that world (no learner) and reads its counts. Listed: the record's (``lback_dq.LISTED``)."""
    from . import compare, usefulness
    from .lback_dq import LISTED, read_world

    scale = max(model.scales)
    world = World(model, scale, 0)
    pop_file = work / "population.json"
    work.mkdir(parents=True, exist_ok=True)
    pop = world.population("train")
    pop_file.write_bytes(lback.canonical(pop))
    runner = e2e.java_runner(classpath, java)
    original = e2e.copy_original(examples / model.mtheory, work)
    args = [str(original), str(pop_file.resolve()), str(world.seed("train")), str(e2e.WORLDS), str(work / "data")]
    e2e._java_step(runner, "sample", args, e2e.SAMPLE_CLASS, work)
    tw = read_world(work / "data", pop)
    states = json.loads((work / "data" / "states.json").read_text(encoding="utf-8"))
    counts = {r: dict(__import__("collections").Counter(v.values())) for r, v in tw.values.items()}
    reference, _n, _why = compare.coverage_reference((examples / model.mtheory).with_suffix(".owl"))
    order = lback.template_order(model, examples)
    schema = [(r, states[r]) for r in order if r in states]
    size = sum(len(v) for v in pop["entities"].values())
    mech = usefulness.mechanical_queries(
        reference, schema, [usefulness.TrainingWorld(size, world.seed("train"), counts)]
    )
    listed = [usefulness.DecisionQuery(t, s, tuple(k), "listed") for t, s, k in LISTED.get(model.id, [])]
    return {
        "model": model.id,
        "read_from": {
            "data_set": lback.data_set_name(model.id, scale, "train"),
            "item": 0,
            "seed": world.seed("train"),
        },
        "queries": [
            {
                "target": q.target,
                "state": q.state,
                "known": None if q.known is None else list(q.known),
                "origin": q.origin,
            }
            for q in mech + listed
        ],
    }


def queries_of(fixed: dict):
    from .usefulness import DecisionQuery

    return [
        DecisionQuery(q["target"], q["state"], None if q["known"] is None else tuple(q["known"]), q["origin"])
        for q in fixed["queries"]
    ]


# --- the measures of one world ----------------------------------------------------------------------------------------


def arcs_from_outside(train: Path, outside: list[str]) -> list[str]:
    """The learned arcs whose parent is a template outside the record's order (the research lead's ruling: they count
    as extra arcs in repair effort, and are also reported on their own line), as ``child <- parent``."""
    theory = json.loads((train / "learned" / "theory.json").read_text(encoding="utf-8"))
    out = []
    for child, fam in sorted(theory.get("families", {}).items()):
        for f in fam.get("map", {}).get("features", []):
            if f.get("attr") in outside:
                out.append(f"{child} <- {f['attr']}")
    return out


def measure_world(out: Path, fixed: dict, classpath: str | None = None, java: str | None = None, extra=None) -> dict:
    """Repair effort (from the comparison report) and decision quality on the test world; writes ``out/measures.json``.

    ``extra`` maps more systems' names to ``fn(train, test_data, work, seed, population) -> fn(query, targets)`` (the
    gradient-boosting baseline when it exists). ``ONE`` is always run."""
    from dataclasses import asdict

    from . import lback_dq

    train = out / "train"
    record = json.loads((train / "run.json").read_text(encoding="utf-8"))
    rep = json.loads((train / "report.json").read_text(encoding="utf-8"))
    pop = json.loads((out / "test.population.json").read_text(encoding="utf-8"))
    seed = record["lback"]["seeds"]["test"]
    systems = {"ONE": lback_dq.one_system(train, out / "test" / "data", out / "one", seed, pop)}
    for name, make in (extra or {}).items():
        systems[name] = make(train, out / "test" / "data", out / name, seed, pop)
    rows = lback_dq.evaluate(
        train, out / "test" / "data", pop, queries_of(fixed), lback_dq.engine_runner(classpath, java), seed, systems
    )
    result = {
        "world": record["lback"],
        "learner": record["learner"],
        "repair_effort": rep["structure"].get("repair_effort"),
        "arcs_from_outside_the_order": arcs_from_outside(
            train, record["learner"].get("templates_outside_the_order", [])
        ),
        "one_slots": getattr(systems["ONE"], "slots", {}),
        "decision_quality": [
            {
                "query": asdict(r.query),
                "n_instances": r.n_instances,
                "mode_family": r.mode_family,
                "findings_left_out": r.findings_left_out,
                "log_loss_detail": r.log_loss_detail,
                "notes": r.notes,
                "result": None if r.result is None else asdict(r.result),
            }
            for r in rows
        ],
    }
    e2e._write_json(out / "measures.json", json.loads(json.dumps(result, default=str)))
    return result


# --- running a model, and the report ---------------------------------------------------------------------------------


def run_model(
    model: lback.Model,
    scale: int,
    smoke: bool,
    setting: str,
    examples: Path,
    frozen: Path,
    out: Path,
    classpath: str | None = None,
    java: str | None = None,
    extra=None,
) -> list[Path]:
    """Every world of one model, scale and setting (the smoke run: its one world), with its measures. A world whose
    ``measures.json`` exists is skipped, so an interrupted run resumes."""
    qfile = out / "queries" / f"{model.id}.json"
    if not qfile.is_file():
        fixed = fixed_queries(model, examples, out / "queries" / f"{model.id}-sample", classpath, java)
        qfile.parent.mkdir(parents=True, exist_ok=True)
        e2e._write_json(qfile, fixed)
    fixed = json.loads(qfile.read_text(encoding="utf-8"))
    items = lback.SMOKE_ITEMS if smoke else lback.ITEMS
    done = []
    for item in range(items):
        w = World(model, scale, item, smoke, setting)
        folder = out / "worlds" / w.tag
        if (folder / "measures.json").is_file():
            done.append(folder)
            continue
        if folder.exists():
            import shutil

            shutil.rmtree(folder)  # an interrupted world starts again from nothing
        run_world(w, examples, frozen, folder, classpath, java)
        measure_world(folder, fixed, classpath, java, extra)
        done.append(folder)
    return done


def _mean(xs):
    xs = [x for x in xs if x is not None]
    return None if not xs else sum(xs) / len(xs)


def _f(x, nd=3):
    return "-" if x is None else ("inf" if x == float("inf") else f"{x:.{nd}f}")


def render_report(out: Path) -> str:
    """The run's report: every number labelled *learn-back (demonstration)*; smoke worlds apart and not counted; the
    number of target instances beside every decision-quality number; MODE families apart from exact ones; the listed
    Vehicle Identification query (ours) apart."""
    worlds = [json.loads(p.read_text(encoding="utf-8")) for p in sorted((out / "worlds").glob("*/measures.json"))]
    lines = [
        "# Learn-back (demonstration): results",
        "",
        "**Learn-back (demonstration).** Development data, not confirmation; never pooled with other sets.  Run record: `docs/l-back/run-record.md`.",
        "",
        (
            "The gradient-boosting baseline is not in these tables: it is computed later on the same stored worlds (the"
            " research lead's ruling of 2026-12-23). G-large is G-large's limits, searched in full; the frozen learner has no"
            " greedy search, so its result is at least as good by the score, and nothing is claimed about accuracy."
        ),
        "",
    ]
    envs = sorted(
        {
            (w["learner"].get("commit"), w["learner"].get("interpreter"), w["learner"].get("uv_lock_sha256"))
            for w in worlds
        }
    )
    for commit, interpreter, lock in envs:
        lines += [f"Learner `{commit}`; interpreter {interpreter}; `uv.lock` sha256 `{lock}`.", ""]
    groups: dict[tuple, list] = {}
    for w in worlds:
        key = (w["world"]["model"], w["learner"]["setting"], w["world"]["counted"], w["world"]["scale"])
        groups.setdefault(key, []).append(w)
    for (model, setting, counted, scale), ws in sorted(
        groups.items(), key=lambda kv: (kv[0][0], kv[0][1], not kv[0][2], kv[0][3])
    ):
        tag = "" if counted else " (smoke, not counted)"
        lines += [f"## {model}, x{scale}, {setting}{tag}", "", f"{len(ws)} world(s).", ""]
        lines += ["| item | repair distance | reference size | effort saved |", "|---|---|---|---|"]
        for w in sorted(ws, key=lambda w: w["world"]["item"]):
            e = w["repair_effort"] or {}
            lines.append(
                f"| {w['world']['item']} | {e.get('distance')} | {e.get('reference_size')} | {_f(e.get('effort_saved'))} |"
            )
        outside = sorted({t for w in ws for t in w["learner"].get("templates_outside_the_order", [])})
        if outside:
            lines += ["", f"Templates outside the record's order (placed first, no parents): {', '.join(outside)}."]
            for w in sorted(ws, key=lambda w: w["world"]["item"]):
                arcs = w.get("arcs_from_outside_the_order", [])
                lines.append(
                    f"- item {w['world']['item']}: arcs drawn from them (extra arcs in the repair distance): "
                    + (", ".join(arcs) if arcs else "none")
                )
        lines += ["", "Decision quality, mean over the worlds (lift over the worlds where the query gives one):", ""]
        sysnames = sorted({s for w in ws for d in w["decision_quality"] if d["result"] for s in d["result"]["systems"]})
        head = (
            "| query | origin | family | instances | no lift | "
            + " | ".join(f"{s}: precision / lift / log-loss" for s in sysnames)
            + " |"
        )
        lines += [head, "|" + "---|" * (5 + len(sysnames))]
        by_q: dict[tuple, list] = {}
        for w in ws:
            for d in w["decision_quality"]:
                q = d["query"]
                by_q.setdefault((q["origin"], q["target"], q["state"]), []).append(d)

        def fam(ds):
            m = sum(1 for d in ds if d["mode_family"])
            return "exact" if m == 0 else ("MODE" if m == len(ds) else f"MODE in {m} of {len(ds)}")

        for (origin, target, state), ds in sorted(by_q.items(), key=lambda kv: (fam(kv[1]) != "exact", kv[0])):
            res = [d["result"] for d in ds if d["result"]]
            n = sorted({d["n_instances"] for d in ds})
            nolift = sum(1 for r in res if r["no_lift"])
            cells = []
            for s in sysnames:
                sc = [r["systems"][s] for r in res if s in r["systems"]]
                cells.append(
                    " / ".join(_f(_mean([x[k] for x in sc])) for k in ("precision", "lift_recovered", "log_loss"))
                )
            label = origin + (" (ours, kept apart)" if origin == "listed" and model == "vehicle-identification" else "")
            lines.append(
                f"| {target} = {state} | {label} | {fam(ds)} | {', '.join(map(str, n))} | {nolift} of {len(res)} | "
                + " | ".join(cells)
                + " |"
            )
        lines += [
            "",
            (
                "Log-loss is not clipped. Per query and system, over the worlds: the instances whose log-loss is infinite,"
                " and the mean over the finite ones (labelled finite). Findings left out: known values in a state the"
                " training world never drew, which the learned model could not be given; the reference got every finding."
            ),
            "",
            "| query | origin | findings left out (learned) | "
            + " | ".join(f"{s}: infinite rows / finite mean" for s in sysnames)
            + " |",
            "|" + "---|" * (3 + len(sysnames)),
        ]
        for (origin, target, state), ds in sorted(by_q.items()):
            cells = []
            for s in sysnames:
                det = [d.get("log_loss_detail", {}).get(s) for d in ds]
                det = [x for x in det if x]
                inf_rows = sum(x["infinite_rows"] for x in det)
                cells.append(f"{inf_rows} / {_f(_mean([x['finite_mean'] for x in det]))} (finite)")
            left = sum(d.get("findings_left_out", 0) for d in ds)
            lines.append(f"| {target} = {state} | {origin} | {left} | " + " | ".join(cells) + " |")
        notes = sorted({f"{d['query']['target']}: {x}" for w in ws for d in w["decision_quality"] for x in d["notes"]})
        if notes:
            lines += ["", "Notes:", ""] + [f"- {x}" for x in notes[:20]]
        lines.append("")
    return "\n".join(lines) + "\n"


def main(argv: list[str] | None = None) -> int:
    import argparse

    p = argparse.ArgumentParser(prog="python -m mebn_learning.lback_run", description=__doc__.split("\n")[0])
    sub = p.add_subparsers(dest="command", required=True)
    r = sub.add_parser("run", help="run every world of one model, scale and setting, with its measures")
    r.add_argument("--model", required=True, choices=[m.id for m in lback.MODELS])
    g = r.add_mutually_exclusive_group(required=True)
    g.add_argument("--scale", type=int)
    g.add_argument("--smoke", action="store_true", help="the smoke run (scale 1, not counted)")
    r.add_argument("--setting", default="A0", choices=sorted(SETTINGS))
    r.add_argument("--examples", type=Path, required=True, help="the examples/mebn folder")
    r.add_argument("--frozen", type=Path, required=True, help=f"a clean checkout of {FROZEN_COMMIT}")
    r.add_argument("--out", type=Path, required=True)
    r.add_argument("--classpath")
    r.add_argument("--java")
    rep = sub.add_parser("report", help="write report.md from the worlds' measures")
    rep.add_argument("out", type=Path)
    a = p.parse_args(argv)
    if a.command == "run":
        model = next(m for m in lback.MODELS if m.id == a.model)
        scale = lback.SMOKE_SCALE if a.smoke else a.scale
        if not a.smoke and scale not in model.scales:
            p.error(f"{model.id} runs at scales {model.scales} (the record), not {scale}")
        done = run_model(model, scale, a.smoke, a.setting, a.examples, a.frozen, a.out, a.classpath, a.java)
        print(f"{len(done)} world(s) of {model.id} x{scale} {a.setting} in {a.out / 'worlds'}")
    else:
        (a.out / "report.md").write_text(render_report(a.out), encoding="utf-8")
        print(f"wrote {a.out / 'report.md'}")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
