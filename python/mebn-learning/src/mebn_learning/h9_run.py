"""H9's queries, each in its own JVM, with the peak memory of each (R27, #2076).

``python -m mebn_learning.h9_run H9DIR --out OUTDIR [--classpath CP]`` answers every query of the H9 cases in ``H9DIR`` (the folders written by
``python -m mebn_learning.h9``) one after the other, each in a fresh JVM with the same ``-Xmx`` (a constant of this file, :data:`XMX`), and
measures the peak resident memory of that JVM from outside, so the 17 heaviest queries of H9 are not measured as one group. It writes
``h9-memory.json`` and ``h9-memory.md``: for each query its difference to the learner's exact posterior, its time, its peak memory in GB (two
decimals) and the cells of the largest clique and of all cliques. A query that peaks above :data:`PEAK_LIMIT_GB`, that runs out of memory or that
fails is an **R23 row**: it is listed with what is known about its size, never dropped. Run the whole command under the org's ``heavyrun`` (one heavy
job at a time, a cap on the group's memory); the queries are sequential.
"""

from __future__ import annotations

import argparse
import json
import subprocess
import time
from pathlib import Path

from . import mtheory

XMX = "19g"  # R27: one value for every query, fixed here before the run
PEAK_LIMIT_GB = 20.0  # R17: the whole process, at most 20 GB (GB = 2**30 bytes, as the process's resident size is read)
BAR = 1e-6  # H9's bar for the difference to the learner's posterior
H9_QUERY_CLASS = "unbbayes.learning.mebn.H9Query"
GB = 2**30


def heavy_queries() -> list[str]:
    """The 17 heaviest queries of H9, as keys (the list file next to this module)."""
    text = (Path(__file__).parent / "h9_heavy_queries.txt").read_text()
    return [ln.strip() for ln in text.splitlines() if ln.strip() and not ln.startswith("#")]


def list_queries(h9dir: Path, only: list[str] | None = None) -> list[tuple[str, str, int]]:
    """``[(theory folder, case file stem, query index)]`` in the order of the files; ``only`` keeps the keys ``h9-NN:case-CC:Q``."""
    out: list[tuple[str, str, int]] = []
    for t in sorted(p for p in h9dir.iterdir() if p.is_dir() and p.name.startswith("h9-")):
        for cf in sorted(t.glob("case-*.json")):
            for q in range(len(json.loads(cf.read_text())["queries"])):
                out.append((t.name, cf.stem, q))
    if only:
        wanted = set(only)
        out = [x for x in out if f"{x[0]}:{x[1]}:{x[2]}" in wanted]
    return out


def run_measured(cmd: list[str], interval: float = 0.1) -> tuple[int, str, str, int]:
    """Runs ``cmd`` and returns ``(exit code, stdout, stderr, peak resident bytes)``; the peak is read from ``ps`` while the process lives."""
    proc = subprocess.Popen(cmd, stdout=subprocess.PIPE, stderr=subprocess.PIPE, text=True)
    peak = 0
    import threading

    chunks: dict[str, str] = {}

    def drain(name: str, stream) -> None:
        chunks[name] = stream.read()

    threads = [threading.Thread(target=drain, args=(n, s)) for n, s in (("out", proc.stdout), ("err", proc.stderr))]
    for t in threads:
        t.start()
    while proc.poll() is None:
        peak = max(peak, _rss_bytes(proc.pid))
        time.sleep(interval)
    for t in threads:
        t.join()
    return proc.returncode, chunks.get("out", ""), chunks.get("err", ""), peak


def _rss_bytes(pid: int) -> int:
    done = subprocess.run(["ps", "-o", "rss=", "-p", str(pid)], capture_output=True, text=True, check=False)
    try:
        return int(done.stdout.strip()) * 1024
    except ValueError:
        return 0


def classify(key: str, code: int, out: str, err: str, peak: int, limit_gb: float = PEAK_LIMIT_GB) -> dict:
    """One row of the report. ``status`` is ``ok`` or one of the R23 reasons: ``over_limit``, ``out_of_memory``, ``failed``, or ``different``."""
    row: dict = {"key": key, "peak_rss_gb": round(peak / GB, 2)}
    line = next((ln for ln in out.splitlines() if ln.startswith("H9Q ")), None)
    if code != 0 or line is None:
        oom = "OutOfMemoryError" in err or code == 137
        row.update(status="out_of_memory" if oom else "failed", difference=None, seconds=None)
        row.update(largest_clique_cells=None, total_clique_cells=None, kind=None)
        row["reason"] = "OutOfMemoryError" if oom else (err.strip().splitlines() or [f"exit code {code}"])[-1][:200]
        return row
    data = json.loads(line[4:])
    row.update(
        kind=data["kind"],
        difference=data["difference"],
        seconds=data["seconds"],
        largest_clique_cells=data["largest_clique_cells"],
        total_clique_cells=data["total_clique_cells"],
    )
    if row["peak_rss_gb"] > limit_gb:
        row["status"] = "over_limit"
    elif data["difference"] > BAR:
        row["status"] = "different"
    else:
        row["status"] = "ok"
    return row


def render(rows: list[dict], xmx: str, limit_gb: float) -> str:
    def cells(v) -> str:
        return "not measured" if v is None else f"{v:,}"

    out = [
        "# H9 memory per query (R27)",
        "",
        (
            f"One JVM per query, `-Xmx{xmx}`, sequential. Peak = the process's resident memory, in GB (2^30 bytes), read from outside. "
            f"Limit {limit_gb:.2f} GB (R17). Bar for the difference: {BAR:.0e}."
        ),
        "",
        "| query | kind | difference | seconds | peak GB | largest clique (cells) | all cliques (cells) | status |",
        "|---|---|---|---|---|---|---|---|",
    ]
    for r in rows:
        diff = "-" if r["difference"] is None else f"{r['difference']:.1e}"
        secs = "-" if r["seconds"] is None else f"{r['seconds']:.0f}"
        out.append(
            f"| {r['key']} | {r['kind'] or '-'} | {diff} | {secs} | {r['peak_rss_gb']:.2f} | {cells(r['largest_clique_cells'])} | "
            f"{cells(r['total_clique_cells'])} | {r['status']} |"
        )
    r23 = [r for r in rows if r["status"] != "ok"]
    out += ["", f"**{len(rows)} queries; {len(rows) - len(r23)} ok; {len(r23)} R23 rows.**", ""]
    if r23:
        out += ["## R23 rows (reported, not dropped)", ""]
        for r in r23:
            why = (
                r.get("reason")
                or {"over_limit": f"peak above {limit_gb:.2f} GB", "different": "difference above the bar"}[r["status"]]
            )
            out.append(
                f"- `{r['key']}`: {r['status']} ({why}); peak {r['peak_rss_gb']:.2f} GB; largest clique {cells(r['largest_clique_cells'])} cells."
            )
        out.append("")
    return "\n".join(out)


def run_all(
    h9dir: Path,
    out: Path,
    classpath: str | None = None,
    java: str | None = None,
    only: list[str] | None = None,
    xmx: str = XMX,
    limit_gb: float = PEAK_LIMIT_GB,
) -> list[dict]:
    rows: list[dict] = []
    for theory, case, q in list_queries(h9dir, only):
        key = f"{theory}:{case}:{q}"
        cmd = mtheory.java_command(
            [str(h9dir), theory, case, str(q)], classpath, java, main_class=H9_QUERY_CLASS, jvm_options=(f"-Xmx{xmx}",)
        )
        code, so, se, peak = run_measured(cmd)
        row = classify(key, code, so, se, peak, limit_gb)
        rows.append(row)
        print(f"{key}: {row['status']} peak {row['peak_rss_gb']:.2f} GB", flush=True)
        out.mkdir(parents=True, exist_ok=True)
        (out / "h9-memory.json").write_text(
            json.dumps({"xmx": xmx, "limit_gb": limit_gb, "queries": rows}, indent=1) + "\n"
        )
        (out / "h9-memory.md").write_text(render(rows, xmx, limit_gb))
    return rows


def main(argv: list[str] | None = None) -> int:
    p = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    p.add_argument(
        "h9dir", type=Path, help="the folder with the h9-NN theory folders (python -m mebn_learning.h9 writes them)"
    )
    p.add_argument("--out", type=Path, required=True, help="folder for h9-memory.json and h9-memory.md")
    p.add_argument(
        "--classpath",
        help="the Java class path, or a bridge jar (default: $MEBN_LEARNING_CLASSPATH, else the cached bridge jar)",
    )
    p.add_argument("--java", help="the java executable")
    p.add_argument("--only", nargs="*", help="only these queries, as h9-NN:case-CC:Q")
    p.add_argument(
        "--heavy",
        action="store_true",
        help="only the 17 heaviest queries (h9_heavy_queries.txt), the ones R27 measures",
    )
    args = p.parse_args(argv)
    only = args.only
    if args.heavy:
        only = heavy_queries()
    rows = run_all(args.h9dir, args.out, args.classpath, args.java, only)
    if any(r["status"] == "different" for r in rows):
        return 1
    return 3 if any(r["status"] != "ok" for r in rows) else 0


if __name__ == "__main__":
    raise SystemExit(main())
