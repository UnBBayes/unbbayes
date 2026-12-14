"""Command line: ``mebn-learning generate``, ``learn`` and ``report``."""

from __future__ import annotations

import argparse
import json
import sys
from pathlib import Path

from . import __version__
from .dataio import read_dataset
from .datasets import describe
from .generate import generate_to_folder
from .importer import import_database
from .learn import learn_theory
from .relational import RULE_SETS
from .report import render_report


def _build_parser() -> argparse.ArgumentParser:
    p = argparse.ArgumentParser(prog="mebn-learning", description="Reference learner and generator for MEBN learning.")
    p.add_argument("--version", action="version", version=f"mebn-learning {__version__}")
    sub = p.add_subparsers(dest="command", required=True)

    g = sub.add_parser("generate", help="write a generated data set with its planted theory to a folder")
    g.add_argument("folder", type=Path)
    g.add_argument("--seed", type=int, required=True, help="no default: every run names its seed")
    g.add_argument("--types", type=int, default=3, help="number of entity types (default 3)")
    g.add_argument("--extra-relations", type=int, default=1)
    g.add_argument("--root-entities", type=int, default=100, help="entities of the first type (default 100)")
    g.add_argument("--fanout", type=int, default=3, help="each type has this many times more entities than the last")
    g.add_argument("--p-gate", type=float, default=0.0, help="chance of a gating context per family with parents")

    i = sub.add_parser(
        "import", help="read a relational database (CSV folder with database.json, or SQLite) into a data folder"
    )
    i.add_argument("source", type=Path)
    i.add_argument("out", type=Path)
    i.add_argument("--rules", choices=sorted(RULE_SETS), default="main", help="preprocessing rule set (default main)")

    d = sub.add_parser(
        "datasets", help="list the real data sets of the evaluation plan: source and licence status (no download)"
    )
    d.add_argument("name", nargs="?")

    l = sub.add_parser("learn", help="learn a theory from a data folder; writes theory.json and report.md")
    l.add_argument("folder", type=Path)
    l.add_argument("--out", type=Path, default=None, help="output folder (default <folder>/learned)")
    l.add_argument("--max-parents", type=int, default=2)
    l.add_argument("--no-gates", action="store_true", help="do not search gating contexts")

    r = sub.add_parser("report", help="render report.md from a theory.json")
    r.add_argument("theory", type=Path)
    r.add_argument("--out", type=Path, default=None, help="Markdown file (default: next to the theory)")
    return p


def main(argv: list[str] | None = None) -> int:
    """Entry point; returns the process exit code."""
    args = _build_parser().parse_args(argv)
    try:
        if args.command == "generate":
            generate_to_folder(
                args.folder,
                args.seed,
                n_types=args.types,
                extra_fks=args.extra_relations,
                root_entities=args.root_entities,
                p_gate=args.p_gate,
                fanout=args.fanout,
            )
            print(f"wrote data and truth.json to {args.folder}")
        elif args.command == "import":
            ld = import_database(args.source, args.out, RULE_SETS[args.rules])
            print(
                f"wrote {args.out} ({len(ld.schema.types)} types, {len(ld.schema.attrs)} templates, {sum(ld.row_counts.values())} rows)"
            )
        elif args.command == "datasets":
            print(describe(args.name))
        elif args.command == "learn":
            schema, order, skel, values = read_dataset(args.folder)
            theory = learn_theory(
                schema, order, skel, values, max_parents=args.max_parents, search_gates=not args.no_gates
            )
            out = args.out or args.folder / "learned"
            out.mkdir(parents=True, exist_ok=True)
            (out / "theory.json").write_text(json.dumps(theory, indent=2) + "\n")
            (out / "report.md").write_text(render_report(theory))
            print(f"wrote {out / 'theory.json'} and {out / 'report.md'}")
        elif args.command == "report":
            theory = json.loads(args.theory.read_text())
            out = args.out or args.theory.with_name("report.md")
            out.write_text(render_report(theory))
            print(f"wrote {out}")
    except (OSError, ValueError, KeyError) as e:
        print(f"mebn-learning: error: {e}", file=sys.stderr)
        return 1
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
