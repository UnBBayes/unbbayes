"""Command line: ``mebn-learning generate``, ``learn`` and ``report``."""

from __future__ import annotations

import argparse
import json
import os
import shlex
import sys
import time
from contextlib import nullcontext
from pathlib import Path

from . import __version__, confirm, estimate, mtheory
from . import bootstrap as bs
from .configs import MECHANISMS, PRESET_NAMES, preset
from .core import PRIOR_BDEU1, PRIORS
from .dataio import read_dataset
from .datasets import describe
from .e2e import DEFAULT_AGGREGATORS
from .e2e import MAX_QUERIES as E2E_MAX_QUERIES
from .generate import generate_to_folder
from .importer import WARNINGS_FILE, import_database, skipped_relations, warning_text
from .learn import learn_theory
from .measure import Settings, run_h6c
from .measure import render as render_h6c
from .noisy_or import REGISTERED_MARGIN
from .progress import (
    BAD_INPUT,
    CANNOT_WRITE,
    OVER_LIMIT,
    STEP_FAILED,
    UNEXPECTED,
    Cancelled,
    Progress,
    cancellable,
    end_with_starter,
)
from .relational import RULE_SETS, dry_load_report, load_relbench, preprocess, read_declaration, render_dry_load
from .report import render_report
from .seeds import SeedPlan, checked_out_commit


def _confirmatory(args: argparse.Namespace) -> int:
    """Run h1, h2, h6a, h6b or h6c-confirm: seeds from the checked-out commit (clean tree) or, for a development run, a number."""
    if args.dev_seed0 is not None:
        plan = SeedPlan(dev_seed0=args.dev_seed0)
    else:
        if args.freeze is None:
            raise ValueError(
                "a confirmatory run needs --freeze <sha of the run-freeze commit> (or --dev-seed0 for a development run)"
            )
        if args.theories not in (None, confirm.THEORIES):
            raise ValueError(
                f"--theories {args.theories} is refused with --freeze: the registered run has {confirm.THEORIES} "
                "theories per data set (leave the option out)"
            )
        if args.resamples != bs.RESAMPLES:
            raise ValueError(
                f"--resamples {args.resamples} is refused with --freeze: the registered run has {bs.RESAMPLES} "
                "resamples (leave the option out)"
            )
        head = checked_out_commit()  # raises RuntimeError on a dirty tree
        if args.freeze != head:
            raise RuntimeError(
                f"--freeze {args.freeze} is not the checked-out commit {head}: check out the run-freeze commit"
            )
        plan = SeedPlan(commit=head)
    theories = args.theories or confirm.THEORIES
    kw = {"theories": theories, "jobs": args.jobs, "resamples": args.resamples}
    if args.what == "h1":
        results = [confirm.h1(plan, **kw)]
    elif args.what == "h2":
        results = [confirm.h2(plan, **kw)]
    elif args.what == "h6c-confirm":
        results = [confirm.h6c(plan, **kw)]
    else:
        a, b = confirm.h6(plan, **kw)
        results = [a if args.what == "h6a" else b]
    text = "\n".join(confirm.render(r, plan) for r in results)
    if args.out:
        args.out.mkdir(parents=True, exist_ok=True)
        (args.out / "report.md").write_text(text)
        written = confirm.write_records(results, plan, args.out, " ".join(sys.argv))
        print(f"wrote {args.out / 'report.md'} and {', '.join(p.name for p in written)}")
    else:
        print(text)
    return 0


def _h5(args: argparse.Namespace) -> int:
    """The H5 harness on the databases named by ``--relbench``, ``--db`` and ``--generated``.

    With ``--run-freeze`` (#2514, #2519) every result-changing option is checked against the freeze before any data is
    read: only ``--relbench`` with exactly the frozen databases, declarations, roots and time columns, the frozen folds
    and resamples, the second rule set, and no ``--seed`` (the seeds come from the run-freeze merge commit, --freeze-commit). Without it, an H5
    database is refused, before its data is read.
    """
    from . import h5
    from .relational import load_database, load_relbench, read_declaration, sha256_file

    for item in args.relbench:
        if len(item) not in (3, 4):
            raise ValueError(f"--relbench takes FOLDER DECLARATION ROOT [TIME_COLUMN], got {' '.join(item)}")
    for item in args.db:
        if len(item) not in (2, 3):
            raise ValueError(f"--db takes SOURCE ROOT [TIME_COLUMN], got {' '.join(item)}")
    frozen = args.run_freeze is not None
    if args.freeze_commit is not None and not frozen:
        raise ValueError("--freeze-commit goes with --run-freeze")
    if frozen:  # every check before any data is read
        fr = h5.load_frozen_run(args.run_freeze, args.freeze_commit)
        h5.check_frozen_options(
            fr,
            [
                (read_declaration(it[1])["name"], it[2], it[3] if len(it) == 4 else None, sha256_file(it[1]))
                for it in args.relbench
            ],
            db=bool(args.db),
            generated=bool(args.generated),
            root_entities=args.root_entities is not None,
            seed=args.seed is not None,
            folds=args.folds,
            resamples=args.resamples,
            second_rule_set=not args.no_second_rule_set,
        )
    else:
        for item in args.relbench:
            name = read_declaration(item[1])["name"]
            h5.check_run_freeze(name, None)  # an H5 database is refused here, before its data is read
    dbs = []
    for item in args.relbench:
        dbs.append((load_relbench(item[0], item[1]), item[2], item[3] if len(item) == 4 else None))
    for item in args.db:
        raw = load_database(item[0])
        h5.check_run_freeze(raw.name, None)
        dbs.append((raw, item[1], item[2] if len(item) == 3 else None))
    for seed in args.generated:
        n = args.root_entities if args.root_entities is not None else 60
        dbs.append((h5.generated_database(seed, n, f"generated-{seed}"), "T0", None))
    if not dbs:
        raise ValueError("name at least one database (--relbench, --db or --generated)")
    summary = h5.run(
        dbs,
        args.out,
        seed=None if frozen else (args.seed if args.seed is not None else 0),
        folds=args.folds,
        second_rule_set=not args.no_second_rule_set,
        resamples=args.resamples,
        run_freeze=args.run_freeze,
        freeze_commit=args.freeze_commit,
    )
    if args.out:
        print(f"wrote {args.out / 'h5.md'} and h5.json; verdict {summary['primary']['verdict']}")
    else:
        print(h5.render(summary))
    return 0


def _count(text: str) -> int:
    if (n := int(text)) < 0:
        raise argparse.ArgumentTypeError("it can't be negative")
    return n


def _build_parser() -> argparse.ArgumentParser:
    p = argparse.ArgumentParser(prog="mebn-learning", description="Reference learner and generator for MEBN learning.")
    p.add_argument("--version", action="version", version=f"mebn-learning {__version__}")
    sub = p.add_subparsers(dest="command", required=True)

    g = sub.add_parser("generate", help="write a generated data set with its planted theory to a folder")
    g.add_argument("folder", type=Path)
    g.add_argument("--seed", type=int, required=True, help="no default: every run names its seed")
    g.add_argument(
        "--config", default="G-main", choices=PRESET_NAMES, help="a set of the evaluation plan (default G-main)"
    )
    g.add_argument("--mechanism", choices=MECHANISMS, help="the G-out mechanism (G-out defaults to noisy-or)")
    g.add_argument("--root-entities", type=int, help="entities of the first type")
    g.add_argument("--test-fan-ins", help="comma-separated fan-ins of extra test sets, for example 1,3,6,12")
    g.add_argument(
        "--set",
        action="append",
        default=[],
        metavar="NAME=VALUE",
        help="override any setting of docs/generator.md (VALUE is JSON, e.g. max_parents=3); repeatable",
    )

    m = sub.add_parser(
        "measure",
        help="measure a hypothesis of the evaluation plan on generated data (h1, h2, h6a, h6b: confirmatory; h6c: development)",
    )
    m.add_argument(
        "what",
        choices=["h1", "h2", "h6a", "h6b", "h6c", "h6c-confirm"],
        help="h1, h2, h6a, h6b, h6c-confirm: the confirmatory measures (seeds from the checked-out commit, clean tree required); "
        "h6c: the noisy-or candidate, a development run",
    )
    m.add_argument("--seed0", type=int, help="h6c only: first seed; no default: every run names its seeds")
    m.add_argument(
        "--dev-seed0",
        type=int,
        help="h1, h2, h6a, h6b: a DEVELOPMENT run with seeds from this number instead of the commit (not a confirmation)",
    )
    m.add_argument(
        "--freeze",
        metavar="SHA",
        help="h1, h2, h6a, h6b: the run-freeze commit (40 hex digits); required unless --dev-seed0, and it must equal "
        "the checked-out commit, so that a run on any other commit is refused",
    )
    m.add_argument("--theories", type=int, default=None, help="theories per data set (default 200; h6c 30)")
    m.add_argument("--jobs", type=int, default=1, help="worker processes for h1, h2, h6a, h6b")
    m.add_argument("--resamples", type=int, default=10_000, help="bootstrap resamples (plan: 10000)")
    m.add_argument("--root-entities", type=int, default=200)
    m.add_argument("--test-root-entities", type=int, default=150)
    m.add_argument("--out", type=Path, help="folder for report.md and raw.json (default: print the report)")

    i = sub.add_parser(
        "import", help="read a relational database (CSV folder with database.json, or SQLite) into a data folder"
    )
    i.add_argument("source", type=Path)
    i.add_argument("out", type=Path)
    i.add_argument("--rules", choices=sorted(RULE_SETS), default="main", help="preprocessing rule set (default main)")

    d = sub.add_parser(
        "check-data",
        help="read your own tables (CSV folder or SQLite), list every problem at once, and apply your choices",
        description="Reads your tables and never changes them. RUN gets check.json, choices.json, left-out.csv, "
        "import-report.md and, when nothing is left to decide, data/ for 'learn'. Exit 0: ready to learn. 2: something "
        "to settle first (it is listed), or a wrong choice. 3: RUN can't be written.",
    )
    d.add_argument("source", type=Path, help="a folder of CSV files, with database.json for the keys, or a SQLite file")
    d.add_argument("run", type=Path, help="the run folder: new, empty, or one of an earlier check")
    d.add_argument(
        "--choices", type=Path, default=None, help="your choices, in the form of the run folder's choices.json"
    )
    d.add_argument(
        "--progress",
        choices=["text", "json"],
        default="text",
        help="json: also write which table is being read to standard error, one JSON object a line (docs/events.md)",
    )

    ld = sub.add_parser(
        "learn-data",
        help="learn a model from your own tables, test it on hidden rows, and export it for UnBBayes",
        description="Checks your tables as 'check-data' does, tests on hidden rows how well each column is predicted, learns the model "
        "on all the rows and exports it. RUN gets report.md, report.json, learned/learned.ubf and check/. See docs/learn-data.md. "
        "Exit 0: done. 2: something you can settle, such as an empty key or a missing Java. 3: RUN can't be written. 4: a step failed. 5: it would pass a limit of time or memory, and nobody said to go ahead.",
    )
    ld.add_argument(
        "source", type=Path, help="a folder of CSV files, with database.json for the keys, or a SQLite file"
    )
    ld.add_argument("run", type=Path, nargs="?", help="the run folder: new or empty")
    ld.add_argument(
        "--estimate-only",
        action="store_true",
        help="say how long the whole run would take with 2 and with 3 parents, and stop; it needs no RUN and no Java, and writes nothing",
    )
    ld.add_argument(
        "--continue",
        dest="go_on",
        action="store_true",
        help="go on with the run that failed or was cancelled in RUN: keep its finished steps",
    )
    ld.add_argument(
        "--choices",
        type=Path,
        default=None,
        help="your choices: the choices.json of a check-data run, with how columns are treated and their order",
    )
    ld.add_argument(
        "--date",
        metavar="TABLE.COLUMN",
        help="the column of dates that orders the rows, to test on later ones; needed when there are several. none: test on random rows",
    )
    ld.add_argument(
        "--period",
        choices=("month", "week", "day"),
        help="test on whole months, weeks or days (default: the largest that leaves enough to learn from)",
    )
    ld.add_argument(
        "--test-periods", type=int, metavar="N", help="how many of them, the last ones, are the test (default: a third)"
    )
    ld.add_argument("--max-parents", type=int, choices=(2, 3), default=2, help="most parents of a column (default 2)")
    ld.add_argument(
        "--most-common",
        action=argparse.BooleanOptionalAction,
        default=True,
        help="also try the most common value of the related rows, where UnBBayes can hold it (default: yes)",
    )
    ld.add_argument(
        "--prior",
        choices=list(PRIORS),
        default=PRIOR_BDEU1,
        help="how small counts are treated: BDeu1 (default) is more cautious; CELL1 often accepts a link with fewer rows. "
        "With several rows for each person, BDeu1 is safer (docs/learn-data.md)",
    )
    ld.add_argument("--seed", type=int, default=0, help="which rows are hidden in each round (default 0)")
    ld.add_argument("--min-support", type=int, default=20, help="mark table rows learned from fewer cases (default 20)")
    ld.add_argument(
        "--progress",
        choices=["text", "json"],
        default="text",
        help="json: also write the progress events to standard error, one JSON object a line (docs/events.md)",
    )
    _limit_options(ld)
    _java_options(ld)

    y = sub.add_parser(
        "dry-load",
        help="load a RelBench database (parquet) against its declaration and report tables, kinds and order; no learning",
    )
    y.add_argument("source", type=Path, help="the database folder (manifest.yaml and db/*.parquet); never copied")
    y.add_argument("declaration", type=Path, help="its declaration.json (data/h5/<db>/declaration.json)")
    y.add_argument("--rules", choices=sorted(RULE_SETS), default="main", help="preprocessing rule set (default main)")
    y.add_argument("--out", type=Path, default=None, help="folder for dry-load.md and dry-load.json (default: print)")

    h = sub.add_parser(
        "h5",
        help="H5 harness: held-out log-loss of A0 against ONE (and FLAT) on relational databases (plan section 5, H5)",
    )
    h.add_argument(
        "--relbench",
        nargs="+",
        action="append",
        default=[],
        metavar="ITEM",
        help="a RelBench database: FOLDER DECLARATION ROOT [TIME_COLUMN] (read by load_relbench, every file checked "
        "against the declaration; needs the extra 'parquet'); repeatable",
    )
    h.add_argument(
        "--db",
        nargs="+",
        action="append",
        default=[],
        metavar="ITEM",
        help="a database: SOURCE ROOT [TIME_COLUMN] (CSV folder with database.json, or SQLite; ROOT is the root table; "
        "TIME_COLUMN, a declared date column of ROOT, gives a split by time); repeatable",
    )
    h.add_argument(
        "--generated",
        type=int,
        action="append",
        default=[],
        metavar="SEED",
        help="a generated G-main database from this seed (root T0); repeatable",
    )
    h.add_argument("--root-entities", type=int, help="--generated only: root entities (default 60)")
    h.add_argument(
        "--seed",
        type=int,
        help="seed of the split, of ONE's random instances and of the bootstrap (default 0); refused with --run-freeze, "
        "where each database's seed comes from the run-freeze merge commit (--freeze-commit)",
    )
    h.add_argument("--folds", type=int, default=5, help="folds of a random split (plan: 5)")
    h.add_argument("--resamples", type=int, default=10_000, help="bootstrap resamples (plan: 10000)")
    h.add_argument("--no-second-rule-set", action="store_true", help="skip the sensitivity rule set")
    h.add_argument(
        "--run-freeze",
        type=Path,
        help="the run freeze file (format mebn-learning-h5-freeze/2), committed by the run-freeze pull request; "
        "required for an H5 database, with --freeze-commit. A frozen run takes exactly rel-f1, rel-stack and rel-salt through --relbench, with the frozen "
        "declarations, roots, time columns, folds and resamples; --db, --generated, --root-entities, --seed and "
        "--no-second-rule-set are refused",
    )
    h.add_argument(
        "--freeze-commit",
        help="with --run-freeze: <c>, the merge commit of the run-freeze pull request on main (40 hex digits). The seeds "
        "are base_seed(<c>, S); the run must be checked out at <c>^2, <c> on origin/main's first-parent line, and "
        "<c>^1..<c> must change only the freeze file",
    )
    h.add_argument("--out", type=Path, help="folder for h5.md and h5.json (default: print the report)")

    d = sub.add_parser(
        "datasets", help="list the real data sets of the evaluation plan: source and licence status (no download)"
    )
    d.add_argument("name", nargs="?")

    l = sub.add_parser("learn", help="learn a theory from a data folder; writes theory.json and report.md")
    l.add_argument("folder", type=Path)
    l.add_argument("--out", type=Path, default=None, help="output folder (default <folder>/learned)")
    l.add_argument("--max-parents", type=_count, default=2)
    l.add_argument(
        "--estimate-only",
        action="store_true",
        help="say how long learning with 2 and with 3 parents will take, and stop (docs/estimate.md)",
    )
    _limit_options(l)
    l.add_argument(
        "--progress",
        choices=["none", "json"],
        default="none",
        help="json: write the progress events to standard error, one JSON object a line (docs/events.md)",
    )
    l.add_argument("--no-gates", action="store_true", help="do not search gating contexts")
    l.add_argument(
        "--aggregators",
        default=None,
        help="limit the aggregator search to a comma-separated subset of VALUE,ANY,MODE (off by default: all three). "
        "VALUE,ANY gives a theory whose every table family exports to UnBBayes as an exact table; MODE has no exact form there. "
        "With --noisy-or a chosen noisy-or is not an exact table (see docs/aggregators.md)",
    )
    l.add_argument(
        "--prior",
        choices=list(PRIORS),
        default=PRIOR_BDEU1,
        help="the prior over table cells, in every family's score and fitted table: BDeu1 (default; BDeu with "
        "equivalent sample size 1) or CELL1 (one imaginary case per cell; evaluation plan 1.7, section 3.1)",
    )
    l.add_argument("--min-support", type=int, default=20, help="mark table rows fitted on fewer cases (default 20)")
    l.add_argument("--noisy-or", action="store_true", help="also fit a noisy-or candidate per family (off by default)")
    l.add_argument(
        "--noisy-or-margin",
        type=float,
        default=REGISTERED_MARGIN,
        help="nats of BIC the noisy-or must win by to be chosen (default 5, the plan's margin; 0 = plain BIC; needs --noisy-or)",
    )

    e = sub.add_parser("export", help="write a learned theory as an MTheory (UBF), through UnBBayes (needs Java)")
    e.add_argument("theory", type=Path)
    e.add_argument("out", type=Path, help="the UBF file to write")
    e.add_argument("--name", default=None, help="the MTheory's name (default: the file's name)")
    e.add_argument(
        "--report", type=Path, default=None, help="write the export report (fidelity class per family) as JSON"
    )
    e.add_argument(
        "--gate-as",
        choices=("context_node", "input_node"),
        default=None,
        help="how a gate is written (default context_node)",
    )
    e.add_argument(
        "--data",
        type=Path,
        default=None,
        help="the data folder the theory was learned from: the states get the names of its values, as far as an MTheory "
        "can hold them (default: numbers, <node>_s0); needs --mapping",
    )
    e.add_argument(
        "--mapping",
        type=Path,
        default=None,
        help="with --data: write the original value of every state, and how each name is written, as JSON",
    )
    _java_options(e)

    q = sub.add_parser("query", help="query an exported theory, posteriors as JSON, through UnBBayes (needs Java)")
    q.add_argument("model", type=Path, help="a .ubf file, or a theory.json that is exported in memory")
    q.add_argument("findings", type=Path, help="the findings file (entities, relations, subclasses, attribute states)")
    q.add_argument("--node", action="append", default=[], required=True, help="the node to query; repeat with --entity")
    q.add_argument(
        "--entity", action="append", default=[], required=True, help="the entity of the query; one per --node"
    )
    q.add_argument(
        "--observe", default=None, help="comma-separated attributes whose states in the findings are observed"
    )
    q.add_argument(
        "--mapping",
        type=Path,
        default=None,
        help="the file that 'export --data' wrote with this .ubf: needed to observe a state, and the answer gets the values' own words",
    )
    q.add_argument("--out", type=Path, required=True, help="the posteriors, JSON")
    _java_options(q)

    sd = sub.add_parser(
        "save-data",
        help="save the rows of a 'learn-data' run for the MEBN editor, as a knowledge base",
        description="Writes the rows, links and values that a model was learned from as a knowledge base (.plm). In the MEBN editor, open "
        "the model, then this file with Load Knowledge Base, and ask about your rows. See docs/save-data.md.",
    )
    sd.add_argument("run", type=Path, help="the folder of a finished 'learn-data' run")
    sd.add_argument("out", type=Path, nargs="?", help="the .plm file to write")
    sd.add_argument(
        "--all-rows",
        action="store_true",
        help="write the file also when it has more rows than the MEBN editor is known to manage",
    )
    sd.add_argument("--model-name", default=None, help="what the model's file is called, for the first lines of OUT")
    sd.add_argument(
        "--facts",
        type=Path,
        default=None,
        metavar="JSON",
        help="instead of OUT, write how many rows it would have, and what there is to know about their names",
    )
    a = sub.add_parser(
        "ask",
        help="ask about one row of your tables: its links and the rows that matter are filled in (needs Java)",
    )
    a.add_argument("data", type=Path, help="the data folder that 'learn' read (what 'import' writes)")
    a.add_argument("theory", type=Path, help="the theory.json learned from it")
    a.add_argument("--node", required=True, help="the column to ask about, as Table.Column")
    which = a.add_mutually_exclusive_group(required=True)
    which.add_argument(
        "--key",
        action="append",
        help="the row, by its own key in your tables; for a key of several columns, give --key once for each, in order",
    )
    which.add_argument("--row", help="the row, by its number in the data folder's table, from 0")
    a.add_argument(
        "--observe",
        default=None,
        help='comma-separated columns whose values are known; "" for none (default: every column)',
    )
    a.add_argument(
        "--max-rows",
        type=int,
        default=None,
        help="use at most this many rows; an answer that leaves rows out is marked approximate",
    )
    a.add_argument(
        "--known",
        type=Path,
        default=None,
        help="a JSON file with single values to leave out or to change, for a 'what if' (docs/ask.md)",
    )
    a.add_argument("--before", action="store_true", help="also give the answer when only the links are known")
    a.add_argument(
        "--list",
        action="store_true",
        help="ask nothing: write the known values that the answer would rest on, and the states of their columns (no Java)",
    )
    a.add_argument("--out", type=Path, required=True, help="the answer, or with --list the list, JSON (docs/ask.md)")
    _java_options(a)

    b = sub.add_parser(
        "ask-both",
        help="ask the original and the learned model of an e2e run the same question (needs Java; docs/ask-both.md)",
    )
    b.add_argument("run_dir", type=Path, help="the folder of a finished e2e run")
    b.add_argument("--node", required=True, help="what to ask about: an attribute by its name in the original model")
    b.add_argument("--entity", required=True, help="which one, by its name in the population")
    b.add_argument("--max-cells", type=int, default=None, help="cap on the largest clique of each question")
    b.add_argument("--timeout-ms", type=int, default=None, help="time limit of each question")
    b.add_argument("--out", type=Path, required=True, help="the answers, JSON")
    _java_options(b)

    j = sub.add_parser(
        "setup-java",
        help="download this release's Java bridge jar once (checked by sha256) so export and query run without Maven",
    )
    j.add_argument("--force", action="store_true", help="fetch it again even if it is in the cache")
    j.add_argument(
        "--check", action="store_true", help="download nothing: say whether the Java side is there (exit 1: missing)"
    )
    j.add_argument(
        "--sha256",
        default=None,
        help="the fingerprint the jar must have (default: the one published beside it); also checks a jar already in the cache",
    )
    j.add_argument("--version", default=None, help="the release to fetch (default: this package's version)")
    j.add_argument(
        "--url-base", default=None, help="where releases are downloaded from (default: the GitHub releases of UnBBayes)"
    )

    c = sub.add_parser(
        "compare",
        help="compare a learned theory with the original MTheory of a run folder: report.json, report.md, cost.json "
        "(docs/comparison-report.md)",
    )
    c.add_argument("run_dir", type=Path, help="the run folder of the headless pipeline")
    c.add_argument("--max-cells", type=int, default=None, help="cap on the largest clique of each query")
    c.add_argument("--timeout-ms", type=int, default=None, help="time limit of each query")
    c.add_argument("--no-queries", action="store_true", help="leave out part (c), the queries (no Java needed)")
    _java_options(c)

    x = sub.add_parser(
        "e2e",
        help="the headless cycle: sample tables from an MTheory, learn, export a UBF and compare it with the original "
        "(docs/e2e.md; needs Java)",
    )
    x.add_argument("--mtheory", type=Path, required=True, help="the original MTheory, a .ubf file (its .owl beside it)")
    x.add_argument("--population", type=Path, required=True, help="the population file (docs/sampling.md)")
    x.add_argument("--seed", type=int, required=True, help="the sampler's seed; the run is determined by it")
    x.add_argument("--out", type=Path, required=True, help="the run folder to write (must not exist or be empty)")
    x.add_argument(
        "--continue",
        dest="go_on",
        action="store_true",
        help="go on with the run that failed or was cancelled in --out: keep its finished steps",
    )
    x.add_argument("--max-parents", type=int, default=2)
    x.add_argument("--no-gates", action="store_true", help="do not search gating contexts")
    x.add_argument(
        "--aggregators",
        default=",".join(DEFAULT_AGGREGATORS),
        help="the aggregators the learner may use (default VALUE,ANY: every family exports as an exact table)",
    )
    x.add_argument("--prior", choices=list(PRIORS), default=PRIOR_BDEU1, help="the prior over table cells")
    x.add_argument("--min-support", type=int, default=20, help="mark table rows fitted on fewer cases (default 20)")
    x.add_argument("--no-queries", action="store_true", help="leave out part (c) of the report, the queries")
    x.add_argument("--max-queries", type=int, default=E2E_MAX_QUERIES, help="at most this many questions (default 10)")
    x.add_argument("--max-cells", type=int, default=None, help="cap on the largest clique of each query")
    x.add_argument("--timeout-ms", type=int, default=None, help="time limit of each query")
    x.add_argument(
        "--progress",
        choices=["none", "json"],
        default="none",
        help="json: also write the progress events to standard error, one JSON object a line (docs/events.md)",
    )
    _java_options(x)

    d = sub.add_parser(
        "describe",
        help="say what there is to learn from an MTheory before e2e runs: its attributes, which arcs can't be, and the rows a population gives "
        "(docs/e2e.md; no Java)",
    )
    d.add_argument("mtheory", type=Path, help="the MTheory, a .ubf file (its .owl beside it)")
    d.add_argument("--population", type=Path, default=None, help="the population file (docs/sampling.md)")
    d.add_argument(
        "--progress",
        choices=["none", "json"],
        default="none",
        help="json: also write the description to standard error, as a progress event (docs/events.md)",
    )

    r = sub.add_parser("report", help="render report.md from a theory.json")
    r.add_argument("theory", type=Path)
    r.add_argument("--out", type=Path, default=None, help="Markdown file (default: next to the theory)")
    return p


def _limit_options(p: argparse.ArgumentParser) -> None:
    p.add_argument(
        "--go-ahead", action="store_true", help="learn also when it will pass a limit of time or memory; don't ask"
    )
    p.add_argument(
        "--limit-minutes",
        type=_positive,
        default=estimate.MINUTES,
        help="ask first when learning will take longer than this (default 10)",
    )
    p.add_argument(
        "--limit-memory",
        type=_positive,
        default=estimate.MEMORY_SHARE,
        help="ask first when learning will need more than this share of the computer's memory (default 0.5)",
    )
    p.add_argument(
        "--jobs",
        type=_at_least_one,
        help=f"how many columns to learn at once, each in its own process (default: up to {estimate.MOST_JOBS} when that is worth it). "
        "Fewer start when the memory limit has no room for them. The result is the same",
    )


def _java_options(p: argparse.ArgumentParser) -> None:
    p.add_argument(
        "--classpath",
        default=None,
        help="Java class path of modules/unbbayes.learning.mebn and the UnBBayes core (default: $MEBN_LEARNING_CLASSPATH)",
    )
    p.add_argument("--java", default=None, help="the java executable (default: the one on the PATH)")


def _overrides(args: argparse.Namespace) -> dict:
    """The settings given on the command line as keyword overrides of the preset."""
    out: dict = {}
    for item in args.set:
        name, sep, raw = item.partition("=")
        if not sep:
            raise ValueError(f"--set expects NAME=VALUE, got '{item}'")
        try:
            value = json.loads(raw)
        except json.JSONDecodeError:
            raise ValueError(f"--set {name}: value is not JSON: {raw}") from None
        out[name] = tuple(value) if isinstance(value, list) else value
    if args.mechanism:
        out["mechanism"] = args.mechanism
    if args.root_entities:
        out["root_entities"] = args.root_entities
    if args.test_fan_ins:
        out["test_fan_ins"] = tuple(int(x) for x in args.test_fan_ins.split(","))
    return out


def _dry_load(args: argparse.Namespace) -> int:
    """Load a RelBench database and report it, with the wall time and the process's peak memory (issue #2425).

    Nothing is learned or scored, and nothing derived from the data is written except the report itself.
    """
    import resource
    import time

    t0 = time.perf_counter()
    db = load_relbench(args.source, args.declaration)
    loaded = preprocess(db, RULE_SETS[args.rules])
    report = dry_load_report(db, loaded, read_declaration(args.declaration))
    report["seconds"] = round(time.perf_counter() - t0, 1)
    peak = resource.getrusage(resource.RUSAGE_SELF).ru_maxrss
    # ru_maxrss is in bytes on macOS and in kilobytes on Linux
    report["peak_rss_mb"] = round(peak / (1 << 20) if sys.platform == "darwin" else peak / 1024, 1)
    text = render_dry_load(report) + f"\nLoaded in {report['seconds']} s; peak memory {report['peak_rss_mb']} MB.\n"
    if args.out:
        args.out.mkdir(parents=True, exist_ok=True)
        (args.out / "dry-load.md").write_text(text)
        (args.out / "dry-load.json").write_text(json.dumps(report, indent=2) + "\n")
        print(f"wrote {args.out / 'dry-load.md'} and dry-load.json")
    else:
        print(text, end="")
    return 0


EXIT_ASK, EXIT_CANCELLED = estimate.EXIT_ASK, 130


def _at_least_one(text: str) -> int:
    x = int(text)
    if x < 1:
        raise argparse.ArgumentTypeError("it must be 1 or more")
    return x


def _positive(text: str) -> float:
    x = float(text)
    if not 0 < x < float("inf"):
        raise argparse.ArgumentTypeError("it must be more than 0")
    return x


def _learn(args) -> int:
    """``learn``: say how long it will take, ask when that passes a limit, learn. 5: it asked, and the answer wasn't yes."""
    progress = Progress(sys.stderr if args.progress == "json" else None)
    reason = BAD_INPUT
    try:
        run = args.folder.parent
        if not args.folder.exists() and args.folder.name == "data" and (run / "check.json").is_file():
            raise ValueError(
                f"{run}: 'check-data' still has something to settle there, so there is nothing to learn from yet"
            )
        with cancellable() if args.progress == "json" else nullcontext():
            with progress.step("estimate") as detail:
                schema, order, skel, values = read_dataset(args.folder)
                aggregators = None if args.aggregators is None else [x.strip() for x in args.aggregators.split(",")]
                kw = {"max_parents": args.max_parents, "search_gates": not args.no_gates}
                kw |= {"aggregators": aggregators, "prior": args.prior}
                memory = estimate.computer_memory()
                most = None if args.go_ahead or memory is None else args.limit_memory * memory
                each = estimate.of_each_process(skel, values)
                room = None if memory is None else args.limit_memory * memory

                def measure(most_bytes: float | None) -> tuple[dict, int]:
                    est = estimate.estimate(schema, order, skel, values, **kw, most_bytes=most_bytes)
                    return est, estimate.share_out(est, each, len(order), args.jobs, room)

                est, jobs = measure(most)
                detail.update(estimate.described(est, memory, args.limit_minutes, args.limit_memory))
                over = detail["over"]
            for k, e in est["parents"].items():
                print(f"With {k} parents: {estimate.words(e)}", flush=True)
            if args.estimate_only:
                progress.done()
                return 0
            while over and not args.go_ahead:
                if not estimate.asked(
                    est, memory, over, args.limit_minutes, args.limit_memory, at_terminal=args.progress == "none"
                ):
                    progress.failed(EXIT_ASK, OVER_LIMIT)
                    return EXIT_ASK
                if est["parents"][str(args.max_parents)]["seconds"] is not None:
                    break
                est, jobs = measure(None)  # the memory is fine: now the time can be measured
                over = [
                    x for x in estimate.over(est, memory, args.limit_minutes, args.limit_memory) if x == estimate.TIME
                ]
            reason = STEP_FAILED
            with progress.step("learn") as detail:
                left, columns = estimate.Left(est), 0

                def on_column(column: str) -> None:
                    nonlocal columns
                    columns += 1
                    progress.update(column=columns, of=len(order), seconds_left=round(left.finished(column), 3))

                t0 = time.perf_counter()
                theory = learn_theory(
                    schema,
                    order,
                    skel,
                    values,
                    **kw,
                    noisy_or_candidate=args.noisy_or,
                    noisy_or_margin=args.noisy_or_margin,
                    min_support=args.min_support,
                    on_column=on_column,
                    jobs=jobs,
                )
                est["took"] = {"seconds": time.perf_counter() - t0}
                detail["arcs"] = sum(len(f["map"]["features"]) for f in theory["families"].values())
                reason = CANNOT_WRITE
                out = args.out or args.folder / "learned"
                out.mkdir(parents=True, exist_ok=True)
                dropped = import_warnings(args.folder)
                if dropped:  # plan 2.3: a reference left out is never silent: a WARN line, theory.json and report.md
                    theory["references_left_out"] = dropped
                    for n in dropped:
                        print(f"WARN {warning_text(n)}", file=sys.stderr)
                (out / "theory.json").write_text(json.dumps(theory, indent=2) + "\n")
                (out / "report.md").write_text(render_report(theory))
                (out / "estimate.json").write_text(json.dumps(est, indent=2) + "\n")
            print(f"wrote {out / 'theory.json'} and {out / 'report.md'}")
            progress.done()
            return 0
    except Cancelled:
        progress.cancelled()
        return EXIT_CANCELLED
    except Exception:
        progress.failed(1, reason)
        raise


def _check_data(args) -> int:
    """``check-data``: 0 when the tables are ready to learn, 2 when something is left to settle, 3 when RUN can't be written."""
    progress = Progress(sys.stderr if args.progress == "json" else None)
    try:
        return _check_tables(args, progress)
    except Exception:
        progress.failed(1, UNEXPECTED)  # what the window waits for; the error itself is still shown
        raise


def _check_tables(args, progress: Progress) -> int:
    from . import owndata

    def failed(code: int, reason: str, e: Exception) -> int:
        print(f"mebn-learning: error: {e}", file=sys.stderr)
        progress.failed(code, reason)
        return code

    try:
        with cancellable() if args.progress == "json" else nullcontext(), progress.step("check") as detail:
            done = owndata.check_to_folder(
                args.source, args.run, args.choices, lambda t, i, k: progress.update(table=t, number=i, of=k)
            )
            r = done.report
            detail |= {"tables": len(r["tables"]), "rows": sum(t["rows"] for t in r["tables"]), "ready": r["ready"]}
    except Cancelled:
        progress.cancelled()
        return EXIT_CANCELLED
    except (OSError, owndata.NotOurFolder) as e:
        return failed(3, CANNOT_WRITE, e)
    except owndata.DataCheckError as e:
        return failed(2, BAD_INPUT, e)
    for p in r["problems"]:
        print(f"{owndata.problem_text(p)} Choice: {owndata.choice_text(p)}.")
    waiting = owndata.to_decide(r)
    for k in waiting:
        print(f"TO DECIDE {owndata.proposed_text(k)}", file=sys.stderr)
    for c in r["choices_not_used"]:
        where = ".".join([c["table"], *([" + ".join(c["columns"])] if c.get("columns") else [])])
        said = f"WARN no such problem in these tables: {c['problem']} in {where}"
        if c["choice"] == owndata.LEAVE_COLUMN_OUT:
            said += '. To leave out a column without empty cells, list it under "columns" with "treat": "leave-out"'
        print(said, file=sys.stderr)
    for text in r["to_settle"]:
        print(f"TO SETTLE {text}", file=sys.stderr)
    out = sum(t["left_out"] for t in r["tables"])
    print(
        f"wrote {args.run} ({len(r['tables'])} tables, {out:,} rows left out)"
        + ("" if r["ready"] else "; not ready to learn")
    )
    choices = "" if args.choices is None else f" --choices {shlex.quote(str(args.choices))}"
    if waiting:
        lines = shlex.quote(str(args.run / owndata.REPORT_FILE))
        print(
            f"To confirm the proposed link{'s' * (len(waiting) > 1)} or give {'them' if len(waiting) > 1 else 'it'} up: {lines} has the lines for your choices"
        )
    if r["ready"]:
        dates = [f"{d['table']}.{d['column']}" for d in r["dates"]]
        which = " --date COLUMN" if len(dates) > 1 else ""
        print(f"Next: mebn-learning learn-data {shlex.quote(str(args.source))} NEW_FOLDER{choices}{which}")
        if which:
            print(
                f"COLUMN is the column of dates that orders the rows: {', '.join(dates)}. Or none, to test on random rows"
            )
    elif not r["files_not_read"]:
        mine = shlex.quote(str(args.run / owndata.CHOICES_FILE))
        accept = any("proposed" in p for p in r["problems"])
        print(
            f"Next: copy {mine}, fill in what is to settle, and check again with --choices and your copy (docs/own-data.md)"
            + '. To accept a proposed key, delete "by": "proposed" from its entry' * accept
        )
    progress.done()
    return 0 if r["ready"] else 2


def import_warnings(folder: Path) -> list[dict]:
    """What `import` recorded in the data folder about relations it dropped (empty for a folder that was not imported)."""
    marker = folder / WARNINGS_FILE
    if not marker.is_file():
        return []
    return json.loads(marker.read_text())


def main(argv: list[str] | None = None) -> int:
    """Entry point; returns the process exit code."""
    end_with_starter()
    args = _build_parser().parse_args(argv)
    if args.command not in STOP_THEIR_JAVA:
        return _run_command(args)
    try:
        with cancellable():
            return _run_command(args)
    except Cancelled:
        print("mebn-learning: cancelled", file=sys.stderr)
        return EXIT_CANCELLED


# Asked to stop, these stop their Java too (#3463). e2e, learn and learn-data have progress events, and do it themselves
STOP_THEIR_JAVA = ("ask", "ask-both", "compare", "export", "query")


def _run_command(args) -> int:
    try:
        if args.command == "generate":
            cfg = preset(args.config, **_overrides(args))
            gs = generate_to_folder(args.folder, args.seed, cfg)
            extra = f" and {len(gs.tests)} test sets" if gs.tests else ""
            print(f"wrote {args.config} (seed {args.seed}) data, truth.json{extra} to {args.folder}")
        elif args.command == "measure" and args.what != "h6c":  # h6c alone is the development run
            return _confirmatory(args)
        elif args.command == "measure":
            if args.seed0 is None:
                raise SystemExit("measure h6c: --seed0 is required (every run names its seeds)")
            res = run_h6c(Settings(args.seed0, args.theories or 30, args.root_entities, args.test_root_entities))
            text = render_h6c(res)
            if args.out:
                args.out.mkdir(parents=True, exist_ok=True)
                (args.out / "report.md").write_text(text)
                (args.out / "raw.json").write_text(json.dumps(res, indent=2) + "\n")
                print(f"wrote {args.out / 'report.md'} and raw.json")
            else:
                print(text)

        elif args.command == "import":
            ld = import_database(args.source, args.out, RULE_SETS[args.rules])
            for n in skipped_relations(ld):
                print(f"WARN {warning_text(n)}", file=sys.stderr)
            print(
                f"wrote {args.out} ({len(ld.schema.types)} types, {len(ld.schema.attrs)} templates, {sum(ld.row_counts.values())} rows)"
            )
        elif args.command == "check-data":
            return _check_data(args)
        elif args.command == "dry-load":
            return _dry_load(args)
        elif args.command == "h5":
            return _h5(args)
        elif args.command == "datasets":
            print(describe(args.name))
        elif args.command == "learn":
            return _learn(args)
        elif args.command == "export":
            code = mtheory.run_java(
                mtheory.export_args(
                    args.theory, args.out, args.name, args.report, args.gate_as, args.data, args.mapping
                ),
                args.classpath,
                args.java,
            )
            if code == 0 and args.mapping is not None:
                mtheory.name_merged(args.data, args.mapping)
            return code
        elif args.command == "query":
            return mtheory.run_java(
                mtheory.query_args(
                    args.model,
                    args.findings,
                    args.node,
                    args.entity,
                    args.out,
                    args.observe.split(",") if args.observe else None,
                    args.mapping,
                ),
                args.classpath,
                args.java,
            )
        elif args.command == "save-data":
            from mebn_learning import savedata

            if args.facts is not None:
                facts = json.dumps(savedata.Saved(args.run).facts(), indent=1, ensure_ascii=False)
                args.facts.write_text(facts + "\n", encoding="utf-8")
            elif args.out is None:
                raise ValueError("save-data needs the .plm file to write, or --facts")
            else:
                print("\n".join(savedata.save_data(args.run, args.out, args.all_rows, args.model_name)))
        elif args.command == "ask":
            from mebn_learning import ask

            observe = None if args.observe is None else [x.strip() for x in args.observe.split(",") if x.strip()]
            question = (args.data, args.theory, args.node, args.key or args.row, args.out, observe)
            if args.list:
                if args.before or args.max_rows is not None:
                    raise ValueError("--list asks nothing, so --before and --max-rows don't go with it")
                print(ask.list_line(ask.list_file(*question, changed=args.known)))
                return 0
            answer = ask.ask_file(
                *question, args.max_rows, args.classpath, args.java, changed=args.known, before=args.before
            )
            print(ask.line(answer))
        elif args.command == "ask-both":
            from mebn_learning import askboth

            print(
                askboth.line(
                    askboth.ask_file(
                        args.run_dir,
                        args.node,
                        args.entity,
                        args.out,
                        args.classpath,
                        args.java,
                        args.max_cells,
                        args.timeout_ms,
                    )
                )
            )
        elif args.command == "setup-java":
            from mebn_learning import bridge

            if args.check:
                jar = bridge.cached_jar(args.version)
                there = bool(os.environ.get(mtheory.CLASSPATH_ENV)) or jar.is_file()
                print(f"ready: {jar}" if there else f"missing: {jar}")
                return 0 if there else 1
            try:
                jar = bridge.setup_java(args.version, args.url_base, args.force, args.sha256)
            except bridge.BridgeError as e:
                print(f"mebn-learning: error: {e}", file=sys.stderr)
                return 1 if args.sha256 is None else e.exit_code
            print(f"bridge jar ready: {jar}")
            print("export and query use it when --classpath and $MEBN_LEARNING_CLASSPATH are not set")
        elif args.command == "compare":
            from mebn_learning import compare

            return compare.report(
                args.run_dir, args.classpath, args.java, args.max_cells, args.timeout_ms, queries_off=args.no_queries
            )
        elif args.command == "e2e":
            from mebn_learning import e2e

            return e2e.run(
                args.mtheory,
                args.population,
                args.seed,
                args.out,
                args.classpath,
                args.java,
                e2e.LearnOptions(
                    max_parents=args.max_parents,
                    aggregators=tuple(x.strip() for x in args.aggregators.split(",") if x.strip()),
                    prior=args.prior,
                    search_gates=not args.no_gates,
                    min_support=args.min_support,
                ),
                queries_off=args.no_queries,
                max_queries=args.max_queries,
                events=sys.stderr if args.progress == "json" else None,
                max_cells=args.max_cells,
                timeout_ms=args.timeout_ms,
                go_on=args.go_on,
            )
        elif args.command == "describe":
            from mebn_learning.describe import run as run_describe

            return run_describe(args.mtheory, args.population, sys.stderr if args.progress == "json" else None)
        elif args.command == "learn-data":
            from mebn_learning import learndata

            if args.estimate_only and (args.run or args.go_on):
                _build_parser().error("--estimate-only writes nothing: leave RUN and --continue out")
            if not args.estimate_only and not args.run:
                _build_parser().error("learn-data needs RUN, a new or empty folder")
            return learndata.run(
                args.source,
                args.run,
                args.choices,
                args.seed,
                args.max_parents,
                args.min_support,
                args.classpath,
                args.java,
                limits=learndata.Limits(args.limit_minutes, args.limit_memory, args.go_ahead, args.jobs),
                dates=learndata.Dates(args.date, args.period, args.test_periods),
                go_on=args.go_on,
                events=sys.stderr if args.progress == "json" else None,
                most_common=args.most_common,
                prior=args.prior,
            )
        elif args.command == "report":
            theory = json.loads(args.theory.read_text())
            out = args.out or args.theory.with_name("report.md")
            out.write_text(render_report(theory))
            print(f"wrote {out}")
    except (
        OSError,
        ValueError,
        KeyError,
        RuntimeError,
        ImportError,
    ) as e:  # BridgeError and JavaSideError are RuntimeErrors
        print(f"mebn-learning: error: {e}", file=sys.stderr)
        return 1
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
