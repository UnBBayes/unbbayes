"""Temporary (#3978): how far apart the learned probabilities are by number of threads, before and after the repair."""
import json, os, platform, subprocess, sys, tempfile, time
import numpy as np
V = ("OMP_NUM_THREADS", "OPENBLAS_NUM_THREADS", "MKL_NUM_THREADS", "VECLIB_MAXIMUM_THREADS")
CASES = [("random", 9000, k) for k in (3, 20, 41, 100)] + [("random", 1000000, k) for k in (41, 100)]
CASES += [("ties", 0, k) for k in (10, 20, 30, 40, 60)]

def family(core, kind, n, k, seed):
    g = np.random.default_rng([seed, n, k])
    if kind == "random":
        m = g.random((n, k)) < 0.05
        return core.FamilyScores("c", [], None, [], g.normal(size=n), m, np.ones(k), np.zeros(n, int), [None]), g.normal(size=k)
    # real lists of sets, up to 3 parents; each second link is a copy of the one before: sets with the same score
    sets, m, gate = core.every_set([[2 * i, 2 * i + 1] for i in range(k)], 1, 3)
    pair = m.reshape(len(m), k // 2, 2).sum(axis=2)
    code = pair @ (3 ** np.arange(k // 2, dtype=object)) if k <= 10 else None
    r = g.integers(1, 2**31, size=k // 2)
    key = (pair * r).sum(axis=1)
    _, same = np.unique(key, return_inverse=True)
    logml = (g.normal(size=same.max() + 1) * 2)[same]
    return core.FamilyScores("c", [], sets, [], logml, m, np.full(k, 2), gate, [None]), np.full(k, np.log(1 / k))

if len(sys.argv) > 1:
    from mebn_learning import _oldcore, core
    ms = {}
    for name, mod in (("before", _oldcore), ("after", core)):
        for kind, n, k in CASES:
            for seed in range(20 if kind == "ties" and k <= 30 else 3):
                fs, logit = family(core, kind, n, k, seed)
                t = []
                for _ in range(3):
                    s = time.perf_counter(); w, pip, e = mod.posterior(fs, logit); t.append(time.perf_counter() - s)
                key = f"{name}/{kind}-{len(w)}-{k}"
                ms[key] = round(1000 * min(t), 2)
                np.savez(f"{sys.argv[1]}~{key.replace('/', '~')}~{seed}.npz", w=w, pip=pip, e=e, best=np.argmax(w))
    print(json.dumps(ms)); sys.exit()
print(platform.machine(), platform.platform(), "cores", os.cpu_count(), "numpy", np.__version__)
print("blas:", np.show_config(mode="dicts")["Build Dependencies"]["blas"]["name"])
d, T, NS = tempfile.mkdtemp(), {}, ("1", "1b", "2", "4", "free")
for n in NS:
    env = {a: b for a, b in os.environ.items() if a not in V}
    if n != "free": env.update(dict.fromkeys(V, n[0]))
    T[n] = json.loads(subprocess.run([sys.executable, __file__, f"{d}/{n}"], env=env, stdout=-1, check=True).stdout)
import glob
for key in T["1"]:
    files = sorted(glob.glob(f"{d}/1~{key.replace('/', '~')}~*.npz"))
    print(f"\n{key}  ms by threads {[(n, T[n][key]) for n in NS]}")
    for n in NS[1:]:
        dw = dp = de = 0.0; other = flips = 0
        for f in files:
            a, b = np.load(f), np.load(f.replace("/1~", f"/{n}~"))
            dw, dp, de = max(dw, np.abs(a["w"] - b["w"]).max()), max(dp, np.abs(a["pip"] - b["pip"]).max()), max(de, abs(a["e"] - b["e"]))
            other += not all((a[q] == b[q]).all() for q in ("w", "pip", "e")); flips += int(a["best"] != b["best"])
        print(f"  1 thread against {n}: {other} of {len(files)} differ; largest difference: set {dw:.2g}, link {dp:.2g}, evidence {de:.2g}; another best set in {flips}")
