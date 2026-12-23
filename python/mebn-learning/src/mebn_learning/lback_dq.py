"""Decision quality of the learn-back demonstration (#2567, plan section 4 and 2.6), on the test world of a run.

A world of the run (``lback_run.run_world``) has a training run folder ``train/`` and a test world ``test/data`` with its
population. For each decision query this module asks the UnBBayes engine, in one call per model, for the probability of
the query's state for every instance of the target in the test world:

- **the reference**: the hand-built MTheory (``train/original.ubf``), with the test population's entities, its given
  relations, and the known attributes as findings;
- **the learned theory**: its export (``train/learned/learned.ubf``), with the same world in the learned names: every
  row of every table an entity, every foreign key a relation finding, the known attributes as findings.

``usefulness.decision_quality`` then scores them. On top of it the record adds (section 6): the number of target
instances is printed with every number, and a query whose budget is half the instances or more gives no lift.

Amendment 4 of the record (both rules found after the counted results were seen):

- **An answer the engine could not give is "not answered"**, for the reference and the learned model alike
  (:func:`read_answers`). When the findings' joint probability falls below float32's range, the engine returns every
  marginal as 0 and no error (#2792). An answer whose marginals sum below :data:`NOT_ANSWERED_BELOW` is that case: the
  system gets no probabilities, no log-loss and no precision on that world. With no reference answer no system gets a
  lift (``usefulness.decision_quality``). Answers whose marginals sum to anything else outside 1 ± :data:`SUM_TOLERANCE`
  are kept and flagged.
- **A family the exporter did not write is not in the learned model** (``learned/export-report.json``: today a family
  whose aggregator is ``MODE``). Its findings are left out of the learned model's call and counted apart from the
  never-drawn states, and a query on it is "not answered (family not exported)".

The engine sees the test world only: the original's knowledge base (``original.plm``, the facts of the model's own
sample) is not read, and the entity instances and findings that a model file carries are removed before the query
(``QueryWorld``), as the sampler removes them before it grounds a population.
"""

from __future__ import annotations

import csv
import json
import subprocess
import tempfile
from collections.abc import Callable, Mapping, Sequence
from dataclasses import dataclass, field
from pathlib import Path

from . import mtheory, usefulness

QUERY_WORLD = "unbbayes.learning.mebn.sample.QueryWorld"

#: The listed queries of the record (section 7): model -> (target, state, known attributes). The VI query is "ours"
#: (no source), kept apart. Given relations are always known.
LISTED = {
    "fraud-v04": [
        (target, "true", known)
        for target in ("doFurtherInvestigation", "isCompetitionCompromised", "existsFrontInEnterprise")
        for known in [
            (
                "hasValue",
                "hasCriminalHistory",
                "hasAdministrativeHistory",
                "hasAnnualIncome",
                "hasEducationLevel",
                "isSuspendedForBiddingInPublicProcurements",
            )
        ]
    ],
    "vehicle-identification": [
        ("ObjectType", "Tracked", ("GISReport", "ImageTypeReport", "MTI", "TerrainType", "Weather")),
    ],
}

#: An engine call: (model file, the call's JSON) -> the result's JSON.
Engine = Callable[[Path, dict], dict]

#: Amendment 4: an answer whose marginals sum below this was not given (float32 underflow of the evidence, #2792).
NOT_ANSWERED_BELOW = 0.5
#: Amendment 4: an answer whose marginals sum outside 1 +- this (and not below :data:`NOT_ANSWERED_BELOW`) is flagged.
SUM_TOLERANCE = 1e-6
#: Why a system has no probabilities on a world (amendment 4); the report prints them as "not answered".
NOT_ANSWERED_ZERO = "not answered (evidence of probability 0 in float32)"
NOT_ANSWERED_NOT_EXPORTED = "not answered (family not exported)"
#: The engine's own refusals since #2731 and #2792, read as amendment 4's "not answered" (the TL's ruling on #2812).
#: An engine of the counted runs (086aff1b) never sends them: it returned vanished marginals instead.
NOT_ANSWERED_IMPOSSIBLE = "not answered (evidence impossible under the model)"
#: Amendment 5: since #2926 EVIDENCE_UNDERFLOW says that the engine's check of its own answer could not run. The answer may
#: have been right; the engine does not return it.
NOT_ANSWERED_UNCHECKED = "not answered (the engine's check could not run)"
ENGINE_REFUSALS = {
    "IMPOSSIBLE_EVIDENCE": NOT_ANSWERED_IMPOSSIBLE,
    "EVIDENCE_UNDERFLOW": NOT_ANSWERED_UNCHECKED,
}


def _name(sampled_id: str) -> str:
    """``0:o1`` -> ``o1``; a link row ``0:o1|0:T0`` -> ``o1|T0``."""
    return "|".join(part.split(":", 1)[-1] for part in sampled_id.split("|"))


@dataclass
class TestWorld:
    """A sampled world, read from the sampler's tables (``docs/sampling.md``) and its population.

    ``values`` maps each drawn resident to its instances, ``args -> state``, in the tables' row order. ``rows`` keeps each
    table's rows (column -> value, ids as entity names) for the learned model's findings.
    """

    entities: dict[str, list[str]]
    given: list[dict]
    values: dict[str, dict[tuple[str, ...], str]] = field(default_factory=dict)
    rows: dict[str, list[dict[str, str]]] = field(default_factory=dict)


def read_world(data: Path, population: Mapping) -> TestWorld:
    states = json.loads((data / "states.json").read_text(encoding="utf-8"))
    given_nodes = {r["node"] for r in population.get("relations", [])}
    drawn = set(states) - given_nodes
    w = TestWorld({t: list(v) for t, v in population["entities"].items()}, list(population.get("relations", [])))
    for f in sorted(data.glob("*.csv")):
        table = f.stem
        with open(f, newline="", encoding="utf-8") as fh:
            reader = csv.DictReader(fh)
            cols = reader.fieldnames or []
            keys = [c for c in cols[1:] if c not in states]  # foreign keys or argument columns
            rows = []
            for raw in reader:
                row = {c: (_name(v) if c == "id" or c in keys else v) for c, v in raw.items()}
                rows.append(row)
                args = (row["id"],) if table in w.entities else tuple(row[k] for k in keys)
                for c in cols[1:]:
                    if c in drawn:
                        w.values.setdefault(c, {})[args] = row[c]
        w.rows[table] = rows
    return w


def original_call(world: TestWorld, target: str, known: set[str]) -> dict:
    findings = [{"node": r["node"], "arguments": list(r["args"]), "state": r["value"]} for r in world.given]
    for resident in sorted(known):
        for args, state in world.values.get(resident, {}).items():
            findings.append({"node": resident, "arguments": list(args), "state": state})
    queries = [{"node": target, "arguments": list(args)} for args in world.values[target]]
    return {"entities": world.entities, "findings": findings, "queries": queries}


@dataclass(frozen=True)
class LearnedNames:
    """The learned model's names, read from the training run folder: ``schema.json`` of ``learned/data`` and
    ``mapping.json``."""

    entity_types: frozenset[str]  # the population's entity types
    fks: Mapping[str, list[tuple[str, str]]]  # table -> [(column, learned fk name)]
    attrs: Mapping[str, str]  # resident -> learned template name (Table.Column)
    states: Mapping[str, Mapping[str, str]]  # learned template -> state name -> learned index
    tables: Mapping[str, str]  # learned template -> its table
    #: learned template -> why the exporter did not write its family (amendment 4; read from ``export-report.json``)
    not_exported: Mapping[str, str] = field(default_factory=dict)

    @classmethod
    def read(cls, train: Path, population: Mapping) -> LearnedNames:
        schema = json.loads((train / "learned" / "data" / "schema.json").read_text(encoding="utf-8"))
        mapping = json.loads((train / "mapping.json").read_text(encoding="utf-8"))
        fks: dict[str, list[tuple[str, str]]] = {}
        for f in schema["fks"]:
            fks.setdefault(f["src"], []).append((f["name"].split(".", 1)[1], f["name"]))
        attrs, states, tables = {}, {}, {}
        for name, m in mapping["attributes"].items():
            attrs[m["resident"]] = name
            states[name] = {s: k for k, s in m["states"].items()}
            tables[name] = name.split(".", 1)[0]
        report = train / "learned" / "export-report.json"
        families = json.loads(report.read_text(encoding="utf-8")).get("families", {}) if report.is_file() else {}
        not_exported = {
            name: f.get("reason", "not exported")
            for name, f in families.items()
            if isinstance(f, dict) and f.get("fidelity") == "not_exported"
        }
        return cls(frozenset(population["entities"]), fks, attrs, states, tables, not_exported)


def _row_entity(table: str, row: Mapping[str, str], entity_types: frozenset[str]) -> str:
    return row["id"] if table in entity_types else mtheory.identifier(f"{table}_{row['id'].replace('|', '_')}")


@dataclass
class LeftOut:
    """Known values the learned model's call could not carry (the reference got every finding)."""

    never_drawn: int = 0  # a state the training world never drew: the learned model has no such state
    not_exported: int = 0  # a family the exporter did not write: the learned model has no such node (amendment 4)


def learned_call(world: TestWorld, names: LearnedNames, target: str, known: set[str]) -> tuple[dict, list, LeftOut]:
    """The call on the learned model; also the query rows' arguments in the original's terms, and the known values
    left out (:class:`LeftOut`). The target's family must have been exported (see :func:`evaluate`)."""
    entities: dict[str, list[str]] = {}
    findings = []
    entity_of: dict[tuple[str, tuple[str, ...]], str] = {}  # (table, original args) -> learned entity
    for table, rows in world.rows.items():
        if table not in names.entity_types and table not in names.fks:
            continue  # a table the learned model has no type for
        tid = mtheory.identifier(table)
        for row in rows:
            ent = _row_entity(table, row, names.entity_types)
            entities.setdefault(tid, []).append(ent)
            for col, fk in names.fks.get(table, []):
                if row.get(col):
                    other = _row_entity(_fk_target(names, fk, world), {"id": row[col]}, names.entity_types)
                    findings.append({"node": mtheory.identifier(fk), "arguments": [ent], "state": other})
            keys = [c for c, _ in names.fks.get(table, [])] if table not in names.entity_types else []
            args = (row["id"],) if table in names.entity_types else tuple(row[c] for c in keys)
            entity_of[(table, args)] = ent
    # given relations that import made attribute columns (isProcurementFinished) are data: always findings
    given_attrs = {r["node"] for r in world.given} & set(names.attrs)
    dropped = LeftOut()
    for resident in sorted(known | given_attrs):
        attr = names.attrs.get(resident)
        if attr is None:
            continue
        table = names.tables[attr]
        source = world.values.get(resident) or {
            (r["args"][0],): r["value"] for r in world.given if r["node"] == resident
        }
        if attr in names.not_exported:
            dropped.not_exported += len(source)
            continue
        for args, state in source.items():
            k = names.states[attr].get(state)
            if k is None:
                dropped.never_drawn += 1
                continue
            findings.append(
                {
                    "node": mtheory.identifier(attr),
                    "arguments": [entity_of[(table, tuple(args))]],
                    "state": f"{mtheory.identifier(attr)}_s{k}",
                }
            )
    attr = names.attrs[target]
    if attr in names.not_exported:
        raise ValueError(f"{attr}: the exporter did not write its family ({names.not_exported[attr]})")
    targets = list(world.values[target])
    queries = [{"node": mtheory.identifier(attr), "arguments": [entity_of[(names.tables[attr], a)]]} for a in targets]
    return {"entities": entities, "findings": findings, "queries": queries}, targets, dropped


def _fk_target(names: LearnedNames, fk: str, world: TestWorld) -> str:
    """The table a foreign key points to: the population type whose entity names its values are."""
    col = fk.split(".", 1)[1]
    if col in names.entity_types:
        return col
    base = col.rsplit("_", 1)[0]  # Person_1 -> Person
    if base in names.entity_types:
        return base
    for r in world.given:  # a V2 relation: the type of the entity its value names
        if r["node"] == col:
            return next(t for t, v in world.entities.items() if r["value"] in v)
    for table, rows in world.rows.items():  # a relation column of an entity table
        if rows and col in rows[0] and table in names.entity_types:
            value = next((row[col] for row in rows if row.get(col)), None)
            if value is not None:
                return next(t for t, v in world.entities.items() if value in v)
    raise ValueError(f"cannot tell the type that {fk} points to")


def engine_runner(classpath: str | None = None, java: str | None = None) -> Engine:
    """One ``QueryWorld`` call per JVM (the module ``unbbayes.learning.mebn``): ``HeadlessMebnCli``'s call, on the
    sampled world only. The model's own entity instances and findings are removed first, as the sampler removes them,
    and the model's knowledge base is not read (see the module's text)."""

    def run(model: Path, call: dict) -> dict:
        with tempfile.TemporaryDirectory() as tmp:
            f = Path(tmp) / "call.json"
            f.write_text(json.dumps(call), encoding="utf-8")
            cmd = mtheory.java_command([str(model), str(f)], classpath, java, main_class=QUERY_WORLD)
            p = subprocess.run(cmd, capture_output=True, text=True, check=False)
        out = p.stdout.strip()
        if not out:
            return {"error": {"code": "NO_OUTPUT", "message": (p.stderr.strip().splitlines() or ["?"])[-1]}}
        try:
            return json.loads(out.splitlines()[-1])
        except ValueError:
            return {"error": {"code": "BAD_OUTPUT", "message": out[-200:]}}

    return run


def probabilities(result: dict, state: str) -> list[float] | None:
    """The probability of ``state`` in each answer, in order; ``None`` when the call failed. A state the model does not
    have gets 0 (a learned model never has a state its training world never drew)."""
    return read_answers(result, state).probabilities


@dataclass
class Answers:
    """One engine call read for one state (amendment 4)."""

    probabilities: list[float] | None  # None: no answer (the call failed, or :attr:`not_answered`)
    not_answered: str = ""  # :data:`NOT_ANSWERED_ZERO` when the marginals vanished; "" otherwise
    off_sum: int = 0  # answers kept whose marginals sum outside 1 +- SUM_TOLERANCE (flagged, not excluded)
    #: answers the engine gave from its double-precision pass (``"precision": "float64"`` in the answer, #2792): the
    #: float32 junction tree underflowed. Counted, not excluded; an engine before #2792 marks none
    float64: int = 0


def read_answers(result: dict, state: str) -> Answers:
    """The probability of ``state`` in each answer, with amendment 4's rule, the same for every model.

    The engine answers every query of a call from one junction tree with the same findings, so when P(findings)
    underflows float32 every answer's marginals are 0 (#2792). A call any of whose answers sums below
    :data:`NOT_ANSWERED_BELOW` is therefore not answered as a whole: reading those zeros as probabilities gave log-loss
    0 or infinity by the state alone. Other sums outside 1 +- :data:`SUM_TOLERANCE` are counted in ``off_sum``."""
    if "error" in result:
        error = result.get("error")
        code = error.get("code") if isinstance(error, dict) else None
        return Answers(None, ENGINE_REFUSALS.get(code, ""))
    sums = [float(sum(a["marginals"])) for a in result["answers"]]
    if any(t < NOT_ANSWERED_BELOW for t in sums):
        return Answers(None, NOT_ANSWERED_ZERO)
    out = []
    for a in result["answers"]:
        p = dict(zip(a["states"], a["marginals"]))
        out.append(float(p.get(state, 0.0)))
    return Answers(
        out,
        "",
        sum(1 for t in sums if abs(t - 1.0) > SUM_TOLERANCE),
        sum(1 for a in result["answers"] if a.get("precision") == "float64"),
    )


def no_lift_by_budget(n: int) -> str:
    """The record's rule (section 6): a budget of half the target's instances or more gives no lift."""
    k = usefulness.budget(n)
    return f"the budget ({k}) is half the {n} instances of the target or more" if 2 * k >= n else ""


@dataclass
class QueryRow:
    """One decision query on one test world, ready for the report."""

    query: usefulness.DecisionQuery
    result: usefulness.DecisionResult | None
    n_instances: int
    mode_family: bool
    notes: list[str] = field(default_factory=list)
    #: known values the learned model could not be given (a state its training world never drew); the reference got all
    findings_left_out: int = 0
    #: known values left out because the exporter did not write their family (amendment 4), apart from the above
    findings_not_exported: int = 0
    #: per system that has no probabilities on this world: why ("not answered (...)", or the failed call's note)
    not_answered: dict[str, str] = field(default_factory=dict)
    #: per system: answers kept whose marginals sum outside 1 +- SUM_TOLERANCE (amendment 4: flagged, not excluded)
    off_sum: dict[str, int] = field(default_factory=dict)
    #: per system not answered for vanished marginals: the rows whose log-loss the reading before amendment 4 made
    #: infinite (probability 0 for what happened), so the report shows that mechanism's share before and after
    infinite_before_amendment_4: dict[str, int] = field(default_factory=dict)
    #: per system: answers the engine gave from its double-precision pass (#2792), counted, not excluded
    float64: dict[str, int] = field(default_factory=dict)
    #: per model the engine was asked: its answers as they came (states, marginals, precision), or the error's code.
    #: Amendment 5 compares two engines answer by answer, which the scores alone do not allow
    answers: dict[str, dict] = field(default_factory=dict)
    #: per system: how many instances have an infinite log-loss (probability 0 for what happened), and the mean over the
    #: finite ones (the research lead's ruling: the log-loss is not clipped, and these are reported beside it)
    log_loss_detail: dict[str, dict] = field(default_factory=dict)


def log_loss_detail(probabilities: Sequence[float], in_state: Sequence[bool]) -> dict:
    """``{"infinite_rows": n, "finite_mean": m}``: the rows whose probability of what happened is 0, and the mean
    log-loss over the other rows (``None`` when every row is infinite)."""
    import math

    losses = [
        -math.log(p if t else 1.0 - p) if (p if t else 1.0 - p) > 0 else math.inf
        for p, t in zip(probabilities, in_state)
    ]
    finite = [x for x in losses if x != math.inf]
    return {"infinite_rows": len(losses) - len(finite), "finite_mean": sum(finite) / len(finite) if finite else None}


def _read_system(row: QueryRow, truth: list[bool], system: str, result: dict, state: str | None) -> list[float] | None:
    """One model's call read for ``row`` under amendment 4 (:func:`read_answers`), the same for every model; ``state``
    ``None`` is a state the learned model does not have (probability 0, if the call was answered)."""
    if "error" in result:
        error = result.get("error") or {}
        row.answers[system] = {"error": error.get("code", "?") if isinstance(error, dict) else str(error)}
    else:
        row.answers[system] = {
            "answers": [{k: a[k] for k in ("states", "marginals", "precision") if k in a} for a in result["answers"]]
        }
    if state is None:
        got = read_answers(result, "")
        got.probabilities = None if got.probabilities is None else [0.0] * len(truth)
    else:
        got = read_answers(result, state)
    if got.off_sum:
        row.off_sum[system] = got.off_sum
    if got.float64:
        row.float64[system] = got.float64
    if got.not_answered:
        row.not_answered[system] = got.not_answered
        if "error" not in result:  # only vanished marginals were read as probabilities before amendment 4
            row.infinite_before_amendment_4[system] = sum(truth)  # 0 read for the state: infinite where it happened
    elif got.probabilities is None:
        error = result.get("error") or {}
        row.not_answered[system] = f"the call failed ({error.get('code', '?') if isinstance(error, dict) else error})"
        who = "learned model" if system == "learned" else system
        row.notes.append(f"the {who}'s call failed: {result.get('error')}")
    return got.probabilities


def evaluate(
    train: Path,
    test_data: Path,
    population: Mapping,
    queries: Sequence[usefulness.DecisionQuery],
    engine: Engine,
    seed: int,
    extra: Mapping[str, Callable[[usefulness.DecisionQuery, list[tuple[str, ...]]], list[float]]] | None = None,
) -> list[QueryRow]:
    """Every query on the test world: the reference and the learned theory through ``engine``, and each ``extra``
    system (``ONE``, gradient boosting) through its own function of the query and the target's instances."""
    world = read_world(test_data, population)
    names = LearnedNames.read(train, population)
    theory = json.loads((train / "learned" / "theory.json").read_text(encoding="utf-8"))
    all_drawn = set(world.values)
    rows = []
    for q in queries:
        known = (set(q.known) if q.known is not None else all_drawn - {q.target}) & all_drawn
        targets = list(world.values.get(q.target, {}))
        n = len(targets)
        attr = names.attrs.get(q.target)
        mode = bool(attr) and _uses_mode(theory, attr)
        row = QueryRow(q, None, n, mode)
        if n == 0:
            row.notes.append("no instance of the target in the test world")
            rows.append(row)
            continue
        truth = [world.values[q.target][a] == q.state for a in targets]

        ref = _read_system(
            row, truth, "reference", engine(train / "original.ubf", original_call(world, q.target, known)), q.state
        )
        systems: dict[str, list[float]] = {}
        if attr is None:
            row.notes.append("the learned model has no template for the target")
            row.not_answered["learned"] = "the learned model has no template for the target"
        elif attr in names.not_exported:
            row.not_answered["learned"] = NOT_ANSWERED_NOT_EXPORTED
            row.notes.append(f"{NOT_ANSWERED_NOT_EXPORTED}: {names.not_exported[attr]}")
        else:
            call, order, dropped = learned_call(world, names, q.target, known)
            assert order == targets
            k = names.states[attr].get(q.state)
            state = f"{mtheory.identifier(attr)}_s{k}" if k is not None else None
            p = _read_system(row, truth, "learned", engine(train / "learned" / "learned.ubf", call), state)
            if p is not None:
                systems["learned"] = p
            row.findings_left_out = dropped.never_drawn
            row.findings_not_exported = dropped.not_exported
        for name, fn in (extra or {}).items():
            systems[name] = fn(q, targets)
        result = usefulness.decision_quality(q, truth, systems, ref, seed)
        for name, probs in [*systems.items(), *([("reference", ref)] if ref is not None else [])]:
            row.log_loss_detail[name] = log_loss_detail(probs, truth)
        why = no_lift_by_budget(n)
        if why and not result.no_lift:
            result.no_lift = why
            for s in result.systems.values():
                s.lift_recovered = None
        row.result = result
        rows.append(row)
    return rows


def _uses_mode(theory: Mapping, attr: str) -> bool:
    fam = theory.get("families", {}).get(attr, {})
    return any("MODE" in (f.get("agg") or []) for f in fam.get("map", {}).get("features", []))


# --- ONE: the one-row baseline -------------------------------------------------------------------------------------


def combined_data(train_data: Path, test_data: Path, out: Path) -> Path:
    """The training and the test world as one sampled data set: the test world's ids move from world 0 to world 1
    (``0:o1`` -> ``1:o1``), so that ``import`` gives both one set of templates and states. Rows keep their order, the
    training world's first."""
    out.mkdir(parents=True, exist_ok=True)
    for name in ("database.json", "states.json"):
        (out / name).write_bytes((train_data / name).read_bytes())
    test_states = json.loads((test_data / "states.json").read_text(encoding="utf-8"))
    states = json.loads((train_data / "states.json").read_text(encoding="utf-8"))
    if test_states != states:
        raise ValueError("the training and the test world list different states")
    for f in sorted(train_data.glob("*.csv")):
        with open(f, newline="", encoding="utf-8") as fh:
            train_rows = list(csv.reader(fh))
        with open(test_data / f.name, newline="", encoding="utf-8") as fh:
            test_rows = list(csv.reader(fh))
        if sorted(train_rows[0]) != sorted(test_rows[0]):
            raise ValueError(f"{f.name}: the two worlds' columns differ")
        # the sampler writes columns in the order it draws them, which differs between worlds: match them by name
        at = [test_rows[0].index(c) for c in train_rows[0]]
        test_rows = [[r[i] for i in at] for r in test_rows]
        keys = {i for i, c in enumerate(train_rows[0]) if c == "id" or c not in states}

        def moved(v: str) -> str:
            # an id names its world (``0:o1``); a given value written as a column (``true``) is no id and stays
            return "|".join("1:" + p.split(":", 1)[1] if ":" in p else p for p in v.split("|"))

        with open(out / f.name, "w", newline="", encoding="utf-8") as fh:
            w = csv.writer(fh, lineterminator="\n")
            w.writerows(train_rows)
            w.writerows([[moved(v) if i in keys else v for i, v in enumerate(r)] for r in test_rows[1:]])
    return out


def check_rows(source: list[dict], column: str, imported: Mapping[str, list[str]], targets: list, entity_table: bool):
    """The rows of the target's table in the import, tied to the combined source rows: ``(tr, te)``.

    ``import`` renumbers rows and keeps no id, so each imported row is checked against its source row in **every
    column** the import kept (``imported``: column -> value per imported row; an attribute as its state's label, a
    foreign key as the source id of the row it points to, "" for none): the same number of rows, and the same value in
    each column of each row. Comparing every column, not only the target, catches two rows with the same target that
    swapped across the split. Then ``tr`` are the rows whose source id is in world 0 (the training world) and ``te``
    those in world 1, and the test rows' arguments, in order, must be ``targets``. Raises ``ValueError`` on any
    mismatch, so that no test row can enter a fit unseen (checked even when Python runs with ``-O``)."""
    import numpy as np

    if column not in imported:
        raise ValueError(f"{column}: the import has no column for the target")
    for col, values in imported.items():
        if len(source) != len(values):
            raise ValueError(f"{col}: {len(values)} imported rows for {len(source)} source rows")
        for i, (row, value) in enumerate(zip(source, values)):
            if row.get(col, "") != value:
                raise ValueError(
                    f"{col}: imported row {i} is {value!r}, its source row {row['id']} has {row.get(col)!r}"
                )
    worlds = [row["id"].split(":", 1)[0] for row in source]
    if set(worlds) - {"0", "1"}:
        raise ValueError(f"{column}: rows of worlds other than 0 (training) and 1 (test): {sorted(set(worlds))}")
    tr = np.array([i for i, w in enumerate(worlds) if w == "0"], dtype=np.int64)
    te = np.array([i for i, w in enumerate(worlds) if w == "1"], dtype=np.int64)
    if entity_table:
        args = [(_name(source[i]["id"]),) for i in te]
    else:
        keys = [c for c in source[0] if c != "id" and c != column and ":" in source[0][c]]
        args = [tuple(_name(source[i][c]) for c in keys) for i in te]
    if args != [tuple(t) for t in targets]:
        raise ValueError(f"{column}: the test rows are not the target's instances in order")
    return tr, te


def one_system(train: Path, test_data: Path, work: Path, seed: int, population: Mapping):
    """``ONE`` (plan section 3.2, as H5 runs it): for each candidate slot of the target, the state of one random related
    instance; the set of at most two slots with the best BDeu score plus the uniform prior; the table fitted on the
    training world. Candidate slots are the paths of at most two steps to a *known* attribute (every other one for a
    mechanical query; the listed ones, and the given ones, for a listed query). Returns ``fn(query, targets) -> probs``.
    """
    import math

    import numpy as np

    from .confirm import _best_one_set, _one_columns
    from .core import Grounder, candidate_slots, config_index, fitted_table
    from .dataio import read_dataset
    from .importer import import_database

    sampled = combined_data(train / "data", test_data, work / "data")
    imported = work / "imported"
    import_database(sampled, imported)
    schema, _order, skel, values = read_dataset(imported)
    labels = json.loads((imported / "labels.json").read_text(encoding="utf-8"))
    g = Grounder(schema, skel)
    given = {r["node"] for r in population.get("relations", [])}
    resident_of = {a.name: a.name.split(".", 1)[1] for a in schema.attrs}

    tables: dict[str, list[dict]] = {}

    def source_rows(table: str) -> list[dict]:
        if table not in tables:
            with open(sampled / f"{table}.csv", newline="", encoding="utf-8") as fh:
                tables[table] = list(csv.DictReader(fh))
        return tables[table]

    def imported_columns(table: str) -> dict[str, list[str]]:
        """Every column the import kept for ``table``, in the source's terms (see ``check_rows``)."""
        cols = {}
        for at in schema.attrs:
            if at.etype == table:
                cols[at.name.split(".", 1)[1]] = [labels[at.name][v] for v in values[at.name]]
        for f in schema.fks:
            if f.src == table:
                ids = [r["id"] for r in source_rows(f.dst)]
                cols[f.name.split(".", 1)[1]] = [ids[i] if i >= 0 else "" for i in skel.fk[f.name]]
        return cols

    def fn(q: usefulness.DecisionQuery, targets: list) -> list[float]:
        attr = next(n for n, r in resident_of.items() if r == q.target)
        a = schema.attr(attr)
        tr, te = check_rows(
            source_rows(a.etype), q.target, imported_columns(a.etype), targets, a.etype in population["entities"]
        )
        known = (set(q.known) | given) if q.known is not None else set(resident_of.values()) - {q.target}
        allowed = {n for n, r in resident_of.items() if r in known and n != attr}
        cand = candidate_slots(schema, attr, 2, allowed=allowed)
        # train and test are imported together only to share states: check_rows has tied every imported row to its
        # source row, so tr are the training world's rows only; the test world's target column is never read (only ytr)
        ytr = values[attr][tr]
        k = labels[attr].index(q.state) if q.state in labels[attr] else None
        key = f"{q.origin}:{q.target}={q.state}"
        fn.slots[key] = {"candidates": [str(c) for c in cand], "chosen": []}
        if k is None:
            return [0.0] * len(te)
        if not cand:
            return [float(fitted_table(ytr, a.r, [], [])[0, k])] * len(te)
        rng = np.random.default_rng([seed, schema.attrs.index(a)])
        cols, cards = _one_columns(rng, g, a.etype, cand, values)
        best = _best_one_set(ytr, a.r, [c[tr] for c in cols], cards, math.log(1.0 / len(cand)))
        fn.slots[key]["chosen"] = [str(cand[j]) for j in best]
        table = fitted_table(ytr, a.r, [cols[j][tr] for j in best], [cards[j] for j in best])
        cfg, _ = config_index([cols[j][te] for j in best], [cards[j] for j in best], len(te))
        return [float(x) for x in table[cfg, k]]

    fn.slots = {}  # each query's candidate slots and the set chosen: recorded with the run (the research lead's ruling)
    return fn
