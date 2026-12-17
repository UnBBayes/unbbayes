"""Does the committed H9 development set equal what the code at this commit draws? ``python -m mebn_learning.h9_regen_check [--committed DIR] [--out DIR] [--json FILE]``.

R38 on #2076: the development cases of the L run are the ones that the frozen commit's own generator draws from the development seeds
without a cap. This regenerates them (``python -m mebn_learning.h9 OUT``, default seeds, no ``--cap``) into a temporary folder, and compares
them with the committed ``modules/unbbayes.learning.mebn/src/test/resources/h9`` at hash level: file by file (sha256 of the bytes), and query by
query (sha256 of the query's canonical JSON, with its position in the case). It prints the commit it ran at (and refuses a dirty tree unless
``--allow-dirty``), the count of files and queries that differ, which keys of the case files differ, and ``IDENTICAL``, ``EQUAL EXCEPT selection`` or ``DIFFERENT``
(exit 0 only for IDENTICAL; 1 otherwise, each difference listed: the field-level lines are a report, never an acceptance). It also prints the sha256 of the ``h9.py`` that ran, and refuses when that file is not the one committed at HEAD of its checkout.
"""

from __future__ import annotations

import argparse
import hashlib
import json
import subprocess
import sys
import tempfile
from collections import Counter
from pathlib import Path

from . import h9

COMMITTED = Path("modules/unbbayes.learning.mebn/src/test/resources/h9")
# What R38 accepts as a known difference: the two counters that 81935ba45 added to a case's ``selection`` and the ``references.json`` files
# (one per theory) that the same commit added. Any other ``selection`` key (``worlds_drawn`` and the statistics) or other file must be equal.
ALLOWED_SELECTION_KEYS = frozenset({"relation_rows", "relation_rows_without_target"})
ALLOWED_ONLY_REGENERATED = "references.json"


def _sha(data: bytes) -> str:
    return hashlib.sha256(data).hexdigest()


def hash_files(root: Path) -> dict[str, str]:
    """``{relative path: sha256 of the bytes}`` of every file below ``root``."""
    return {p.relative_to(root).as_posix(): _sha(p.read_bytes()) for p in sorted(root.rglob("*")) if p.is_file()}


def query_hashes(root: Path) -> dict[str, str]:
    """``{"theory/case#index": sha256 of the canonical JSON of the query}`` of every query of every case below ``root``."""
    out: dict[str, str] = {}
    for case in sorted(root.glob("h9-*/case-*.json")):
        for i, q in enumerate(json.loads(case.read_text())["queries"]):
            out[f"{case.parent.name}/{case.stem}#{i}"] = _sha(
                json.dumps(q, sort_keys=True, separators=(",", ":")).encode()
            )
    return out


def _canonical(obj) -> bytes:
    return json.dumps(obj, sort_keys=True, separators=(",", ":")).encode()


def compare(regenerated: Path, committed: Path) -> dict:
    """The comparison of two folders of cases, by hashes.

    * theories: sha256 of each ``theory.json``, raw bytes;
    * cases: sha256 of each case file's canonical JSON with ``selection`` removed (``cases_equal_without_selection``), and which ``selection`` keys
      differ (``selection_keys_differing``: counts of the keys that differ in value or are on one side only);
    * queries: sha256 of each query's canonical JSON, by position in its case;
    * files that exist on one side only (``files_only_regenerated``, ``files_only_committed``), for example the ``references.json`` that
      81935ba45 added; and ``files_differing``, every file whose bytes differ (the byte-level count).

    ``equal_except_selection`` is true when the theories, the cases without ``selection`` and the queries are all equal; ``identical`` when every
    file is also byte-equal and there is none on one side only.
    """
    a, b = hash_files(regenerated), hash_files(committed)
    both = sorted(set(a) & set(b))
    theories = [f for f in both if f.endswith("/theory.json")]
    theories_equal = sum(a[f] == b[f] for f in theories)
    cases = [f for f in both if "/case-" in f and f.endswith(".json")]
    selection_keys: Counter = Counter()
    cases_equal = 0
    for f in cases:
        ja, jb = json.loads((regenerated / f).read_text()), json.loads((committed / f).read_text())
        sa, sb = ja.pop("selection", {}), jb.pop("selection", {})
        cases_equal += _sha(_canonical(ja)) == _sha(_canonical(jb))
        selection_keys.update(k for k in set(sa) | set(sb) if sa.get(k) != sb.get(k))
    qa, qb = query_hashes(regenerated), query_hashes(committed)
    queries = sorted(k for k in set(qa) | set(qb) if qa.get(k) != qb.get(k))
    differing = sorted(f for f in both if a[f] != b[f])
    only_regenerated, only_committed = sorted(set(a) - set(b)), sorted(set(b) - set(a))
    unexpected_keys = sorted(set(selection_keys) - ALLOWED_SELECTION_KEYS)
    unexpected_files = [f for f in only_regenerated if Path(f).name != ALLOWED_ONLY_REGENERATED]
    equal_except_selection = (
        theories_equal == len(theories)
        and cases_equal == len(cases)
        and not queries
        and len(cases) > 0
        and not only_committed
        and not unexpected_keys
        and not unexpected_files
    )
    return {
        "theories": len(theories),
        "theories_byte_equal": theories_equal,
        "cases": len(cases),
        "cases_equal_without_selection": cases_equal,
        "selection_keys_differing": dict(selection_keys),
        "selection_keys_unexpected": unexpected_keys,
        "files_only_regenerated_unexpected": unexpected_files,
        "queries_regenerated": len(qa),
        "queries_committed": len(qb),
        "queries_differing": len(queries),
        "files_regenerated": len(a),
        "files_committed": len(b),
        "files_differing": len(differing),
        "files_only_regenerated": only_regenerated,
        "files_only_committed": only_committed,
        "differing_queries": queries,
        "differing_files": differing,
        "equal_except_selection": equal_except_selection,
        "identical": not differing and not only_regenerated and not only_committed,
    }


def _git(cwd: Path, *args: str) -> str | None:
    """The output of ``git -C cwd ARGS``, ``None`` when git fails (no repository, no HEAD, no git)."""
    try:
        done = subprocess.run(["git", "-C", str(cwd), *args], capture_output=True, text=True, check=False)
    except OSError:
        return None
    return done.stdout.strip() if done.returncode == 0 else None


def _blob_sha256(repo: Path, relative: str) -> str | None:
    """The sha256 of ``relative`` as committed at ``HEAD`` of ``repo`` (``None`` when git has no such file)."""
    done = subprocess.run(["git", "-C", str(repo), "show", f"HEAD:{relative}"], capture_output=True, check=False)
    return _sha(done.stdout) if done.returncode == 0 else None


def _toplevel(path: Path) -> str | None:
    """The root of the git repository that holds ``path``, ``None`` when there is none."""
    top = _git(path if path.is_dir() else path.parent, "rev-parse", "--show-toplevel")
    return str(Path(top).resolve()) if top else None


def main(argv: list[str] | None = None) -> int:
    p = argparse.ArgumentParser(description=__doc__.splitlines()[0])
    p.add_argument(
        "--committed",
        type=Path,
        default=COMMITTED,
        help="the committed cases (default: the module's test resources, run from the repository root)",
    )
    p.add_argument("--out", type=Path, help="keep the regenerated cases here (default: a temporary folder)")
    p.add_argument("--json", type=Path, help="write the comparison as JSON")
    p.add_argument(
        "--allow-dirty",
        action="store_true",
        help="run on a dirty tree (a check for development only: the commit is reported with +dirty)",
    )
    args = p.parse_args(argv)
    module = Path(h9.__file__).resolve()  # the generator that will run: its repository is the one whose commit counts
    repo = module.parent
    head = _git(repo, "rev-parse", "HEAD")
    status = _git(repo, "status", "--porcelain")
    if not head or status is None or _toplevel(module) is None:
        print(
            f"refused: the generator ({module}) is not in a git checkout with a HEAD, so no commit can be recorded",
            file=sys.stderr,
        )
        return 2
    dirty = bool(status)
    if args.out is not None and args.out.exists() and any(args.out.iterdir()):
        print(f"refused: --out {args.out} is not empty", file=sys.stderr)
        return 2
    if dirty and not args.allow_dirty:
        print(
            "refused: the working tree is not clean (R38 needs a clean checkout; --allow-dirty is for development)",
            file=sys.stderr,
        )
        return 2
    if not args.committed.is_dir():
        print(
            f"refused: no committed cases at {args.committed} (run from the repository root, or pass --committed)",
            file=sys.stderr,
        )
        return 2
    top = Path(_toplevel(module) or "")
    module_sha = _sha(module.read_bytes())
    in_head = _blob_sha256(top, module.relative_to(top).as_posix()) if module.is_relative_to(top) else None
    if in_head != module_sha and not args.allow_dirty:
        print(
            f"refused: the generator that was loaded ({module}, sha256 {module_sha[:12]}) is not the file committed at HEAD of its checkout",
            file=sys.stderr,
        )
        return 2
    if _toplevel(module) != _toplevel(args.committed.resolve()):
        print(
            f"refused: the generator ({module}) and the committed cases ({args.committed}) are in different repositories",
            file=sys.stderr,
        )
        return 2
    with tempfile.TemporaryDirectory() as tmp:
        out = args.out or Path(tmp) / "regenerated"
        if h9.main([str(out)]) != 0:  # the documented command: default development seeds, no --cap
            print("refused: the generator failed", file=sys.stderr)
            return 2
        result = compare(out, args.committed)
    result["commit"] = head + ("+dirty" if dirty else "")
    result["generator"] = str(module)
    result["generator_sha256"] = module_sha
    result["generator_matches_head"] = in_head == module_sha
    result["command"] = "python -m mebn_learning.h9 OUT  (default development seeds, no --cap)"
    if args.json:
        args.json.write_text(json.dumps(result, indent=1) + "\n")
    print(f"commit {result['commit']} (generator {module}, sha256 {module_sha})")
    print(f"theories byte-equal: {result['theories_byte_equal']} of {result['theories']}")
    print(f"cases equal without selection: {result['cases_equal_without_selection']} of {result['cases']}")
    print(f"selection keys that differ (case files affected): {result['selection_keys_differing'] or 'none'}")
    print(
        f"queries differing: {result['queries_differing']} of {result['queries_regenerated']} regenerated / {result['queries_committed']} committed"
    )
    print(
        f"files differing by bytes: {result['files_differing']}; only in the regenerated set: {len(result['files_only_regenerated'])}; only in the committed set: {len(result['files_only_committed'])}"
    )
    for f in result["files_only_regenerated"]:
        print(f"only in the regenerated set: {f}")
    for f in result["files_only_committed"]:
        print(f"only in the committed set: {f}")
    for f in result["differing_files"]:
        print(f"bytes differ: {f}")
    for q in result["differing_queries"]:
        print(f"query differs: {q}")
    verdict = (
        "IDENTICAL"
        if result["identical"]
        else "EQUAL EXCEPT selection"
        if result["equal_except_selection"]
        else "DIFFERENT"
    )
    print(verdict)
    # exit 0 only when every file and every query is identical: the field-level lines above are a report, never an acceptance
    return 0 if result["identical"] else 1


if __name__ == "__main__":
    raise SystemExit(main())
