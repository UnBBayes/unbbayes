"""Coverage: what part of a hand-built MTheory the learner's language can state (#1910).

Reads a PR-OWL 1 MTheory (the ``.owl`` beside each ``.ubf`` in ``examples/mebn``) with the standard
library only, and applies the coverage rules of the evaluation plan (section 2.6, rules V1 to V4,
A1 to A3, the gate rule). Nothing is learned and nothing is sampled. The module is new and no
frozen command imports it (``docs/coverage.md``).

Run it::

    python -m mebn_learning.coverage FILE.owl [FILE.owl ...]            # the report of each model
    python -m mebn_learning.coverage --table FILE.owl [FILE.owl ...]    # the table, as Markdown

Known limits, kept from the proof of concept it comes from (the research lead's ``mtheory_scan``):

* only five shapes of context node are read, under ``and``: ``x = R(y)``, ``R(x, y)``,
  ``not (x = y)``, ``B(x)`` and ``not B(x)``; any other shape is listed in the report as
  *undecided* and the arcs of its MFrag are decided without it;
* how a local distribution uses a parent is read by a pattern over its text, not by parsing it;
* a condition counts for an arc only when its variable is the child's or lies on the chain.
"""

from __future__ import annotations

import argparse
import collections
import itertools
import re
import sys
import xml.etree.ElementTree as ET
from collections.abc import Collection
from dataclasses import dataclass, field
from pathlib import Path

RDF = "{http://www.w3.org/1999/02/22-rdf-syntax-ns#}"
DISCRETE = ("categorical", "boolean")


def local(name: str) -> str:
    """Local part of a tag or a URI reference."""
    name = name.rsplit("}", 1)[-1]
    return name.rsplit("#", 1)[-1]


class Graph:
    """The RDF/XML of a PR-OWL file as triples, by local name."""

    def __init__(self, root: ET.Element):
        self.po: dict[str, dict[str, list]] = collections.defaultdict(lambda: collections.defaultdict(list))
        self.types: dict[str, set[str]] = collections.defaultdict(set)
        self._blank = 0
        for el in root:
            self._node(el)

    @classmethod
    def from_path(cls, path: str | Path) -> Graph:
        return cls(ET.parse(path).getroot())

    @classmethod
    def from_string(cls, text: str) -> Graph:
        return cls(ET.fromstring(text))

    def _id(self, el: ET.Element) -> str:
        for key in ("ID", "about", "nodeID"):
            v = el.get(RDF + key)
            if v is not None:
                return local(v)
        self._blank += 1
        return f"_:b{self._blank}"

    def _node(self, el: ET.Element) -> str:
        s = self._id(el)
        if el.tag != RDF + "Description":
            self.types[s].add(local(el.tag))
        for prop in el:
            p = local(prop.tag)
            res = prop.get(RDF + "resource")
            if res is not None:
                o = local(res)
                if p == "type":
                    self.types[s].add(o)
                self.po[s][p].append(o)
            elif len(prop):
                for child in prop:
                    o = self._node(child)
                    if p == "type":
                        self.types[s].add(o)
                    self.po[s][p].append(o)
            else:
                self.po[s][p].append(("lit", prop.text or ""))
        return s

    def of_type(self, t: str) -> list[str]:
        return sorted(s for s, ts in self.types.items() if t in ts)

    def out(self, s: str, p: str, inverse: str | None = None) -> list[str]:
        """Objects of (s p ?), together with subjects of (? inverse s)."""
        got = [o for o in self.po[s][p] if not isinstance(o, tuple)]
        if inverse:
            got += [x for x in list(self.po) if s in self.po[x][inverse]]
        seen: set[str] = set()
        res = []
        for o in got:
            if o not in seen:
                seen.add(o)
                res.append(o)
        return res

    def lit(self, s: str, p: str) -> list[str]:
        return [o[1] for o in self.po[s][p] if isinstance(o, tuple)]


_CHILD_PARENT = re.compile(r"^\s*(\w+)\(.*<-\s*(\w+)\(")

# Why an arc isn't stated, for a program that chooses its own words: the start of the status, and its code
REASONS = {
    "on its own instances": "own-instances",
    "the parent is a relation given as data": "parent-is-given",
    "an end is no stated variable": "no-stated-variable",
    "an end is no column of the data": "no-column",
    "the parent's pairs are not given": "pairs-not-given",
    "no relation given as data ties": "no-link",
    "tied along": "several-chains",
    "the chain has": "chain-too-long",
}


@dataclass
class Arc:
    """One parent link of a resident node, decided by the rules."""

    label: str
    status: str  # "stated" or "not stated: <reason>"
    steps: int | None = None
    reading: str = ""  # "direct" or "with link tables" (stated arcs)
    loose: str = ""  # why a stated arc is only stated loosely ("" if not)
    use: str = ""  # how the local distribution uses the parent ("not named" = left out)

    @property
    def stated(self) -> bool:
        return self.status == "stated"

    @property
    def child(self) -> str | None:
        m = _CHILD_PARENT.match(self.label)
        return m.group(1) if m else None

    @property
    def parent(self) -> str | None:
        m = _CHILD_PARENT.match(self.label)
        return m.group(2) if m else None

    @property
    def reason(self) -> str:
        """Why it isn't stated, in words; "" when it is."""
        return "" if self.stated else self.status.removeprefix("not stated: ")

    @property
    def code(self) -> str | None:
        """The code of :data:`REASONS`, or None when it is stated."""
        return None if self.stated else next(c for start, c in REASONS.items() if self.reason.startswith(start))


@dataclass
class Variable:
    """A resident node: the entity types of its arguments, in their order, the rule that states it, or "" when none does, and what its
    values are: ``boolean``, ``categorical``, ``entity:<type>``, or something else that no rule reads."""

    arguments: list[str]
    rule: str
    values: str


@dataclass
class Coverage:
    name: str
    mfrags: int
    resident: int
    inputs: int
    context: int  # context nodes of the MFrags, each counted once at the top of its formula
    context_parts: int  # every Context individual, the parts of a formula included
    ovars: int
    entity_types: list[str]
    v1: int = 0
    v2: int = 0
    v3: int = 0
    v4: int = 0
    not_stated_vars: list[str] = field(default_factory=list)
    var_reasons: dict[str, str] = field(default_factory=dict)  # variable left out -> the rule
    arcs: list[Arc] = field(default_factory=list)
    gates: list[tuple[str, str, str]] = field(default_factory=list)  # child, condition, "gate" / "no gate"
    undecided: list[str] = field(default_factory=list)
    context_kinds: dict[str, int] = field(default_factory=dict)
    variables: dict[str, Variable] = field(default_factory=dict)
    own_parents: list[str] = field(default_factory=list)  # listed as their own direct parent: no arc (#3040)

    # counts as the plan's table reads them
    @property
    def variables_direct(self) -> int:
        return self.v1 + self.v2

    @property
    def variables_linked(self) -> int:
        return self.v1 + self.v2 + self.v3 + self.v4

    @property
    def counted(self) -> list[Arc]:
        return [a for a in self.arcs if a.use != "not named" or not a.stated]

    @property
    def left_out(self) -> int:
        return len(self.arcs) - len(self.counted)

    @property
    def stated_arcs(self) -> list[Arc]:
        return [a for a in self.arcs if a.stated and a.use != "not named"]

    @property
    def stated_direct(self) -> int:
        return sum(1 for a in self.stated_arcs if a.reading == "direct")

    @property
    def loosely(self) -> int:
        return sum(1 for a in self.stated_arcs if a.loose)

    @property
    def not_stated(self) -> int:
        return len(self.counted) - len(self.stated_arcs)

    @property
    def n_gates(self) -> int:
        return sum(1 for g in self.gates if g[2] == "gate")

    @property
    def no_gate(self) -> int:
        return len(self.gates) - self.n_gates

    @property
    def beyond_two_parents(self) -> int:
        per_child = collections.Counter(a.label.split("(")[0] for a in self.stated_arcs)
        return sum(n - 2 for n in per_child.values() if n > 2)

    @property
    def reference_slots(self) -> int:
        return len(self.stated_arcs)

    @property
    def reference_size(self) -> int:
        return self.reference_slots + self.n_gates

    def not_learnable(self) -> list[dict]:
        """The arcs that the learner has no way to express, by name, each with its reason in words (#3012) and its code (#3024)."""
        rows = [
            {"child": a.child, "parent": a.parent, "arc": a.label, "reason": a.reason, "code": a.code}
            for a in self.counted
            if not a.stated
        ]
        return sorted(rows, key=lambda r: r["arc"])

    @property
    def relations(self) -> set[str]:
        """The variables that are relations when they are given as data (V2 and V3)."""
        return {v for v, x in self.variables.items() if x.rule in ("V2", "V3")}

    def not_stated_reasons(self) -> dict[str, int]:
        return dict(sorted(collections.Counter(a.status for a in self.counted if not a.stated).items()))


# --- the analysis -----------------------------------------------------------------------------------------------


def _short(name: str) -> str:
    return name.removeprefix("Domain_Res.")


def analyse(graph: Graph, name: str = "", columns: Collection[str] | None = None) -> Coverage:
    """The coverage of a model. ``columns`` names the variables that are columns in the data, to be learned (#3024). A relation among them
    is drawn like any variable, not given as data: V2 and V3 don't hold for it, so it ties nothing. An arc with an end that isn't a column
    isn't stated. By default the relations are given, and everything else is a column."""
    drawn = set(columns or ())
    g = graph
    res = g.of_type("Domain_Res")
    inputs = g.of_type("Generative_input")
    ctx = g.of_type("Context")
    mfrags = g.of_type("Domain_MFrag")
    ovars = g.of_type("OVariable")
    labels = [
        m for m in g.of_type("MetaEntity") if m.endswith("_label") and m not in ("Category_label", "Boolean_label")
    ]
    cov = Coverage(
        name=name,
        mfrags=len(mfrags),
        resident=len(res),
        inputs=len(inputs),
        context=0,
        context_parts=len(ctx),
        ovars=len(ovars),
        entity_types=[x.removesuffix("_label") for x in labels],
    )
    if not res:
        return cov

    def args(node: str) -> list[str | None]:
        rels = g.out(node, "hasArgument", "isArgumentOf")
        items = []
        for r in rels:
            num = g.lit(r, "hasArgNumber")
            term = g.out(r, "hasArgTerm", "isArgTermIn")
            items.append((int(num[0]) if num and num[0].strip().isdigit() else 99, term[0] if term else None))
        return [t for _, t in sorted(items, key=lambda x: (x[0], str(x[1])))]

    def ov_type(ov: str) -> str:
        t = g.out(ov, "isSubsBy", "subsOVar")
        return t[0].removesuffix("_label") if t else "?"

    def ov_terms(node: str) -> list[str]:
        return [t for t in args(node) if t is not None and "OVariable" in g.types[t]]

    def home(node: str, prop_in: str, prop_has: str) -> str:
        m = g.out(node, prop_in, prop_has)
        return m[0] if m else "?"

    def value_kind(node: str) -> str:
        kinds: collections.Counter[str] = collections.Counter()
        for v in g.out(node, "hasPossibleValues", "isPossibleValueOf"):
            ts = g.types[v]
            if "BooleanRVState" in ts:
                kinds["boolean"] += 1
            elif "CategoricalRVState" in ts:
                kinds["categorical"] += 1
            elif "MetaEntity" in ts:
                kinds["entity:" + v.removesuffix("_label")] += 1
            else:
                kinds["other"] += 1
        ent = next((k for k in kinds if k.startswith("entity:")), None)
        if ent:
            return ent
        if kinds.get("categorical"):
            return "categorical"
        if kinds.get("boolean"):
            return "boolean"
        return "none listed"

    def parent_base(par: str) -> str:
        if "Generative_input" in g.types[par]:
            inst = g.out(par, "isInputInstanceOf", "hasInputInstance")
            return inst[0] if inst else par
        return par

    def parents(r: str) -> list[str]:
        """The parents of a resident node. A node that is listed as its own is left out, as UnBBayes does (``createParents``
        in ``BuilderStructureImpl``, #3040). A parent through an input node, such as an earlier time step, is another entry."""
        return [p for p in g.out(r, "hasParent", "isParentOf") if p != r]

    cov.own_parents = sorted(_short(r) for r in res if r in g.out(r, "hasParent", "isParentOf"))

    # rows of the resident nodes
    info: dict[str, tuple[str, list[str], str, int]] = {}
    arg_ids: dict[str, list[str]] = {}
    for r in res:
        a = ov_terms(r)
        info[r] = (
            home(r, "isResidentNodeIn", "hasResidentNode"),
            [ov_type(o) for o in a],
            value_kind(r),
            len(parents(r)),
        )
        arg_ids[r] = a

    # context nodes that belong to an MFrag, at the top of their formula
    inner = {t for c in ctx for t in args(c) if t is not None and "Context" in g.types[t]}
    inner |= {t for c in ctx for t in g.out(c, "hasInnerTerm", "isInnerTermOf")}
    top = [c for c in ctx if c not in inner and g.out(c, "isContextNodeIn", "hasContextNode")]
    cov.context = len(top)

    v1 = {r for r, (m, ty, k, n) in info.items() if len(ty) == 1 and k in DISCRETE}
    v2 = {
        r
        for r, (m, ty, k, n) in info.items()
        if len(ty) == 1 and k.startswith("entity:") and n == 0 and _short(r) not in drawn
    }
    v3 = {
        r for r, (m, ty, k, n) in info.items() if len(ty) == 2 and k == "boolean" and n == 0 and _short(r) not in drawn
    }

    def tree(c: str):
        head = g.out(c, "isContextInstanceOf", "hasContextInstance")
        kids = []
        for term in args(c):
            if term is None:
                kids.append(("?", None))
            elif "OVariable" in g.types[term]:
                kids.append(("ov", term))
            elif "Context" in g.types[term]:
                kids.append(tree(term))
            else:
                kids.append(("other", term))
        return (head[0] if head else "?", kids)

    def parts(tr):
        if tr[0] == "and":
            for k in tr[1]:
                if isinstance(k[1], list):
                    yield from parts(k)
        else:
            yield tr

    def kind(tr):
        h, kids = tr
        ovs = [k[1] for k in kids if k[0] == "ov"]
        subs = [k for k in kids if isinstance(k[1], list)]
        if h == "equalto" and len(kids) == 2:
            if len(ovs) == 2:
                return ("eq", ovs[0], ovs[1])
            if len(ovs) == 1 and len(subs) == 1:
                sh, sk = subs[0]
                sov = [k[1] for k in sk if k[0] == "ov"]
                if sh in v2 and len(sk) == 1 and len(sov) == 1:
                    return ("tie2", sov[0], ovs[0], sh)  # sov[0].sh = ovs[0]: forwards from sov[0] to ovs[0]
            return ("other", h)
        if h == "not" and len(kids) == 1 and subs:
            sh, sk = subs[0]
            sov = [k[1] for k in sk if k[0] == "ov"]
            if sh == "equalto" and len(sk) == 2 and len(sov) == 2:
                return ("ineq", sov[0], sov[1])
            if sh in res and len(sk) == 1 and len(sov) == 1:
                return ("cond", sov[0], sh, True)
            return ("other", h)
        if h in res:
            if h in v3 and len(kids) == 2 and len(ovs) == 2:
                return ("tie3", ovs[0], ovs[1], h)
            if len(kids) == 1 and len(ovs) == 1:
                return ("cond", ovs[0], h, False)
            return ("other", h)
        return ("other", h)

    by_mfrag: dict[str, list[tuple]] = collections.defaultdict(list)
    for c in top:
        m = home(c, "isContextNodeIn", "hasContextNode")
        for part in parts(tree(c)):
            q = kind(part)
            by_mfrag[m].append(q)
            if q[0] == "other":
                cov.undecided.append(f"{m.removeprefix('Domain_MFrag.')}: context node of shape '{q[1]}'")

    # V4: the pairs are given, by a time step or by a V3 relation of the two arguments in the variable's MFrag
    v4 = set()
    for r, (m, ty, k, n) in info.items():
        if r in v3 or len(ty) != 2 or k not in DISCRETE:
            continue
        own = set(ov_terms(r))
        if "TimeStep" in ty or any(q[0] == "tie3" and {q[1], q[2]} == own for q in by_mfrag[m]):
            v4.add(r)
    stated = v1 | v2 | v3 | v4
    cov.v1, cov.v2, cov.v3, cov.v4 = len(v1), len(v2), len(v3), len(v4)
    rules = {r: rule for rule, found in (("V1", v1), ("V2", v2), ("V3", v3), ("V4", v4)) for r in found}
    cov.variables = {_short(r): Variable(info[r][1], rules.get(r, ""), info[r][2]) for r in res}
    cov.not_stated_vars = sorted(_short(r) for r in set(res) - stated)

    def why_not(r: str) -> str:
        _, ty, k, _ = info[r]
        if _short(r) in drawn:
            return "a relation that isn't given as data (V2, V3)"
        if len(ty) not in (1, 2):
            return f"{len(ty)} arguments: V1 to V4 read one or two (V1 to V4)"
        if len(ty) == 1:
            if k.startswith("entity:"):
                return "an entity-valued relation with parents: V2 needs none (V2)"
            return "one argument, but no states and no entity values (V1, V2)"
        if k == "boolean":
            return "two arguments, true-or-false, with parents: V3 needs none (V3)"
        if k.startswith("entity:"):
            return "two arguments with entity values (V1 to V4)"
        return "two arguments with states, and no pairs given: no time step, and no relation of its two arguments in its MFrag (V4)"

    cov.var_reasons = {_short(r): why_not(r) for r in sorted(set(res) - stated)}
    cov.context_kinds = dict(sorted(collections.Counter(q[0] for cons in by_mfrag.values() for q in cons).items()))

    def row(base: str, ovs: list[str], cons: list[tuple]):
        """The row of a variable instance: an entity, an (entity, time step) pair, or a pair of a given relation."""
        if base in v1:
            return ("E", ovs[0])
        if base in v4:
            if "TimeStep" in [ov_type(o) for o in ovs]:
                return ("T", frozenset(ovs))
            for q in cons:
                if q[0] == "tie3" and {q[1], q[2]} == set(ovs):
                    return ("P", q[3], q[1], q[2])
        return None

    def graph_of(cons: list[tuple], ends: list):
        adj: dict = collections.defaultdict(set)
        fwd: set = set()  # directed edges that lead to exactly one row
        for q in cons:
            if q[0] == "tie2":
                a, b = ("E", q[1]), ("E", q[2])
                adj[a].add(b), adj[b].add(a), fwd.add((a, b))
            elif q[0] == "tie3":
                pr = ("P", q[3], q[1], q[2])
                for o in (q[1], q[2]):
                    adj[pr].add(("E", o)), adj[("E", o)].add(pr), fwd.add((pr, ("E", o)))
        for e in ends:
            if e[0] == "T":
                for o in e[1]:
                    adj[e].add(("E", o)), adj[("E", o)].add(e), fwd.add((e, ("E", o)))
        return adj, fwd

    def simple_paths(adj: dict, a, b) -> list[list]:
        found: list[list] = []

        def walk(n, seen, path):
            if n == b:
                found.append(list(path))
                return
            if len(path) > 7:
                return
            for nb in sorted(adj.get(n, ()), key=str):
                if nb not in seen:
                    seen.add(nb), path.append(nb)
                    walk(nb, seen, path)
                    path.pop(), seen.discard(nb)

        walk(a, {a}, [a])
        return found

    def use(decl: str, pname: str, to_one: bool) -> str:
        if not re.search(r"\b" + re.escape(pname) + r"\s*=", decl):
            return "not named"
        if to_one:
            return "by value"
        segs = re.findall(r"if\s+(any|all)\s+[\w.\s]+?\s+have\s*\(([^()]*)\)", decl, flags=re.IGNORECASE)
        mine = [(q.lower(), s) for q, s in segs if re.search(r"\b" + re.escape(pname) + r"\s*=", s)]
        values = {v for _, s in mine for v in re.findall(r"\b" + re.escape(pname) + r"\s*=\s*(\w+)", s)}
        joint = any("&" in s and len(set(re.findall(r"(\w+)\s*=", s))) > 1 for _, s in mine)
        label = (
            "two parents on one related instance"
            if joint
            else "all"
            if any(q == "all" for q, _ in mine) and len(values) == 1
            else "any, one state"
            if len(values) == 1
            else "any, several states"
        )
        if re.search(r"cardinality|\bmin\s*\(|\bmax\s*\(", decl, flags=re.IGNORECASE):
            label += " + a count"
        return label

    for r in sorted(res, key=lambda x: (info[x][0], x)):
        m = info[r][0]
        child_ovs = ov_terms(r)
        cons = by_mfrag[m]
        decl = " ".join(d for dist in g.out(r, "hasProbDist", "isProbDistOf") for d in g.lit(dist, "hasDeclaration"))
        if r in v1 or r in v4:
            for q in cons:
                if q[0] == "cond" and q[1] in child_ovs:
                    b = q[2]
                    is_gate = b in v1 and info[b][2] == "boolean" and info[b][3] == 0
                    cov.gates.append(
                        (_short(r), ("not " if q[3] else "") + _short(b), "gate" if is_gate else "no gate")
                    )
        for par in sorted(parents(r)):
            base = parent_base(par)
            par_ovs = ov_terms(par)
            label = (
                f"{_short(r)}({', '.join(o.split('.')[-1] for o in child_ovs)}) <- "
                f"{_short(base)}({', '.join(o.split('.')[-1] for o in par_ovs)})"
            )
            arc = Arc(label=label, status="stated")
            if base == r:
                arc.status = "not stated: on its own instances (A2)"
            elif base in v2 or base in v3:
                arc.status = "not stated: the parent is a relation given as data (A1)"
            elif r not in stated or base not in stated or info[base][2] not in DISCRETE:
                arc.status = "not stated: an end is no stated variable (A1)"
            else:
                a, b = row(r, child_ovs, cons), row(base, par_ovs, cons)
                if a is None or b is None:
                    arc.status = "not stated: the parent's pairs are not given in this MFrag (A3)"
                else:
                    adj, fwd = graph_of(cons, [a, b])
                    paths = [[a]] if a == b else simple_paths(adj, a, b)
                    if not paths:
                        arc.status = "not stated: no relation given as data ties the two (A3)"
                    elif len(paths) > 1:
                        arc.status = (
                            f"not stated: tied along {len(paths)} chains at once, of "
                            f"{sorted(len(q) - 1 for q in paths)} steps; a relation given as data excludes "
                            f"what the short path also reaches (A3)"
                        )
                    elif len(paths[0]) - 1 > 2:
                        arc.status = f"not stated: the chain has {len(paths[0]) - 1} steps (A3)"
                    else:
                        path = paths[0]
                        arc.steps = len(path) - 1
                        to_one = all((u, v) in fwd for u, v in itertools.pairwise(path))
                        on_chain = {n[1] for n in path if n[0] == "E"} | set(par_ovs)
                        for n in path:
                            if n[0] == "T":
                                on_chain |= set(n[1])
                            elif n[0] == "P":
                                on_chain |= {n[2], n[3]}
                        other = on_chain - set(child_ovs)
                        why = []
                        for q in cons:
                            if q[0] == "ineq" and (
                                (q[1] in child_ovs and q[2] in other) or (q[2] in child_ovs and q[1] in other)
                            ):
                                why.append("own instance")
                            elif q[0] == "ineq" and q[1] in other and q[2] in other:
                                why.append("an inequality on the parent's side")
                            elif q[0] == "cond" and q[1] in other:
                                why.append("filter " + ("not " if q[3] else "") + _short(q[2]))
                        arc.loose = "; ".join(sorted(set(why)))
                        pairs_used = any(n[0] in ("T", "P") for n in path)
                        arc.reading = "with link tables" if pairs_used or r in v4 or base in v4 else "direct"
                        arc.use = use(decl, _short(base), to_one)
            cov.arcs.append(arc)
    if columns is not None:
        cov.gates = [x for x in cov.gates if x[0] in columns and x[1].removeprefix("not ") in columns]
        for i, full in enumerate(analyse(graph, name).arcs):
            arc = cov.arcs[i]
            if full.stated and full.use == "not named":  # left out of every count, as before
                cov.arcs[i] = full
            elif arc.stated and not full.stated:
                # what is left of the ties reaches rows that the drawn relation would have excluded
                status = "not stated: no relation given as data ties the two as the model does (A3)"
                cov.arcs[i] = Arc(label=arc.label, status=status)
            elif arc.stated and not {arc.child, arc.parent} <= set(columns):
                cov.arcs[i] = Arc(label=arc.label, status="not stated: an end is no column of the data (A1)")
    return cov


def analyse_file(path: str | Path, columns: Collection[str] | None = None) -> Coverage:
    p = Path(path)
    return analyse(Graph.from_path(p), p.name, columns)


# --- output -----------------------------------------------------------------------------------------------------


def report(c: Coverage) -> str:
    """The report of one model: counts, then every arc with the rule that decides it."""
    lines = [
        f"=== {c.name}",
        (
            f"MFrags {c.mfrags}; resident {c.resident}; input {c.inputs}; context {c.context}; "
            f"ordinary variables {c.ovars}; entity types {len(c.entity_types)}: {', '.join(c.entity_types)}"
        ),
    ]
    if not c.resident:
        lines.append("  (no Domain_Res individuals: not a PR-OWL 1 MTheory in this vocabulary)")
        return "\n".join(lines)
    lines.append(
        f"  variables stated, direct (V1 {c.v1} + V2 {c.v2}): {c.variables_direct} of {c.resident}; with link tables "
        f"(+ V3 {c.v3} + V4 {c.v4}): {c.variables_linked} of {c.resident}"
    )
    lines.append(f"  not stated even with link tables: {c.not_stated_vars}")
    lines += [f"      {v}: {why}" for v, why in c.var_reasons.items()]
    lines.append(
        f"  arcs: {len(c.arcs)}; left out because the local distribution never names the parent: {c.left_out}; "
        f"counted: {len(c.counted)}"
    )
    if c.own_parents:
        lines.append(
            f"    no arc, and in no count: listed as its own direct parent, which UnBBayes skips: {', '.join(c.own_parents)}"
        )
    lines.append(
        f"    stated: direct {c.stated_direct}, with link tables {len(c.stated_arcs)} (of them loosely {c.loosely}); "
        f"not stated {c.not_stated}"
    )
    for why, n in c.not_stated_reasons().items():
        lines.append(f"      {n} x {why}")
    uses = collections.Counter(a.use for a in c.stated_arcs)
    lines.append(f"    how the local distribution uses the parent of a stated arc: {dict(sorted(uses.items()))}")
    lines.append(f"    stated arcs beyond two parents of one variable: {c.beyond_two_parents}")
    lines.append(f"    conditions on the child's own entity: {len(c.gates)}; gates {c.n_gates}; no gate {c.no_gate}")
    lines.append(
        f"    reference inside the language: {c.reference_slots} slots and {c.n_gates} gates "
        f"(the denominator of 'effort saved' is their sum, {c.reference_size})"
    )
    lines.append(f"    context parts by kind: {c.context_kinds}")
    if c.undecided:
        lines.append("    UNDECIDED (not read; the arcs of that MFrag are decided without it):")
        lines += [f"      {u}" for u in c.undecided]
    for a in c.arcs:
        tail = ""
        if a.stated:
            tail = f"; {a.steps} step(s); {a.reading}; {a.use}" + (f"; LOOSELY ({a.loose})" if a.loose else "")
        lines.append(f"      {a.label}: {a.status}{tail}")
    for child, cond, what in c.gates:
        lines.append(f"      condition on the child {child}: {cond}: {what}")
    return "\n".join(lines)


def table(models: list[Coverage]) -> str:
    """The table of the coverage of several models, in Markdown."""
    head = (
        "| MTheory | Variables stated: direct / with link tables | Arcs counted | Arcs stated: direct / with link tables "
        "| Of them loosely | Not stated | Gates | Conditions on the child that are no gate | Stated arcs beyond two parents |"
    )
    rows = [head, "|" + "---|" * 9]
    for c in models:
        counted = str(len(c.counted)) + (f", and {c.left_out} left out" if c.left_out else "")
        rows.append(
            f"| {c.name} | {c.variables_direct} / {c.variables_linked} of {c.resident} | {counted} | "
            f"{c.stated_direct} / {len(c.stated_arcs)} | {c.loosely} | {c.not_stated} | {c.n_gates} | {c.no_gate} | "
            f"{c.beyond_two_parents} |"
        )
    return "\n".join(rows)


def main(argv: list[str] | None = None) -> int:
    ap = argparse.ArgumentParser(
        prog="python -m mebn_learning.coverage",
        description="What part of a PR-OWL 1 MTheory the learner's language can state (plan, section 2.6).",
    )
    ap.add_argument(
        "files", nargs="+", help="the .owl files, each optionally as 'Name=file.owl' to name it in the output"
    )
    ap.add_argument("--table", action="store_true", help="print one Markdown table instead of the reports")
    ns = ap.parse_args(argv)
    models = []
    for spec in ns.files:
        name, sep, path = spec.partition("=")
        c = analyse_file(path if sep else spec)
        if sep:
            c.name = name
        models.append(c)
    if ns.table:
        print(table(models))
    else:
        print("\n\n".join(report(m) for m in models))
    return 0


if __name__ == "__main__":
    sys.exit(main())
