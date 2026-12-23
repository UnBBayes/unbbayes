#!/usr/bin/env python3
"""R6 pilot, harness 2: tokenizer, parser and evaluator for LPD 2, draft 0.

Does what prompts/grammar_lpd2_for_prompt.md says (draft 0 plus its four clarifications), and no more.
Pure standard library.

    python3 -I harness/lpd2/lpd2.py INPUT.json

INPUT.json is one object (or a JSON array of objects) with the item's context fields
(`child`, `parents`, `grounding`, `child_binding`: see harness/items_structured.json) and `script`.
The answer is one JSON object (or an array), either
    {"ok": true, "rows": [{"parents": [...], "dist": {...}}, ...]}      canonical row order
or  {"ok": false, "stage": "parse"|"compile"|"eval", "diagnostics": "line L, column C: ..."}.

Stages:
  parse    the script is not in the grammar (bad character, unexpected token, missing otherwise ...)
  compile  the script is in the grammar but does not make sense for this node: unknown name, state or
           type, a type mismatch, a parent used with the wrong arguments, a table that does not sum
           to 1, a noisy_or on a node that is not Boolean. Checked on every branch, taken or not.
  eval     a runtime error on one parent configuration: min or max over an empty range, or a parent
           instance that does not exist. The diagnostic names the configuration.

Readings of what the grammar leaves open (each is the plain reading of its text):
  - Names are case-sensitive. Keywords: let case otherwise noisy_or for in where and or not any all
    count min max. (`leak` is only special right after `noisy_or {`.)
  - `not` binds tighter than `and`, which binds tighter than `or`; `and` and `or` are evaluated left to
    right and stop early. `let` values are computed first, in order, for each configuration.
  - A name inside a condition or expression is, in this order: a bound variable (the node's own
    arguments, a comprehension variable) or a `let`; else, only when compared with a min/max result,
    a state of that parent. Entities compare with = and != only (same type). Numbers have no sign.
  - A `let` may hold any expression (number, entity or min/max result).
  - Numbers in tables and noisy_or are used as written; no normalisation happens.
"""
import itertools
import json
import sys

KEYWORDS = {"let", "case", "otherwise", "noisy_or", "for", "in", "where", "and", "or", "not",
            "any", "all", "count", "min", "max"}
CMP = {"=", "!=", "<", "<=", ">", ">="}


class LPDError(Exception):
    def __init__(self, stage, line, col, msg):
        Exception.__init__(self, msg)
        self.stage, self.line, self.col, self.msg = stage, line, col, msg

    def text(self):
        return "line %d, column %d: %s" % (self.line, self.col, self.msg)


# ---------------------------------------------------------------- tokenizer

class Tok(object):
    __slots__ = ("kind", "val", "line", "col")

    def __init__(self, kind, val, line, col):
        self.kind, self.val, self.line, self.col = kind, val, line, col

    def describe(self):
        if self.kind == "eof":
            return "the end of the script"
        return "'%s'" % self.val


def tokenize(src):
    toks = []
    i, line, col = 0, 1, 1
    n = len(src)
    while i < n:
        c = src[i]
        if c == "\n":
            i, line, col = i + 1, line + 1, 1
            continue
        if c in " \t\r":
            i, col = i + 1, col + 1
            continue
        start_col = col
        if c.isalpha() or c == "_":
            j = i
            while j < n and (src[j].isalnum() or src[j] == "_"):
                j += 1
            word = src[i:j]
            toks.append(Tok("kw" if word in KEYWORDS else "name", word, line, start_col))
            col += j - i
            i = j
            continue
        if c.isdigit() or (c == "." and i + 1 < n and src[i + 1].isdigit()):
            j = i
            while j < n and src[j].isdigit():
                j += 1
            if j < n and src[j] == ".":
                j += 1
                if j >= n or not src[j].isdigit():
                    raise LPDError("parse", line, start_col, "malformed number '%s'" % src[i:j])
                while j < n and src[j].isdigit():
                    j += 1
            if j < n and (src[j].isalpha() or src[j] == "_"):
                raise LPDError("parse", line, start_col, "malformed number '%s'" % src[i:j + 1])
            toks.append(Tok("num", src[i:j], line, start_col))
            col += j - i
            i = j
            continue
        two = src[i:i + 2]
        if two in ("->", "!=", "<=", ">="):
            toks.append(Tok("sym", two, line, start_col))
            i, col = i + 2, col + 2
            continue
        if c in "{}(),:=<>+-":
            toks.append(Tok("sym", c, line, start_col))
            i, col = i + 1, col + 1
            continue
        raise LPDError("parse", line, start_col, "unexpected character '%s'" % c)
    toks.append(Tok("eof", "", line, col))
    return toks


# ---------------------------------------------------------------- parser (AST = tuples)
# dists:  ("table", tok, [(state_tok, num_tok)])
#         ("case", tok, [(cond, dist)], otherwise_dist)
#         ("noisy", tok, leak_tok, [(var_tok, type_tok, cond, num_tok)])
# conds:  ("and", a, b) ("or", a, b) ("not", a) ("cmp", optok, l, r)
#         ("atom", nametok, [argtoks], op, statetok) ("quant", kindtok, vartok, typetok, cond)
# exprs:  ("num", tok) ("name", tok) ("count", tok, vartok, typetok, cond)
#         ("minmax", tok, nametok, [argtoks], vartok, typetok, cond_or_None) ("bin", optok, l, r)

class Parser(object):
    def __init__(self, toks):
        self.t = toks
        self.i = 0

    @property
    def cur(self):
        return self.t[self.i]

    def err(self, msg, tok=None):
        tok = tok or self.cur
        raise LPDError("parse", tok.line, tok.col, msg)

    def is_sym(self, s):
        return self.cur.kind == "sym" and self.cur.val == s

    def is_kw(self, s):
        return self.cur.kind == "kw" and self.cur.val == s

    def expect_sym(self, s, what=None):
        if not self.is_sym(s):
            self.err("expected '%s'%s but found %s" % (s, (" " + what) if what else "", self.cur.describe()))
        tok = self.cur
        self.i += 1
        return tok

    def expect_kw(self, s, what=None):
        if not self.is_kw(s):
            self.err("expected '%s'%s but found %s" % (s, (" " + what) if what else "", self.cur.describe()))
        tok = self.cur
        self.i += 1
        return tok

    def expect_name(self, what):
        if self.cur.kind != "name":
            self.err("expected %s but found %s" % (what, self.cur.describe()))
        tok = self.cur
        self.i += 1
        return tok

    def expect_num(self, what):
        if self.cur.kind != "num":
            self.err("expected %s but found %s" % (what, self.cur.describe()))
        tok = self.cur
        self.i += 1
        return tok

    # body ::= let* dist
    def body(self):
        lets = []
        while self.is_kw("let"):
            self.i += 1
            name = self.expect_name("a name after 'let'")
            self.expect_sym("=", "after the name in 'let'")
            lets.append((name, self.expr()))
        d = self.dist()
        if self.cur.kind != "eof":
            self.err("unexpected %s after the end of the distribution" % self.cur.describe())
        return lets, d

    def dist(self):
        if self.is_sym("{"):
            return self.table()
        if self.is_kw("case"):
            return self.case()
        if self.is_kw("noisy_or"):
            return self.noisy()
        self.err("expected a distribution ('{', 'case' or 'noisy_or') but found %s" % self.cur.describe())

    def table(self):
        open_tok = self.expect_sym("{")
        entries = []
        while True:
            st = self.expect_name("a state name")
            self.expect_sym(":", "after the state name")
            entries.append((st, self.expect_num("a probability")))
            if self.is_sym(","):
                self.i += 1
                continue
            break
        self.expect_sym("}", "or ',' to close the table")
        return ("table", open_tok, entries)

    def case(self):
        tok = self.expect_kw("case")
        branches = []
        while not self.is_kw("otherwise"):
            if self.cur.kind == "eof":
                self.err("'case' needs an 'otherwise ->' branch; the script ends first")
            c = self.cond()
            self.expect_sym("->", "after the condition of a branch")
            branches.append((c, self.dist()))
        if not branches:
            self.err("'case' needs at least one branch before 'otherwise'")
        self.i += 1
        self.expect_sym("->", "after 'otherwise'")
        return ("case", tok, branches, self.dist())

    def noisy(self):
        tok = self.expect_kw("noisy_or")
        self.expect_sym("{", "after 'noisy_or'")
        if not (self.cur.kind == "name" and self.cur.val == "leak"):
            self.err("expected 'leak' but found %s" % self.cur.describe())
        self.i += 1
        self.expect_sym(":", "after 'leak'")
        leak = self.expect_num("the leak probability")
        causes = []
        if not self.is_kw("for"):
            self.err("'noisy_or' needs at least one 'for' cause; found %s" % self.cur.describe())
        while self.is_kw("for"):
            self.i += 1
            var = self.expect_name("a variable name after 'for'")
            self.expect_kw("in", "after the variable")
            typ = self.expect_name("a type name")
            self.expect_kw("where", "(a noisy_or cause always has a 'where')")
            c = self.cond()
            self.expect_sym(":", "after the condition of a cause")
            causes.append((var, typ, c, self.expect_num("the cause probability")))
        self.expect_sym("}", "to close 'noisy_or'")
        return ("noisy", tok, leak, causes)

    # conditions
    def cond(self):
        left = self.cond_and()
        while self.is_kw("or"):
            self.i += 1
            left = ("or", left, self.cond_and())
        return left

    def cond_and(self):
        left = self.cond_not()
        while self.is_kw("and"):
            self.i += 1
            left = ("and", left, self.cond_not())
        return left

    def cond_not(self):
        if self.is_kw("not"):
            self.i += 1
            return ("not", self.cond_not())
        return self.cond_prim()

    def cond_prim(self):
        if self.is_sym("("):
            self.i += 1
            c = self.cond()
            self.expect_sym(")", "to close the parenthesis")
            return c
        if self.is_kw("any") or self.is_kw("all"):
            tok = self.cur
            self.i += 1
            self.expect_sym("{", "after '%s'" % tok.val)
            var = self.expect_name("a variable name")
            self.expect_kw("in", "after the variable")
            typ = self.expect_name("a type name")
            self.expect_kw("where", "(in '%s' the condition is required)" % tok.val)
            c = self.cond()
            self.expect_sym("}", "to close '%s'" % tok.val)
            return ("quant", tok, var, typ, c)
        # a parent atom: NAME "(" args ")" ("=" | "!=") STATE
        if self.cur.kind == "name" and self.t[self.i + 1].kind == "sym" and self.t[self.i + 1].val == "(":
            name = self.cur
            self.i += 2
            args = self.args()
            self.expect_sym(")", "to close the arguments")
            if not (self.is_sym("=") or self.is_sym("!=")):
                self.err("expected '=' or '!=' and a state after %s(...) but found %s" % (name.val, self.cur.describe()))
            op = self.cur
            self.i += 1
            st = self.expect_name("a state name")
            return ("atom", name, args, op, st)
        left = self.expr()
        if not (self.cur.kind == "sym" and self.cur.val in CMP):
            self.err("expected a comparison (=, !=, <, <=, >, >=) but found %s" % self.cur.describe())
        op = self.cur
        self.i += 1
        return ("cmp", op, left, self.expr())

    def args(self):
        out = [self.expect_name("an argument name")]
        while self.is_sym(","):
            self.i += 1
            out.append(self.expect_name("an argument name"))
        return out

    # expressions
    def expr(self):
        left = self.term()
        while self.is_sym("+") or self.is_sym("-"):
            op = self.cur
            self.i += 1
            left = ("bin", op, left, self.term())
        return left

    def term(self):
        c = self.cur
        if c.kind == "num":
            self.i += 1
            return ("num", c)
        if c.kind == "name":
            if self.t[self.i + 1].kind == "sym" and self.t[self.i + 1].val == "(":
                self.err("a parent value like %s(...) can only be used as '%s(...) = State', "
                         "or inside min{...} and max{...}" % (c.val, c.val))
            self.i += 1
            return ("name", c)
        if c.kind == "kw" and c.val == "count":
            self.i += 1
            self.expect_sym("{", "after 'count'")
            var = self.expect_name("a variable name")
            self.expect_kw("in", "after the variable")
            typ = self.expect_name("a type name")
            self.expect_kw("where", "(in 'count' the condition is required)")
            cnd = self.cond()
            self.expect_sym("}", "to close 'count'")
            return ("count", c, var, typ, cnd)
        if c.kind == "kw" and c.val in ("min", "max"):
            self.i += 1
            self.expect_sym("{", "after '%s'" % c.val)
            name = self.expect_name("a parent node name")
            self.expect_sym("(", "after the parent name")
            args = self.args()
            self.expect_sym(")", "to close the arguments")
            self.expect_kw("for", "after the parent in '%s'" % c.val)
            var = self.expect_name("a variable name")
            self.expect_kw("in", "after the variable")
            typ = self.expect_name("a type name")
            cnd = None
            if self.is_kw("where"):
                self.i += 1
                cnd = self.cond()
            self.expect_sym("}", "to close '%s'" % c.val)
            return ("minmax", c, name, args, var, typ, cnd)
        self.err("expected a number, a name, 'count', 'min' or 'max' but found %s" % c.describe())


# ---------------------------------------------------------------- the node (from the item's context)

class Node(object):
    def __init__(self, spec):
        self.child = spec["child"]
        self.child_states = list(self.child["states"])
        self.parents = {}
        for p in spec["parents"]:
            self.parents[p["name"]] = p
        self.grounding = spec["grounding"]
        self.binding = spec["child_binding"]
        self.types_of_child_vars = {v["name"]: v["type"] for v in self.child["vars"]}
        # parent instances in context order: (parent name, entity tuple)
        self.instances = []
        for p in spec["parents"]:
            for ent in p["instances"]:
                self.instances.append((p["name"], tuple(ent)))
        self.inst_index = {inst: k for k, inst in enumerate(self.instances)}


# ---------------------------------------------------------------- static check ("compile")
# types: "num", ("ent", T), ("ord", P)

def cerr(tok, msg):
    raise LPDError("compile", tok.line, tok.col, msg)


class Checker(object):
    def __init__(self, node):
        self.n = node

    def check_type(self, tok):
        if tok.val not in self.n.grounding:
            cerr(tok, "unknown type '%s' (types: %s)" % (tok.val, ", ".join(sorted(self.n.grounding))))

    def run(self, lets, d):
        scope = {k: ("ent", t) for k, t in self.n.types_of_child_vars.items()}
        for name, e in lets:
            scope = dict(scope)
            t = self.expr(e, scope)
            if t == "unknown":
                cerr(e[1], "unknown name '%s'" % e[1].val)
            scope[name.val] = t
        self.dist(d, scope)

    def dist(self, d, scope):
        kind = d[0]
        if kind == "table":
            seen = set()
            total = 0.0
            for st, num in d[2]:
                if st.val not in self.n.child_states:
                    cerr(st, "'%s' is not a state of %s (states: %s)" % (
                        st.val, self.n.child["name"], ", ".join(self.n.child_states)))
                if st.val in seen:
                    cerr(st, "state '%s' appears twice in the table" % st.val)
                seen.add(st.val)
                total += float(num.val)
            if abs(total - 1.0) > 1e-9:
                cerr(d[1], "the table sums to %s, not 1" % repr(round(total, 12)))
        elif kind == "case":
            for c, body in d[2]:
                self.cond(c, scope)
                self.dist(body, scope)
            self.dist(d[3], scope)
        else:
            if sorted(self.n.child_states) != ["false", "true"]:
                cerr(d[1], "noisy_or applies only to a Boolean node (states true, false); %s has states %s" % (
                    self.n.child["name"], ", ".join(self.n.child_states)))
            if float(d[2].val) > 1:
                cerr(d[2], "the leak must be between 0 and 1")
            for var, typ, c, num in d[3]:
                self.check_type(typ)
                inner = dict(scope)
                inner[var.val] = ("ent", typ.val)
                self.cond(c, inner)
                if float(num.val) > 1:
                    cerr(num, "a cause probability must be between 0 and 1")

    def cond(self, c, scope):
        k = c[0]
        if k in ("and", "or"):
            self.cond(c[1], scope)
            self.cond(c[2], scope)
        elif k == "not":
            self.cond(c[1], scope)
        elif k == "atom":
            self.parent_call(c[1], c[2], scope)
            p = self.n.parents[c[1].val]
            if c[4].val not in p["states"]:
                cerr(c[4], "'%s' is not a state of %s (states: %s)" % (c[4].val, p["name"], ", ".join(p["states"])))
        elif k == "quant":
            self.check_type(c[3])
            inner = dict(scope)
            inner[c[2].val] = ("ent", c[3].val)
            self.cond(c[4], inner)
        else:
            self.compare(c, scope)

    def parent_call(self, name_tok, args, scope):
        if name_tok.val not in self.n.parents:
            cerr(name_tok, "unknown parent '%s' (parents: %s)" % (name_tok.val, ", ".join(self.n.parents) or "none"))
        p = self.n.parents[name_tok.val]
        if len(args) != len(p["vars"]):
            cerr(name_tok, "%s takes %d argument(s), not %d" % (p["name"], len(p["vars"]), len(args)))
        for a, v in zip(args, p["vars"]):
            t = scope.get(a.val)
            if t is None:
                cerr(a, "unknown name '%s'" % a.val)
            if t != ("ent", v["type"]):
                cerr(a, "argument '%s' is not of type %s, which %s needs here" % (a.val, v["type"], p["name"]))

    def compare(self, c, scope):
        op, l, r = c[1], c[2], c[3]
        lt = self.expr(l, scope, allow_state_of=None)
        rt = self.expr(r, scope, allow_state_of=None)
        # a bare name that is not in scope may be a state of the other side's parent
        lt = self.resolve_state(l, lt, rt, scope)
        rt = self.resolve_state(r, rt, lt, scope)
        if lt is None or rt is None:
            return
        if lt == "num" and rt == "num":
            return
        if lt[0] == "ent" and rt[0] == "ent":
            if lt != rt:
                cerr(op, "cannot compare a %s with a %s" % (lt[1], rt[1]))
            if op.val not in ("=", "!="):
                cerr(op, "entities can only be compared with = and !=")
            return
        if lt[0] == "ord" and rt[0] == "ord":
            if lt != rt:
                cerr(op, "cannot compare values of %s with values of %s" % (lt[1], rt[1]))
            return
        cerr(op, "cannot compare %s with %s" % (self.show(lt), self.show(rt)))

    @staticmethod
    def show(t):
        if t == "num":
            return "a number"
        if t[0] == "ent":
            return "an entity of type " + t[1]
        return "a state of " + t[1]

    def resolve_state(self, e, t, other, scope):
        """An unknown bare name next to a min/max result is a state of that parent."""
        if t != "unknown":
            return t
        name = e[1].val
        if other != "unknown" and other is not None and other != "num" and other[0] == "ord":
            states = self.n.parents[other[1]]["states"]
            if name in states:
                return other
            cerr(e[1], "'%s' is not a state of %s (states: %s)" % (name, other[1], ", ".join(states)))
        cerr(e[1], "unknown name '%s'" % name)

    def expr(self, e, scope, allow_state_of=None):
        k = e[0]
        if k == "num":
            return "num"
        if k == "name":
            t = scope.get(e[1].val)
            if t is not None:
                return t
            return "unknown"
        if k == "bin":
            lt = self.expr(e[2], scope)
            rt = self.expr(e[3], scope)
            for t, sub in ((lt, e[2]), (rt, e[3])):
                if t == "unknown":
                    cerr(sub[1], "unknown name '%s'" % sub[1].val)
                if t != "num":
                    cerr(e[1], "'%s' needs numbers, but one side is %s" % (e[1].val, self.show(t)))
            return "num"
        if k == "count":
            self.check_type(e[3])
            inner = dict(scope)
            inner[e[2].val] = ("ent", e[3].val)
            self.cond(e[4], inner)
            return "num"
        # minmax
        self.check_type(e[5])
        inner = dict(scope)
        inner[e[4].val] = ("ent", e[5].val)
        self.parent_call(e[2], e[3], inner)
        if e[6] is not None:
            self.cond(e[6], inner)
        return ("ord", e[2].val)


# ---------------------------------------------------------------- evaluator

def rerr(tok, msg):
    raise LPDError("eval", tok.line, tok.col, msg)


class Evaluator(object):
    def __init__(self, node, lets, d):
        self.n, self.lets, self.d = node, lets, d

    def row(self, states, label):
        """states: parent instance states (list, context order). Returns {state: p}."""
        self.states = states
        self.label = label
        env = {k: ("ent", self.n.types_of_child_vars[k], v) for k, v in self.n.binding.items()}
        for name, e in self.lets:
            env = dict(env)
            env[name.val] = self.expr(e, env)
        return self.dist(self.d, env)

    def dist(self, d, env):
        kind = d[0]
        if kind == "table":
            out = {s: 0.0 for s in self.n.child_states}
            for st, num in d[2]:
                out[st.val] = float(num.val)
            return out
        if kind == "case":
            for c, body in d[2]:
                if self.cond(c, env):
                    return self.dist(body, env)
            return self.dist(d[3], env)
        # noisy_or
        fail = 1.0 - float(d[2].val)
        for var, typ, c, num in d[3]:
            for ent in self.n.grounding[typ.val]:
                inner = dict(env)
                inner[var.val] = ("ent", typ.val, ent)
                if self.cond(c, inner):
                    fail *= 1.0 - float(num.val)
        return {"true": 1.0 - fail, "false": fail}

    def cond(self, c, env):
        k = c[0]
        if k == "and":
            return self.cond(c[1], env) and self.cond(c[2], env)
        if k == "or":
            return self.cond(c[1], env) or self.cond(c[2], env)
        if k == "not":
            return not self.cond(c[1], env)
        if k == "atom":
            st = self.parent_state(c[1], c[2], env)
            return (st == c[4].val) if c[3].val == "=" else (st != c[4].val)
        if k == "quant":
            vals = (self.cond(c[4], dict(env, **{c[2].val: ("ent", c[3].val, ent)}))
                    for ent in self.n.grounding[c[3].val])
            return any(vals) if c[1].val == "any" else all(vals)
        return self.compare(c, env)

    def parent_state(self, name_tok, args, env):
        ents = tuple(env[a.val][2] for a in args)
        key = (name_tok.val, ents)
        if key not in self.n.inst_index:
            rerr(name_tok, "%s(%s) is not a parent instance of this node (instances: %s)" % (
                name_tok.val, ", ".join(ents),
                ", ".join("%s(%s)" % (p, ", ".join(e)) for p, e in self.n.instances if p == name_tok.val)))
        return self.states[self.n.inst_index[key]]

    def compare(self, c, env):
        op = c[1].val
        lv = self.plain(self.expr(c[2], env, other=c[3]))
        rv = self.plain(self.expr(c[3], env, other=c[2]))
        return {"=": lv == rv, "!=": lv != rv, "<": lv < rv, "<=": lv <= rv, ">": lv > rv, ">=": lv >= rv}[op]

    @staticmethod
    def plain(v):
        """The comparable part of a value: a number, an entity name or a state index."""
        return v[2] if isinstance(v, tuple) else v

    def expr(self, e, env, other=None):
        k = e[0]
        if k == "num":
            return float(e[1].val) if "." in e[1].val else int(e[1].val)
        if k == "name":
            if e[1].val in env:
                return env[e[1].val]
            # a state of the parent whose min/max is on the other side
            p = self.ord_parent(other, env)
            states = self.n.parents[p]["states"] if p in self.n.parents else []
            if e[1].val not in states:
                rerr(e[1], "unknown name '%s'" % e[1].val)
            return states.index(e[1].val)
        if k == "bin":
            a, b = self.expr(e[2], env), self.expr(e[3], env)
            return a + b if e[1].val == "+" else a - b
        if k == "count":
            return sum(1 for ent in self.n.grounding[e[3].val]
                       if self.cond(e[4], dict(env, **{e[2].val: ("ent", e[3].val, ent)})))
        # minmax
        p = self.n.parents[e[2].val]
        vals = []
        for ent in self.n.grounding[e[5].val]:
            inner = dict(env, **{e[4].val: ("ent", e[5].val, ent)})
            if e[6] is not None and not self.cond(e[6], inner):
                continue
            st = self.parent_state(e[2], e[3], inner)
            vals.append(p["states"].index(st))
        if not vals:
            rerr(e[1], "%s over an empty range (no %s satisfies the filter)" % (e[1].val, e[5].val))
        return ("ord", e[2].val, min(vals) if e[1].val == "min" else max(vals))

    def ord_parent(self, other, env):
        """The parent whose state order a bare state name is read in: the other side of the comparison is a
        min/max, or a let-bound min/max (its value in env is ("ord", parent, index))."""
        while other is not None and other[0] == "bin":
            other = other[2]
        if other is not None:
            if other[0] == "minmax":
                return other[2].val
            if other[0] == "name" and isinstance(env.get(other[1].val), tuple) and env[other[1].val][0] == "ord":
                return env[other[1].val][1]
        return None


# ---------------------------------------------------------------- driver

def configs(node):
    """Parent instance states in the canonical order (first instance slowest, declared states)."""
    pstates = [node.parents[p]["states"] for p, _ in node.instances]
    return itertools.product(*pstates)


def internal(stage, e):
    """An unexpected exception in the checker or evaluator becomes a one-line error, never a traceback."""
    return {"ok": False, "stage": stage,
            "diagnostics": "line 1, column 1: the checker could not process this script (%s)" % type(e).__name__}


def score(spec):
    try:
        try:
            toks = tokenize(spec["script"])
            lets, d = Parser(toks).body()
        except LPDError:
            raise
        except Exception as e:
            return internal("parse", e)
        node = Node(spec)
        try:
            Checker(node).run(lets, d)
        except LPDError:
            raise
        except Exception as e:
            return internal("compile", e)
        ev = Evaluator(node, lets, d)
        rows = []
        for states in configs(node):
            label = ", ".join("%s(%s)=%s" % (p, ",".join(e), s) for (p, e), s in zip(node.instances, states))
            try:
                dist = ev.row(list(states), label)
            except LPDError as e:
                e.msg += " [parents: %s]" % (label or "none")
                raise
            except Exception as e:
                return internal("eval", e)
            rows.append({"parents": list(states), "dist": dist})
        return {"ok": True, "rows": rows}
    except LPDError as e:
        return {"ok": False, "stage": e.stage, "diagnostics": e.text()}


def main(argv):
    if len(argv) != 2:
        sys.stderr.write(__doc__)
        return 2
    with open(argv[1], encoding="utf-8") as f:
        data = json.load(f)
    out = [score(x) for x in data] if isinstance(data, list) else score(data)
    sys.stdout.write(json.dumps(out) + "\n")
    return 0


if __name__ == "__main__":
    sys.exit(main(sys.argv))
