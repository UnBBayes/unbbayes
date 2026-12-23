#!/usr/bin/env python3
"""R6 pilot: runs one local model over the items, scores its scripts, writes JSONL.

    python3 -I harness/run_models.py --model qwen3:8b --digest SHA --lang both --items all --out DIR

- Calls only Ollama's local HTTP API (http://127.0.0.1:11434/api/chat), temperature 0, seed 1, no streaming.
- Refuses to start if the model's digest (from /api/tags) differs from --digest (a prefix is enough),
  if prompts/ does not match prompts/SHA256SUMS, or if DIR is inside the repository.
- One conversation per item and language, as prompts/README.md says: system, user; and only if the first script
  gives ok=false, one repair turn (the reply as the assistant turn, then the repair template).
- Order: all of today's items in id order, then all of LPD 2's (a language at a time). --resume skips the
  (model, lang, item) lines already in DIR/results.jsonl.
- Scoring: harness/today/run.sh and harness/lpd2/lpd2.py; a table is equal when every cell is within 1e-6 of
  references/tables.json (PROTOCOL section 10).

Rescore:  python3 -I harness/run_models.py --model M --digest SHA --rescore IN_DIR --out OUT_DIR
  re-scores every stored script_first with the current harness into a new OUT_DIR (never IN_DIR); see rescore_line.
  An empty script is a compile failure (stage "empty") in both languages and gets the repair turn.

DIR/results.jsonl: one line per item and language. DIR/run.json: the run's provenance.
"""
import argparse
import datetime
import hashlib
import json
import socket
import os
import re
import subprocess
import sys
import tempfile
import time
import urllib.error
import urllib.request

sys.dont_write_bytecode = True
HERE = os.path.dirname(os.path.abspath(__file__))
BASE = os.path.dirname(HERE)
TOL = 1e-6
LANGS = ("today", "lpd2")
CALL_TIMEOUT_S = 1800  # PROTOCOL §10, deviation 2
NUM_PREDICT = 8192  # PROTOCOL §10, deviation 2: the most tokens a reply may have (thinking included)
OPTIONS = {"temperature": 0, "seed": 1, "num_predict": NUM_PREDICT}


def die(msg):
    sys.stderr.write("run_models: %s\n" % msg)
    sys.exit(2)


def read(path):
    with open(path, encoding="utf-8") as f:
        return f.read()


def git(*args):
    r = subprocess.run(["git", "-C", BASE] + list(args), capture_output=True, text=True)
    return r.stdout.strip()


# ---------------------------------------------------------------- preconditions

def check_prompts():
    """prompts/ (and grammar/lpd-today.md) against prompts/SHA256SUMS. Returns the list of files checked."""
    checked = []
    for line in read(os.path.join(BASE, "prompts", "SHA256SUMS")).splitlines():
        if not line.strip():
            continue
        digest, rel = line.split(None, 1)
        rel = rel.strip().lstrip("*")
        with open(os.path.join(BASE, rel), "rb") as f:
            got = hashlib.sha256(f.read()).hexdigest()
        if got != digest:
            die("%s does not match prompts/SHA256SUMS" % rel)
        checked.append(rel)
    return checked


def check_out_dir(out):
    out = os.path.realpath(out)
    roots = {os.path.realpath(git("rev-parse", "--show-toplevel"))}
    common = git("rev-parse", "--git-common-dir")
    if common:
        roots.add(os.path.realpath(os.path.dirname(os.path.realpath(os.path.join(BASE, common)))))
    for root in roots:
        if out == root or out.startswith(root + os.sep):
            die("--out %s is inside the repository %s; results stay outside" % (out, root))
    return out


# ---------------------------------------------------------------- Ollama

class Ollama(object):
    def __init__(self, host):
        h = host.split(":")[0]
        if h not in ("127.0.0.1", "localhost", "::1"):
            die("only a local Ollama is allowed (got %s)" % host)
        self.base = "http://%s" % host

    def _get(self, path):
        with urllib.request.urlopen(self.base + path, timeout=60) as r:
            return json.loads(r.read().decode("utf-8"))

    def version(self):
        return self._get("/api/version").get("version")

    def digest(self, model):
        for m in self._get("/api/tags").get("models", []):
            if m.get("name") == model or m.get("model") == model:
                return m.get("digest", "")
        return None

    def chat(self, model, messages):
        """The reply and why it stopped: Ollama's done_reason ("stop", "length"), or "timeout" with an empty reply
        when the call passes CALL_TIMEOUT_S (PROTOCOL §10, deviation 2: scored like any other reply)."""
        body = json.dumps({"model": model, "messages": messages, "stream": False,
                           "options": OPTIONS}).encode("utf-8")
        req = urllib.request.Request(self.base + "/api/chat", data=body, headers={"Content-Type": "application/json"})
        try:
            with urllib.request.urlopen(req, timeout=CALL_TIMEOUT_S) as r:
                d = json.loads(r.read().decode("utf-8"))
        except (TimeoutError, socket.timeout):
            return "", "timeout"
        except urllib.error.URLError as e:
            if isinstance(e.reason, (TimeoutError, socket.timeout)):
                return "", "timeout"
            raise
        return d["message"]["content"], d.get("done_reason")


# ---------------------------------------------------------------- conversations and scoring

EMPTY_DIAGNOSTIC = "the reply contains no script"
FENCE = re.compile(r"```[^\n]*\n(.*?)```", re.S)


def extract_script(reply):
    """The content of the first fenced code block; with no fence, the reply with surrounding whitespace removed."""
    m = FENCE.search(reply)
    return m.group(1) if m else reply.strip()


def fill(template, **kw):
    for k, v in kw.items():
        template = template.replace("{" + k + "}", v)
    return template


def load_module(name, path):
    import importlib.util
    spec = importlib.util.spec_from_file_location(name, path)
    mod = importlib.util.module_from_spec(spec)
    spec.loader.exec_module(mod)
    return mod


class Scorer(object):
    def __init__(self):
        self.structured = json.load(open(os.path.join(HERE, "items_structured.json"), encoding="utf-8"))
        self.tables = json.load(open(os.path.join(BASE, "references", "tables.json"), encoding="utf-8"))

    def harness(self, lang, item, script):
        d = dict(self.structured[item])
        d["script"] = script
        with tempfile.TemporaryDirectory() as tmp:
            p = os.path.join(tmp, "in.json")
            with open(p, "w", encoding="utf-8") as f:
                json.dump(d, f)
            if lang == "today":
                cmd = ["sh", os.path.join(HERE, "today", "run.sh"), p]
            else:
                cmd = [sys.executable, "-I", os.path.join(HERE, "lpd2", "lpd2.py"), p]
            r = subprocess.run(cmd, capture_output=True, text=True)
        lines = [x for x in r.stdout.strip().splitlines() if x.strip()]
        if r.returncode != 0 or not lines:
            return {"ok": False, "stage": "harness", "diagnostics": "harness failed: " + r.stderr[-500:]}
        return json.loads(lines[-1])

    def worst_diff(self, item, answer):
        """Largest cell difference to the reference table; None if the shapes differ."""
        t = self.tables[item]
        got = answer["rows"]
        if len(got) != len(t["rows"]):
            return None
        worst = 0.0
        for g, e in zip(got, t["rows"]):
            if g["parents"] != e["parents"]:
                return None
            for s in t["child_states"]:
                worst = max(worst, abs(g["dist"][s] - e["dist"][s]))
        return worst

    def score(self, lang, item, script):
        t0 = time.time()
        if not script.strip():
            # PROTOCOL §10, deviation 2: an empty reply fails to compile (today's compiler would accept it)
            return {"ok": False, "stage": "empty", "diagnostics": EMPTY_DIAGNOSTIC, "worst_cell_diff": None,
                    "equal_table": False, "wall_s": round(time.time() - t0, 3)}
        a = self.harness(lang, item, script)
        res = {"ok": bool(a.get("ok")), "stage": a.get("stage"), "diagnostics": a.get("diagnostics"),
               "worst_cell_diff": None, "equal_table": False, "wall_s": round(time.time() - t0, 3)}
        if res["ok"]:
            w = self.worst_diff(item, a)
            res["worst_cell_diff"] = w
            res["equal_table"] = w is not None and w <= TOL
        return res


def repair_messages(system, user, reply1, diagnostics, repair_template):
    return [{"role": "system", "content": system}, {"role": "user", "content": user},
            {"role": "assistant", "content": reply1},
            {"role": "user", "content": fill(repair_template, diagnostics=diagnostics or "")}]


def set_measures(out):
    """The m1/m2/m3 fields, from result_first and result_repair (None when there was no repair)."""
    r1, r2 = out["result_first"], out["result_repair"]
    final = r2 if r2 is not None else r1
    out["m1_compiled_first"] = r1["ok"]
    out["m2_compiled_after_repair"] = final["ok"]
    out["m3_equal_table_first"] = r1["equal_table"]
    out["m3_equal_table"] = final["equal_table"]
    out["worst_cell_diff"] = final["worst_cell_diff"]
    out["reply_chars_repair"] = None if out["reply_repair"] is None else len(out["reply_repair"])


def converse(ollama, model, system, user, scorer, lang, item, repair_template):
    out = {}
    messages = [{"role": "system", "content": system}, {"role": "user", "content": user}]
    t0 = time.time()
    reply1, out["stop_first"] = ollama.chat(model, messages)
    out["wall_s_first"] = round(time.time() - t0, 3)
    script1 = extract_script(reply1)
    r1 = scorer.score(lang, item, script1)
    out.update(reply_first=reply1, script_first=script1, result_first=r1, reply_repair=None,
               script_repair=None, result_repair=None, wall_s_repair=None)
    out.setdefault("stop_repair", None)
    if not r1["ok"]:
        messages = repair_messages(system, user, reply1, r1["diagnostics"], repair_template)
        t0 = time.time()
        reply2, out["stop_repair"] = ollama.chat(model, messages)
        out["wall_s_repair"] = round(time.time() - t0, 3)
        script2 = extract_script(reply2)
        out.update(reply_repair=reply2, script_repair=script2, result_repair=scorer.score(lang, item, script2))
    out["reply_chars_first"] = len(reply1)
    set_measures(out)
    return out


# ---------------------------------------------------------------- rescore

def same_verdict(a, b):
    return (a["ok"], a["stage"], a["diagnostics"], a["equal_table"]) == (b["ok"], b["stage"], b["diagnostics"], b["equal_table"])


def rescore_line(old, scorer, chat_repair):
    """Re-scores one stored line with the fixed code. chat_repair(old, diagnostics) -> (reply, stop, wall_s) makes
    the one repair call. Returns the new line (same keys and order as the old one, plus rescored, rescore_reason)."""
    lang, item = old["lang"], old["item"]
    new = dict(old)
    r1_old = old["result_first"]
    r1 = scorer.score(lang, item, old["script_first"])
    new["result_first"] = r1
    had_repair = old.get("result_repair") is not None
    # a first-try failure that was a harness crash got its repair turn on a Python traceback: ask again
    crash_diag = r1_old["stage"] == "harness" and not r1["ok"] and r1["diagnostics"] != r1_old["diagnostics"]
    if r1["ok"] != r1_old["ok"] or crash_diag:
        if r1["ok"]:
            reason = "first try now compiles (was: stage %s)" % r1_old["stage"]
            new.update(reply_repair=None, script_repair=None, result_repair=None, wall_s_repair=None,
                       stop_repair=None)
        else:
            reply2, stop, wall = chat_repair(old, r1["diagnostics"])
            script2 = extract_script(reply2)
            reason = "first try now fails at stage %s (was: %s); repair asked again with the new diagnostics" % (
                r1["stage"], "compiled" if r1_old["ok"] else "stage " + str(r1_old["stage"]))
            new.update(reply_repair=reply2, script_repair=script2, result_repair=scorer.score(lang, item, script2),
                       wall_s_repair=wall, stop_repair=stop)
        set_measures(new)
        new["rescored"], new["rescore_reason"] = True, reason
        return new
    if had_repair:
        r2 = scorer.score(lang, item, old["script_repair"])
        new["result_repair"] = r2
        set_measures(new)
        changed = not same_verdict(old["result_repair"], r2)
        new["rescored"] = changed
        new["rescore_reason"] = ("first-try verdict unchanged; repair verdict changed" if changed
                                 else "first-try and repair verdicts unchanged")
    else:
        set_measures(new)
        new["rescored"] = False
        new["rescore_reason"] = "first-try verdict unchanged"
    return new


def rescore_main(args, out_dir):
    in_dir = os.path.realpath(args.rescore)
    if in_dir == out_dir:
        die("--out must differ from --rescore IN_DIR (the input is never overwritten)")
    if not args.model or not args.digest:
        die("--rescore needs --model and --digest (a repair call may be needed)")
    in_results = os.path.join(in_dir, "results.jsonl")
    if not os.path.exists(in_results):
        die("%s does not exist" % in_results)
    results_path = os.path.join(out_dir, "results.jsonl")
    if os.path.exists(results_path):
        die("%s exists; --rescore writes a new directory" % results_path)
    check_prompts()
    old_lines = [json.loads(x) for x in read(in_results).splitlines() if x.strip()]
    old_run = json.load(open(os.path.join(in_dir, "run.json"), encoding="utf-8"))
    for r in old_lines:
        if r["model"] != args.model:
            die("results.jsonl holds a line of %s, not %s" % (r["model"], args.model))
    want = args.digest.lower().replace("sha256:", "")
    if not (old_run.get("digest", "").startswith(want) or want.startswith(old_run.get("digest", "x"))):
        die("digest of the run is %s, not %s" % (old_run.get("digest"), want))
    items = {i["id"]: i for i in json.load(open(os.path.join(BASE, "items", "descriptions.json"), encoding="utf-8"))}
    systems = {l: read(os.path.join(BASE, "prompts", "system_%s.md" % l)) for l in LANGS}
    user_template = read(os.path.join(BASE, "prompts", "user_template.md"))
    repair_template = read(os.path.join(BASE, "prompts", "repair_template.md"))
    scorer = Scorer()
    holder = {}

    def chat_repair(old, diagnostics):
        if "ollama" not in holder:
            o = Ollama(args.host)
            try:
                have = o.digest(args.model)
            except (urllib.error.URLError, OSError) as e:
                die("a repair call is needed but Ollama at %s is not reachable: %s" % (args.host, e))
            if have is None or not have.lower().replace("sha256:", "").startswith(want[:12]):
                die("digest of %s in Ollama is not %s" % (args.model, want))
            holder["ollama"], holder["version"] = o, o.version()
        it = items[old["item"]]
        user = fill(user_template, context=it["context"], description=it["description"])
        messages = repair_messages(systems[old["lang"]], user, old["reply_first"], diagnostics, repair_template)
        t0 = time.time()
        reply, stop = holder["ollama"].chat(args.model, messages)
        return reply, stop, round(time.time() - t0, 3)

    os.makedirs(out_dir, exist_ok=True)
    now = datetime.datetime.now(datetime.timezone.utc).isoformat()
    run = dict(old_run)
    run["rescore"] = {"note": "scripts re-scored with the fixed harness (empty-script rule, LPD 2 let-bound min/max "
                              "comparison, no tracebacks); repair turns redone only where the first-try verdict "
                              "changed", "from": in_dir, "at": now, "git_commit": git("rev-parse", "HEAD"),
                      "git_dirty": bool(git("status", "--porcelain", "--", "mcp/eval/r6-lpd-authoring")),
                      "options": OPTIONS, "call_timeout_s": CALL_TIMEOUT_S}
    with open(os.path.join(out_dir, "run.json"), "w", encoding="utf-8") as f:
        json.dump(run, f, indent=1)
    for old in old_lines:
        new = rescore_line(old, scorer, chat_repair)
        with open(results_path, "a", encoding="utf-8") as f:
            f.write(json.dumps(new) + "\n")
        print("%s %s rescored=%s %s" % (new["lang"], new["item"], new["rescored"], new["rescore_reason"]), flush=True)
    if "ollama" in holder:
        run["rescore"]["ollama_version"] = holder["version"]
        with open(os.path.join(out_dir, "run.json"), "w", encoding="utf-8") as f:
            json.dump(run, f, indent=1)
    return 0


# ---------------------------------------------------------------- main

def main(argv=None):
    ap = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    ap.add_argument("--model", required=True)
    ap.add_argument("--digest", required=True, help="the model's digest (sha256, a prefix is enough)")
    ap.add_argument("--rescore", metavar="IN_DIR", help="re-score IN_DIR/results.jsonl with the fixed code into "
                    "--out (a new directory); repair turns are redone only where the first-try verdict changed")
    ap.add_argument("--lang", choices=["today", "lpd2", "both"], default="both")
    ap.add_argument("--items", default="all", help="all, or r6-01,r6-02,...")
    ap.add_argument("--out", required=True, help="a directory outside the repository")
    ap.add_argument("--resume", action="store_true")
    ap.add_argument("--host", default="127.0.0.1:11434", help="Ollama host:port (local only)")
    args = ap.parse_args(argv)

    out_dir = check_out_dir(args.out)
    if args.rescore:
        return rescore_main(args, out_dir)
    checked = check_prompts()
    ollama = Ollama(args.host)
    try:
        version = ollama.version()
        digest = ollama.digest(args.model)
    except (urllib.error.URLError, OSError) as e:
        die("cannot reach Ollama at %s: %s" % (args.host, e))
    if digest is None:
        die("model %s is not in /api/tags" % args.model)
    want = args.digest.lower().replace("sha256:", "")
    have = digest.lower().replace("sha256:", "")
    if not want or not (have.startswith(want) or want.startswith(have)):
        die("digest of %s is %s, not %s" % (args.model, have, want))

    items = json.load(open(os.path.join(BASE, "items", "descriptions.json"), encoding="utf-8"))
    items = sorted(items, key=lambda i: i["id"])
    if args.items != "all":
        ids = [x.strip() for x in args.items.split(",") if x.strip()]
        known = {i["id"] for i in items}
        bad = [x for x in ids if x not in known]
        if bad:
            die("unknown item(s): %s" % ", ".join(bad))
        items = [i for i in items if i["id"] in ids]
    langs = LANGS if args.lang == "both" else (args.lang,)

    os.makedirs(out_dir, exist_ok=True)
    results_path = os.path.join(out_dir, "results.jsonl")
    run_path = os.path.join(out_dir, "run.json")
    done = set()
    if os.path.exists(results_path):
        if not args.resume:
            die("%s exists; use --resume to continue it, or another --out" % results_path)
        for line in read(results_path).splitlines():
            if line.strip():
                r = json.loads(line)
                if r["model"] == args.model and r["digest"] != have:
                    die("results.jsonl holds lines of %s with another digest" % args.model)
                done.add((r["model"], r["lang"], r["item"]))

    now = lambda: datetime.datetime.now(datetime.timezone.utc).isoformat()
    run = {"model": args.model, "digest": have, "ollama_version": version,
           "git_commit": git("rev-parse", "HEAD"),
           "git_dirty": bool(git("status", "--porcelain", "--", "mcp/eval/r6-lpd-authoring")),
           "prompts_sha256sums_ok": True, "prompts_checked": checked,
           "options": OPTIONS, "call_timeout_s": CALL_TIMEOUT_S, "tolerance": TOL, "langs": list(langs),
           "items": [i["id"] for i in items], "started": now(), "ended": None, "resumed_at": []}
    if os.path.exists(run_path):
        old = json.load(open(run_path, encoding="utf-8"))
        if old.get("model") != args.model or old.get("digest") != have:
            die("run.json belongs to another model or digest")
        old["resumed_at"] = old.get("resumed_at", []) + [run["started"]]
        old["ended"] = None
        run = old
    with open(run_path, "w", encoding="utf-8") as f:
        json.dump(run, f, indent=1)

    systems = {l: read(os.path.join(BASE, "prompts", "system_%s.md" % l)) for l in LANGS}
    user_template = read(os.path.join(BASE, "prompts", "user_template.md"))
    repair_template = read(os.path.join(BASE, "prompts", "repair_template.md"))
    tables = json.load(open(os.path.join(BASE, "references", "tables.json"), encoding="utf-8"))
    scorer = Scorer()

    for lang in langs:
        for it in items:
            if (args.model, lang, it["id"]) in done:
                continue
            user = fill(user_template, context=it["context"], description=it["description"])
            t0 = time.time()
            rec = {"model": args.model, "digest": have, "lang": lang, "item": it["id"],
                   "expressible_today": tables[it["id"]]["expressible_today"]}
            try:
                rec.update(converse(ollama, args.model, systems[lang], user, scorer, lang, it["id"], repair_template))
            except (urllib.error.URLError, OSError, KeyError, ValueError) as e:
                die("model call failed on %s %s: %s (rerun with --resume)" % (lang, it["id"], e))
            rec["wall_s_total"] = round(time.time() - t0, 3)
            with open(results_path, "a", encoding="utf-8") as f:
                f.write(json.dumps(rec) + "\n")
            print("%s %s m1=%s m2=%s m3=%s" % (lang, it["id"], rec["m1_compiled_first"],
                                              rec["m2_compiled_after_repair"], rec["m3_equal_table"]), flush=True)
    run["ended"] = now()
    with open(run_path, "w", encoding="utf-8") as f:
        json.dump(run, f, indent=1)
    return 0


if __name__ == "__main__":
    sys.exit(main())
