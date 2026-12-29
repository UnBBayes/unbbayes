"""The comparison report: a learned MTheory against the original its data were sampled from (#2581).

``mebn-learning compare RUN_DIR`` (or :func:`report`) reads the run folder that the headless pipeline writes (#2580) and
writes ``report.json`` (canonical, deterministic for a seed), ``report.md`` (the same for a person) and ``cost.json``
(times and memory, not deterministic) into it. The schema and the inputs are fixed in ``docs/comparison-report.md``.

Three parts: (a) structure, the learned slots against the original's reference inside the language, with the repair
effort of #1912; (b) parameters, per attribute the distance between the original's conditional distribution of each
sampled ground node (``data/conditionals.jsonl``) and the learned table's row for it; (c) queries, the same questions
asked of both models through the module's ``QueryWorld``, on the sampled world only: a model's own entities and
findings and a ``.plm`` beside it are left out (#2886). One JVM per question and model (#1771).

A development tool: no registered hypothesis is tested with it. New code that no frozen command imports.
"""

from __future__ import annotations

import hashlib
import json
import math
import re
import sys
import tempfile
import time
from collections.abc import Callable, Mapping, Sequence
from dataclasses import dataclass
from pathlib import Path

import numpy as np

from . import usefulness as u
from .progress import run_program

SCHEMA = "mebn-learning/comparison-report/1"
QUERY_WORLD = "unbbayes.learning.mebn.sample.QueryWorld"
P_TOLERANCE = 1e-6  # the sampler writes the engine's float32 tables (docs/comparison-report.md)
DIGITS = 12

EXIT_OK, EXIT_INPUT, EXIT_WRITE = 0, 2, 3


class InputError(Exception):
    """An input of the run folder is missing or unreadable; the message names the file."""


# --- canonical JSON ----------------------------------------------------------------------------------------------


def _canon(x):
    if isinstance(x, float):
        if math.isnan(x) or math.isinf(x):
            return None if math.isnan(x) else ("inf" if x > 0 else "-inf")
        return float(f"{x:.{DIGITS}g}")
    if isinstance(x, dict):
        return {str(k): _canon(v) for k, v in x.items()}
    if isinstance(x, (list, tuple)):
        return [_canon(v) for v in x]
    if isinstance(x, np.generic):
        return _canon(x.item())
    return x


def canonical_json(obj) -> str:
    """Sorted keys, floats rounded to 12 significant digits, UTF-8, newline at the end: the same bytes for the same
    content."""
    return json.dumps(_canon(obj), sort_keys=True, indent=1, ensure_ascii=False) + "\n"


def sha256_file(path: Path) -> str:
    return hashlib.sha256(path.read_bytes()).hexdigest()


def sha256_dir(path: Path) -> str:
    """The sha256 of the sorted ``name sha256`` lines of every file under ``path``."""
    lines = sorted(f"{p.relative_to(path).as_posix()} {sha256_file(p)}" for p in path.rglob("*") if p.is_file())
    return hashlib.sha256(("\n".join(lines) + "\n").encode()).hexdigest()


# --- the run folder ----------------------------------------------------------------------------------------------


def _read_json(path: Path):
    if not path.is_file():
        raise InputError(f"{path}: missing")
    try:
        return json.loads(path.read_text(encoding="utf-8"))
    except (OSError, ValueError) as e:
        raise InputError(f"{path}: unreadable ({e})") from None


@dataclass
class Run:
    folder: Path
    run: dict
    mapping: dict
    learned: dict
    queries: list
    original_theory: dict | None
    conditionals: list[dict]
    links: list | None = None  # the population's relations, for every question (#3015); None in a folder of 0.2.0

    def attr_to_original(self, learned_attr: str) -> str:
        m = self.mapping.get("attributes", {}).get(learned_attr)
        return m["resident"] if m else learned_attr

    def relation_to_original(self, fk: str) -> str:
        m = self.mapping.get("relations", {}).get(fk)
        return m["resident"] if m else fk


def read_run(folder: Path) -> Run:
    folder = Path(folder)
    run = _read_json(folder / "run.json")
    mapping = _read_json(folder / "mapping.json")
    if not isinstance(mapping.get("attributes"), dict):
        # else every arc would count as one that can't be learned (#3024)
        raise InputError(f"{folder / 'mapping.json'}: it has no 'attributes', the columns that the run learned")
    learned = _read_json(folder / "learned" / "theory.json")
    asked = _read_json(folder / "queries.json")
    queries = asked.get("queries", [])
    ot = folder / "original" / "theory.json"
    original_theory = _read_json(ot) if ot.exists() else None
    cpath = folder / "data" / "conditionals.jsonl"
    if not cpath.is_file():
        raise InputError(f"{cpath}: missing")
    conditionals = []
    for n, line in enumerate(cpath.read_text(encoding="utf-8").splitlines(), 1):
        if line.strip():
            try:
                conditionals.append(json.loads(line))
            except ValueError as e:
                raise InputError(f"{cpath}:{n}: unreadable ({e})") from None
    if original_theory is None and not (folder / "original.owl").is_file():
        raise InputError(f"{folder / 'original.owl'}: missing (and no original/theory.json)")
    return Run(folder, run, mapping, learned, queries, original_theory, conditionals, asked.get("links"))


# --- (a) structure -----------------------------------------------------------------------------------------------

_STEP = re.compile(r"([^<>.]+)>|<([^<>.]+)")


def _steps(path: str) -> list[tuple[str, bool]]:
    return [(m.group(1), True) if m.group(1) else (m.group(2), False) for m in _STEP.finditer(path)]


def _path_text(steps: Sequence[tuple[str, bool]]) -> str:
    return "".join(f"{fk}>" if fwd else f"<{fk}" for fk, fwd in steps)


def reverse_path(path: str) -> str:
    """The path walked back: ``f0><f2`` (forwards f0, then backwards f2) reversed is ``f2><f0``."""
    if path.startswith("steps:"):
        return path
    return _path_text([(fk, not fwd) for fk, fwd in reversed(_steps(path))])


def _families(theory: dict) -> dict:
    from .dataio import feature_from_dict, gate_from_dict

    out = {}
    for n, f in theory["families"].items():
        m = f.get("map", f)  # a learned theory keeps them under "map", a planted one (truth.json) flat
        out[n] = ([feature_from_dict(x) for x in m["features"]], gate_from_dict(m["gate"]))
    return out


def learned_theory(run: Run, steps_only: bool) -> u.Theory:
    """The learned slots and gates in the original's names."""
    t = u.theory_from_families(_families(run.learned))
    slots = []
    for s in t.slots:
        steps = _steps(s.path)
        path = (
            f"steps:{len(steps)}"
            if steps_only
            else _path_text([(run.relation_to_original(fk), fwd) for fk, fwd in steps])
        )
        slots.append(u.Slot(run.attr_to_original(s.child), path, run.attr_to_original(s.attr)))
    gates = [
        u.Gate(run.attr_to_original(g.child), "?" if steps_only else g.sub, True if steps_only else g.positive)
        for g in t.gates
    ]
    return u.Theory(slots, gates)


_ARC = re.compile(r"^\s*(\w+)\([^)]*\)\s*<-\s*(\w+)\(")


def coverage_reference(owl: Path) -> tuple[u.Theory, int, dict]:
    """The original's reference inside the language from coverage (plan 2.6): each stated arc a slot whose path is its
    number of steps, each gate a gate on its child; and the arcs the language cannot state, with their reasons."""
    from . import coverage

    return _reference(coverage.analyse_file(owl), owl)


def _reference(c, owl: Path) -> tuple[u.Theory, int, dict]:
    slots = []
    for a in c.stated_arcs:
        m = _ARC.match(a.label)
        if not m:
            raise InputError(f"{owl}: an arc coverage cannot name: {a.label}")
        slots.append(u.Slot(m.group(1), f"steps:{a.steps}", m.group(2)))
    gates = [u.Gate(child.split("(")[0], "?", True) for child, _cond, kind in c.gates if kind == "gate"]
    return u.Theory(slots, gates), c.not_stated, c.not_stated_reasons()


def structure(run: Run) -> dict:
    if run.original_theory is not None:
        route = "theory"
        ref = u.theory_from_families(_families(run.original_theory))
        unstated, reasons, unstated_arcs, not_given = 0, {}, [], []
        learned = learned_theory(run, steps_only=False)
    else:
        route = "coverage"
        from . import coverage

        owl = run.folder / "original.owl"
        columns = {m["resident"] for m in run.mapping.get("attributes", {}).values()}
        not_given = sorted(coverage.analyse_file(owl).relations & columns)
        c = coverage.analyse_file(owl, columns)
        ref, unstated, reasons = _reference(c, owl)
        unstated_arcs = c.not_learnable()
        learned = learned_theory(run, steps_only=True)

    both = ref.slots & learned.slots
    ref_left, learned_left = set(ref.slots - learned.slots), set(learned.slots - ref.slots)
    rows = [{"child": s.child, "parent": s.attr, "path": s.path, "status": "in_both"} for s in both]
    for r in sorted(ref_left, key=_slot_order):  # reversed: the child and the parent swapped, the path walked back
        rev = u.Slot(r.attr, reverse_path(r.path), r.child)
        if rev in learned_left:
            ref_left.discard(r)
            learned_left.discard(rev)
            rows.append({"child": r.child, "parent": r.attr, "path": r.path, "status": "reversed"})
    for r in sorted(ref_left, key=_slot_order):  # another path: same child and parent
        other = sorted((s for s in learned_left if (s.child, s.attr) == (r.child, r.attr)), key=_slot_order)
        if other:
            ref_left.discard(r)
            learned_left.discard(other[0])
            rows.append(
                {
                    "child": r.child,
                    "parent": r.attr,
                    "path": r.path,
                    "learned_path": other[0].path,
                    "status": "other_path",
                }
            )
    rows += [{"child": s.child, "parent": s.attr, "path": s.path, "status": "missing"} for s in ref_left]
    rows += [{"child": s.child, "parent": s.attr, "path": s.path, "status": "added"} for s in learned_left]
    rows.sort(key=lambda r: (r["child"], r["parent"], r["path"], r["status"]))

    effort = u.repair_effort(learned, ref, unstated)
    ref_nodes = {s.child for s in ref.slots} | {s.attr for s in ref.slots} | _resident_names(run, original=True)
    learned_nodes = {run.attr_to_original(a) for a in run.learned["families"]}
    return {
        "reference": route,
        "nodes": {
            "in_both": sorted(ref_nodes & learned_nodes),
            "only_in_original": sorted(ref_nodes - learned_nodes),
            "only_in_learned": sorted(learned_nodes - ref_nodes),
        },
        "arcs": rows,
        "counts": {
            k: sum(1 for r in rows if r["status"] == k)
            for k in ("in_both", "missing", "added", "reversed", "other_path")
        },
        "gates": {
            "in_both": sorted(g.child for g in ref.gates & learned.gates),
            "missing": sorted(g.child for g in ref.gates - learned.gates),
            "added": sorted(g.child for g in learned.gates - ref.gates),
        },
        "repair_effort": {
            "distance": effort.distance,
            "slot_distance": effort.slot_distance,
            "gate_distance": effort.gate_distance,
            "reference_size": effort.reference_size,
            "effort_saved": effort.effort_saved,
            "unstated_arcs": effort.unstated_arcs,
        },
        "unstated_reasons": reasons,
        "unstated_arcs": unstated_arcs,
        "not_given": not_given,
    }


def _slot_order(s: u.Slot):
    return (s.child, s.attr, s.path)


def _resident_names(run: Run, original: bool) -> set[str]:
    if original and run.original_theory is not None:
        return set(run.original_theory["families"])
    return set()


# --- (b) parameters ----------------------------------------------------------------------------------------------


def learned_rows(run: Run) -> dict[str, np.ndarray]:
    """Per learned attribute, the learned table's row of every entity, on the data ``learn`` read (``learned/data``),
    as the round trip computes them (``roundtrip.expected_rows``)."""
    from .dataio import read_dataset
    from .roundtrip import expected_rows

    folder = run.folder / "learned" / "data"
    if not (folder / "schema.json").is_file():
        raise InputError(f"{folder / 'schema.json'}: missing")
    try:
        schema, _order, skel, values = read_dataset(folder)
    except ValueError as e:
        raise InputError(str(e)) from None
    return {attr: expected_rows(schema, skel, values, run.learned, attr) for attr in run.learned["families"]}


def parameters(run: Run, export_report: Mapping | None = None) -> dict:
    rows = learned_rows(run)
    inverse = {m["resident"]: (k, m) for k, m in run.mapping.get("attributes", {}).items()}
    entities = run.mapping.get("entities", {})
    fidelity = (export_report or {}).get("families", {})
    acc: dict[str, dict] = {}
    for c in run.conditionals:
        resident = c["resident"]
        learned_attr, m = inverse.get(resident, (resident, None))
        if learned_attr not in rows:
            acc.setdefault(resident, {"no_learned_node": True})
            continue
        if len(c["arguments"]) != 1:
            acc.setdefault(resident, {}).setdefault("skipped_multi_argument", 0)
            acc[resident]["skipped_multi_argument"] += 1
            continue
        ent = entities.get(c["arguments"][0])
        if ent is None:
            raise InputError(f"mapping.json: no entity {c['arguments'][0]!r} (needed by data/conditionals.jsonl)")
        row = rows[learned_attr][int(ent[1])]
        p = np.asarray(c["p"], dtype=float)
        if abs(p.sum() - 1.0) > P_TOLERANCE * len(p):
            raise InputError(f"data/conditionals.jsonl: p of {resident}{c['arguments']} sums to {p.sum()}")
        q = _in_original_order(row, m)
        tv = 0.5 * float(np.abs(p - q).sum())
        with np.errstate(divide="ignore", invalid="ignore"):
            terms = np.where(p > 0, p * (np.log(p) - np.log(q)), 0.0)
        kl = float(terms.sum())
        a = acc.setdefault(resident, {"tv": [], "kl": [], "kl_infinite": 0})
        a.setdefault("tv", []).append(tv if tv > P_TOLERANCE else 0.0)
        if math.isinf(kl):
            a["kl_infinite"] = a.get("kl_infinite", 0) + 1
        else:
            a.setdefault("kl", []).append(max(kl, 0.0))
    out = {}
    for resident in sorted(acc):
        a = acc[resident]
        if a.get("no_learned_node"):
            out[resident] = {"ground_nodes": 0, "no_learned_node": True}
            continue
        tv, kl = a.get("tv", []), a.get("kl", [])
        learned_attr = inverse.get(resident, (resident, None))[0]
        row = {
            "ground_nodes": len(tv),
            "tv_mean": float(np.mean(tv)) if tv else None,
            "tv_max": float(np.max(tv)) if tv else None,
            "kl_mean": float(np.mean(kl)) if kl else None,
            "kl_infinite": a.get("kl_infinite", 0),
        }
        if a.get("skipped_multi_argument"):
            row["skipped_multi_argument"] = a["skipped_multi_argument"]
        f = fidelity.get(learned_attr, {}).get("fidelity")
        if f is not None and f != "exact":
            row["export_fidelity"] = f
        out[resident] = row
    return out


def _in_original_order(row: np.ndarray, m: Mapping | None) -> np.ndarray:
    if not m or "states" not in m or "original_states" not in m:
        return np.asarray(row, dtype=float)
    index = {name: int(k) for k, name in m["states"].items()}
    # A state the sample never drew is not a learned state (import keeps only the states that occur): the learned
    # model gives it probability 0, so a p > 0 there counts under kl_infinite (#2580).
    return np.asarray([row[index[s]] if s in index else 0.0 for s in m["original_states"]], dtype=float)


# --- (c) queries -------------------------------------------------------------------------------------------------

Runner = Callable[[Path, dict], dict]


def headless_runner(
    classpath: str | None = None,
    java: str | None = None,
    max_cells: int | None = None,
    timeout_ms: int | None = None,
    costs: list | None = None,
) -> Runner:
    """One ``QueryWorld`` call in its own JVM: ``HeadlessMebnCli``'s call in, the result's JSON out (#1771).

    The model answers on the call's world only: ``QueryWorld`` removes the entities and findings its file carries, as the
    sampler does, and a ``.plm`` beside the model is not read. The data were not sampled from those facts, and the
    learned model does not have them (#2886).

    Every answer is checked in logarithms (#3015): one that can't be checked is an error with the reason.

    The class path is found as ``export`` finds it (``--classpath``, ``$MEBN_LEARNING_CLASSPATH``, the bridge jar); a
    missing Java side raises ``mtheory.JavaSideError`` before any call."""
    from . import mtheory

    mtheory.java_command([], classpath, java, main_class=QUERY_WORLD)  # fail now, not once per question

    def run(model: Path, call: dict) -> dict:
        with tempfile.TemporaryDirectory() as tmp:
            f = Path(tmp) / "call.json"
            f.write_text(json.dumps({**call, "checked": True}), encoding="utf-8")
            args = [str(model), str(f)]
            if max_cells is not None:
                args += ["--max-cells", str(max_cells)]
            if timeout_ms is not None:
                args += ["--timeout-ms", str(timeout_ms)]
            cmd = mtheory.java_command(args, classpath, java, main_class=QUERY_WORLD)
            t0 = time.perf_counter()
            p = run_program(cmd, capture_output=True, text=True)  # a failed call is a row, not a crash
            if costs is not None:
                costs.append({"model": model.name, "seconds": time.perf_counter() - t0, "exit": p.returncode})
        out = p.stdout.strip()
        if not out:
            tail = (p.stderr.strip().splitlines() or [f"exit {p.returncode}"])[-1]
            return {"error": {"code": "NO_OUTPUT", "message": tail}}
        try:
            result = json.loads(out.splitlines()[-1])
        except ValueError:
            return {"error": {"code": "BAD_OUTPUT", "message": out[-200:]}}
        if "error" not in result and any("doubleMarginals" not in a for a in result["answers"]):
            # it doesn't know "checked" and ignored it. Not in TOO_LARGE: the question's size has nothing to do with it
            return {"error": {"code": "OLD_JAVA_SIDE", "message": f"no answer: {mtheory.OLD_JAVA_SIDE}"}}
        return result

    return run


def _learned_call(run: Run, q: dict) -> dict:
    """The question in the learned model's names (entity types, residents, states), as the exported MTheory writes them.

    The learner's names (``Table.Column``) are written as identifiers in the UBF (``mtheory.identifier``, #2700); QueryWorld
    reads the UBF, so the names it gets are the identifiers.
    """
    from . import mtheory

    attr_of = {m["resident"]: k for k, m in run.mapping.get("attributes", {}).items()}
    type_of = {v: k for k, v in run.mapping.get("entity_types", {}).items()}

    def learned(n):
        return attr_of.get(n, n)

    def node(n):
        return mtheory.identifier(learned(n))

    def state(n, s):
        m = run.mapping.get("attributes", {}).get(learned(n))
        if not m or "states" not in m:
            return s
        back = {name: k for k, name in m["states"].items()}
        return back.get(s, s)

    return {
        "entities": {mtheory.identifier(type_of.get(t, t)): v for t, v in q.get("entities", {}).items()},
        "findings": [
            {"node": node(f["node"]), "arguments": f["arguments"], "state": state(f["node"], f["state"])}
            for f in q.get("findings", [])
        ],
        "queries": [{"node": node(q["question"]["node"]), "arguments": q["question"]["arguments"]}],
    }


class _Linked:
    """Part (c)'s questions for the learned model with the links of the sampled tables, on the rows near the asked one
    (#3015). The learned model has more entities than the original (the rows of a link table), so its rows and links come
    from ``learned/data``, the tables it was learned from."""

    def __init__(self, run: Run):
        from . import near
        from .dataio import read_dataset

        folder = run.folder / "learned" / "data"
        try:
            schema, _order, skel, _values = read_dataset(folder)
        except (OSError, ValueError) as e:
            raise InputError(f"{folder}: {e}") from None
        self.near = near.Near(schema, skel, run.learned)
        self.attr_of = {m["resident"]: k for k, m in run.mapping["attributes"].items()}
        self.states = {a: {s: int(k) for k, s in m["states"].items()} for a, m in run.mapping["attributes"].items()}
        self.rows = {e: (t, int(i)) for e, (t, i) in run.mapping["entities"].items()}
        self.names = {row: e for e, row in self.rows.items()}

    def _node(self, x: Mapping):
        """The learned value that a finding or question in the original's names is about."""
        attr = self.attr_of.get(x["node"])
        if attr is None:
            raise ValueError(f"the learned model has no {x['node']}")
        row = self.rows.get(x["arguments"][0]) if len(x["arguments"]) == 1 else None
        if row is None or row[0] != self.near.type_of[attr]:
            raise ValueError(f"the learned model has no row for {x['node']}({', '.join(x['arguments'])})")
        return attr, row[1]

    def ask(self, q: dict, runner: Runner, model: Path) -> dict:
        try:
            known = {}
            for f in q.get("findings", []):
                attr, i = self._node(f)
                if f["state"] not in self.states[attr]:
                    raise ValueError(f"{f['node']} was never {f['state']} in the sampled tables")
                known[attr, i] = self.states[attr][f["state"]]
            question = self.near.question(self._node(q["question"]), known)
        except ValueError as e:
            return {"error": {"code": "NOT_IN_LEARNED_MODEL", "message": str(e)}}
        call = self.near.call(question, lambda t, i: self.names.get((t, i)) or self.near.name(t, i))
        answer = _answer(runner(model, call))
        # nothing is ever left out here: these answers are compared. Too large is an error that names the link
        link = self.near.largest_link(question)
        if link and answer.get("error", {}).get("code") in TOO_LARGE:
            answer["error"]["message"] += f". The largest link: {link}"
        return answer


# the engine's codes for a question that didn't fit, or that it couldn't build: the message then also names the largest link.
# Nothing is asked again with fewer rows here
TOO_LARGE = ("CELL_CAP_EXCEEDED", "SSBN_FAILED", "NOT_CHECKED", "EVIDENCE_UNDERFLOW", "NO_OUTPUT", "TIMEOUT")


def _answer(result: dict) -> dict:
    if "error" in result:
        return {"error": result["error"]}
    a = result["answers"][0]
    return {
        "states": a["states"],
        # the check's own numbers (#3015); the engine's floats can be a few millionths off
        "marginals": a.get("doubleMarginals") or a["marginals"],
        "largest_clique_cells": result.get("ssbn", {}).get("largestCliqueCells"),
        # MEBN couldn't count some links that nobody knows, so the answer can be wrong (#4178)
        **({"left_out": result["leftOut"]} if "leftOut" in result else {}),
    }


def queries(run: Run, runner: Runner, on_question: Callable[[int, int], None] | None = None) -> dict:
    """``on_question(k, n)`` is called before question ``k`` of ``n``."""
    out = {}
    learned_model = run.folder / "learned" / "learned.ubf"
    original_model = run.folder / "original.ubf"
    linked = _Linked(run) if run.links is not None and run.queries else None
    for k, q in enumerate(run.queries, 1):
        if on_question is not None:
            on_question(k, len(run.queries))
        findings = [*(run.links or ()), *q.get("findings", [])]
        call = {"entities": q.get("entities", {}), "findings": findings, "queries": [q["question"]]}
        o = _answer(runner(original_model, call))
        if linked is not None:
            lr = linked.ask(q, runner, learned_model)
        else:
            lr = _answer(runner(learned_model, _learned_call(run, q)))
        row = {"question": q["question"], "original": o, "learned": lr}
        if "error" not in o and "error" not in lr:
            lm = in_original_names(run, q["question"]["node"], lr)
            diffs = [abs(om - lm.get(s, float("nan"))) for s, om in zip(o["states"], o["marginals"])]
            if any(math.isnan(d) for d in diffs):
                row["state_mismatch"] = {"original": o["states"], "learned": lr["states"]}
            else:
                row["max_abs_difference"] = max(diffs)
                row["tv"] = 0.5 * sum(diffs)
        out[q["id"]] = row
    return dict(sorted(out.items()))


def in_original_names(run: Run, node: str, learned: Mapping) -> dict[str, float]:
    """The learned model's answer about the original's ``node``, by the original's states."""
    attr_of = {v["resident"]: k for k, v in run.mapping.get("attributes", {}).items()}
    m = run.mapping.get("attributes", {}).get(attr_of.get(node, ""), {})
    names = m.get("states", {})
    found = {_state_name(st, names): v for st, v in zip(learned["states"], learned["marginals"])}
    # a state of the original that the sample never drew is not a learned state: the learned model gives it 0 (#2580)
    for s in m.get("original_states", []):
        found.setdefault(s, 0.0)
    return found


def _peak_child_mb() -> float | None:
    """The largest of the JVMs this process waited for, in MB; ``None`` where there is no ``resource`` module (Windows),
    which is imported here so that ``e2e``, which the command line loads, still loads there (#2580)."""
    try:
        import resource
    except ImportError:
        return None
    peak = resource.getrusage(resource.RUSAGE_CHILDREN).ru_maxrss  # bytes on macOS, kilobytes on Linux
    return peak / 2**20 if sys.platform == "darwin" else peak / 2**10


def _state_name(learned_state: str, names: Mapping[str, str]) -> str:
    """A learned state as the exporter names it (``A1_s2``) in the original's name, through ``mapping.json``."""
    if learned_state in names.values():
        return learned_state
    idx = learned_state.rsplit("_s", 1)[-1]
    return names.get(idx, learned_state)


# --- the report --------------------------------------------------------------------------------------------------


def _averages(distances: Sequence[float]) -> dict:
    return {
        "tv_mean": float(np.mean(distances)) if distances else None,
        "tv_worst": float(np.max(distances)) if distances else None,
    }


def summary(params: Mapping, questions: Mapping) -> dict:
    """The two averages that say how close the learned model came (#3012), so that no reader computes a measure itself:
    over the attributes of part (b) that have a distance, of their mean total variation; and over the questions of part
    (c) that both models answered, of theirs. ``tv_worst`` is the largest of the same numbers, and ``None`` stands for
    "nothing to average"."""
    tv = [p["tv_mean"] for p in params.values() if p.get("tv_mean") is not None]
    answered = [q["tv"] for q in questions.values() if "tv" in q]
    return {
        "parameters": {"attributes": len(tv), "not_compared": len(params) - len(tv), **_averages(tv)},
        "queries": {"questions": len(answered), "not_compared": len(questions) - len(answered), **_averages(answered)},
    }


def build(
    run: Run,
    runner: Runner | None,
    not_run: str | None = None,
    on_question: Callable[[int, int], None] | None = None,
) -> dict:
    folder = run.folder
    export_report_path = folder / "learned" / "export-report.json"
    export_report = json.loads(export_report_path.read_text()) if export_report_path.exists() else None
    inputs = {
        "run.json": sha256_file(folder / "run.json"),
        "mapping.json": sha256_file(folder / "mapping.json"),
        "queries.json": sha256_file(folder / "queries.json"),
        "learned/theory.json": sha256_file(folder / "learned" / "theory.json"),
        "data/": sha256_dir(folder / "data"),
    }
    for name in ("original.ubf", "learned/learned.ubf", "original/theory.json"):
        if (folder / name).exists():
            inputs[name] = sha256_file(folder / name)
    original_names = set(run.original_theory["families"]) if run.original_theory else set()
    mapped = {m["resident"] for m in run.mapping.get("attributes", {}).values()}
    learned_names = {run.attr_to_original(a) for a in run.learned["families"]}
    rep = {
        "schema": SCHEMA,
        "label": "development data",
        "run": {"run_json_sha256": inputs["run.json"], "seed": run.run.get("seed")},
        "inputs_sha256": inputs,
        "unmapped": {
            "learned": sorted(
                a
                for a in run.learned["families"]
                if run.mapping.get("attributes") and a not in run.mapping["attributes"]
            ),
            "original": sorted(original_names - learned_names) if original_names and mapped else [],
        },
        "structure": structure(run),
        "parameters": parameters(run, export_report),
        "queries": queries(run, runner, on_question) if runner is not None else {},
    }
    rep["summary"] = summary(rep["parameters"], rep["queries"])
    if runner is None:
        rep["queries_not_run"] = not_run or "no runner"
    return rep


def render(rep: dict) -> str:
    s = rep["structure"]
    e = s["repair_effort"]
    lines = [
        "# Comparison report: learned against original",
        "",
        (
            f"Development data. Seed {rep['run']['seed']}; run.json sha256 `{rep['run']['run_json_sha256']}`. "
            f"Structure read through the {'original theory' if s['reference'] == 'theory' else 'coverage of original.owl (paths by their number of steps)'}."
        ),
        "",
        "## (a) Structure",
        "",
        "| arcs | in both | missing | added | reversed | other path |",
        "|---|---|---|---|---|---|",
        "| | "
        + " | ".join(str(s["counts"][k]) for k in ("in_both", "missing", "added", "reversed", "other_path"))
        + " |",
        "",
        f"Repair effort: distance {e['distance']} ({e['slot_distance']} slots, {e['gate_distance']} gates) against a reference of "
        f"{e['reference_size']}; effort saved {_fmt(e['effort_saved'])}"
        + (f"; arcs the language cannot state: {e['unstated_arcs']}" if e["unstated_arcs"] else "")
        + ".",
        *(
            f"\nThe population didn't give {r}, so it was drawn like an attribute and links nothing."
            for r in s.get("not_given", [])
        ),
        "",
        "| child | parent | path | status |",
        "|---|---|---|---|",
    ]
    order = {"missing": 0, "added": 1, "reversed": 2, "other_path": 3, "in_both": 4}
    for r in sorted(s["arcs"], key=lambda r: (order[r["status"]], r["child"], r["parent"], r["path"])):
        path = r["path"] + (f" (learned {r['learned_path']})" if "learned_path" in r else "")
        lines.append(f"| {r['child']} | {r['parent']} | {path or '(own entity)'} | {r['status']} |")
    lines += [
        "",
        "## (b) Parameters",
        "",
        "| attribute | ground nodes | mean TV | max TV | mean KL | KL infinite | note |",
        "|---|---|---|---|---|---|---|",
    ]
    params = rep["parameters"]
    for name in sorted(params, key=lambda n: (-(params[n].get("tv_mean") or -1), n)):
        p = params[name]
        note = "no learned node" if p.get("no_learned_node") else p.get("export_fidelity", "")
        lines.append(
            f"| {name} | {p.get('ground_nodes', 0)} | {_fmt(p.get('tv_mean'))} | {_fmt(p.get('tv_max'))} | {_fmt(p.get('kl_mean'))} | {p.get('kl_infinite', 0)} | {note} |"
        )
    lines += ["", "## (c) Queries", ""]
    if rep.get("queries_not_run"):
        lines.append(f"Not run: {rep['queries_not_run']}.")
    else:
        lines += ["| id | question | max difference | TV | note |", "|---|---|---|---|---|"]
        for qid, r in rep["queries"].items():
            q = r["question"]
            note = "; ".join(
                f"{side}: {r[side]['error']['code']}" for side in ("original", "learned") if "error" in r[side]
            )
            if "state_mismatch" in r:
                note = "states do not match"
            left = [f"{side}: {r[side]['left_out']}" for side in ("original", "learned") if "left_out" in r[side]]
            note = "; ".join([note, *left] if note else left)
            lines.append(
                f"| {qid} | {q['node']}({', '.join(q['arguments'])}) | {_fmt(r.get('max_abs_difference'))} | {_fmt(r.get('tv'))} | {note} |"
            )
    un = rep["unmapped"]
    if un["learned"] or un["original"]:
        lines += [
            "",
            "## Unmapped",
            "",
            f"- learned: {', '.join(un['learned']) or '-'}",
            f"- original: {', '.join(un['original']) or '-'}",
        ]
    return "\n".join(lines) + "\n"


def _fmt(x) -> str:
    if x is None:
        return "-"
    if isinstance(x, str):
        return x
    return f"{x:.4f}"


def report(
    run_dir: Path,
    classpath: str | None = None,
    java: str | None = None,
    max_cells: int | None = None,
    timeout_ms: int | None = None,
    runner: Runner | None = None,
    queries_off: bool = False,
    on_question: Callable[[int, int], None] | None = None,
) -> int:
    """Write report.json, report.md and cost.json into ``run_dir``; the exit code of the command.

    Part (c) runs when a Java side is found (``classpath``, ``$MEBN_LEARNING_CLASSPATH`` or the bridge jar) or a
    ``runner`` is given; otherwise the report says why it was not run."""
    from . import mtheory

    t0 = time.perf_counter()
    costs: list = []
    not_run = "switched off (--no-queries)" if queries_off else None
    try:
        run = read_run(Path(run_dir))
        if runner is None and not queries_off:
            try:
                runner = headless_runner(classpath, java, max_cells, timeout_ms, costs)
            except mtheory.JavaSideError as e:
                not_run = f"no Java side ({e})"
        rep = build(run, None if queries_off else runner, not_run, on_question)
    except InputError as e:
        print(f"mebn-learning: error: {e}", file=sys.stderr)
        return EXIT_INPUT
    try:
        folder = Path(run_dir)
        (folder / "report.json").write_text(canonical_json(rep), encoding="utf-8")
        (folder / "report.md").write_text(render(rep), encoding="utf-8")
        cost = {
            "seconds": time.perf_counter() - t0,
            "query_runs": costs,
            "peak_child_memory_mb": _peak_child_mb(),
        }
        (folder / "cost.json").write_text(json.dumps(cost, indent=1) + "\n", encoding="utf-8")
    except OSError as e:
        print(f"mebn-learning: error: cannot write the report: {e}", file=sys.stderr)
        return EXIT_WRITE
    return EXIT_OK
