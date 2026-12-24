"""H5 of the evaluation plan: held-out prediction on relational databases, A0 against ``ONE`` (and ``FLAT``).

What the plan fixes (``docs/evaluation-plan.md``, version 1.8):

* **The split (section 2.3).** Entities of the root type are split into five folds with their dependants; for a
  database with dates, the last fifth in time is the test set.
* **The measure (section 4).** Held-out log-loss: minus the mean log probability of each held-out attribute value given
  its parents as observed.
* **The test (section 5, H5).** Per database, A0 minus ``ONE`` (five folds, all attributes). Supported if on at least
  three quarters of the databases the interval lies below +0.01 nats and on none wholly above; refuted if on half of them
  or more it lies wholly above +0.01. With the three databases of version 1.8 that reads: supported if all three lie
  below and none wholly above, refuted if two or more lie wholly above.
* **Secondaries.** Against ``FLAT``, one prediction per entity by averaging over its joined rows; the second
  preprocessing rule set; the share of learned parents that use a to-many slot; the learned fragments for a reader; and
  (version 1.7) the ``CELL1`` form of A0 against the registered ``ONE``, with no verdict of its own.
* **Intervals (threat T7).** Groundings of one database are not independent: the cluster is never the row.

How this module reads the parts the plan leaves to the harness (each is in the report's notes and in the PR's Revisit list):

* **One world, rows held out.** The database is loaded once; in fold *k* the attribute values of the entities in fold *k*
  are the test values. Every family is scored and fitted on the training groundings only, and a test value is predicted
  from its parents as observed in the whole database. This is why :func:`relational.preprocess` takes training rows:
  cut points and frequent values come from the training rows of each fold.
* **Dependants.** An entity depends on the root entity that its first relation (by name) to the root type or to a
  dependant type leads to. Entities of a type that reaches no root entity are split into the folds on their own (by the
  same seed); in a split by time they stay in training and their attributes are not scored.
* **A split by time.** The root entities are ordered by the named date column; the test set is every root entity whose
  date is at least that of the entity at the start of the last fifth, so no date is on both sides. Root entities with no
  date stay in training.
* **Clusters.** Each held-out value belongs to its root entity (an independent entity is a cluster of its own). The
  interval of one database resamples those clusters; the pooled interval over databases resamples whole databases.

Nothing here is run on an H5 database before the run freeze: :func:`run_database` refuses a database whose name is on
:data:`H5_DATABASES` unless it is given the run freeze file.
"""

from __future__ import annotations

import hashlib
import itertools
import json
import math
import re
import subprocess
from dataclasses import dataclass, field
from pathlib import Path

import numpy as np

from . import bootstrap as bs
from .configs import preset
from .confirm import _best_one_set, _flat_logml, _one_columns
from .core import PRIOR_BDEU1, Feature, Grounder, Schema, Skeleton, candidate_slots, config_index, fitted_table
from .generate import generate_config
from .learn import map_family
from .relational import _DATE, MAIN, SENSITIVITY, ForeignKey, RawDatabase, RawTable, Rules, preprocess
from .seeds import base_seed, checked_out_commit

#: The databases of H5 since version 1.8 (amendment 8); rel-arxiv left the list. The harness refuses all four names
#: before the run freeze (rel-arxiv too, so that no run on it slips in).
H5_DATABASES = ("rel-f1", "rel-stack", "rel-salt", "rel-arxiv")
FOLDS = 5  # plan section 2.3
TEST_SHARE = 0.2  # "the last fifth in time"
BAR = 0.01  # nats: the bar of H5
MAX_LEN = 2  # candidate paths, as the learner (section 3.1)
MAX_PARENTS = 2
PRIOR_CELL1 = "CELL1"
#: The arms scored on every held-out value: the registered learner, the bar, the flat secondary and the cell prior.
ARMS = ("A0", "ONE", "FLAT", "A0-CELL1")


# ----------------------------------------------------------------------------------------------
# The split
# ----------------------------------------------------------------------------------------------


@dataclass
class Split:
    """Which fold holds out each entity, and the cluster each entity's values belong to.

    ``fold[t][i]`` is the fold in which entity *i* of type *t* is a test entity, or -1 if it is never one. ``cluster``
    numbers the root entities 0..n-1; a dependant carries its root entity's number; an independent entity has a number of
    its own above those. ``kind`` is ``"folds"`` or ``"time"``.
    """

    kind: str
    n_folds: int
    root: str
    fold: dict[str, np.ndarray]
    cluster: dict[str, np.ndarray]
    dependant_via: dict[str, str]  # dependant type -> the relation that ties it to its root entity
    independent: list[str]
    notes: list[str] = field(default_factory=list)


def _balanced_folds(rng: np.random.Generator, n: int, k: int) -> np.ndarray:
    """A random assignment of ``n`` entities to ``k`` folds whose sizes differ by at most one."""
    out = np.empty(n, dtype=np.int64)
    out[rng.permutation(n)] = np.arange(n) % k
    return out


def _time_folds(dates: list, n: int) -> tuple[np.ndarray, str]:
    """Fold 0 for the root entities in the last fifth in time, -1 for the rest; and a note on the cut.

    Dates must be ISO dates or date-times (they compare as text). The cut is the date of the first entity of the last
    fifth (ceil of a fifth of the dated entities); every entity on or after it is a test entity.
    """
    if len(dates) != n:
        raise ValueError(f"the date column has {len(dates)} values for {n} root entities")
    text = [None if v is None or str(v).strip() == "" else str(v).strip() for v in dates]
    bad = [v for v in text if v is not None and not _DATE.match(v)]
    if bad:
        raise ValueError(f"the date column has a value that is not an ISO date: {bad[0]!r}")
    dated = sorted((v, i) for i, v in enumerate(text) if v is not None)
    if not dated:
        raise ValueError("the date column has no date")
    m = math.ceil(TEST_SHARE * len(dated))
    cut = dated[len(dated) - m][0]
    fold = np.full(n, -1, dtype=np.int64)
    test = [i for v, i in dated if v >= cut]
    fold[test] = 0
    note = f"split by time: {len(test)} of {n} root entities dated on or after {cut} are the test set"
    if len(dated) < n:
        note += f"; {n - len(dated)} with no date stay in training"
    return fold, note


def make_split(
    schema: Schema,
    skel: Skeleton,
    root: str,
    seed: int,
    dates: list | None = None,
    folds: int = FOLDS,
) -> Split:
    """The split of plan section 2.3 on one loaded database.

    With ``dates`` (the root type's date column, one value per root entity) the split is by time, with one test set;
    otherwise the root entities go to ``folds`` random folds of equal size (within one). Dependants follow their root
    entity; see the module docstring for which relation ties them.
    """
    if root not in skel.n:
        raise ValueError(f"root type {root!r} is not an entity type of the database ({', '.join(schema.types)})")
    if folds < 2 and dates is None:
        raise ValueError("a split into folds needs at least two folds")
    rng = np.random.default_rng([seed, 2426])
    notes: list[str] = []
    if dates is None:
        fold = {root: _balanced_folds(rng, skel.n[root], folds)}
        kind, n_folds = "folds", folds
    else:
        f0, note = _time_folds(dates, skel.n[root])
        fold, kind, n_folds = {root: f0}, "time", 1
        notes.append(note)
    cluster = {root: np.arange(skel.n[root], dtype=np.int64)}
    via: dict[str, str] = {}
    changed = True
    while changed:  # a fixpoint, so the order of the types does not matter
        changed = False
        for t in schema.types:
            if t in fold:
                continue
            links = sorted((f for f in schema.fks if f.src == t and f.dst in fold), key=lambda f: f.name)
            if links:
                f = links[0]
                idx = skel.fk[f.name]
                fold[t], cluster[t], via[t] = fold[f.dst][idx], cluster[f.dst][idx], f.name
                changed = True
    independent = [t for t in schema.types if t not in fold]
    next_id = skel.n[root]
    for t in independent:
        n = skel.n[t]
        if kind == "folds":
            fold[t] = _balanced_folds(rng, n, folds)
        else:
            fold[t] = np.full(n, -1, dtype=np.int64)
        cluster[t] = np.arange(next_id, next_id + n, dtype=np.int64)
        next_id += n
    if independent:
        notes.append(
            "types that reach no root entity: "
            + ", ".join(independent)
            + (" (split into the folds on their own)" if kind == "folds" else " (kept in training, not scored)")
        )
    return Split(kind, n_folds, root, fold, cluster, via, independent, notes)


# ----------------------------------------------------------------------------------------------
# Training and test views of one world
# ----------------------------------------------------------------------------------------------


class _Cached(Grounder):
    """A grounder that keeps every aggregate column it computes (the training and test views share them)."""

    def __init__(self, schema: Schema, skel: Skeleton):
        super().__init__(schema, skel)
        self._cols: dict = {}

    def column(self, child_type: str, feat: Feature, values) -> tuple[np.ndarray, int]:
        key = (child_type, feat)
        if key not in self._cols:
            self._cols[key] = super().column(child_type, feat, values)
        return self._cols[key]


class _Rows(Grounder):
    """The groundings of one type restricted to some rows: what the learner sees as the child's groundings.

    Parent values come from the whole world (parents as observed); only the rows of the child's own type are cut, so
    ``map_family`` scores and fits on those rows without a change to the learner.
    """

    def __init__(self, base: _Cached, etype: str, rows: np.ndarray):
        super().__init__(base.schema, base.skel)
        self._pm = base._pm
        self.base, self.etype, self.rows = base, etype, rows

    def column(self, child_type: str, feat: Feature, values) -> tuple[np.ndarray, int]:
        col, card = self.base.column(child_type, feat, values)
        return (col[self.rows], card) if child_type == self.etype else (col, card)

    def gate_mask(self, gate, child_type: str) -> np.ndarray:
        m = super().gate_mask(gate, child_type)
        return m[self.rows] if child_type == self.etype else m


def _predict(g: _Rows, etype: str, feats, gate, table: np.ndarray, values, y: np.ndarray) -> np.ndarray:
    """Log probability of each value ``y`` of ``g``'s rows under a fitted table (the last row is a gate's default)."""
    cols, cards = zip(*[g.column(etype, f, values) for f in feats]) if feats else ((), ())
    cfg, q = config_index(list(cols), list(cards), len(y))
    if gate is not None:
        cfg = np.where(g.gate_mask(gate, etype), cfg, q)
    return np.log(table[cfg, y])


def _a0(schema, base, values, child, cand, tr, te, prior) -> tuple[np.ndarray, dict]:
    """A0 (the registered learner, with gate search) fitted on the training rows; log-loss terms on the test rows."""
    a = schema.attr(child)
    gtr, gte = _Rows(base, a.etype, tr), _Rows(base, a.etype, te)
    ytr, yte = values[child][tr], values[child][te]
    vtr = dict(values)
    vtr[child] = ytr
    if not cand:
        table = fitted_table(ytr, a.r, [], [], prior=prior)
        return np.log(table[0, yte]), {"parents": [], "gate": None}
    m = map_family(schema, gtr, vtr, child, cand, MAX_PARENTS, True, None, prior)
    ll = _predict(gte, a.etype, m["feats"], m["gate"], m["table"], values, yte)
    gate = m["gate"]
    return ll, {
        "parents": sorted([_feature_key(f), not _single(f)] for f in m["feats"]),
        "gate": None if gate is None else [gate.sub, gate.positive],
    }


def _one(schema, base, values, child, cand, tr, te, rng) -> np.ndarray:
    """ONE: one random related instance per slot, the best set of at most two slots (BDeu plus the uniform prior)."""
    a = schema.attr(child)
    ytr, yte = values[child][tr], values[child][te]
    if not cand:
        return np.log(fitted_table(ytr, a.r, [], [])[0, yte])
    cols, cards = _one_columns(rng, base, a.etype, cand, values)
    best = _best_one_set(ytr, a.r, [c[tr] for c in cols], cards, math.log(1.0 / len(cand)))
    table = fitted_table(ytr, a.r, [cols[j][tr] for j in best], [cards[j] for j in best])
    cfg, _ = config_index([cols[j][te] for j in best], [cards[j] for j in best], len(yte))
    return np.log(table[cfg, yte])


def _flat(schema, base, values, child, cand, tr, te) -> np.ndarray:
    """FLAT: BDeu on the join-flattened table; a test entity's prediction averages the table over its joined rows.

    The set is chosen as in H1 (influence counts, the rows weighted by the related instances of the other slots). A
    test entity with no joined row (no related instance in a chosen slot) gets the child's training marginal.
    """
    a = schema.attr(child)
    ytr, yte = values[child][tr], values[child][te]
    marginal = fitted_table(ytr, a.r, [], [])[0]
    if not cand:
        return np.log(marginal[yte])
    cm = [np.asarray(base.counts(a.etype, s, values), dtype=float) for s in cand]
    degs = [c[tr].sum(axis=1) for c in cm]
    base_lp = math.log(1.0 / len(cand))
    best, best_val = (), -np.inf
    for k in range(MAX_PARENTS + 1):
        for combo in itertools.combinations(range(len(cand)), k):
            wgt = np.ones(len(ytr))
            for j in range(len(cand)):
                if j not in combo:
                    wgt = wgt * degs[j]
            val = _flat_logml(ytr, a.r, [cm[j][tr] for j in combo], wgt) + k * base_lp
            if val > best_val:
                best, best_val = combo, val
    wgt = np.ones(len(ytr))
    for j in range(len(cand)):
        if j not in best:
            wgt = wgt * degs[j]
    joint = _joint(wgt, [cm[j][tr] for j in best])
    counts = np.zeros((joint.shape[1], a.r))
    for v in range(a.r):
        counts[:, v] = joint[ytr == v].sum(axis=0)
    alpha = 1.0 / (joint.shape[1] * a.r)
    table = (counts + alpha) / (counts.sum(axis=1, keepdims=True) + alpha * a.r)
    jt = _joint(np.ones(len(yte)), [cm[j][te] for j in best])
    tot = jt.sum(axis=1)
    p = np.where(tot > 0, (jt * table[:, yte].T).sum(axis=1) / np.where(tot > 0, tot, 1.0), marginal[yte])
    return np.log(p)


def _joint(weights: np.ndarray, mats: list[np.ndarray]) -> np.ndarray:
    """Joined rows per entity: the product of the influence counts of the slots, one column per joint state."""
    joint = weights.astype(float)[:, None]
    for c in mats:
        joint = (joint[:, :, None] * c[:, None, :]).reshape(len(weights), -1)
    return joint


def _single(f: Feature) -> bool:
    return all(s.fwd for s in f.slot.path)


def _feature_key(f: Feature) -> str:
    path = "/".join(("" if s.fwd else "~") + s.fk for s in f.slot.path)
    return f"{path or '.'}:{f.slot.attr}:{'/'.join(str(x) for x in f.agg)}"


# ----------------------------------------------------------------------------------------------
# One database
# ----------------------------------------------------------------------------------------------


@dataclass
class DatabaseResult:
    """Every held-out value of one database under one rule set: its log probability per arm, cluster, template, fold."""

    name: str
    rules: str
    split: dict
    templates: list[str]
    ll: dict[str, np.ndarray]  # arm -> log probability of each held-out value
    cluster: np.ndarray
    template: np.ndarray  # index into ``templates``
    fold: np.ndarray
    fragments: list[dict]  # A0's most probable parent set per fold and template
    notes: list[str]

    def loss(self, arm: str) -> float:
        return float(-self.ll[arm].mean()) if len(self.cluster) else float("nan")

    def to_dict(self) -> dict:
        return {
            "name": self.name,
            "rules": self.rules,
            "split": self.split,
            "templates": self.templates,
            "held_out_values": len(self.cluster),
            "loss": {a: self.loss(a) for a in self.ll},
            "loss_per_template": {
                t: {a: float(-self.ll[a][self.template == i].mean()) for a in self.ll}
                for i, t in enumerate(self.templates)
                if (self.template == i).any()
            },
            "fragments": self.fragments,
            "notes": self.notes,
        }


#: /2 (#2519): entries name ``seed_name`` and ``declaration_sha256`` instead of ``seed``; optional ``folds``, ``resamples``.
#: No seed is written in it: the seeds come from the run-freeze merge commit (plan section 1, rule 2).
#: /1 (#2514) is refused: a new set of keys is a new format (Uber TL).
FREEZE_FORMAT = "mebn-learning-h5-freeze/2"
#: The databases a frozen H5 run must name, exactly (plan 1.8, amendment 8): rel-arxiv is refused.
H5_RUN_SET = ("rel-f1", "rel-stack", "rel-salt")
_FREEZE_KEYS = {"format", "harness_commit", "databases"}
_FREEZE_OPTIONAL = {"folds", "resamples"}  # absent: the plan's FOLDS and RESAMPLES
_ENTRY_KEYS = {"root", "time_column", "seed_name", "declaration_sha256"}
_SHA1 = re.compile(r"^[0-9a-f]{40}$")
_SHA256 = re.compile(r"^[0-9a-f]{64}$")
#: The data-set name *S* of the bootstrap's seed (research lead's ruling on #2524); each database's is ``H5/<database>``.
BOOTSTRAP_STREAM = "H5/bootstrap"
_UNSET = object()  # "not checked": a time column of None is a value (a split into folds), so None cannot mean this


def read_run_freeze(path: str | Path) -> dict:
    """Read and check an H5 run freeze file (#2514, #2519), format :data:`FREEZE_FORMAT`::

        {"format": "mebn-learning-h5-freeze/2",
         "harness_commit": "<40 hex digits: the commit whose code is frozen>",
         "folds": 5, "resamples": 10000,                      (optional: the plan's values when absent)
         "databases": {"rel-f1": {"root": "<root table>", "time_column": "<date column of the root>" or null,
                                  "seed_name": "H5/rel-f1", "declaration_sha256": "<64 hex digits>"},
                       "rel-stack": {...}, "rel-salt": {...}}}

    ``databases`` names exactly :data:`H5_RUN_SET`, and each ``seed_name`` is ``H5/<database>`` (the research lead's
    names). No seed is written here: the seeds come from the merge commit of the run-freeze pull request
    (:func:`load_frozen_run`). Every other key is required and no unknown key is allowed, so a typo cannot pass as a
    default. Errors name the file.
    """
    p = Path(path)
    if not p.is_file():
        raise ValueError(f"{p}: the run freeze file is missing")
    text = p.read_text(encoding="utf-8")
    if not text.strip():
        raise ValueError(f"{p}: the run freeze file is empty")
    try:
        freeze = json.loads(text)
    except json.JSONDecodeError as e:
        raise ValueError(f"{p}: the run freeze file is not JSON ({e.msg}, line {e.lineno})") from e
    if not isinstance(freeze, dict) or not _FREEZE_KEYS <= set(freeze) <= _FREEZE_KEYS | _FREEZE_OPTIONAL:
        raise ValueError(
            f"{p}: a run freeze has the keys {sorted(_FREEZE_KEYS)}, and optionally {sorted(_FREEZE_OPTIONAL)}"
        )
    if freeze["format"] != FREEZE_FORMAT:
        raise ValueError(f"{p}: format {freeze['format']!r} is not {FREEZE_FORMAT!r}")
    if not isinstance(freeze["harness_commit"], str) or not _SHA1.match(freeze["harness_commit"]):
        raise ValueError(f"{p}: harness_commit must be a full commit SHA (40 lower-case hex digits)")
    for key, least in (("folds", 2), ("resamples", 1)):
        v = freeze.get(key)
        if v is not None and (not isinstance(v, int) or isinstance(v, bool) or v < least):
            raise ValueError(f"{p}: {key} must be an integer of at least {least}")
    dbs = freeze["databases"]
    if not isinstance(dbs, dict) or set(dbs) != set(H5_RUN_SET):
        raise ValueError(f"{p}: databases must name exactly {', '.join(H5_RUN_SET)}")
    for name, e in dbs.items():
        if not isinstance(e, dict) or set(e) != _ENTRY_KEYS:
            raise ValueError(f"{p}: database {name} must have exactly the keys {sorted(_ENTRY_KEYS)}")
        if not isinstance(e["root"], str) or not e["root"]:
            raise ValueError(f"{p}: database {name}: root must be a table name")
        if e["time_column"] is not None and (not isinstance(e["time_column"], str) or not e["time_column"]):
            raise ValueError(f"{p}: database {name}: time_column must be a column name or null")
        if e["seed_name"] != f"H5/{name}":
            raise ValueError(f"{p}: database {name}: seed_name must be H5/{name}")
        if not isinstance(e["declaration_sha256"], str) or not _SHA256.match(e["declaration_sha256"]):
            raise ValueError(f"{p}: database {name}: declaration_sha256 must be 64 lower-case hex digits")
    return freeze


#: The package's folder: where the repository is found (the rule itself covers the whole repository).
PACKAGE_DIR = Path(__file__).resolve().parents[2]


def _git(where: Path, *args: str) -> str:
    try:
        out = subprocess.run(["git", "-C", str(where), *args], check=True, capture_output=True, text=True)
    except (OSError, subprocess.CalledProcessError) as e:
        raise RuntimeError(f"git {' '.join(args)} failed: {getattr(e, 'stderr', '') or e}".strip()) from e
    return out.stdout.strip()


def verify_harness_commit(harness_commit: str, freeze_path: str | Path, package_dir: str | Path = PACKAGE_DIR) -> str:
    """Check that the checked-out code is the frozen code, and that the freeze file is part of the checkout; return HEAD.

    The freeze file is committed by the run-freeze pull request, which merges with a merge commit ``<c>``; the run is made
    after the merge at ``<c>^2``, that pull request's head (plan section 1, rule 1: the confirmatory scripts read no file
    that is not in it; rulings on #2515 and #2524; :func:`verify_freeze_commit` checks ``<c>``). That commit cannot name its own SHA, so
    ``harness_commit`` names the commit whose code is frozen, and the run is accepted at that commit or at a descendant
    of it whose only change in the whole repository is the freeze file (review of #2515; Uber TL's rule). Refused:
    a working tree with changes (untracked files too), a freeze file outside the repository or not committed, a HEAD that
    does not descend from ``harness_commit``, and any other change since it, anywhere in the repository.
    """
    pkg = Path(package_dir).resolve()
    head = checked_out_commit(pkg)  # RuntimeError on a dirty tree
    top = Path(_git(pkg, "rev-parse", "--show-toplevel")).resolve()
    freeze = Path(freeze_path).resolve()
    try:
        rel = freeze.relative_to(top).as_posix()
    except ValueError:
        raise RuntimeError(
            f"the run freeze file {freeze} is outside the repository {top}: commit it in the run-freeze pull request"
        ) from None
    try:
        _git(top, "ls-files", "--error-unmatch", "--", rel)
    except RuntimeError:
        raise RuntimeError(
            f"the run freeze file {rel} is not committed: commit it in the run-freeze pull request"
        ) from None
    if head != harness_commit:
        try:
            _git(top, "merge-base", "--is-ancestor", harness_commit, head)
        except RuntimeError:
            raise RuntimeError(
                f"the checked-out commit {head} does not descend from the harness commit {harness_commit}"
            ) from None
        changed = _git(top, "diff", "--name-only", harness_commit, head).splitlines()
        other = sorted(set(changed) - {rel})
        if other:
            raise RuntimeError(
                f"the repository changed since the harness commit {harness_commit} (other than the freeze file): "
                + ", ".join(other)
            )
    return head


def verify_freeze_commit(
    freeze_commit: str,
    freeze_path: str | Path,
    package_dir: str | Path = PACKAGE_DIR,
    main_ref: str = "origin/main",
) -> str:
    """Check the run-freeze merge commit ``<c>`` that the seeds come from; return HEAD (the run commit).

    Plan section 1, rule 2, as the research lead read it for H5 (comment 7969441051 on #2524; the Uber TL agrees):
    ``<c>`` is the merge commit that the run-freeze pull request creates on main, and the run is made after the merge,
    checked out at ``<c>^2``, the pull request's head. Refused unless ``<c>`` is on ``main_ref``'s first-parent line,
    ``<c>^2`` is HEAD, and ``<c>^1..<c>`` changes only the freeze file. A merge on main cannot be amended or repeated,
    so the seeds cannot be re-rolled; a second freeze is a new merge, reported under rule 8.
    """
    if not _SHA1.match(freeze_commit):
        raise RuntimeError(f"the run-freeze commit {freeze_commit!r} must be a full SHA (40 lower-case hex digits)")
    pkg = Path(package_dir).resolve()
    top = Path(_git(pkg, "rev-parse", "--show-toplevel")).resolve()
    head = _git(top, "rev-parse", "HEAD")
    if freeze_commit not in _git(top, "rev-list", "--first-parent", main_ref).split():
        raise RuntimeError(
            f"the run-freeze commit {freeze_commit} is not on {main_ref}'s first-parent line: "
            "give the merge commit of the run-freeze pull request"
        )
    try:
        second = _git(top, "rev-parse", "--verify", "-q", f"{freeze_commit}^2")
    except RuntimeError:
        second = ""
    if second != head:
        raise RuntimeError(
            f"the checked-out commit {head} is not the second parent of the run-freeze commit {freeze_commit} "
            f"({second or 'none: it is not a merge'}): check out {freeze_commit}^2"
        )
    rel = Path(freeze_path).resolve().relative_to(top).as_posix()
    changed = _git(top, "diff", "--name-only", f"{freeze_commit}^1", freeze_commit).splitlines()
    if changed != [rel]:
        raise RuntimeError(
            f"the run-freeze merge {freeze_commit} must change only the freeze file {rel}; it changes "
            + (", ".join(changed) or "nothing")
        )
    return head


@dataclass
class FrozenRun:
    """What a run freeze fixes, with the seeds derived from the run-freeze merge commit."""

    path: str
    freeze_sha256: str
    harness_commit: str
    freeze_commit: str  # <c>: the merge commit of the run-freeze pull request, on main
    run_commit: str  # HEAD at the run: <c>^2
    folds: int
    resamples: int
    databases: dict[str, dict]
    seeds: dict[str, int]  # database -> split seed, base_seed(<c>, "H5/<database>")
    bootstrap_seed: int  # base_seed(<c>, BOOTSTRAP_STREAM)

    def record(self) -> dict:
        """What ``h5.json`` records of the freeze (research lead's ruling on #2524)."""
        names = {n: e["seed_name"] for n, e in self.databases.items()}
        return {
            "file": self.path,
            "file_sha256": self.freeze_sha256,
            "freeze_commit": self.freeze_commit,
            "run_commit": self.run_commit,
            "harness_commit": self.harness_commit,
            "folds": self.folds,
            "resamples": self.resamples,
            "seed_names": {**names, "bootstrap": BOOTSTRAP_STREAM},
            "seeds": {**self.seeds, "bootstrap": self.bootstrap_seed},
        }


def load_frozen_run(
    run_freeze: str | Path,
    freeze_commit: str | None,
    *,
    head: str | None = None,
    package_dir: str | Path = PACKAGE_DIR,
    main_ref: str = "origin/main",
) -> FrozenRun:
    """Read the freeze, check the checkout and the run-freeze merge commit ``freeze_commit``, and derive the seeds.

    Each database's seed is ``base_seed(<c>, seed_name)`` and the bootstrap's ``base_seed(<c>, "H5/bootstrap")``, with
    ``<c>`` = ``freeze_commit`` (plan section 1, rule 2): seeds nobody chose, which do not exist before the freeze merges.
    ``head`` replaces the git checks, for the tests of the format: HEAD is ``head``, which must be ``harness_commit``.
    Raises ``ValueError`` (a refusal, as the command line reports it).
    """
    freeze = read_run_freeze(run_freeze)
    if freeze_commit is None:
        raise ValueError(
            f"{run_freeze}: a frozen run needs the run-freeze commit (--freeze-commit): the merge commit of the "
            "run-freeze pull request, which the seeds come from"
        )
    if head is not None:
        if head != freeze["harness_commit"]:
            raise ValueError(
                f"{run_freeze}: the harness commit is {freeze['harness_commit']}, the checked-out commit is {head}: "
                "check out the frozen commit"
            )
        if not _SHA1.match(freeze_commit):
            raise ValueError(f"{run_freeze}: the run-freeze commit must be a full SHA (40 lower-case hex digits)")
        run_commit = head
    else:
        try:
            verify_harness_commit(freeze["harness_commit"], run_freeze, package_dir)
            run_commit = verify_freeze_commit(freeze_commit, run_freeze, package_dir, main_ref)
        except RuntimeError as e:  # a dirty tree, no git, or not the frozen code at the run-freeze merge
            raise ValueError(f"cannot check the run freeze: {e}") from e
    dbs = freeze["databases"]
    return FrozenRun(
        str(run_freeze),
        hashlib.sha256(Path(run_freeze).read_bytes()).hexdigest(),
        freeze["harness_commit"],
        freeze_commit,
        run_commit,
        freeze.get("folds", FOLDS),
        freeze.get("resamples", bs.RESAMPLES),
        dbs,
        {n: base_seed(freeze_commit, e["seed_name"]) for n, e in dbs.items()},
        base_seed(freeze_commit, BOOTSTRAP_STREAM),
    )


def check_run_freeze(
    name: str,
    run_freeze: str | Path | None,
    root=_UNSET,
    time_column=_UNSET,
    seed=_UNSET,
    freeze_commit: str | None = None,
    head: str | None = None,
) -> dict | None:
    """Refuse a run on an H5 database unless the run freeze names it with these settings (#2426, #2514, #2519).

    For a database on :data:`H5_DATABASES` the freeze must exist, be valid, be at the checked-out code and its
    run-freeze merge commit ``freeze_commit`` (:func:`load_frozen_run`; ``head`` is for the tests), name the database (rel-arxiv is never named), and agree with the run on the root type, the
    time column and the seed derived for it (each checked when given). Returns the database's freeze entry with its
    ``seed``, or ``None`` for a database that is not an H5 one (no freeze is needed).
    """
    if name not in H5_DATABASES:
        return None
    if run_freeze is None:
        raise ValueError(
            f"{name} is an H5 database: the harness runs on it only with the run freeze file (--run-freeze)"
        )
    fr = load_frozen_run(run_freeze, freeze_commit, head=head)
    entry = fr.databases.get(name)
    if entry is None:
        raise ValueError(
            f"{run_freeze}: the run freeze does not name {name} (it names {', '.join(sorted(fr.databases))})"
        )
    for key, value, frozen in (
        ("root", root, entry["root"]),
        ("time_column", time_column, entry["time_column"]),
        ("seed", seed, fr.seeds[name]),
    ):
        if value is not _UNSET and value != frozen:
            raise ValueError(f"{run_freeze}: {name}: the run's {key} {value!r} is not the frozen {frozen!r}")
    return {**entry, "seed": fr.seeds[name]}


def check_frozen_options(
    fr: FrozenRun,
    relbench: list[tuple[str, str, str | None, str]],
    *,
    db: bool,
    generated: bool,
    root_entities: bool,
    seed: bool,
    folds: int,
    resamples: int,
    second_rule_set: bool,
) -> None:
    """Every result-changing option of ``mebn-learning h5`` against the freeze (#2519), before any data is read.

    ``relbench`` lists ``(name from the declaration, root, time column or None, sha256 of the declaration file)``; the
    flags say whether ``--db``, ``--generated``, ``--root-entities`` or ``--seed`` were given. The research lead's list of
    11 options (comment 7967408910 on #2519): the set of databases (exactly the freeze's, no repeat), ``--db`` and
    ``--generated``, ``--root-entities``, each declaration's sha256, root and time column (its absence too), ``--seed``
    (derived from the run-freeze merge commit, so none may be given), ``--folds``, ``--resamples`` and
    ``--no-second-rule-set``. The data files themselves are checked by ``load_relbench`` against the declaration.
    """
    where = fr.path
    for given, option in ((db, "--db"), (generated, "--generated"), (root_entities, "--root-entities")):
        if given:
            raise ValueError(
                f"{where}: {option} is refused under --run-freeze: a frozen run has only the frozen databases"
            )
    if seed:
        raise ValueError(
            f"{where}: --seed is refused under --run-freeze: each database's seed comes from the run-freeze commit "
            f"{fr.freeze_commit} (plan section 1, rule 2)"
        )
    if not second_rule_set:
        raise ValueError(
            f"{where}: --no-second-rule-set is refused under --run-freeze: the second rule set is registered"
        )
    for option, value, frozen in (("--folds", folds, fr.folds), ("--resamples", resamples, fr.resamples)):
        if value != frozen:
            raise ValueError(f"{where}: {option} {value} is not the frozen {frozen}")
    names = [r[0] for r in relbench]
    if len(names) != len(set(names)) or set(names) != set(fr.databases):
        raise ValueError(
            f"{where}: a frozen run has exactly the databases {', '.join(sorted(fr.databases))}, "
            f"once each; it was given {', '.join(names) or 'none'}"
        )
    for name, root, time_column, decl_sha in relbench:
        e = fr.databases[name]
        for key, value, frozen in (
            ("declaration sha256", decl_sha, e["declaration_sha256"]),
            ("root", root, e["root"]),
            ("time column", time_column, e["time_column"]),
        ):
            if value != frozen:
                raise ValueError(f"{where}: {name}: the {key} {value!r} is not the frozen {frozen!r}")


def run_database(
    db: RawDatabase,
    root: str,
    rules: Rules = MAIN,
    seed: int = 0,
    time_column: str | None = None,
    folds: int = FOLDS,
    arms: tuple[str, ...] = ARMS,
    run_freeze: str | Path | None = None,
    freeze_commit: str | None = None,
) -> DatabaseResult:
    """Split ``db``, then in each fold preprocess with that fold's training rows and score every arm on its test values.

    ``root`` is the root type (a table name); ``time_column`` names a date column of the root table for a split by time.
    The preprocessing of each fold is the plan's, with cut points and frequent values from the training rows; the
    templates of a fold are those its preprocessing keeps. Families are visited in the template order of section 2.3.
    """
    check_run_freeze(db.name, run_freeze, root, time_column, seed, freeze_commit)
    unknown = [a for a in arms if a not in ARMS]
    if unknown:
        raise ValueError(f"unknown arms {unknown}; the arms are {', '.join(ARMS)}")
    full = preprocess(db, rules)
    dates = None
    if time_column is not None:
        dates = full.dates.get(root, {}).get(time_column)
        if dates is None:
            raise ValueError(f"table {root} has no date column {time_column!r} (declare it as a date)")
    split = make_split(full.schema, full.skeleton, root, seed, dates, folds)
    templates: list[str] = []
    ll: dict[str, list[np.ndarray]] = {a: [] for a in arms}
    clusters, tidx, fidx, fragments = [], [], [], []
    for k in range(split.n_folds):
        train_rows = {t: split.fold[t] != k for t in full.schema.types}
        ld = preprocess(db, rules, train_rows)
        base = _Cached(ld.schema, ld.skeleton)
        for i, child in enumerate(ld.order):
            a = ld.schema.attr(child)
            te = np.flatnonzero(split.fold[a.etype] == k)
            tr = np.flatnonzero(split.fold[a.etype] != k)
            if len(te) == 0 or len(tr) == 0:
                continue
            cand = candidate_slots(ld.schema, child, MAX_LEN, allowed=set(ld.order[:i]))
            if child not in templates:
                templates.append(child)
            rec = {"fold": k, "template": child}
            if "A0" in arms:
                x, frag = _a0(ld.schema, base, ld.values, child, cand, tr, te, PRIOR_BDEU1)
                ll["A0"].append(x)
                rec.update(frag)
            if "A0-CELL1" in arms:
                ll["A0-CELL1"].append(_a0(ld.schema, base, ld.values, child, cand, tr, te, PRIOR_CELL1)[0])
            if "ONE" in arms:
                rng = np.random.default_rng([seed, k, i])
                ll["ONE"].append(_one(ld.schema, base, ld.values, child, cand, tr, te, rng))
            if "FLAT" in arms:
                ll["FLAT"].append(_flat(ld.schema, base, ld.values, child, cand, tr, te))
            clusters.append(split.cluster[a.etype][te])
            tidx.append(np.full(len(te), templates.index(child), dtype=np.int64))
            fidx.append(np.full(len(te), k, dtype=np.int64))
            fragments.append(rec)

    def cat(xs, dtype=float):
        return np.concatenate(xs) if xs else np.zeros(0, dtype=dtype)

    return DatabaseResult(
        db.name,
        rules.name,
        {
            "kind": split.kind,
            "folds": split.n_folds,
            "root": root,
            "time_column": time_column,
            "seed": seed,
            "dependant_via": split.dependant_via,
            "independent": split.independent,
            "test_entities": {t: int((split.fold[t] >= 0).sum()) for t in full.schema.types},
            "entities": {t: len(split.fold[t]) for t in full.schema.types},
        },
        templates,
        {a: cat(v) for a, v in ll.items()},
        cat(clusters, np.int64),
        cat(tidx, np.int64),
        cat(fidx, np.int64),
        fragments,
        split.notes,
    )


# ----------------------------------------------------------------------------------------------
# Intervals and the verdict
# ----------------------------------------------------------------------------------------------


def _cluster_sums(res: DatabaseResult, arm: str, against: str) -> np.ndarray:
    """Per cluster: the summed loss difference ``arm`` minus ``against`` (nats) and the number of held-out values."""
    if len(res.cluster) == 0:
        return np.zeros((0, 2))
    _, inv = np.unique(res.cluster, return_inverse=True)
    diff = res.ll[against] - res.ll[arm]  # loss(arm) - loss(against)
    return np.column_stack([np.bincount(inv, weights=diff), np.bincount(inv).astype(float)])


def difference(res: DatabaseResult, arm: str, against: str, seed: int, resamples: int = bs.RESAMPLES) -> bs.Interval:
    """Held-out log-loss per value of ``arm`` minus ``against`` on one database, resampling its root-entity clusters."""
    return bs.cluster_bootstrap(_cluster_sums(res, arm, against), bs.ratio_stat, seed, resamples)


def pooled_difference(
    results: list[DatabaseResult], arm: str, against: str, seed: int, resamples: int = bs.RESAMPLES
) -> bs.Interval:
    """The mean of the per-database differences, resampling whole databases (T7: the cluster is the database)."""
    per_db = np.array([[_cluster_sums(r, arm, against)[:, 0].sum() / max(len(r.cluster), 1)] for r in results])
    return bs.cluster_bootstrap(per_db, bs.mean_stat, seed, resamples)


def database_call(iv: bs.Interval, bar: float = BAR) -> str:
    """``below`` (the interval lies below the bar), ``above`` (wholly above it) or ``across``."""
    if iv.hi < bar:
        return "below"
    if iv.lo > bar:
        return "above"
    return "across"


def h5_verdict(calls: list[str]) -> str:
    """Rule of H5 over the databases' calls: supported if at least three quarters are below and none wholly above;
    refuted if half or more are wholly above; inconclusive otherwise."""
    n = len(calls)
    below, above = calls.count("below"), calls.count("above")
    refuted = n > 0 and above >= n / 2
    supported = n > 0 and below >= 0.75 * n and above == 0
    return bs.rule5(supported, refuted)


def to_many_share(results: list[DatabaseResult]) -> tuple[int, int]:
    """Learned parents (A0, every fold and template) that use a to-many slot, and all learned parents."""
    many = total = 0
    for r in results:
        for f in r.fragments:
            for _, is_many in f.get("parents", []):
                total += 1
                many += int(is_many)
    return many, total


def summarise(
    main: list[DatabaseResult],
    second: list[DatabaseResult] | None = None,
    seed: int = 0,
    resamples: int = bs.RESAMPLES,
) -> dict:
    """The primary test, the secondaries and the descriptive counts, as one JSON-ready dict."""

    def rows(results: list[DatabaseResult], arm: str, against: str) -> list[dict]:
        out = []
        for j, r in enumerate(results):
            if arm not in r.ll or against not in r.ll:
                continue
            iv = difference(r, arm, against, seed + j, resamples)
            out.append(
                {
                    "database": r.name,
                    "rules": r.rules,
                    "values": len(r.cluster),
                    "clusters": len(np.unique(r.cluster)),
                    "point": iv.point,
                    "lo": iv.lo,
                    "hi": iv.hi,
                    "call": database_call(iv),
                    "wrong_side": iv.wrong_side(BAR, "below"),
                }
            )
        return out

    def pooled(results, arm, against) -> dict | None:
        if not results or any(arm not in r.ll or against not in r.ll for r in results):
            return None
        iv = pooled_difference(results, arm, against, seed + 100, resamples)
        return {"point": iv.point, "lo": iv.lo, "hi": iv.hi, "databases": len(results)}

    primary = rows(main, "A0", "ONE")
    many, total = to_many_share(main)
    out = {
        "bar": BAR,
        "resamples": resamples,
        "primary": {
            "test": "A0 minus ONE, held-out log-loss per attribute value (nats)",
            "databases": primary,
            "verdict": h5_verdict([p["call"] for p in primary]),
            "pooled": pooled(main, "A0", "ONE"),
        },
        "secondary": {
            "flat": rows(main, "A0", "FLAT"),
            "cell1": rows(main, "A0-CELL1", "ONE"),
            "to_many_parents": {"to_many": many, "parents": total},
        },
        "losses": [r.to_dict() for r in main],
    }
    if second:
        sec = rows(second, "A0", "ONE")
        out["secondary"]["second_rule_set"] = {"databases": sec, "pooled": pooled(second, "A0", "ONE")}
        out["losses_second_rule_set"] = [r.to_dict() for r in second]
    return out


# ----------------------------------------------------------------------------------------------
# Report
# ----------------------------------------------------------------------------------------------


def _iv(p: dict) -> str:
    return f"{p['point']:+.4f} [{p['lo']:+.4f}, {p['hi']:+.4f}]"


def families_without_parent(losses: list[dict]) -> list[tuple[str, int, int]]:
    """For each database: its name, how many of A0's families have no learned parent, and how many families it has.

    Descriptive (#2861). Where no family has a parent, A0 uses each column's own frequencies and can only tie with a
    baseline that found nothing either.
    """
    return [(r["name"], sum(not f.get("parents") for f in r["fragments"]), len(r["fragments"])) for r in losses]


def render(summary: dict) -> str:
    """The H5 report in Markdown: the verdict, one row per database, the secondaries and the learned fragments."""
    p = summary["primary"]
    lines = [
        "# H5: held-out prediction on relational databases",
        "",
        (
            f"Primary test: {p['test']}. Bar: +{summary['bar']} nats. Intervals: 95% percentile, "
            f"{summary['resamples']} resamples of the root-entity clusters of each database (threat T7)."
        ),
        "",
        (
            f"**Verdict: {p['verdict']}.** Supported if at least three quarters of the databases lie below the bar and "
            "none wholly above; refuted if half or more lie wholly above."
        ),
        "",
        (
            f"Supported means no worse than `ONE` by more than {summary['bar']} nats. A tie counts, so this alone does "
            "not show that the model predicts well."
        ),
        "",
        "Families with no learned parent (a family is one column, learned once per fold):",
        "",
        *(f"- {name}: {none} of {total}" for name, none, total in families_without_parent(summary["losses"])),
        "",
        "| database | rules | held-out values | clusters | A0 − ONE | call |",
        "|---|---|---:|---:|---|---|",
    ]
    for d in p["databases"]:
        lines.append(f"| {d['database']} | {d['rules']} | {d['values']} | {d['clusters']} | {_iv(d)} | {d['call']} |")
    fz = summary.get("run_freeze")
    if fz:
        seeds = ", ".join(f"{fz['seed_names'][n]} → {fz['seeds'][n]}" for n in sorted(fz["seeds"]))
        lines[4:4] = [
            (
                f"Frozen run: run-freeze commit {fz['freeze_commit']}, run commit {fz['run_commit']}, harness commit "
                f"{fz['harness_commit']}, freeze file sha256 {fz['file_sha256']}; seeds {seeds}."
            ),
            "",
        ]
    if p.get("pooled"):
        lines += ["", f"Pooled over {p['pooled']['databases']} databases (resampling databases): {_iv(p['pooled'])}."]
    s = summary["secondary"]
    for title, key in (("Against FLAT (A0 − FLAT)", "flat"), ("Cell prior (A0-CELL1 − ONE), no verdict", "cell1")):
        if s.get(key):
            lines += ["", f"## {title}", "", "| database | A0 − baseline | call |", "|---|---|---|"]
            lines += [f"| {d['database']} | {_iv(d)} | {d['call']} |" for d in s[key]]
    if s.get("second_rule_set"):
        lines += [
            "",
            "## Second rule set (A0 − ONE), no verdict",
            "",
            "| database | A0 − ONE | call |",
            "|---|---|---|",
        ]
        lines += [f"| {d['database']} | {_iv(d)} | {d['call']} |" for d in s["second_rule_set"]["databases"]]
    m = s["to_many_parents"]
    share = f"{m['to_many'] / m['parents']:.3f}" if m["parents"] else "n/a"
    lines += ["", f"Learned parents that use a to-many slot: {m['to_many']} of {m['parents']} ({share})."]
    for r in summary["losses"]:
        lines += [
            "",
            f"## {r['name']} ({r['rules']})",
            "",
            (
                f"Split: {r['split']['kind']}, root {r['split']['root']}, {r['split']['folds']} fold(s), seed "
                f"{r['split']['seed']}."
            ),
        ]
        lines += [f"- {n}" for n in r["notes"]]
        arms = list(r["loss"])
        lines += ["", "| template | " + " | ".join(arms) + " |", "|---|" + "---:|" * len(arms)]
        for t, v in r["loss_per_template"].items():
            lines.append(f"| {t} | " + " | ".join(f"{v[a]:.4f}" for a in arms) + " |")
        lines.append("| **all** | " + " | ".join(f"**{r['loss'][a]:.4f}**" for a in arms) + " |")
        lines += ["", "Learned fragments (A0, most probable parents per fold):", ""]
        for f in r["fragments"]:
            parents = ", ".join(k for k, _ in f.get("parents", [])) or "none"
            gate = f.get("gate")
            lines.append(
                f"- fold {f['fold']}, {f['template']}: {parents}" + (f"; gate {gate[0]} {gate[1]}" if gate else "")
            )
    return "\n".join(lines) + "\n"


def run(
    databases: list[tuple[RawDatabase, str, str | None]],
    out: str | Path | None = None,
    seed: int | None = 0,
    folds: int = FOLDS,
    second_rule_set: bool = True,
    resamples: int = bs.RESAMPLES,
    run_freeze: str | Path | None = None,
    freeze_commit: str | None = None,
) -> dict:
    """The whole harness: each ``(database, root, time column)`` under both rule sets, the summary and the report.

    With ``run_freeze`` and an H5 database, the run is a frozen one (#2519): the databases must be exactly the freeze's,
    folds and resamples the frozen values, the second rule set on, and ``seed`` must be ``None``: each database's split seed
    and the bootstrap's come from ``freeze_commit``, the run-freeze merge commit ``<c>``, and the run is made at ``<c>^2``
    (:func:`verify_freeze_commit`). From Python the declarations are not at hand,
    so options 4 and 5 (each declaration's sha256, and the data files against it) are checked only on the command line:
    the confirmatory run goes through ``mebn-learning h5``. Otherwise ``seed`` (default 0) is used for every database.
    With ``out`` it writes ``h5.json`` and ``h5.md`` there.
    """
    frozen = run_freeze is not None and any(db.name in H5_DATABASES for db, _, _ in databases)
    if frozen:
        fr = load_frozen_run(run_freeze, freeze_commit)
        check_frozen_options(
            fr,
            [
                (db.name, root, tc, fr.databases.get(db.name, {}).get("declaration_sha256", ""))
                for db, root, tc in databases
            ],
            db=False,
            generated=False,
            root_entities=False,
            seed=seed is not None,
            folds=folds,
            resamples=resamples,
            second_rule_set=second_rule_set,
        )
        seeds = [fr.seeds[db.name] for db, _, _ in databases]
        boot = fr.bootstrap_seed
    else:
        if seed is None:
            raise ValueError("seed None is only for a frozen run (--run-freeze on the H5 databases)")
        for db, root, tc in databases:
            check_run_freeze(db.name, run_freeze, root, tc, seed)
        seeds = [seed] * len(databases)
        boot = seed
    main = [
        run_database(db, root, MAIN, sd, tc, folds, run_freeze=run_freeze, freeze_commit=freeze_commit)
        for (db, root, tc), sd in zip(databases, seeds, strict=True)
    ]
    second = (
        [
            run_database(db, root, SENSITIVITY, sd, tc, folds, ("A0", "ONE"), run_freeze, freeze_commit)
            for (db, root, tc), sd in zip(databases, seeds, strict=True)
        ]
        if second_rule_set
        else None
    )
    summary = summarise(main, second, boot, resamples)
    if frozen:
        summary["run_freeze"] = fr.record()
    if out is not None:
        o = Path(out)
        o.mkdir(parents=True, exist_ok=True)
        (o / "h5.json").write_text(json.dumps(summary, indent=2, allow_nan=True) + "\n")
        (o / "h5.md").write_text(render(summary))
    return summary


# ----------------------------------------------------------------------------------------------
# A generated relational database (for the tests and the demonstration run; never an H5 database)
# ----------------------------------------------------------------------------------------------


def generated_database(seed: int, root_entities: int = 60, name: str = "generated") -> RawDatabase:
    """One G-main world written as a raw database, so that it goes through the same preprocessing as a real one.

    Each type ``T<i>`` is a table with an ``id`` key, one column per relation (named after it) and one categorical column
    per attribute (values ``s0``, ``s1``, ...). The root table ``T0`` also gets ``created``, a date drawn by seed (declared
    a date, for a split by time), and ``score``, a number that follows the first attribute of ``T0`` with noise (binned
    at the terciles of the training rows).
    """
    cfg = preset("G-main", root_entities=root_entities, test_root_entities=1, test_fan_ins=(1,))
    g = generate_config(seed, cfg).train
    rng = np.random.default_rng([seed, 7])
    tables = {}
    for t in g.schema.types:
        n = g.skeleton.n[t]
        data: dict[str, list] = {"id": [str(i) for i in range(n)]}
        kinds: dict[str, str] = {}
        for f in g.schema.fks:
            if f.src == t:
                data[f.name] = [str(int(j)) for j in g.skeleton.fk[f.name]]
        for a in g.schema.attrs:
            if a.etype == t:
                data[a.name] = [f"s{int(v)}" for v in g.values[a.name]]
        if t == g.schema.types[0]:
            days = rng.integers(0, 3650, size=n)
            data["created"] = [str(np.datetime64("2010-01-01") + int(d)) for d in days]
            kinds["created"] = "date"
            first = next(a.name for a in g.schema.attrs if a.etype == t)
            data["score"] = [f"{float(v) + rng.normal(0, 0.6):.4f}" for v in g.values[first]]
            kinds["score"] = "numeric"
        tables[t] = RawTable(t, list(data), data, ["id"], kinds)
    fks = [ForeignKey(f.src, (f.name,), f.dst) for f in g.schema.fks]
    return RawDatabase(name, tables, fks)
