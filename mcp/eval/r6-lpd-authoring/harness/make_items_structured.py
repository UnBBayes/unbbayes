#!/usr/bin/env python3 -I
"""Derives items_structured.json from ../items/descriptions.json (context text only).

Usage: python3 -I make_items_structured.py        (rewrites items_structured.json)
Fails loudly on any context line it does not recognise.
"""
import json
import os
import re
import sys

HERE = os.path.dirname(os.path.abspath(__file__))
ITEMS = os.path.join(HERE, "..", "items", "descriptions.json")
OUT = os.path.join(HERE, "items_structured.json")


def parse_vars(text):
    out = []
    for part in text.split(","):
        m = re.fullmatch(r"\s*(\w+): (\w+)\s*", part)
        if not m:
            raise ValueError("bad variable list: %r" % text)
        out.append({"name": m.group(1), "type": m.group(2)})
    return out


def parse_states(text):
    return [s.strip() for s in text.split(",")]


def parse_context(ctx):
    lines = ctx.split("\n")
    m = re.fullmatch(r"Child node: (\w+)\((.*?)\), where (.*?)\. States, in order: (.*?)\.", lines[0])
    if not m:
        raise ValueError("bad child line: %r" % lines[0])
    child = {"name": m.group(1), "args": [a.strip() for a in m.group(2).split(",")],
             "vars": parse_vars(m.group(3)), "states": parse_states(m.group(4))}
    if child["args"] != [v["name"] for v in child["vars"]]:
        raise ValueError("child arguments and variables differ: %r" % lines[0])
    parents = []
    i = 1
    if lines[i] == "Parent nodes: none.":
        i += 1
    else:
        if lines[i] != "Parent nodes:":
            raise ValueError("bad parent header: %r" % lines[i])
        i += 1
        while lines[i].startswith("- "):
            m = re.fullmatch(r"- (\w+)\((.*?)\), where (.*?)\. States, in order: (.*?)\. Instances: (.*)\.", lines[i])
            if not m:
                raise ValueError("bad parent line: %r" % lines[i])
            name = m.group(1)
            insts = []
            for inst in re.findall(r"%s\(([^)]*)\)" % re.escape(name), m.group(5)):
                insts.append([a.strip() for a in inst.split(",")])
            parents.append({"name": name, "args": [a.strip() for a in m.group(2).split(",")],
                            "vars": parse_vars(m.group(3)), "states": parse_states(m.group(4)),
                            "instances": insts})
            i += 1
    m = re.match(r"Grounding: ([^.]*)\.(?: The distribution is for the one child instance whose ordinary "
                 r"variables are bound to (.*?); the table must cover)?", lines[i])
    if not m:
        raise ValueError("bad grounding line: %r" % lines[i])
    grounding = {}
    for cnt, typ, names in re.findall(r"(\d+) (\w+) \(([^)]*)\)", m.group(1)):
        ents = [n.strip() for n in names.split(",")]
        if len(ents) != int(cnt):
            raise ValueError("count mismatch in %r" % m.group(1))
        grounding[typ] = ents
    if m.group(2) is None:
        # the worked examples omit the sentence: the child's variables are bound to <Type>1
        bound = [grounding[v["type"]][0] for v in child["vars"]]
    else:
        bound = [b.strip() for b in m.group(2).split(",")]
    if len(bound) != len(child["vars"]):
        raise ValueError("binding mismatch: %r" % m.group(2))
    binding = {v["name"]: b for v, b in zip(child["vars"], bound)}
    return {"child": child, "parents": parents, "grounding": grounding, "child_binding": binding}


def main():
    items = json.load(open(ITEMS, encoding="utf-8"))
    out = {}
    for it in items:
        s = parse_context(it["context"])
        for p in s["parents"]:
            for inst in p["instances"]:
                if len(inst) != len(p["vars"]):
                    raise ValueError("%s: instance arity" % it["id"])
        out[it["id"]] = s
    with open(OUT, "w", encoding="utf-8") as f:
        json.dump(out, f, indent=1, sort_keys=False)
        f.write("\n")
    print("wrote %d items to %s" % (len(out), OUT))


if __name__ == "__main__":
    main()
