"""#2192's pattern (R34), a structural scan of learned theories, not a run.

The pattern is two ordinary variables of one type, each bound by its own context node. In the exporter, each distinct
step sequence (prefix of a feature path, from the child's entity) gets its own ordinary variable, bound by the context
node of its last step. So a family has the pattern when one entity type is reached by two different step sequences:
two features whose paths reach one type through different steps, or one path that passes a type twice (the child's
own type, reached by the empty sequence, included).

Usage: python scan2192.py H9DIR OUT.json
"""

import json
import sys
from pathlib import Path


def scan(h9dir: Path) -> dict:
    hits = []
    families = with_parent = 0
    for t in sorted(p for p in h9dir.iterdir() if p.is_dir() and p.name.startswith("h9-")):
        theory = json.loads((t / "theory.json").read_text())
        fks = {f["name"]: (f["src"], f["dst"]) for f in theory["schema"]["fks"]}
        etype = {a["name"]: a["etype"] for a in theory["schema"]["attrs"]}
        for attr, fam in theory["families"].items():
            families += 1
            feats = fam["map"]["features"]
            if not feats:
                continue
            with_parent += 1
            reached: dict[str, set] = {etype[attr]: {()}}
            for f in feats:
                cur, prefix = etype[attr], ()
                for st in f["path"]:
                    src, dst = fks[st["fk"]]
                    assert cur == (src if st["fwd"] else dst), (t.name, attr, f)
                    cur = dst if st["fwd"] else src
                    prefix = prefix + ((st["fk"], st["fwd"]),)
                    reached.setdefault(cur, set()).add(prefix)
            twice = {ty: sorted(map(str, p)) for ty, p in reached.items() if len(p) >= 2}
            if twice:
                hits.append({"theory": t.name, "family": attr, "features": len(feats), "types_reached_twice": twice})
    return {"families": families, "families_with_a_parent": with_parent, "families_with_the_pattern": len(hits), "hits": hits}


if __name__ == "__main__":
    out = scan(Path(sys.argv[1]))
    Path(sys.argv[2]).write_text(json.dumps(out, indent=1) + "\n")
    print({k: out[k] for k in ("families", "families_with_a_parent", "families_with_the_pattern")})
    for h in out["hits"][:5]:
        print(" ", h["theory"], h["family"], h["types_reached_twice"])
