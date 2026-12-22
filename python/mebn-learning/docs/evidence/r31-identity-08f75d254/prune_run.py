"""R31 identity run: every query of the h9dir, hub then direct, one JVM each under heavyrun; resumable; stops at the first 'different'."""
import json, os, sys, subprocess
from pathlib import Path
sys.path.insert(0, os.path.expanduser("~/Developer/unbbayes/git/wt-r31/python/mebn-learning/src"))
from mebn_learning import h9_run as H

h9dir, out, heavyrun, cp = Path(sys.argv[1]), Path(sys.argv[2]), Path(sys.argv[3]), Path(sys.argv[4]).read_text().strip()
bound = int(sys.argv[5]) if len(sys.argv) > 5 else 120
only = sys.argv[6].split(",") if len(sys.argv) > 6 else None
out.mkdir(parents=True, exist_ok=True)
log = out / "prune-identity.jsonl"
done = {(json.loads(l)["key"], json.loads(l)["form"]) for l in log.read_text().splitlines()} if log.exists() else set()
OLD = "unbbayes.util.dseparation.impl.old.OldMSeparationUtilityIncludingSeparators"
for theory, case, q in H.list_queries(h9dir, only):
    key = f"{theory}:{case}:{q}"
    for form in ("hub", "direct"):
        if (key, form) in done:
            continue
        jvm = ["java", "-Djava.awt.headless=true", "-Dapple.awt.UIElement=true", "-Xmx8g", f"-Dh9.oldpruner={OLD}", "-cp", cp,
               "unbbayes.learning.mebn.H9Query", "--prune", form, str(h9dir), theory, case, str(q), str(bound)]
        code, so, se, rss = H.run_measured(H.heavyrun_command(heavyrun, f"{key} {form} prune", jvm, 20.0, 600))
        rec = None
        for ln in (so + "\n" + se).splitlines():
            i = ln.find("H9P {")
            if i >= 0:
                rec = json.loads(ln[i + 4:])
        total, one = H.parse_heavyrun(se)
        if rec is None:
            rec = {"key": key, "form": form, "status": "no_record", "exit": code, "error": [x for x in se.splitlines() if x.strip()][-1:]}
        rec["peak_footprint_gb"] = total
        rec["peak_rss_gb"] = round(rss / 2**30, 2)
        with log.open("a") as f:
            f.write(json.dumps(rec) + "\n")
        print(key, form, rec.get("status"), flush=True)
        if rec["status"] == "different":
            print("STOP: different pruned set at", key, form, flush=True)
            sys.exit(3)
        if rec["status"] in ("no_record",) and code in (75, 77):
            print("heavyrun refused:", code, flush=True)
            sys.exit(code)
print("ALL DONE", flush=True)
