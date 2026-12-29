# /// script
# requires-python = ">=3.11"
# dependencies = ["numpy==2.3.5"]
# ///
# Copyright (C) 2026 UnBBayes contributors. Licensed under the GNU LGPL v3 (see LICENSE.txt).
"""Answers of the gallery's BNMA models, calculated from the original Netica files without UnBBayes (issue #4141).

    uv run tools/gallery/netica_answers.py --originals <folder with <number>.dne>

It has its own small reader for Netica's .dne format and its own variable elimination, written apart from the core's,
so a mistake in reading a file or in the junction tree shows as a difference. For each model it writes
``src/test/resources/unbbayes/io/bnma-gallery/<id>.tsv``, which the core's ``BnmaGalleryTest`` compares with UnBBayes's answers on the
converted copy. One line each, tab-separated, states counted from 0 in the file's order:

- ``Q``, then the findings of a question as ``node=state`` (none in the first question);
- ``P``, a chance node and its probabilities;
- ``U``, a decision and for each option the best expected value over the other decisions, or ``-`` if the option is
  impossible with these findings.
"""

import argparse
import itertools
import math
import os
import random
import re
import sys

import numpy as np

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, HERE)
import catalogue_bnma as catalogue  # noqa: E402
import import_bnlearn  # noqa: E402  (the checksum check)

OUT = os.path.join(HERE, "..", "..", "src", "test", "resources", "unbbayes", "io", "bnma-gallery")
QUESTIONS = 12
TOKEN = re.compile(r'"(?:\\.|[^"\\])*"|//[^\n]*|[{}()=;,]|[^\s{}()=;,"]+', re.S)


def parse(text):
    """The nodes of a .dne file: a list of (name, {field: tokens})."""
    tokens = [t for t in TOKEN.findall(text) if not t.startswith("//")]

    def block(i):
        fields, nodes = {}, []
        while tokens[i] != "}":
            if tokens[i] == ";":
                i += 1
            elif tokens[i] == "node":
                name = tokens[i + 1]
                (body, _), i = block(i + 3)
                nodes.append((name, body))
            elif tokens[i + 1] == "=":
                key, value, depth = tokens[i], [], 0
                i += 2
                while depth or tokens[i] != ";":
                    depth += (tokens[i] == "{") - (tokens[i] == "}")
                    value.append(tokens[i])
                    i += 1
                fields[key] = value
            elif tokens[i + 2] == "{":
                _, i = block(i + 3)  # a named block, such as visual V1 {...}
            else:
                raise ValueError("unexpected: %s" % " ".join(tokens[i:i + 4]))
        return (fields, nodes), i + 1

    return block(tokens.index("bnet") + 3)[0][1]


def flat(value):
    return [t for t in value or [] if t not in ("(", ")", ",")]


class Model:
    """The tables of a Netica file: ``factors`` for chance nodes, ``utilities``, and the decisions."""

    def __init__(self, text):
        self.size, self.factors, self.utilities, self.decisions, self.chance = {}, [], {}, [], []
        nodes = [(n, b, b["kind"][0]) for n, b in parse(text) if b["kind"][0] != "CONSTANT"]
        for name, body, _ in nodes:
            levels = flat(body.get("levels"))
            ranges = len(levels) - (0 if body.get("discrete") == ["TRUE"] else 1)
            self.size[name] = len(flat(body.get("states"))) or len(flat(body.get("statetitles"))) or max(ranges, 0)
        for name, body, kind in nodes:
            parents, k = flat(body.get("parents")), self.size[name]
            shape = [self.size[p] for p in parents]
            if kind == "UTILITY":
                self.utilities[name] = (parents, np.array([float(x) for x in flat(body["functable"])]).reshape(shape))
            elif kind == "DECISION":
                self.decisions.append(name)
                self.factors.append(((name,), np.ones(k) / k))
            else:
                self.chance.append(name)
                self.factors.append((tuple(parents) + (name,), self.table(body, shape, k)))

    @staticmethod
    def table(body, shape, k):
        if "probs" in body:
            a = np.array([float(x) for x in flat(body["probs"])]).reshape(shape + [k])
            return a / a.sum(-1)[..., None]
        if "functable" in body:  # the state of each row; @imposs marks a row that can't occur
            names = flat(body.get("states"))
            rows = [np.ones(k) / k if x == "@imposs" else np.eye(k)[int(x[1:]) if x[0] == "#" else names.index(x)]
                    for x in flat(body["functable"])]
            return np.array(rows).reshape(shape + [k])
        return np.ones(shape + [k]) / k

    def joint(self, query, findings):
        """The table over ``query`` of P(query, findings), by variable elimination."""
        factors = []
        for scope, a in self.factors:
            fixed = [v in findings and v not in query for v in scope]
            a = a[tuple(findings[v] if f else slice(None) for v, f in zip(scope, fixed))]
            factors.append((tuple(v for v, f in zip(scope, fixed) if not f), a))
        for v in query:
            if v in findings:
                factors.append(((v,), np.eye(self.size[v])[findings[v]]))

        def product(parts, keep):
            scope = list(dict.fromkeys(v for s, _ in parts for v in s))
            args = [x for s, a in parts for x in (a, [scope.index(v) for v in s])]
            keep = [v for v in scope if v in keep]
            return tuple(keep), np.einsum(*args, [scope.index(v) for v in keep], optimize="greedy")

        left = {v for s, _ in factors for v in s} - set(query)
        while left:
            def cost(v):
                near = set().union(*[s for s, _ in factors if v in s])
                return math.prod(self.size[x] for x in near)
            v = min(sorted(left), key=cost)
            left.remove(v)
            with_v = [f for f in factors if v in f[0]]
            factors = [f for f in factors if v not in f[0]]
            factors.append(product(with_v, set().union(*[s for s, _ in with_v]) - {v}))
        scope, a = product(factors, set(query))
        return np.transpose(a, [scope.index(v) for v in query]) if query else a

    def probabilities(self, node, findings):
        p = self.joint((node,), findings)
        return p / p.sum()

    def value(self, findings, options):
        """The expected value with every decision fixed, or None if the findings can't occur with these options."""
        given, total = {**findings, **options}, 0.0
        if any(findings.get(d, s) != s for d, s in options.items()) or self.joint((), given) <= 0:
            return None
        for parents, table in self.utilities.values():
            table = table[tuple(options[p] if p in options else slice(None) for p in parents)]
            query = tuple(p for p in parents if p not in options)
            if query:
                w = self.joint(query, given)
                total += float((w / w.sum() * table).sum())
            else:
                total += float(table)
        return total

    def best(self, findings):
        """For each decision, the best expected value of each option over the other decisions; None if impossible."""
        plans = {c: self.value(findings, dict(zip(self.decisions, c)))
                 for c in itertools.product(*[range(self.size[d]) for d in self.decisions])}
        out = {}
        for i, d in enumerate(self.decisions):
            out[d] = [max((v for c, v in plans.items() if c[i] == s and v is not None), default=None)
                      for s in range(self.size[d])]
        return out


def questions(model, seed):
    """No findings, then up to QUESTIONS sets of one to three findings on chance nodes, each with a probability."""
    r, out = random.Random(seed), [{}]
    for k in range(QUESTIONS):
        findings, nodes = {}, list(model.chance)
        r.shuffle(nodes)
        for n in nodes[:1 + k % 3]:
            possible = [s for s, p in enumerate(model.probabilities(n, findings)) if p > 1e-3]
            findings[n] = r.choice(possible)
        if findings not in out:
            out.append(findings)
    return out


def lines(model, seed):
    for findings in questions(model, seed):
        yield "\t".join(["Q"] + ["%s=%d" % f for f in findings.items()])
        for n in model.chance:
            yield "\t".join(["P", n] + ["%.9g" % p for p in model.probabilities(n, findings)])
        if model.utilities:
            for d, values in model.best(findings).items():
                yield "\t".join(["U", d] + ["-" if v is None else "%.9g" % v for v in values])


def main(argv=None):
    parser = argparse.ArgumentParser(description=__doc__.split("\n")[0])
    parser.add_argument("--originals", required=True, help="folder with the downloaded files, <number>.dne")
    args = parser.parse_args(argv)
    os.makedirs(OUT, exist_ok=True)
    for model_id, m in catalogue.MODELS.items():
        path = os.path.join(args.originals, "%d.dne" % m["bnma"])
        with open(path, "rb") as f:
            data = f.read()
        import_bnlearn.verify(data, m["sha256"], path)
        text = "\n".join(lines(Model(data.decode("cp1252", errors="replace")), m["bnma"]))
        with open(os.path.join(OUT, model_id + ".tsv"), "w", encoding="utf-8", newline="\n") as f:
            f.write("# %s, calculated by tools/gallery/netica_answers.py from the file with SHA-256 %s\n%s\n"
                    % (catalogue.page(model_id), m["sha256"], text))
        print(model_id)
    return 0


if __name__ == "__main__":
    sys.exit(main())
