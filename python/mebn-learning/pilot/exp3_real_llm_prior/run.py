"""Experiment 3: is a REAL language model's structure prior worth anything, and is the learned trust safe?

For four hand-written domains (domains.py) a language model is asked, for every attribute, how
likely it is to depend directly on each type-valid candidate slot. Those probabilities become the
structure prior of the learner of approach.md (Method A). Data are then sampled from
  * the "plausible" structure of the domain (common sense holds), and
  * random "twins" with the same names and a structure drawn at random (common sense fails),
and six ways of using the elicitation are compared:
  UNIF      ignore it
  FACE      trust 1 (stated probabilities at face value)
  HARD      constraints: the two most asserted slots (p > 0.5) are the parents
  EB        trust learned from this domain's data (weak hyperprior at 0)
  TRANSFER  trust learned on the OTHER three domains (plausible versions), then fixed
  EB+T      trust learned from this domain's data with a hyperprior centred on the transferred value

Run:  uv run python exp3_real_llm_prior/run.py                       (uses the cached elicitations)
      uv run python exp3_real_llm_prior/run.py --elicit ollama:gemma4:12b,ollama:gpt-oss:20b
      uv run python exp3_real_llm_prior/run.py --elicit claude:claude-fable-5-2    (headless Claude Code)
      uv run python exp3_real_llm_prior/run.py --quick
"""
from __future__ import annotations

import argparse
import glob
import json
import math
import os
import re
import subprocess
import sys
import urllib.request
from concurrent.futures import ProcessPoolExecutor

import numpy as np

sys.path.insert(0, os.path.join(os.path.dirname(__file__), ".."))
sys.path.insert(0, os.path.dirname(__file__))
from domains import DOMAINS
from mebnlearn.core import (FK, Attr, Family, Feature, Grounder, Schema, Slot, Step, Theory, _card, _table, candidate_slots,
                            is_single_valued, learn_trust, path_end, posterior, random_skeleton, sample, score_family,
                            slot_logits, variants)

HERE = os.path.dirname(__file__)
ELICIT_DIR = os.path.join(HERE, "results", "elicit")
ARMS = ["UNIF", "FACE", "HARD", "EB", "TRANSFER", "EB+T"]
OLLAMA = os.environ.get("OLLAMA_HOST", "http://localhost:11434")

# ----------------------------------------------------------------------------------------
# Domains -> schema, candidates, English
# ----------------------------------------------------------------------------------------


def build(name):
    d = DOMAINS[name]
    schema = Schema([t for t, _ in d["types"]], [FK(n, s, t) for n, s, t, _, _ in d["fks"]],
                    [Attr(n, t, len(st)) for n, t, st, _ in d["attrs"]])
    order = [n for n, _, _, _ in d["attrs"]]
    truth = {c: [Feature(Slot(tuple(Step(fk, fwd) for fk, fwd in path), attr), agg) for path, attr, agg in feats]
             for c, feats in d["truth"].items()}
    return schema, order, truth


def cands(schema, order, child):
    return candidate_slots(schema, child, 2, allowed=set(order[:order.index(child)]))


def phrase(name, start, path):
    d = DOMAINS[name]
    fk = {n: (fw, bw) for n, _, _, fw, bw in d["fks"]}
    x = f"this {start}"
    for s in path:
        x = (fk[s.fk][0] if s.fwd else fk[s.fk][1]).format(x=x)
    return x


def slot_text(name, schema, child, slot):
    d = DOMAINS[name]
    desc = {n: (st, ds) for n, _, st, ds in d["attrs"]}
    start = schema.attr(child).etype
    if not slot.path:
        where = f"the same {start}"
    else:
        where = phrase(name, start, slot.path)
        if path_end(schema, start, slot.path) == start:
            where += " (other than this one)"
    many = "" if is_single_valued(slot.path) else " [several entities: think of a summary such as 'any of them' or 'most of them']"
    return f"`{slot.attr}` ({desc[slot.attr][1]}) of {where}{many}"


def prompt_for(name, schema, order, child):
    d = DOMAINS[name]
    lines = [f"We are building a probabilistic model of this domain: {d['description']}", "", "Entity types:"]
    lines += [f"- {t}: {ds}" for t, ds in d["types"]]
    lines += ["", "Relations:"] + [f"- every {s} has one {t} ({fw.format(x='it')})" for _, s, t, fw, _ in d["fks"]]
    lines += ["", "Attributes:"] + [f"- `{n}` of a {t} ({', '.join(st)}): {ds}" for n, t, st, ds in d["attrs"]]
    a = schema.attr(child)
    slots = cands(schema, order, child)
    lines += ["", f"Target: `{child}` of a {a.etype}.", "",
              "For each candidate below, give the probability (between 0 and 1) that the target depends DIRECTLY on it: "
              "that is, the candidate would still help to predict the target after every other candidate in the list is known. "
              "An influence that acts only through another candidate in the list is indirect and should get a low probability. "
              "Most candidates are irrelevant; expect zero, one or two direct influences.", "", "Candidates:"]
    lines += [f"{i + 1}. {slot_text(name, schema, child, s)}" for i, s in enumerate(slots)]
    lines += ["", "Reply with one JSON object and nothing else, mapping each candidate number to its probability, "
              'for example {"1": 0.05, "2": 0.8}.']
    return "\n".join(lines), slots


# ----------------------------------------------------------------------------------------
# Elicitation back ends
# ----------------------------------------------------------------------------------------


def ask_ollama(model, prompt):
    body = {"model": model, "messages": [{"role": "user", "content": prompt}], "stream": False, "format": "json",
            "think": False, "options": {"temperature": 0, "seed": 1, "num_ctx": 16384, "num_predict": 4000}}
    for attempt in range(2):
        req = urllib.request.Request(OLLAMA + "/api/chat", data=json.dumps(body).encode(), headers={"Content-Type": "application/json"})
        try:
            with urllib.request.urlopen(req, timeout=900) as resp:
                return json.loads(resp.read())["message"]["content"]
        except urllib.error.HTTPError:
            body.pop("think", None)  # the model does not take the option
    raise RuntimeError("ollama call failed")


def ask_claude(model, prompt):
    cmd = ["claude", "-p", prompt, "--model", model, "--tools", "", "--strict-mcp-config", "--setting-sources", "",
           "--no-session-persistence", "--output-format", "json"]
    out = subprocess.run(cmd, capture_output=True, text=True, timeout=900, cwd=HERE)
    try:
        return json.loads(out.stdout)["result"]
    except Exception:
        return out.stdout


def parse(text, n):
    m = re.search(r"\{.*\}", text, re.S)
    pi = np.full(n, 0.5)
    if not m:
        return pi, 0
    try:
        obj = json.loads(m.group(0))
    except ValueError:
        return pi, 0
    got = 0
    for k, v in obj.items():
        try:
            i = int(str(k).strip().rstrip(".")) - 1
            if 0 <= i < n:
                pi[i] = float(v); got += 1
        except (ValueError, TypeError):
            pass
    return np.clip(pi, 0.02, 0.98), got


def elicit(model_spec):
    kind, model = model_spec.split(":", 1)
    ask = ask_ollama if kind == "ollama" else ask_claude
    out = {}
    for name in DOMAINS:
        schema, order, _ = build(name)
        out[name] = {}
        for child in order:
            prompt, slots = prompt_for(name, schema, order, child)
            if not slots:
                continue
            text = ask(model, prompt)
            pi, got = parse(text, len(slots))
            out[name][child] = dict(pi=[round(float(x), 4) for x in pi], answered=got, n=len(slots),
                                    slots=[slot_text(name, schema, child, s) for s in slots])
            print(f"  {model_spec} {name}.{child}: {got}/{len(slots)} answered", flush=True)
    os.makedirs(ELICIT_DIR, exist_ok=True)
    json.dump(out, open(os.path.join(ELICIT_DIR, re.sub(r"[^A-Za-z0-9.]+", "_", model_spec) + ".json"), "w"), indent=1)


# ----------------------------------------------------------------------------------------
# Data and learning
# ----------------------------------------------------------------------------------------


def make_theory(rng, name, twin):
    schema, order, truth = build(name)
    fams = {}
    for child in order:
        feats = list(truth.get(child, []))
        if twin and feats:
            slots = [s for s in cands(schema, order, child) if s not in {f.slot for f in feats}] or cands(schema, order, child)
            pick = rng.choice(len(slots), size=min(len(feats), len(slots)), replace=False)
            feats = []
            for j in pick:
                vs = variants(schema, slots[j])
                feats.append(vs[int(rng.integers(len(vs)))])
        q = int(np.prod([_card(schema, f) for f in feats])) if feats else 1
        fams[child] = Family(child, feats, None, _table(rng, q, schema.attr(child).r, 0.15 if q <= 12 else 0.0), None)
    return Theory(schema, order, fams)


def sizes(schema, scale):
    return {t: scale * 3 ** i for i, t in enumerate(schema.types)}


def score_dataset(seed, name, twin, scale):
    rng = np.random.default_rng(seed)
    theory = make_theory(rng, name, twin)
    schema, order = theory.schema, theory.order
    skel = random_skeleton(rng, schema, sizes(schema, scale))
    vals = sample(rng, theory, skel)
    g = Grounder(schema, skel)
    fams, truth, children = [], [], []
    for child in order:
        slots = cands(schema, order, child)
        if not slots:
            continue
        fams.append(score_family(schema, g, vals, child, slots, max_parents=2))
        ts = {f.slot for f in theory.families[child].features}
        truth.append(np.array([s in ts for s in slots]))
        children.append(child)
    return fams, truth, children


def learn_centered(fams, pis, bases, center, rate=1.0):
    grid = np.linspace(0.0, 4.0, 17)
    best, best_val = center, -np.inf
    for lp_ in grid:
        for ln_ in grid:
            val = -rate * (abs(lp_ - center[0]) + abs(ln_ - center[1]))
            for fs, pi, b in zip(fams, pis, bases):
                val += posterior(fs, slot_logits(pi, b, lp_, ln_))[2]
            if val > best_val:
                best, best_val = (float(lp_), float(ln_)), val
    return best


def transfer_trust(args):
    """Trust learned for one model on the plausible versions of the other three domains."""
    held_out, elic = args
    fams, pis, bases = [], [], []
    for name in DOMAINS:
        if name == held_out:
            continue
        for rep in range(3):
            f, _, children = score_dataset(900 + rep, name, False, 200)
            fams += f
            pis += [np.array(elic[name][c]["pi"]) for c in children]
            bases += [-math.log(len(x.slots)) for x in f]
    (lp_, ln_), _ = learn_trust(fams, pis, bases, grid=np.linspace(0.0, 4.0, 17), rate=0.0)
    return held_out, (lp_, ln_)


def one_dataset(args):
    seed, name, twin, scale, elics, transfers = args
    fams, truth, children = score_dataset(seed, name, twin, scale)
    bases = [-math.log(len(f.slots)) for f in fams]
    rows = []
    for model, elic in elics.items():
        pis = [np.array(elic[name][c]["pi"]) for c in children]
        t_trust = transfers[model][name]
        trust = {"UNIF": (0.0, 0.0), "FACE": (1.0, 1.0), "TRANSFER": t_trust}
        trust["EB"], _ = learn_trust(fams, pis, bases)
        trust["EB+T"] = learn_centered(fams, pis, bases, t_trust)
        for arm in ARMS:
            tp = fp = fn = 0
            loss, n_slots = 0.0, 0
            for fs, pi, b, t in zip(fams, pis, bases, truth):
                if arm == "HARD":
                    pred = np.zeros(len(t), dtype=bool)
                    pred[[j for j in np.argsort(-pi)[:2] if pi[j] > 0.5]] = True
                    pip = np.where(pred, 0.99, 0.01)  # a constraint is a (nearly) certain statement
                else:
                    pip = posterior(fs, slot_logits(pi, b, *trust[arm]))[1]
                    pred = pip > 0.5
                tp += int((pred & t).sum()); fp += int((pred & ~t).sum()); fn += int((~pred & t).sum())
                q = np.clip(pip, 1e-6, 1 - 1e-6)
                loss += float(-(np.log(q[t]).sum() + np.log(1 - q[~t]).sum())); n_slots += len(t)
            rows.append(dict(model=model, domain=name, twin=twin, scale=scale, arm=arm, tp=tp, fp=fp, fn=fn,
                             lam=trust.get(arm), loss=loss, n_slots=n_slots, ds=seed))
    return rows


def f1c(tp, fp, fn):
    p = tp / (tp + fp) if tp + fp else 1.0; rc = tp / (tp + fn) if tp + fn else 1.0
    return 2 * p * rc / (p + rc) if p + rc else 0.0


def paired(rows_a, rows_b, rng, n_boot=2000):
    """F1(b) - F1(a) on the same datasets, with a 95% bootstrap interval over datasets."""
    a = {(r["domain"], r["ds"]): (r["tp"], r["fp"], r["fn"]) for r in rows_a}
    b = {(r["domain"], r["ds"]): (r["tp"], r["fp"], r["fn"]) for r in rows_b}
    keys = sorted(a)
    A, B = np.array([a[k] for k in keys]), np.array([b[k] for k in keys])
    d = []
    for _ in range(n_boot):
        i = rng.integers(0, len(keys), len(keys))
        d.append(f1c(*B[i].sum(0)) - f1c(*A[i].sum(0)))
    lo, hi = np.percentile(d, [2.5, 97.5])
    return f1c(*B.sum(0)) - f1c(*A.sum(0)), float(lo), float(hi)


def f1(rows):
    tp = sum(r["tp"] for r in rows); fp = sum(r["fp"] for r in rows); fn = sum(r["fn"] for r in rows)
    p = tp / (tp + fp) if tp + fp else 1.0; rc = tp / (tp + fn) if tp + fn else 1.0
    return 2 * p * rc / (p + rc) if p + rc else 0.0


def auroc(score, label):
    pos, neg = score[label], score[~label]
    if len(pos) == 0 or len(neg) == 0:
        return float("nan")
    return float(((pos[:, None] > neg[None, :]).sum() + 0.5 * (pos[:, None] == neg[None, :]).sum()) / (len(pos) * len(neg)))


def elicitation_quality(elic):
    """How good the stated probabilities are against the plausible structures (no data involved)."""
    scores, labels, anc_fp, fp_total = [], [], 0, 0
    for name in DOMAINS:
        schema, order, truth = build(name)
        parents = {c: {f.slot.attr for f in truth.get(c, [])} for c in order}

        def ancestors(c, seen=None):
            seen = set() if seen is None else seen
            for p in parents[c]:
                if p not in seen:
                    seen.add(p); ancestors(p, seen)
            return seen

        for child in order:
            slots = cands(schema, order, child)
            if not slots or child not in elic[name]:
                continue
            pi = np.array(elic[name][child]["pi"])
            ts = {f.slot for f in truth.get(child, [])}
            lab = np.array([s in ts for s in slots])
            scores.append(pi); labels.append(lab)
            an = ancestors(child) - parents[child]
            for s, p_, l_ in zip(slots, pi, lab):
                if p_ > 0.5 and not l_:
                    fp_total += 1
                    anc_fp += int(s.attr in an or s.attr in parents[child])  # indirect, or right attribute through another path
    s, l = np.concatenate(scores), np.concatenate(labels)
    asserted = s > 0.5
    prec = (asserted & l).sum() / max(1, asserted.sum()); rec = (asserted & l).sum() / max(1, l.sum())
    return dict(auroc=auroc(s, l), precision=float(prec), recall=float(rec), n_candidates=int(len(s)), n_true=int(l.sum()),
                n_asserted=int(asserted.sum()), false_assertions=fp_total, false_assertions_related=anc_fp)


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--elicit", default="", help="comma-separated model specs to (re)query, e.g. ollama:gemma4:12b")
    ap.add_argument("--quick", action="store_true")
    ap.add_argument("--reps", type=int, default=12)
    ap.add_argument("--clip", type=float, default=0.02,
                    help="stated probabilities are clipped to [clip, 1 - clip] (sensitivity analysis: 0.1, 0.2)")
    args = ap.parse_args()
    for spec in [m for m in args.elicit.split(",") if m]:
        print("eliciting", spec, flush=True)
        elicit(spec)
    elics = {os.path.basename(p)[:-5]: json.load(open(p)) for p in sorted(glob.glob(os.path.join(ELICIT_DIR, "*.json")))}
    if not elics:
        sys.exit("no cached elicitation; run with --elicit ollama:<model>")
    for e in elics.values():
        for dom in e.values():
            for c in dom.values():
                c["pi"] = [float(min(max(x, args.clip), 1 - args.clip)) for x in c["pi"]]
    tag = "" if args.clip == 0.02 else f"_clip{args.clip}"
    reps = 3 if args.quick else args.reps
    scales = [10, 20, 50, 100, 200] if not args.quick else [20, 100]
    with ProcessPoolExecutor() as ex:
        tr = list(ex.map(transfer_trust, [(d, elics[m]) for m in elics for d in DOMAINS]))
        transfers = {m: {} for m in elics}
        for (m, d), (_, lam) in zip([(m, d) for m in elics for d in DOMAINS], tr):
            transfers[m][d] = lam
        jobs = [(3000 + 97 * r + (1000 if twin else 0), name, twin, s, elics, transfers)
                for name in DOMAINS for twin in (False, True) for s in scales for r in range(reps)]
        rows = [x for part in ex.map(one_dataset, jobs, chunksize=2) for x in part]
    json.dump(dict(rows=rows, transfers=transfers), open(os.path.join(HERE, "results", f"raw{tag}.json"), "w"))

    out = ["# Experiment 3 results", "", "## How good is the elicitation itself (against the plausible structures, no data)", "",
           "| model | candidates | true slots | AUROC | asserted (p > 0.5) | precision | recall | false assertions | of which indirect or same attribute by another path |",
           "|---|---|---|---|---|---|---|---|---|"]
    for m, e in elics.items():
        q = elicitation_quality(e)
        out.append(f"| {m} | {q['n_candidates']} | {q['n_true']} | {q['auroc']:.3f} | {q['n_asserted']} | {q['precision']:.2f} | {q['recall']:.2f} | "
                   f"{q['false_assertions']} | {q['false_assertions_related']} |")
    out += ["", "Trust transferred to each domain (learned on the other three, assert / deny):", "",
            "| model | " + " | ".join(DOMAINS) + " |", "|---|" + "---|" * len(DOMAINS)]
    for m in elics:
        out.append(f"| {m} | " + " | ".join(f"{transfers[m][d][0]:.2f} / {transfers[m][d][1]:.2f}" for d in DOMAINS) + " |")
    for twin, title in ((False, "Plausible structures (common sense holds)"), (True, "Random twins (same names, common sense fails)")):
        out += ["", f"## {title}", "", f"Slot F1, micro-averaged over the four domains, {reps} datasets per domain and size.", ""]
        for m in elics:
            out += [f"### {m}", "", "| entities (s/3s/9s) | " + " | ".join(ARMS) + " | learned trust EB (assert, deny) |", "|---|" + "---|" * (len(ARMS) + 1)]
            for s in scales:
                rs = [r for r in rows if r["model"] == m and r["twin"] == twin and r["scale"] == s]
                eb = [r["lam"] for r in rs if r["arm"] == "EB"]
                out.append(f"| {s}/{3*s}/{9*s} | " + " | ".join(f"{f1([r for r in rs if r['arm'] == a]):.3f}" for a in ARMS)
                           + f" | {np.mean([l[0] for l in eb]):.2f}, {np.mean([l[1] for l in eb]):.2f} |")
            out.append("")
        rng = np.random.default_rng(0)
        out += ["### Paired differences in slot F1 against UNIF (same datasets; 95% bootstrap interval over datasets)", "",
                "| model | entities | EB | TRANSFER | EB+T |", "|---|---|---|---|---|"]
        for m in elics:
            for s in scales:
                rs = [r for r in rows if r["model"] == m and r["twin"] == twin and r["scale"] == s]
                base = [r for r in rs if r["arm"] == "UNIF"]
                cells = []
                for a in ("EB", "TRANSFER", "EB+T"):
                    d, lo, hi = paired(base, [r for r in rs if r["arm"] == a], rng)
                    cells.append(f"{d:+.3f} [{lo:+.3f}, {hi:+.3f}]")
                out.append(f"| {m} | {s}/{3*s}/{9*s} | " + " | ".join(cells) + " |")
        out += ["", "### Log-loss of the posterior inclusion probabilities against the true slots (nats per candidate slot; lower is better)", "",
                "| model | entities | " + " | ".join(ARMS) + " |", "|---|---|" + "---|" * len(ARMS)]
        for m in elics:
            for s in scales:
                rs = [r for r in rows if r["model"] == m and r["twin"] == twin and r["scale"] == s]
                out.append(f"| {m} | {s}/{3*s}/{9*s} | " + " | ".join(
                    f"{sum(r['loss'] for r in rs if r['arm'] == a) / sum(r['n_slots'] for r in rs if r['arm'] == a):.4f}" for a in ARMS) + " |")
        out.append("")
    if tag:
        out[0] += f" (stated probabilities clipped to [{args.clip}, {1 - args.clip}])"
    open(os.path.join(HERE, "results", f"summary{tag}.md"), "w").write("\n".join(out) + "\n")
    print("\n".join(out))
    if tag:
        return

    try:
        import matplotlib
        matplotlib.use("Agg")
        import matplotlib.pyplot as plt
        ms = list(elics)
        fig, axes = plt.subplots(2, len(ms), figsize=(3.4 * len(ms), 6), sharey=True, squeeze=False)
        style = {"UNIF": "k-o", "FACE": "C1--s", "HARD": "C3:^", "EB": "C0-o", "TRANSFER": "C4--x", "EB+T": "C2-.d"}
        for j, m in enumerate(ms):
            for i, twin in enumerate((False, True)):
                for a in ARMS:
                    axes[i][j].plot([13 * s for s in scales], [f1([r for r in rows if r["model"] == m and r["twin"] == twin and r["scale"] == s and r["arm"] == a]) for s in scales], style[a], label=a, ms=4)
                axes[i][j].set_xscale("log"); axes[i][j].set_title(f"{m}\n{'twin' if twin else 'plausible'}", fontsize=8)
        axes[0][0].legend(fontsize=7); axes[1][0].set_xlabel("entities"); axes[0][0].set_ylabel("slot F1"); axes[1][0].set_ylabel("slot F1")
        fig.tight_layout(); fig.savefig(os.path.join(HERE, "results", "real_prior.png"), dpi=130)
    except Exception as e:
        print("plot skipped:", e)


if __name__ == "__main__":
    main()
