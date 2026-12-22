"""H9's queries, each in its own JVM under ``heavyrun``, with the peak memory of each (R27, #2076, freeze record #2126).

``python -m mebn_learning.h9_run H9DIR --out OUTDIR --heavyrun PATH [--classpath CP] [--heavy]`` answers the queries of the H9 cases in ``H9DIR`` (the
folders written by ``python -m mebn_learning.h9``) one after the other, each in a fresh JVM with the same ``-Xmx`` (a constant of this file,
:data:`XMX`) and under ``heavyrun --max-gb 20``. R17's 20 GB is judged on heavyrun's peak **physical footprint**, which counts the compressed and
swapped pages that the resident size leaves out; the peak resident size is recorded next to it. The run writes ``h9-memory.json`` and
``h9-memory.md``: for each query the cells of the largest clique and of all cliques, the peak footprint, the peak RSS, the time and the difference to
the learner's exact posterior. A query whose footprint passes 20.00 GB (heavyrun stops it), that runs out of memory or that fails is an **R23 row**:
listed with its clique size from the sizes pass when there is one, never dropped.

**The class-path order matters:** put the reactor's core classes (``target/classes`` of the repository root after building main) and the MEBN plug-in's classes *before* any jar of the same code (the core jar of the local Maven repository, the release's bridge jar), because the first one on the path wins. The run reads the engine from the JVM it will use, writes the code sources and commits into ``h9-memory.*``, and **refuses to start** (exit 4) unless the core has #2091's normalisation tolerance (``PotentialTable.NORMALIZE_TOLERANCE``, #2124) and the plug-in has #2093 (``SSBNNode.getAllArgumentsForMFrag``): it says "H9 needs a core with #2091 and #2109 (min-fill and its restarts) and a MEBN plug-in with #2093". The sizes pass (``--cliques-only``) and ``python -m mebn_learning.h9 --cap`` make the same check first (:func:`check_engine`), because the sizes decide which queries a frozen case keeps.

``--cliques-only`` (also ``--sizes``) is the other mode: no inference. One JVM builds the SSBN of every query, triangulates it as the engine does (minimum fill, with the seeded restarts above 2^20 cells) and writes
the cells of the largest clique of each, ``h9-sizes.json`` and ``h9-sizes.md``, with a count of the queries above a size limit L for a few values of
L, so the share a limit would redraw can be estimated. The memory run reads ``h9-sizes.json`` from the same ``--out`` folder when it is there.

**Two forms, one verdict** (Rommel's "B for H9", R45 on #2076). Every query is exported in two forms: the **direct form** (``h9.hubcounts=false``),
which is the one H9 judges, and the **hub form** (count nodes over the children of a hub, the exporter's default), reported beside it as secondary.
The memory run answers each query in both forms, each in its own JVM (the direct form first, with ``-Dh9.hubcounts=false``); the bar, the R23 rows
and the exit code are the direct form's, and a hub form past the bar or that does not fit is a secondary finding, not a refutation. The sizes pass
sizes both forms, and the value it compares with a limit L is the larger of the two (the rule of the cap in ``h9.py``). The comparison run
(``--compare-direct``) is judged on the direct form too; R33 (the hub form fits wherever the direct form does) is a secondary report.
"""

from __future__ import annotations

import argparse
import json
import re
import subprocess
import sys
import threading
import time
from pathlib import Path

from . import mtheory

XMX = "19g"  # R27: one value for every query, fixed here before the run
PEAK_LIMIT_GB = (
    20.0  # R17: the whole process's physical footprint, at most 20 GB (GB = 2**30 bytes, as heavyrun counts)
)
BAR = 1e-6  # H9's bar for the difference to the learner's posterior
H9_QUERY_CLASS = "unbbayes.learning.mebn.H9Query"
SIZES_XMX = "4g"  # building the SSBN and triangulating it needs no tables
LIMITS = (2**20, 10**7, 10**8, 10**9)  # the size limits L of the redraw estimate
GB = 2**30
HEAVYRUN_EXIT_CAP = 77  # heavyrun stopped the run: its footprint passed the cap (or swap or pressure rose)
HEAVYRUN_EXIT_LOCK = 75  # heavyrun could not take the lock: another heavy run held it
FORMS = (
    "direct",
    "hub",
)  # R45: the direct form is judged, the hub form is reported beside it (the order the memory run measures them in)
PRIMARY_FORM = "direct"

_HEAVYRUN_LINE = re.compile(r"peak total ([0-9.]+) GB, peak of one process ([0-9.]+) GB")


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


def _process_table() -> dict[int, tuple[int, int]]:
    """``{pid: (parent pid, resident bytes)}`` for every process."""
    done = subprocess.run(["ps", "-A", "-o", "pid=,ppid=,rss="], capture_output=True, text=True, check=False)
    table: dict[int, tuple[int, int]] = {}
    for line in done.stdout.splitlines():
        parts = line.split()
        if len(parts) == 3 and all(x.isdigit() for x in parts):
            table[int(parts[0])] = (int(parts[1]), int(parts[2]) * 1024)
    return table


def _largest_descendant_rss(root: int, table: dict[int, tuple[int, int]]) -> int:
    """The largest resident size among the descendants of ``root`` (the JVM, under the wrapper), not the wrapper itself."""
    children: dict[int, list[int]] = {}
    for pid, (ppid, _rss) in table.items():
        children.setdefault(ppid, []).append(pid)
    best, stack = 0, list(children.get(root, []))
    while stack:
        pid = stack.pop()
        best = max(best, table[pid][1])
        stack.extend(children.get(pid, []))
    return best


def run_measured(cmd: list[str], interval: float = 0.1) -> tuple[int, str, str, int]:
    """Runs ``cmd`` and returns ``(exit code, stdout, stderr, peak RSS in bytes)``.

    The peak resident size is the largest of any descendant of ``cmd`` (the JVM under heavyrun), sampled from ``ps`` while it runs; with no
    descendant (a command that is the JVM itself) it is the process's own.
    """
    proc = subprocess.Popen(cmd, stdout=subprocess.PIPE, stderr=subprocess.PIPE, text=True)
    chunks: dict[str, str] = {}

    def drain(name: str, stream) -> None:
        chunks[name] = stream.read()

    threads = [threading.Thread(target=drain, args=(n, s)) for n, s in (("out", proc.stdout), ("err", proc.stderr))]
    for t in threads:
        t.start()
    peak = 0
    while proc.poll() is None:
        table = _process_table()
        sample = _largest_descendant_rss(proc.pid, table) or table.get(proc.pid, (0, 0))[1]
        peak = max(peak, sample)
        time.sleep(interval)
    for t in threads:
        t.join()
    return proc.returncode, chunks.get("out", ""), chunks.get("err", ""), peak


def heavyrun_command(
    heavyrun: Path, key: str, cmd: list[str], limit_gb: float = PEAK_LIMIT_GB, wait_min: float = 600
) -> list[str]:
    """``python3 heavyrun.py --label KEY --max-gb LIMIT --wait-min N -- CMD``: one heavy job at a time, stopped past ``limit_gb`` of footprint."""
    return [
        sys.executable,
        str(heavyrun),
        "--label",
        key,
        "--max-gb",
        f"{limit_gb:g}",
        "--wait-min",
        f"{wait_min:g}",
        "--",
        *cmd,
    ]


def parse_heavyrun(err: str) -> tuple[float | None, float | None]:
    """``(peak total footprint GB, peak footprint of one process GB)`` from heavyrun's closing line, ``None`` when it is not there."""
    found = _HEAVYRUN_LINE.findall(err)
    if not found:
        return None, None
    total, one = found[-1]
    return float(total), float(one)


def classify(
    key: str,
    code: int,
    out: str,
    err: str,
    rss: int,
    limit_gb: float = PEAK_LIMIT_GB,
    sizes: dict[str, int] | None = None,
    form: str | None = None,
) -> dict:
    """One row of the report.

    ``status`` is ``ok`` or one of the R23 reasons: ``over_limit`` (footprint past the limit, heavyrun stopped it), ``out_of_memory``, ``failed``
    or ``different`` (a posterior beyond the bar). ``peak_footprint_gb`` is heavyrun's peak total, ``peak_rss_gb`` the resident peak.

    With ``form`` (R45) the row is that form's: ``primary`` says whether it is judged (the direct form) or reported beside it (the hub form), and a
    record answered in another form than the one asked for is ``failed`` (the JVM's switch did not take), never counted as the form asked for.
    """
    total, one = parse_heavyrun(err)
    row: dict = {
        "key": key,
        **({"form": form, "primary": form == PRIMARY_FORM} if form is not None else {}),
        "peak_footprint_gb": None if total is None else round(total, 2),
        "peak_footprint_one_process_gb": None if one is None else round(one, 2),
        "peak_rss_gb": round(rss / GB, 2),
        "largest_clique_before_inference": (sizes or {}).get(key),
    }
    line = next((ln for ln in out.splitlines() if ln.startswith("H9Q ")), None)
    if code != 0 or line is None:
        oom = "OutOfMemoryError" in err or code == 137
        stopped = code == HEAVYRUN_EXIT_CAP
        row.update(difference=None, seconds=None, largest_clique_cells=None, total_clique_cells=None, kind=None)
        if stopped:
            row["status"] = "over_limit"
            row["reason"] = f"heavyrun stopped it: footprint past {limit_gb:.2f} GB"
        elif code == HEAVYRUN_EXIT_LOCK:
            row["status"] = "failed"
            row["reason"] = "heavyrun could not take its lock (another heavy run); not run"
        elif oom:
            row["status"] = "out_of_memory"
            row["reason"] = "OutOfMemoryError"
        else:
            row["status"] = "failed"
            row["reason"] = (
                [ln for ln in err.strip().splitlines() if not ln.startswith("heavyrun:")] or [f"exit code {code}"]
            )[-1][:200]
        return row
    data = json.loads(line[4:])
    if form is not None and data.get("form") != form:
        row.update(
            difference=None, seconds=None, largest_clique_cells=None, total_clique_cells=None, kind=data.get("kind")
        )
        row["status"] = "failed"
        row["reason"] = (
            f"the JVM answered in the {data.get('form') or 'unnamed'} form, not the {form} form it was started for"
        )
        return row
    row.update(
        kind=data["kind"],
        difference=data["difference"],
        seconds=data["seconds"],
        largest_clique_cells=data["largest_clique_cells"],
        total_clique_cells=data["total_clique_cells"],
    )
    tri = data.get("triangulation") or {}
    row.update(
        first_order_largest_clique=tri.get("first_largest_clique_cells"),
        restarts_run=tri.get("restarts_run"),
        hub_count_nodes=data.get("hub_count_nodes"),
        hub_count_families=data.get("hub_count_families"),
        safety_net_fired=bool(tri.get("safety_net_fired")),
        double_vs_learner=data.get("double_vs_learner"),
        double_error=data.get("double_error"),
    )
    footprint = row["peak_footprint_gb"]
    if row["safety_net_fired"]:
        row["status"] = "failed"
        row["reason"] = "the triangulation's wall-clock safety net fired, so its order depends on the machine"
    elif footprint is not None and footprint > limit_gb:
        row["status"] = "over_limit"
    elif data["difference"] > BAR:
        row["status"] = "different"
    else:
        row["status"] = "ok"
    return row


def double_record(rows: list[dict], float_key: str, double_key: str, error_key: str | None = None) -> dict:
    """R43: the double-precision record next to the float32 one, for the rows that have a float32 difference.

    ``worst_double_vs_learner``: the largest double difference to the learner's posterior. ``float_above_bar_double_within``: the queries whose float32
    posterior is past the bar and whose double posterior is within it (their own row: they are still above the bar as measured, the double posterior
    is a record beside the float32 one, never a replacement; a miss is never excused by it). ``not_computed``: every query with a float32 posterior and no
    double one, with the reason (never silently dropped, and ``null`` never excuses a miss).
    """
    measured = [r for r in rows if r.get(float_key) is not None]
    with_double = [r for r in measured if r.get(double_key) is not None]
    return {
        "queries_with_a_float32_posterior": len(measured),
        "queries_with_a_double_posterior": len(with_double),
        "worst_double_vs_learner": max((r[double_key] for r in with_double), default=None),
        "float_above_bar_double_within": [r["key"] for r in with_double if r[float_key] > BAR and r[double_key] <= BAR],
        "float_above_bar_double_above": [r["key"] for r in with_double if r[float_key] > BAR and r[double_key] > BAR],
        "not_computed": [
            {"key": r["key"], "reason": r.get(error_key or "double_error") or "not computed"}
            for r in measured
            if r.get(double_key) is None
        ],
    }


def render_double_record(rec: dict, label: str = "") -> list[str]:
    nc = rec["not_computed"]
    return [
        f"## Double-precision record{label} (R43)",
        "",
        (
            "The same posterior summed out in double precision on the engine's own junction tree (`DoublePass`, no change to the core), a record "
            "beside the float32 posterior, never a replacement: the bar is judged on the float32 one."
        ),
        "",
        f"- queries with a float32 posterior: {rec['queries_with_a_float32_posterior']}; with a double one: {rec['queries_with_a_double_posterior']}",
        f"- worst double-vs-learner difference: {rec['worst_double_vs_learner']}",
        f"- float32 above the bar and double within it (own row): {len(rec['float_above_bar_double_within'])}"
        + (
            ": " + ", ".join(f"`{k}`" for k in rec["float_above_bar_double_within"])
            if rec["float_above_bar_double_within"]
            else ""
        ),
        f"- float32 above the bar and double above it: {len(rec['float_above_bar_double_above'])}"
        + (
            ": " + ", ".join(f"`{k}`" for k in rec["float_above_bar_double_above"])
            if rec["float_above_bar_double_above"]
            else ""
        ),
        f"- not computed (null, with the reason; null never excuses a miss): {len(nc)}"
        + ("".join(f"\n  - `{u['key']}`: {u['reason']}" for u in nc) if nc else ""),
        "",
    ]


def _cells(v) -> str:
    return "not measured" if v is None else f"{v:,}"


def _gb(v) -> str:
    return "not measured" if v is None else f"{v:.2f}"


FITS = (
    "ok",
    "different",
)  # the statuses of a form that ran within the budget (a difference past the bar is a verdict, not a size)


def both_forms(rows: list[dict]) -> list[dict]:
    """R45: per query, the larger of the two forms' largest cliques and footprints (plan §5's rule for L reads the larger of the two), with each form's.

    A query is ``under_budget`` only when both forms ran within the budget (status ``ok`` or ``different``). One whose form did not (R23: stopped
    past the limit, out of memory, failed) is not dropped from L's figures (review of #2418): its ``budget_clique_cells`` is the larger of the two
    forms' cliques, each the measured one or, for a form that gave no answer, the sizes pass's (``largest_clique_before_inference``), and it counts
    for L as a query that is **not** under the budget at that size (R39: L is the largest measured clique under the budget, so L stays below it).
    ``budget_clique_cells`` is None only when a form has neither a measured nor a sized clique.
    """
    per: dict[str, dict] = {}
    for r in rows:
        f = r.get("form")
        if f is None:
            continue
        q = per.setdefault(r["key"], {"key": r["key"], "kind": None})
        q["kind"] = q["kind"] or r.get("kind")
        q[f"{f}_largest_clique_cells"] = r.get("largest_clique_cells")
        q[f"{f}_peak_footprint_gb"] = r.get("peak_footprint_gb")
        q[f"{f}_status"] = r["status"]
        q[f"{f}_sized_clique_cells"] = r.get("largest_clique_before_inference")
    for q in per.values():
        cells = [q.get(f"{f}_largest_clique_cells") for f in FORMS]
        gbs = [q.get(f"{f}_peak_footprint_gb") for f in FORMS]
        q["both_measured"] = all(c is not None for c in cells) and all(g is not None for g in gbs)
        q["largest_clique_cells"] = max(cells) if all(c is not None for c in cells) else None
        q["peak_footprint_gb"] = max(gbs) if all(g is not None for g in gbs) else None
        q["under_budget"] = all(q.get(f"{f}_status") in FITS for f in FORMS)
        known = [
            q.get(f"{f}_largest_clique_cells")
            if q.get(f"{f}_largest_clique_cells") is not None
            else q.get(f"{f}_sized_clique_cells")
            for f in FORMS
        ]
        q["budget_clique_cells"] = max(known) if all(c is not None for c in known) else None
    return list(per.values())


def render_both_forms(per: list[dict]) -> list[str]:
    measured = [q for q in per if q["both_measured"]]
    largest = max(measured, key=lambda q: q["largest_clique_cells"], default=None)
    heaviest = max(measured, key=lambda q: q["peak_footprint_gb"], default=None)
    out = [
        "## Both forms per query (R45: the larger of the two is what L is read from)",
        "",
        f"- queries: {len(per)}; measured in both forms: {len(measured)}; not measured in both (listed above with the reason): {len(per) - len(measured)}",
    ]
    if largest:
        out.append(
            f"- largest clique over both forms: {largest['largest_clique_cells']:,} cells (`{largest['key']}`: direct "
            f"{_cells(largest.get('direct_largest_clique_cells'))}, hub {_cells(largest.get('hub_largest_clique_cells'))})"
        )
    if heaviest:
        out.append(
            f"- largest footprint over both forms: {heaviest['peak_footprint_gb']:.2f} GB (`{heaviest['key']}`: direct "
            f"{_gb(heaviest.get('direct_peak_footprint_gb'))}, hub {_gb(heaviest.get('hub_peak_footprint_gb'))})"
        )
    bigger = sum(1 for q in measured if q["direct_largest_clique_cells"] > q["hub_largest_clique_cells"])
    out.append(f"- queries whose direct form has the larger clique: {bigger}")
    over = sorted(
        (q for q in per if not q["under_budget"]),
        key=lambda q: (q["budget_clique_cells"] is None, q["budget_clique_cells"] or 0),
    )
    out.append(
        f"- queries with a form not under the budget: {len(over)}. Each counts for L as **not under the budget** at the larger of its two "
        "cliques (the measured one, or the sizes pass's for a form that gave no answer), so L stays below it (R39); none is left out of L's figures"
        + (":" if over else ".")
    )
    for q in over:
        forms = ", ".join(f"{f} {q.get(f'{f}_status')}" for f in FORMS)
        size = (
            f"{q['budget_clique_cells']:,} cells"
            if q["budget_clique_cells"] is not None
            else "size unknown (no measured or sized clique)"
        )
        out.append(f"  - `{q['key']}`: {size} ({forms})")
    out.append("")
    return out


def render(rows: list[dict], xmx: str, limit_gb: float) -> str:
    formed = any(r.get("form") for r in rows)
    out = [
        "# H9 memory per query (R27)",
        "",
        (
            f"One JVM per query under `heavyrun --max-gb {limit_gb:g}`, `-Xmx{xmx}`, sequential. **Footprint** = heavyrun's peak physical footprint "
            f"(compressed and swapped pages included), the figure R17's {limit_gb:.2f} GB is judged on; **RSS** = the JVM's peak resident size. "
            f"GB = 2^30 bytes. Bar for the difference: {BAR:.0e}. Cells of the largest clique and of all cliques are those of the compiled junction tree. "
            "The footprint, RSS and seconds include the double-precision pass (R43), which runs in the same JVM after the float32 answer."
        ),
        "",
    ]
    if formed:
        out += [
            (
                "**Two forms, one verdict** (R45): each query is answered in the **direct form** (`-Dh9.hubcounts=false`), which is judged against "
                "the bar, and in the **hub form**, reported beside it as secondary, each in its own JVM. A hub-form row past the bar or that does not "
                "fit is a secondary finding, not a refutation, and is listed apart from the R23 rows."
            ),
            "",
        ]
    out += [
        "| query | form | kind | largest clique, plain order (cells) | largest clique, kept (cells) | restarts run | hub counts in the SSBN | all cliques (cells) | footprint GB | RSS GB | seconds | difference | status |",
        "|---|---|---|---|---|---|---|---|---|---|---|---|---|",
    ]
    for r in rows:
        diff = "-" if r["difference"] is None else f"{r['difference']:.1e}"
        secs = "-" if r["seconds"] is None else f"{r['seconds']:.0f}"
        form = r.get("form") or "-"
        if r.get("form") and not r.get("primary"):
            form += " (secondary)"
        out.append(
            f"| {r['key']} | {form} | {r['kind'] or '-'} | {_cells(r.get('first_order_largest_clique'))} | {_cells(r['largest_clique_cells'])} | "
            f"{'-' if r.get('restarts_run') is None else r['restarts_run']} | "
            f"{_hubs(r)} | {_cells(r['total_clique_cells'])} | "
            f"{_gb(r['peak_footprint_gb'])} | {_gb(r['peak_rss_gb'])} | {secs} | {diff} | {r['status']} |"
        )
    judged = [r for r in rows if r.get("primary", True)]
    secondary = [r for r in rows if not r.get("primary", True)]
    r23 = [r for r in judged if r["status"] != "ok"]
    if formed:
        off = [r for r in secondary if r["status"] != "ok"]
        out += [
            "",
            f"**Direct form (judged): {len(judged)} queries; {len(judged) - len(r23)} ok; {len(r23)} R23 rows.**",
            "",
            f"Hub form (secondary, not a verdict): {len(secondary)} queries; {len(secondary) - len(off)} ok; {len(off)} not ok.",
            "",
        ]
    else:
        out += ["", f"**{len(rows)} queries; {len(rows) - len(r23)} ok; {len(r23)} R23 rows.**", ""]
    lists = [("## R23 rows (reported, not dropped)", r23)]
    if formed:
        lists.append(
            (
                "## Hub form, secondary: not ok (a secondary finding, not a refutation)",
                [r for r in secondary if r["status"] != "ok"],
            )
        )
    for title, listed in lists:
        if not listed:
            continue
        out += [title, ""]
        for r in listed:
            why = (
                r.get("reason")
                or {"over_limit": f"footprint above {limit_gb:.2f} GB", "different": "difference above the bar"}[
                    r["status"]
                ]
            )
            size = (
                r["largest_clique_cells"]
                if r["largest_clique_cells"] is not None
                else r.get("largest_clique_before_inference")
            )
            out.append(
                f"- `{r['key']}`{' (' + r['form'] + ' form)' if r.get('form') else ''}: {r['status']} ({why}); footprint {_gb(r['peak_footprint_gb'])} GB; "
                f"RSS {_gb(r['peak_rss_gb'])} GB; largest clique {_cells(size)} cells."
            )
        out.append("")
    if formed:
        out += render_both_forms(both_forms(rows))
        for f in FORMS:
            label = ", direct form (judged)" if f == PRIMARY_FORM else ", hub form (secondary)"
            out += render_double_record(
                double_record([r for r in rows if r.get("form") == f], "difference", "double_vs_learner"), label
            )
    else:
        out += render_double_record(double_record(rows, "difference", "double_vs_learner"))
    return "\n".join(out)


STATES_LIMIT = 10  # R29 (#2182): the exporter picks states by position and the engine sorts them by name, which is wrong from 11 states up
STATES_REFUSAL = "H9 refuses a world with an attribute of more than 10 states (R29, #2182)"


def largest_states(h9dir: Path) -> tuple[int, str]:
    """The largest number of states of any attribute (or node of the exported MTheory) in the H9 folder, and where it is.

    Reads every theory (its schema and each family) and every case (the states it observes), so it covers the training and the query worlds
    and every node the exporter will write. Reads only; it never drops a world.
    """
    best, where = 0, "no theory"
    for theory in sorted(p for p in h9dir.iterdir() if p.is_dir() and p.name.startswith("h9-")):
        doc = json.loads((theory / "theory.json").read_text())
        found = [(a["r"], f"{theory.name}:{a['name']}") for a in doc["schema"]["attrs"]]
        found += [(f["states"], f"{theory.name}:{name} (family)") for name, f in doc["families"].items()]
        for case in sorted(theory.glob("case-*.json")):
            fixture = json.loads(case.read_text())
            for attr, values in fixture.get("states", {}).get("values", {}).items():
                if values:
                    found.append((max(values) + 1, f"{theory.name}:{case.stem}:{attr} (observed)"))
        for n, w in found:
            if n > best:
                best, where = n, w
    return best, where


ENGINE_REFUSAL = "H9 needs a core with #2091 and #2109 (min-fill and its restarts), a MEBN plug-in with #2093 and an exporter with the hub counts (#2175)"


def _git_state(path: str) -> str | None:
    """``COMMIT`` or ``COMMIT+dirty`` of the git checkout that holds ``path`` (a ``target/classes`` folder), ``None`` for a jar or no checkout."""
    p = Path(path)
    if not p.is_dir():
        return None
    head = subprocess.run(["git", "-C", str(p), "rev-parse", "HEAD"], capture_output=True, text=True, check=False)
    if head.returncode != 0:
        return None
    dirty = subprocess.run(
        ["git", "-C", str(p), "status", "--porcelain"], capture_output=True, text=True, check=False
    ).stdout.strip()
    return head.stdout.strip() + ("+dirty" if dirty else "")


def _sha256(path: str) -> str | None:
    import hashlib

    p = Path(path)
    return hashlib.sha256(p.read_bytes()).hexdigest() if p.is_file() else None


def folder_digest(path: str) -> str | None:
    """The content digest of a folder of classes, ``None`` for anything else: the sha256 over the lines ``<relative path>\\0<sha256 of the file>\\n``
    of every ``.class`` file below ``path``, in the order of the sorted relative paths (``/`` as the separator). It depends on the bytes of the
    classes and on where they sit in the folder, not on the folder's location, the time stamps or the other files in it; one changed class changes it."""
    import hashlib

    root = Path(path)
    if not root.is_dir():
        return None
    lines = sorted(
        (f.relative_to(root).as_posix(), hashlib.sha256(f.read_bytes()).hexdigest())
        for f in root.rglob("*.class")
        if f.is_file()
    )
    digest = hashlib.sha256()
    for rel, h in lines:
        digest.update(f"{rel}\0{h}\n".encode())
    return digest.hexdigest()


def not_citable(info: dict) -> list[str]:
    """What stops an engine record from being cited as the run that set L (the commit is the checkout's ``HEAD`` where the classes sit, not proof of
    what built them: the content digest is the proof of the classes, the commit says where they came from): a source built from a dirty checkout, or without a commit or a content
    hash (a class folder outside a git checkout has no commit; a jar has no commit and only its own sha256)."""
    out = []
    if info.get("allow_old_core"):
        out.append("old core allowed (--allow-old-core, R30): the core is not the frozen one")
    for k in ("core", "plugin", "harness"):
        commit = info.get(f"{k}_commit")
        if commit is None:
            out.append(f"{k}: no git commit (not a class folder in a clean checkout)")
        elif commit.endswith("+dirty"):
            out.append(f"{k}: the checkout is dirty ({commit})")
        if not (info.get(f"{k}_digest") or info.get(f"{k}_sha256")):
            out.append(f"{k}: no content hash")
    return out


def engine_info(classpath: str | None = None, java: str | None = None) -> dict:
    """The engine the JVM runs on, from ``H9Query --engine``, with the commit of each code source (a ``target/classes`` folder's git HEAD, or a jar's sha256)."""
    cmd = mtheory.java_command(["--engine"], classpath, java, main_class=H9_QUERY_CLASS)
    done = subprocess.run(cmd, capture_output=True, text=True, check=False)
    line = next((ln for ln in done.stdout.splitlines() if ln.startswith("H9E ")), None)
    if done.returncode != 0 or line is None:
        raise mtheory.JavaSideError(
            f"could not read the engine's code sources (exit {done.returncode}): {done.stderr.strip()[-300:]}"
        )
    info = json.loads(line[4:])
    for k in ("core", "plugin", "harness"):
        src = info[f"{k}_source"]
        info[f"{k}_commit"] = _git_state(src)
        info[f"{k}_sha256"] = _sha256(src)
        info[f"{k}_digest"] = folder_digest(src)
        info[f"{k}_source"] = _private(src)  # after the commit is read: the report must not carry the home folder
    return info


def _private(path: str) -> str:
    """The path with the user's home folder written as ``~``, so that a committed report does not carry a private path."""
    home = str(Path.home())
    return "~" + path[len(home) :] if path.startswith(home) else path


OLD_CORE_PROBLEMS = (
    "#2109",
    "#2116",
    "#2151",
    "#2069",
)  # the only refusals --allow-old-core waives: the triangulation of the core and the d-separation pruner


def check_engine(
    classpath: str | None = None, java: str | None = None, allow_old_core: bool = False, require_citable: bool = False
) -> tuple[dict, int]:
    """The engine of the JVM that will run, and 0, or the refusal (exit 4, printed) when it cannot run H9. Shared by every mode that sizes or runs queries.

    ``allow_old_core`` (``--allow-old-core``, for a comparison with an old core only; a freeze run never sets it) waives the refusal for a core
    without #2109's min-fill or #2151's restarts; it is printed and recorded in the engine (and so in every report), never silent.
    """
    engine = engine_info(classpath, java)
    engine["allow_old_core"] = bool(
        allow_old_core
    )  # always written, False included: R30 needs it shown, an absent key is not "not used"
    problems = engine_problems(engine)
    if allow_old_core:
        waived = [pr for pr in problems if any(tag in pr for tag in OLD_CORE_PROBLEMS)]
        if waived:
            print(
                "WARNING --allow-old-core: " + "; ".join(waived) + " (comparison only, never a freeze run)",
                file=sys.stderr,
            )
            problems = [pr for pr in problems if pr not in waived]
    reasons = not_citable(engine)
    engine[
        "citable"
    ] = not reasons  # every report says whether its engine can be cited (R37), a run without the flag too
    engine["not_citable"] = reasons
    if require_citable:
        # the run that sets L: every source a commit of a clean checkout and a content hash (#2127 freeze); never a dirty or unhashed build
        problems = problems + [f"not citable: {w}" for w in reasons]
    if problems:
        print(
            f"{ENGINE_REFUSAL}: "
            + "; ".join(problems)
            + f". Class path used: core from {engine['core_source']}, plug-in from {engine['plugin_source']}.",
            file=sys.stderr,
        )
        return engine, 4
    return engine, 0


def engine_problems(info: dict) -> list[str]:
    """Why this engine cannot run H9; empty when it can."""
    out = []
    if not info.get("core_has_2124_tolerance"):
        out.append("the core lacks #2091's normalisation tolerance (PotentialTable.NORMALIZE_TOLERANCE, #2124)")
    if not info.get("core_has_2109_min_fill"):
        out.append("the core lacks #2109's minimum-fill triangulation (JunctionTreeAlgorithm.getMinFillNode, #2116)")
    if not info.get("core_has_2151_restarts"):
        out.append("the core lacks #2109's seeded restarts (JunctionTreeAlgorithm.getLastTriangulationReport, #2151)")
    if not info.get("plugin_has_2093"):
        out.append("the MEBN plug-in lacks #2093 (SSBNNode.getAllArgumentsForMFrag)")
    if info.get("pruner") != "bayes-ball":
        out.append(
            f"the d-separation pruner is {info.get('pruner')!r}, not 'bayes-ball' (#2069): the cliques and memory of an unpruned or route-enumerating run "
            "are not those of the pruned network, and an L measured on one setting never caps a run on the other"
        )
    if info.get("pruner_forced"):
        out.append(
            f"the pruner is forced with -Dh9.pruner={info['pruner_forced']} (#2069), a setting for a comparison only"
        )
    if info.get("exporter_hub_counts_default") is not True:
        out.append(
            "the exporter does not write an ANY over the children of a hub as count nodes by default (R28, #2175); "
            "the H9 run never uses --any-as parents or chain"
        )
    return out


def _hubs(r: dict) -> str:
    """The hub counts of a query's SSBN: the nodes and the families that read them (R28, #2175)."""
    if r.get("hub_count_nodes") is None:
        return "-"
    fams = r.get("hub_count_families")
    return f"{r['hub_count_nodes']} nodes, {len(fams)} families" if fams is not None else str(r["hub_count_nodes"])


def render_engine(info: dict) -> str:
    def src(k: str) -> str:
        where = info[f"{k}_source"]
        rev = info.get(f"{k}_commit") or (
            f"sha256 {info[f'{k}_sha256']}" if info.get(f"{k}_sha256") else "no commit known"
        )
        cite = "" if info.get("citable", True) else "; **not citable: " + "; ".join(info.get("not_citable", [])) + "**"
        digest = f", classes digest {info[f'{k}_digest']}" if info.get(f"{k}_digest") else ""
        return f"`{where}` ({rev}{digest}){cite if k == 'core' else ''}"

    return "\n".join(
        [
            "## Engine used",
            "",
            f"- core: {src('core')}; has #2091's tolerance (#2124): {info['core_has_2124_tolerance']}; has #2109's minimum-fill triangulation (#2116): {info['core_has_2109_min_fill']}",
            f"- triangulation restarts (#2151): {info.get('core_has_2151_restarts')}; constants of the core: "
            + ", ".join(
                f"{k.removeprefix('DEFAULT_TRIANGULATION_').lower()} {v:,}"
                for k, v in (info.get("triangulation_constants") or {}).items()
            ),
            f"- MEBN plug-in: {src('plugin')}; has #2093: {info['plugin_has_2093']}",
            f"- learning module (harness): {src('harness')}",
            (
                f"- largest number of states of any attribute in the worlds: {info.get('largest_states', '-')} "
                f"({info.get('largest_states_where', '-')}); the run refuses above {STATES_LIMIT} (R29, #2182)"
            ),
            f"- d-separation pruner: **{info.get('pruner')}**"
            + (f" (forced with -Dh9.pruner={info['pruner_forced']})" if info.get("pruner_forced") else "")
            + "; an L measured on one setting never caps a run on another (#2069)",
            f"- Java: {info['java']}",
            *(
                ["- **OLD CORE ALLOWED (`--allow-old-core`): a comparison, never a freeze run.**"]
                if info.get("allow_old_core")
                else []
            ),
            "",
        ]
    )


def load_references(h9dir: Path) -> dict[str, dict]:
    """``{theory: references.json}`` for the theories that have it (``python -m mebn_learning.h9`` writes it, plan 2.3)."""
    out: dict[str, dict] = {}
    for t in sorted(p for p in h9dir.iterdir() if p.is_dir() and p.name.startswith("h9-")):
        f = t / "references.json"
        if f.is_file():
            out[t.name] = json.loads(f.read_text())
    return out


def render_references(refs: dict[str, dict], theories: list[str]) -> str:
    """The section of references left out per training world; a theory without the file is said to be unrecorded, never skipped."""
    out = [
        "## References left out, per training world (plan 2.3)",
        "",
        "| theory | relation rows checked in the training world | references left out | all worlds (training and cases): rows checked | left out |",
        "|---|---|---|---|---|",
    ]
    for t in theories:
        r = refs.get(t)
        if r is None:
            out.append(f"| {t} | not recorded | not recorded | not recorded | not recorded |")
            continue
        tw, aw = r["training_world"], r["all_worlds"]
        out.append(
            f"| {t} | {tw['relation_rows_checked']:,} | {tw['references_left_out']} | {aw['relation_rows_checked']:,} | {aw['references_left_out']} |"
        )
    return "\n".join(out) + "\n"


def render_size_cap(h9dir: Path) -> str:
    """The size-cap report of the plan (``h9.py --cap`` writes ``size-cap.json``) as a section; empty when the cases were drawn without a cap."""
    f = h9dir / "size-cap.json"
    if not f.is_file():
        return ""
    from .h9 import render_size_report

    return (
        render_size_report(json.loads(f.read_text()))
        .replace("# H9 size cap", "## H9 size cap", 1)
        .replace("\n## ", "\n### ")
    )


def load_sizes(out: Path, form: str | None = None) -> dict[str, int]:
    """The largest clique of each query from the sizes pass in ``out``: the larger of the two forms, or ``form``'s own (R45; none from a sizes file
    written before the forms were sized apart)."""
    f = out / "h9-sizes.json"
    if not f.is_file():
        return {}
    field = "largest_clique_cells" if form is None else f"{form}_largest_clique_cells"
    return {r["key"]: r[field] for r in json.loads(f.read_text())["queries"] if r.get(field) is not None}


def run_all(
    h9dir: Path,
    out: Path,
    heavyrun: Path,
    classpath: str | None = None,
    java: str | None = None,
    only: list[str] | None = None,
    xmx: str = XMX,
    limit_gb: float = PEAK_LIMIT_GB,
    engine: dict | None = None,
) -> list[dict]:
    """Every query that is listed, in both forms (R45): the direct form (judged) and then the hub form (secondary), each in its own JVM under
    heavyrun, one JVM at a time; ``h9-memory.*`` is rewritten after each query, so a stopped run keeps what it measured."""
    rows: list[dict] = []
    sizes = {f: load_sizes(out, f) for f in FORMS}
    refs = load_references(h9dir)
    theories = sorted({t for t, _c, _q in list_queries(h9dir, only)})
    for theory, case, q in list_queries(h9dir, only):
        key = f"{theory}:{case}:{q}"
        for form in FORMS:
            options = (f"-Xmx{xmx}",) + (("-Dh9.hubcounts=false",) if form == "direct" else ())
            jvm = mtheory.java_command(
                [str(h9dir), theory, case, str(q)], classpath, java, main_class=H9_QUERY_CLASS, jvm_options=options
            )
            code, so, se, rss = run_measured(heavyrun_command(heavyrun, f"{key} {form}", jvm, limit_gb))
            row = classify(key, code, so, se, rss, limit_gb, sizes[form], form)
            rows.append(row)
            print(
                f"{key} {form}: {row['status']} footprint {_gb(row['peak_footprint_gb'])} GB, RSS {_gb(row['peak_rss_gb'])} GB",
                flush=True,
            )
        out.mkdir(parents=True, exist_ok=True)
        (out / "h9-memory.json").write_text(
            json.dumps(
                {
                    "xmx": xmx,
                    "limit_gb": limit_gb,
                    "engine": engine,
                    "primary_form": PRIMARY_FORM,
                    "double_record": {
                        f: double_record([r for r in rows if r["form"] == f], "difference", "double_vs_learner")
                        for f in FORMS
                    },
                    "both_forms": both_forms(rows),
                    "queries": rows,
                },
                indent=1,
            )
            + "\n"
        )
        (out / "h9-memory.md").write_text(
            render(rows, xmx, limit_gb)
            + "\n"
            + (render_engine(engine) + "\n" if engine else "")
            + render_references(refs, theories)
        )
    return rows


def memory_exit(rows: list[dict]) -> int:
    """The memory run's exit code, from the judged rows only (R45: the direct form; a row without a form is judged, as before): 1 when a posterior
    is past the bar, 3 when any other row is an R23 row, 0 otherwise. A hub-form row never changes it."""
    judged = [r for r in rows if r.get("primary", True)]
    if any(r["status"] == "different" for r in judged):
        return 1
    return 3 if any(r["status"] != "ok" for r in judged) else 0


def compare_exit(rows: list[dict]) -> int:
    """The comparison run's exit code (R45): 1 when the direct form's posterior is past the bar, 3 when the direct form has no answer (it did not
    fit or was not built), 0 otherwise. The hub form, hub vs direct and R33 are reported in ``h9-compare.*`` and never change it."""
    if any(r["direct_verdict"] == "past_bar" for r in rows):
        return 1
    return 3 if any(r["direct_verdict"] == "no_answer" for r in rows) else 0


def classify_form(code: int, out: str, err: str, rss: int, limit_gb: float = PEAK_LIMIT_GB) -> dict:
    """One form of one query from its own JVM (``H9Query --form hub|direct``): the record of the JVM and its footprint.

    A JVM stopped by heavyrun's cap or killed without a record is ``out_of_memory`` (the form did not fit); a JVM that ended without a record for
    another reason, or whose record says ``not_built``, is ``not_built`` with its error (R34). A record whose triangulation fired the wall-clock safety net
    is ``safety_net``: no answer, treated like a form that did not fit (a hub one beside a direct answer is an R33 failure).
    """
    total, _one = parse_heavyrun(err)
    row: dict = {"peak_footprint_gb": None if total is None else round(total, 2), "peak_rss_gb": round(rss / GB, 2)}
    line = next((ln for ln in out.splitlines() if ln.startswith("H9F ")), None)
    if line is not None:
        row.update(json.loads(line[4:]))
        if (row.get("triangulation") or {}).get("safety_net_fired") and "marginals" in row:
            # the triangulation's wall-clock safety net fired: its order depends on the machine, so this answer is not a measurement of the form
            del row["marginals"]
            row.pop("vs_learner", None)
            row.update(error="the triangulation's wall-clock safety net fired", error_kind="safety_net")
    elif code == HEAVYRUN_EXIT_CAP or "OutOfMemoryError" in err or code == 137:
        row.update(
            error=f"heavyrun stopped it: footprint past {limit_gb:.2f} GB"
            if code == HEAVYRUN_EXIT_CAP
            else "OutOfMemoryError",
            error_kind="out_of_memory",
        )
    else:
        last = ([ln for ln in err.strip().splitlines() if not ln.startswith("heavyrun:")] or [f"exit code {code}"])[-1][
            :200
        ]
        row.update(error=last, error_kind="not_built")
    return row


def classify_compare(key: str, hub: dict, direct: dict) -> dict:
    """One row of the hub-vs-direct comparison (R28, #2297) from the two forms' records, each measured in its own JVM.

    ``status``: ``compared`` (both answered; ``hub_vs_direct`` is the measured worst difference over the states), ``different`` (past the bar),
    ``learner_mismatch`` (a form that answered differs from the learner's posterior by more than the bar), ``unchecked`` (the hub form answered and the direct form did not fit, or neither fit; ``unchecked_reason`` says why; both sizes
    are in the row), ``direct_only`` (the direct form answered and the hub form did not fit: **an R33 acceptance failure**), ``not_built`` (a form's
    build or inference threw; its error is in ``reason``: not a size question, R34). An unchecked query is never counted as agreeing.
    """
    row: dict = {"key": key, "kind": hub.get("kind") or direct.get("kind")}
    for name, f in (("hub", hub), ("direct", direct)):
        row[f"{name}_largest_clique_cells"] = f.get("largest_clique_cells")
        row[f"{name}_peak_footprint_gb"] = f.get("peak_footprint_gb")
        row[f"{name}_seconds"] = f.get("seconds")
        for k in ("vs_learner", "error", "error_kind", "double_vs_learner", "double_error"):
            if k in f:
                row[f"{name}_{k}"] = f[k]
    row["pruner"] = hub.get("pruner") or direct.get("pruner")
    hub_ok, direct_ok = "marginals" in hub, "marginals" in direct
    # R45: the verdict is the direct form's; everything about the hub form in this row is secondary
    row["direct_verdict"] = (
        "no_answer" if not direct_ok else "past_bar" if direct.get("vs_learner", 0) > BAR else "within_bar"
    )
    thrown = [n for n, f in (("hub", hub), ("direct", direct)) if f.get("error_kind") == "not_built"]
    off = [n for n, f in (("hub", hub), ("direct", direct)) if f.get("vs_learner", 0) > BAR]
    if off:  # an answer that is not the learner's posterior is wrong whatever the other form did
        row["status"] = "learner_mismatch"
        row["reason"] = "; ".join(
            f"{n} form differs from the learner by {(hub if n == 'hub' else direct)['vs_learner']:.3g} (bar {BAR:g})"
            for n in off
        )
        if hub_ok and direct_ok and len(hub["marginals"]) == len(direct["marginals"]):
            row["hub_vs_direct"] = max((abs(a - b) for a, b in zip(hub["marginals"], direct["marginals"])), default=0.0)
    elif hub_ok and direct_ok:
        if len(hub["marginals"]) != len(direct["marginals"]):
            row["status"] = "different"
            row["reason"] = f"the posteriors have {len(hub['marginals'])} and {len(direct['marginals'])} states"
        else:
            row["hub_vs_direct"] = max((abs(a - b) for a, b in zip(hub["marginals"], direct["marginals"])), default=0.0)
            row["status"] = "compared" if row["hub_vs_direct"] <= BAR else "different"
    elif thrown:
        row["r33_direct_only"] = (
            direct_ok and "hub" in thrown
        )  # the hub form threw where the direct form answered: also an R33 failure
        row["status"] = "not_built"
        row["reason"] = "; ".join(f"{n} form: {(hub if n == 'hub' else direct).get('error')}" for n in thrown)
    elif direct_ok:
        row["status"] = "direct_only"
        row["reason"] = (
            f"the direct form answered and the hub form did not fit: {hub.get('error')} (R33: the hub form must fit wherever the direct form does)"
        )
    elif hub_ok:
        row["status"] = "unchecked"
        row["unchecked_reason"] = f"the direct form did not fit: {direct.get('error')}"
    else:
        row["status"] = "unchecked"
        row["unchecked_reason"] = f"neither form fit: hub {hub.get('error')}; direct {direct.get('error')}"
    return row


def compare_summary(rows: list[dict]) -> dict:
    """Counts, the worst measured differences and the lists (name, reason and both sizes) of a comparison."""
    done = [r for r in rows if "hub_vs_direct" in r]

    def worst(field: str) -> float | None:
        values = [r[field] for r in rows if field in r]
        return max(values) if values else None

    def listed(status: str, reason_field: str) -> list[dict]:
        return [
            {
                "key": r["key"],
                "reason": r[reason_field],
                "hub_largest_clique_cells": r.get("hub_largest_clique_cells"),
                "direct_largest_clique_cells": r.get("direct_largest_clique_cells"),
            }
            for r in rows
            if r["status"] == status
        ]

    return {
        "queries": len(rows),
        "compared": len(done),
        "above_bar": [r["key"] for r in done if r["hub_vs_direct"] > BAR],
        "worst_hub_vs_direct": worst("hub_vs_direct"),
        "worst_hub_vs_learner": worst("hub_vs_learner"),
        "worst_direct_vs_learner": worst("direct_vs_learner"),
        "unchecked": listed("unchecked", "unchecked_reason"),
        "unchecked_hub_within_bar": sum(
            1 for r in rows if r["status"] == "unchecked" and r.get("hub_vs_learner", 1) <= BAR
        ),
        "learner_mismatch": listed("learner_mismatch", "reason"),
        "direct_only": listed("direct_only", "reason")
        + [
            {
                "key": r["key"],
                "reason": "the direct form answered and the hub form threw (R34 not_built, R33 acceptance failure): "
                + r["reason"],
                "hub_largest_clique_cells": r.get("hub_largest_clique_cells"),
                "direct_largest_clique_cells": r.get("direct_largest_clique_cells"),
            }
            for r in rows
            if r.get("r33_direct_only")
        ],
        "not_built": listed("not_built", "reason"),
        "direct_verdict": {
            v: [r["key"] for r in rows if r.get("direct_verdict") == v] for v in ("within_bar", "past_bar", "no_answer")
        },
        "double_record": {
            "hub": double_record(rows, "hub_vs_learner", "hub_double_vs_learner", "hub_double_error"),
            "direct": double_record(rows, "direct_vs_learner", "direct_double_vs_learner", "direct_double_error"),
        },
    }


def render_compare(rows: list[dict], summary: dict) -> str:
    def lines(items: list[dict]) -> list[str]:
        return [
            f"- `{u['key']}`: {u['reason']}; hub largest clique {_cells(u['hub_largest_clique_cells'])} cells, direct {_cells(u['direct_largest_clique_cells'])} cells"
            for u in items
        ] or ["none"]

    dv = summary.get("direct_verdict") or {}
    out = [
        "# Hub form vs direct form (R28)",
        "",
        (
            "**The direct form is judged** (R45): it is the form H9's verdict is computed on. Direct form within the bar of the learner: "
            f"{len(dv.get('within_bar', []))}; past the bar: {', '.join(dv.get('past_bar', [])) or 'none'}; no answer: "
            f"{', '.join(dv.get('no_answer', [])) or 'none'}. The hub form, hub vs direct and R33 below are secondary: a hub form past the bar or "
            "that does not fit is a secondary finding, not a refutation."
        ),
        "",
        (
            f"{summary['queries']} queries; **{summary['compared']} compared** (both forms answered): worst hub vs direct "
            f"{summary['worst_hub_vs_direct']}, worst hub vs learner {summary['worst_hub_vs_learner']}, worst direct vs learner {summary['worst_direct_vs_learner']}. "
            f"Past the bar of {BAR:g}: {', '.join(summary['above_bar']) or 'none'}."
        ),
        "",
        f"## Differs from the learner's posterior ({len(summary['learner_mismatch'])})",
        "",
        *lines(summary["learner_mismatch"]),
        "",
        f"## R33, secondary (R45): the direct form answered and the hub form did not fit ({len(summary['direct_only'])})",
        "",
        *lines(summary["direct_only"]),
        "",
        (
            f"## Unchecked against the direct form: the direct form did not fit, or neither did ({len(summary['unchecked'])}; "
            f"{summary['unchecked_hub_within_bar']} of them have the hub form within the bar of the learner)"
        ),
        "",
        *lines(summary["unchecked"]),
        "",
        f"## Not built (R34): a form threw, which is not a size question ({len(summary['not_built'])})",
        "",
        *lines(summary["not_built"]),
        "",
        *render_double_record(summary["double_record"]["hub"], ", hub form"),
        *render_double_record(summary["double_record"]["direct"], ", direct form"),
    ]
    return "\n".join(out)


def compare_all(
    h9dir: Path,
    out: Path,
    heavyrun: Path,
    classpath: str | None = None,
    java: str | None = None,
    only: list[str] | None = None,
    xmx: str = XMX,
    limit_gb: float = PEAK_LIMIT_GB,
    engine: dict | None = None,
) -> list[dict]:
    """Every query that is listed, the hub form and then the direct form, each in its own JVM, one JVM at a time under heavyrun (the memory rules of :func:`run_all`)."""
    rows: list[dict] = []
    for theory, case, q in list_queries(h9dir, only):
        key = f"{theory}:{case}:{q}"
        forms = {}
        for form in ("hub", "direct"):  # each form in its own JVM: one form's memory never counts against the other's
            jvm = mtheory.java_command(
                ["--form", form, str(h9dir), theory, case, str(q)],
                classpath,
                java,
                main_class=H9_QUERY_CLASS,
                jvm_options=(f"-Xmx{xmx}",),
            )
            code, so, se, rss = run_measured(heavyrun_command(heavyrun, f"{key} {form}", jvm, limit_gb))
            forms[form] = classify_form(code, so, se, rss, limit_gb)
        row = classify_compare(key, forms["hub"], forms["direct"])
        rows.append(row)
        print(f"{key}: {row['status']} hub vs direct {row.get('hub_vs_direct', '-')}", flush=True)
        out.mkdir(parents=True, exist_ok=True)
        summary = compare_summary(rows)
        (out / "h9-compare.json").write_text(
            json.dumps(
                {"xmx": xmx, "limit_gb": limit_gb, "engine": engine, "summary": summary, "queries": rows}, indent=1
            )
            + "\n"
        )
        (out / "h9-compare.md").write_text(
            render_compare(rows, summary) + "\n" + (render_engine(engine) + "\n" if engine else "")
        )
    return rows


def sizes_summary(rows: list[dict], limits: tuple[int, ...] = LIMITS) -> dict:
    """How many queries have a largest clique above each limit L, of those that could be sized.

    ``above`` counts the larger of the two forms (R45: the cap redraws a query when either form is above L); ``above_by_form`` counts each form on its
    own, and ``direct_larger`` / ``hub_larger`` how many queries have the larger clique in that form.
    """
    sized = [r["largest_clique_cells"] for r in rows if r.get("largest_clique_cells") is not None]
    both = [
        r
        for r in rows
        if r.get("largest_clique_cells") is not None
        and all(r.get(f"{f}_largest_clique_cells") is not None for f in FORMS)
    ]
    out = {
        "queries": len(rows),
        "sized": len(sized),
        "errors": len(rows) - len(sized),
        "largest": max(sized) if sized else None,
        "above": {str(limit): sum(1 for c in sized if c > limit) for limit in limits},
    }
    if both:
        out["above_by_form"] = {
            f: {str(limit): sum(1 for r in both if r[f"{f}_largest_clique_cells"] > limit) for limit in limits}
            for f in FORMS
        }
        out["largest_by_form"] = {f: max(r[f"{f}_largest_clique_cells"] for r in both) for f in FORMS}
        out["direct_larger"] = sum(1 for r in both if r["direct_largest_clique_cells"] > r["hub_largest_clique_cells"])
        out["hub_larger"] = sum(1 for r in both if r["hub_largest_clique_cells"] > r["direct_largest_clique_cells"])
    return out


def safety_net_fired(r: dict) -> bool:
    """Whether the triangulation's wall-clock safety net fired for either form of a sized query (its size then depends on the machine)."""
    return any((r.get(k) or {}).get("safety_net_fired") for k in ("triangulation", "hub_triangulation"))


def render_sizes(rows: list[dict], summary: dict) -> str:
    out = [
        "# H9 largest clique per query, triangulated before inference",
        "",
        (
            "Minimum-fill triangulation with the seeded restarts, as the engine does it, on the SSBN of each query; no tables, no propagation. "
            f"{summary['queries']} queries; {summary['sized']} sized, {summary['errors']} could not be built or sized (an error row has the reason)."
        ),
        "",
        (
            "Each query is sized in both forms (R45): the direct form, which H9 judges, and the hub form, reported beside it. A limit L redraws a "
            "query when either form is above it, so the count is of the larger of the two."
        ),
        "",
        "| limit L (cells) | queries above L, larger form | share | direct form above L | hub form above L |",
        "|---|---|---|---|---|",
    ]
    by_form = summary.get("above_by_form") or {}
    for limit, n in summary["above"].items():
        share = n / summary["sized"] if summary["sized"] else 0
        out.append(
            f"| {int(limit):,} | {n} | {share:.1%} | {by_form.get('direct', {}).get(limit, '-')} | {by_form.get('hub', {}).get(limit, '-')} |"
        )
    out += ["", f"Largest of all: {_cells(summary['largest'])} cells."]
    if "largest_by_form" in summary:
        out.append(
            f"Largest per form: direct {_cells(summary['largest_by_form']['direct'])}, hub {_cells(summary['largest_by_form']['hub'])} cells. "
            f"Queries with the larger clique in the direct form: {summary['direct_larger']}; in the hub form: {summary['hub_larger']}."
        )
    out += [
        "",
        "| query | kind | largest clique, larger form (cells) | direct form | hub form | hub counts in the SSBN |",
        "|---|---|---|---|---|---|",
    ]
    for r in rows:
        cells = r.get("largest_clique_cells")
        hubs = r.get("hub_count_nodes")
        out.append(
            f"| {r['key']} | {r.get('kind', '-')} | {'error: ' + r['error'][:80] if cells is None else f'{cells:,}'} | "
            f"{_cells(r.get('direct_largest_clique_cells'))} | {_cells(r.get('hub_largest_clique_cells'))} | "
            f"{'-' if hubs is None else hubs} |"
        )
    return "\n".join(out) + "\n"


def size_case(
    theory: dict,
    fixture: dict,
    name: str,
    classpath: str | None = None,
    java: str | None = None,
    workdir: Path | None = None,
) -> list[dict]:
    """The largest clique, triangulated before inference, of each query of one drawn case in both forms (no tables, no inference, no answers read).

    Writes the theory and the case to a scratch folder and asks the sizes pass for them; one record per query, in order:
    ``largest_clique_cells`` (the larger of the two forms, the value the cap compares with L, R45), ``direct_largest_clique_cells`` and
    ``hub_largest_clique_cells``. A query that cannot be built in either form is an error, not a size: the draw must not go on with it unseen.
    """
    import tempfile

    with tempfile.TemporaryDirectory(dir=workdir) as tmp:
        d = Path(tmp) / name
        d.mkdir()
        (d / "theory.json").write_text(json.dumps(theory))
        (d / "case-00.json").write_text(json.dumps(fixture))
        cmd = mtheory.java_command(
            ["--sizes", tmp, name], classpath, java, main_class=H9_QUERY_CLASS, jvm_options=(f"-Xmx{SIZES_XMX}",)
        )
        done = subprocess.run(cmd, capture_output=True, text=True, check=False)
    rows = [json.loads(ln[4:]) for ln in done.stdout.splitlines() if ln.startswith("H9S ")]
    fired = [r for r in rows if safety_net_fired(r)]
    if fired:
        raise mtheory.JavaSideError(
            f"{name}: the triangulation's wall-clock safety net fired on {fired[0]['key']}, so its size depends on the machine "
            "and the draw cannot keep or redraw it"
        )
    if done.returncode != 0 or len(rows) != len(fixture["queries"]) or any("error" in r for r in rows):
        raise mtheory.JavaSideError(
            f"{name}: the size of the drawn queries could not be read (exit {done.returncode}): "
            + (next((r["error"] for r in rows if "error" in r), "") or done.stderr.strip()[-300:])
        )
    missing = [r["key"] for r in rows if any(r.get(f"{f}_largest_clique_cells") is None for f in FORMS)]
    if missing:
        raise mtheory.JavaSideError(
            f"{name}: the sizes pass did not size both forms of {missing[0]} (R45 needs the direct and the hub form): an engine from before #2410?"
        )
    return [
        {
            k: r[k]
            for k in ("largest_clique_cells", "direct_largest_clique_cells", "hub_largest_clique_cells", "larger_form")
            if k in r
        }
        for r in rows
    ]


def run_sizes(
    h9dir: Path,
    out: Path,
    classpath: str | None = None,
    java: str | None = None,
    prefix: str | None = None,
    states: tuple[int, str] | None = None,
    engine: dict | None = None,
) -> list[dict]:
    args = ["--sizes", str(h9dir)] + ([prefix] if prefix else [])
    cmd = mtheory.java_command(args, classpath, java, main_class=H9_QUERY_CLASS, jvm_options=(f"-Xmx{SIZES_XMX}",))
    done = subprocess.run(cmd, capture_output=True, text=True, check=False)
    rows = [json.loads(ln[4:]) for ln in done.stdout.splitlines() if ln.startswith("H9S ")]
    if done.returncode != 0 or not rows:
        raise mtheory.JavaSideError(f"the sizes pass failed (exit {done.returncode}): {done.stderr.strip()[-300:]}")
    for r in rows:
        if safety_net_fired(r):
            # its size depends on the machine's speed: not a size, an error (a failed query, as in the memory run)
            r["unreliable_largest_clique_cells"] = r.pop("largest_clique_cells", None)
            r["largest_clique_cells"] = None
            for f in FORMS:
                if f"{f}_largest_clique_cells" in r:
                    r[f"unreliable_{f}_largest_clique_cells"] = r.pop(f"{f}_largest_clique_cells")
            r["error"] = "the triangulation's wall-clock safety net fired, so its size depends on the machine"
    out.mkdir(parents=True, exist_ok=True)
    summary = sizes_summary(rows)
    (out / "h9-sizes.json").write_text(
        json.dumps({"summary": summary, "engine": engine, "queries": rows}, indent=1) + "\n"
    )
    text = render_sizes(rows, summary)
    if engine:
        text += "\n" + render_engine(engine)
    if states:
        text += f"\nLargest number of states of any attribute in these worlds: {states[0]} ({states[1]}); the limit is {STATES_LIMIT} (R29).\n"
    (out / "h9-sizes.md").write_text(text)
    return rows


def main(argv: list[str] | None = None) -> int:
    p = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    p.add_argument(
        "h9dir", type=Path, help="the folder with the h9-NN theory folders (python -m mebn_learning.h9 writes them)"
    )
    p.add_argument("--out", type=Path, required=True, help="folder for h9-memory.* (or h9-sizes.* with --sizes)")
    p.add_argument("--heavyrun", type=Path, help="the org's core/heavyrun.py (required for the memory run)")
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
    p.add_argument(
        "--cliques-only",
        "--sizes",
        dest="sizes",
        action="store_true",
        help="no inference: the largest clique of every query, triangulated before inference",
    )
    p.add_argument(
        "--compare-direct",
        action="store_true",
        dest="compare_direct",
        help="hub form vs direct form of every query, one JVM each (R28, #2297); writes h9-compare.json and .md; the engine record is the hub form's",
    )
    p.add_argument(
        "--require-citable",
        action="store_true",
        help="refuse (exit 4) unless the core, the plug-in and the harness each have the commit of a clean checkout and a content hash: the run that sets L",
    )
    p.add_argument(
        "--allow-old-core",
        action="store_true",
        help="compare with a core that lacks #2109/#2151 (logged and recorded in the report); a freeze run never sets it",
    )
    p.add_argument("--theory-prefix", help="with --sizes: only the theories whose folder starts with this")
    args = p.parse_args(argv)
    if args.compare_direct and args.sizes:
        p.error("--compare-direct and --sizes are different runs")
    if args.require_citable and args.allow_old_core:
        p.error("--require-citable is for the run that sets L; --allow-old-core is for a comparison: never both")
    if args.heavy:
        args.require_citable = True  # the --heavy run is the freeze run (R37): its engine must be citable
    if args.allow_old_core and args.heavy:
        p.error("--allow-old-core is for a comparison; the --heavy run of the freeze never uses it")
    states, states_where = largest_states(args.h9dir)
    if states > STATES_LIMIT:
        print(f"{STATES_REFUSAL}: {states} states at {states_where}", file=sys.stderr)
        return 5
    if args.sizes:
        engine, refused = check_engine(args.classpath, args.java, args.allow_old_core, args.require_citable)
        if refused:
            return refused
        rows = run_sizes(
            args.h9dir, args.out, args.classpath, args.java, args.theory_prefix, (states, states_where), engine
        )
        print(f"sized {sum(1 for r in rows if r.get('largest_clique_cells') is not None)} of {len(rows)} queries")
        return 0
    if not args.heavyrun or not args.heavyrun.is_file():
        p.error("--heavyrun PATH (the org's core/heavyrun.py) is required: the 20 GB is judged on its footprint")
    only = heavy_queries() if args.heavy else args.only
    engine, refused = check_engine(args.classpath, args.java, args.allow_old_core, args.require_citable)
    engine["largest_states"], engine["largest_states_where"] = states, states_where
    if refused:
        return refused
    if args.compare_direct:
        crows = compare_all(args.h9dir, args.out, args.heavyrun, args.classpath, args.java, only, engine=engine)
        return compare_exit(crows)
    rows = run_all(args.h9dir, args.out, args.heavyrun, args.classpath, args.java, only, engine=engine)
    return memory_exit(rows)


if __name__ == "__main__":
    raise SystemExit(main())
