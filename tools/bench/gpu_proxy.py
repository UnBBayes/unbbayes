"""GPU (and vectorised CPU) proxies for UnBBayes inference kernels (issue #807).

Not production code. It runs the same arithmetic as UnBBayes' junction tree and likelihood
weighting on NumPy (CPU), PyTorch CPU and PyTorch MPS (the Apple GPU), so that we can see where a
GPU would pay before writing any Java GPU code. Inputs are JSON files written by
``InferenceBench export`` (structure, calibrated clique tables, CPTs, evidence cases and the
marginals UnBBayes computed for the first cases, used as the correctness check).

Run (from the repository root):

    uv run --with torch==2.15.0 --with numpy==2.5.5 python tools/bench/gpu_proxy.py kernel  --csv OUT.csv
    uv run --with torch==2.15.0 --with numpy==2.5.5 python tools/bench/gpu_proxy.py jt  FILE.json --csv OUT.csv
    uv run --with torch==2.15.0 --with numpy==2.5.5 python tools/bench/gpu_proxy.py lw  FILE.json --csv OUT.csv

The results in docs/research/performance/data/ were taken with torch 2.15.0 and numpy 2.5.5.
``--threads N`` sets PyTorch's CPU thread count (torch.set_num_threads); it is printed.
"""

import argparse
import json
import platform
import statistics
import sys
import time

import numpy as np
import torch

MPS = torch.device("mps") if torch.backends.mps.is_available() else None
CPU = torch.device("cpu")


def sync(dev):
    if dev is not None and dev.type == "mps":
        torch.mps.synchronize()


def timeit(fn, dev=None, reps=7, min_warm=3, min_sample_s=0.02):
    """Median/min/max seconds per call after warm-up; short calls are repeated inside a sample."""
    t0 = time.perf_counter()
    n = 0
    while n < min_warm or (time.perf_counter() - t0 < 0.5 and n < 1000):
        fn(); sync(dev); n += 1
    one = (time.perf_counter() - t0) / n
    inner = max(1, int(min_sample_s / max(one, 1e-9)))
    xs = []
    for _ in range(reps):
        a = time.perf_counter()
        for _ in range(inner):
            fn()
        sync(dev)
        xs.append((time.perf_counter() - a) / inner)
    xs.sort()
    return statistics.median(xs), xs[0], xs[-1]


class Csv:
    def __init__(self, path):
        self.path = path
        if path:
            with open(path, "a") as f:
                pass

    def row(self, *cols):
        line = ",".join(str(c) for c in cols)
        print(line, flush=True)
        if self.path:
            with open(self.path, "a") as f:
                f.write(line + "\n")


# --------------------------------------------------------------------------- index maps

def index_map(frm, to, card):
    """For each cell of a table over vars ``frm`` (first variable fastest), the cell of the table over ``to``."""
    size = int(np.prod([card[v] for v in frm])) if frm else 1
    idx = np.arange(size, dtype=np.int64)
    out = np.zeros(size, dtype=np.int64)
    stride = 1
    to_stride = {}
    s = 1
    for v in to:
        to_stride[v] = s
        s *= card[v]
    for v in frm:
        coord = (idx // stride) % card[v]
        if v in to_stride:
            out += coord * to_stride[v]
        stride *= card[v]
    return out


# --------------------------------------------------------------------------- 1. kernel microbenchmark

def cmd_kernel(args):
    """One Hugin absorb on a batch: marginalise a clique table onto a separator (scatter-add through
    an index map), divide by the old separator, multiply the ratio into the neighbour clique
    (gather). Table sizes and batch sizes vary; GPU timed with and without host<->device copies."""
    out = Csv(args.csv)
    rng = np.random.default_rng(1)
    for T in [10**3, 10**4, 10**5, 10**6, 10**7]:
        # clique of binary variables; separator keeps every other variable (S ~ sqrt(T))
        nv = int(round(np.log2(T)))
        card = [2] * nv
        frm = list(range(nv))
        to = list(range(0, nv, 2))
        T2 = 2 ** nv
        m = index_map(frm, to, card)
        S = int(m.max()) + 1
        for B in [1, 16, 256, 4096]:
            if B * T2 > 2.0e8:
                continue
            clique = rng.random((B, T2), dtype=np.float32)
            neigh = rng.random((B, T2), dtype=np.float32)
            old = rng.random((B, S), dtype=np.float32) + 0.1

            def np_absorb():
                ns = np.zeros((B, S), dtype=np.float32)
                for b in range(B):
                    ns[b] = np.bincount(m, weights=clique[b], minlength=S)
                r = np.where(old != 0, ns / old, 0)
                return neigh * r[:, m]

            if B * T2 <= 2e7:
                med, lo, hi = timeit(np_absorb, None, reps=5)
                out.row("kernel-absorb", "numpy", T2, B, f"{med*1e3:.4f}", f"{lo*1e3:.4f}", f"{hi*1e3:.4f}", f"{med*1e9/(B*T2):.4f}", "ns/cell")
            for dev, label in [(CPU, "torch-cpu"), (MPS, "torch-mps")]:
                if dev is None:
                    continue
                c = torch.from_numpy(clique).to(dev)
                nb = torch.from_numpy(neigh).to(dev)
                o = torch.from_numpy(old).to(dev)
                mm = torch.from_numpy(m).to(dev)

                def t_absorb(c=c, nb=nb, o=o, mm=mm, dev=dev):
                    ns = torch.zeros((B, S), dtype=torch.float32, device=dev).index_add_(1, mm, c)
                    r = torch.where(o != 0, ns / o, torch.zeros_like(ns))
                    return nb * r[:, mm]

                med, lo, hi = timeit(t_absorb, dev, reps=5)
                out.row("kernel-absorb", label, T2, B, f"{med*1e3:.4f}", f"{lo*1e3:.4f}", f"{hi*1e3:.4f}", f"{med*1e9/(B*T2):.4f}", "ns/cell")
                if dev is MPS:
                    def t_absorb_copy():
                        c2 = torch.from_numpy(clique).to(dev)
                        n2 = torch.from_numpy(neigh).to(dev)
                        res = t_absorb(c=c2, nb=n2)
                        return res.cpu()
                    med, lo, hi = timeit(t_absorb_copy, dev, reps=5)
                    out.row("kernel-absorb", "torch-mps+copy", T2, B, f"{med*1e3:.4f}", f"{lo*1e3:.4f}", f"{hi*1e3:.4f}", f"{med*1e9/(B*T2):.4f}", "ns/cell")


# --------------------------------------------------------------------------- 2. batched junction tree

class BatchedJT:
    def __init__(self, model, dev):
        self.dev = dev
        card = model["cards"]
        self.card = card
        cl = model["cliques"]
        self.nc = len(cl)
        self.order = model["order"]
        self.parent = [c["parent"] for c in cl]
        self.init = [torch.tensor(c["values"], dtype=torch.float32, device=dev) for c in cl]
        self.sep_init = [torch.tensor(c["sepValues"], dtype=torch.float32, device=dev) if c["parent"] >= 0 else None for c in cl]
        self.map_self = [None] * self.nc
        self.map_par = [None] * self.nc
        self.sep_size = [0] * self.nc
        for d, c in enumerate(cl):
            if c["parent"] >= 0:
                self.map_self[d] = torch.from_numpy(index_map(c["vars"], c["sepVars"], card)).to(dev)
                self.map_par[d] = torch.from_numpy(index_map(cl[c["parent"]]["vars"], c["sepVars"], card)).to(dev)
                self.sep_size[d] = len(c["sepValues"])
        n = len(card)
        self.home = []
        self.home_map = []
        for i in range(n):
            best = min((c for c in range(self.nc) if i in cl[c]["vars"]), key=lambda c: len(cl[c]["values"]))
            self.home.append(best)
            self.home_map.append(torch.from_numpy(index_map(cl[best]["vars"], [i], card)).to(dev))

    def prepare(self, cases):
        """Evidence as one likelihood matrix [B, card] per observed node, built with array operations
        (no per-case Python loop) and moved to the device. Timed separately from propagation."""
        arr = np.asarray(cases, dtype=np.int64)          # [B, 2k]
        B = arr.shape[0]
        nodes, states = arr[:, 0::2], arr[:, 1::2]
        out = []
        for node in np.unique(nodes):
            rows, cols = np.nonzero(nodes == node)
            L = np.ones((B, self.card[node]), dtype=np.float32)
            L[rows] = 0
            L[rows, states[rows, cols]] = 1
            out.append((int(node), torch.from_numpy(L).to(self.dev)))
        return B, out

    def run(self, cases, marginals=True, prepared=None):
        """cases: list of [node, state, node, state, ...]; returns list over nodes of [B, card] tensors."""
        B, ev = prepared if prepared is not None else self.prepare(cases)
        dev = self.dev
        tab = [t.unsqueeze(0).expand(B, -1) for t in self.init]
        sep = [s.unsqueeze(0).expand(B, -1) if s is not None else None for s in self.sep_init]
        for node, L in ev:
            h = self.home[node]
            tab[h] = tab[h] * L[:, self.home_map[node]]
        for k in range(self.nc - 1, -1, -1):          # collect
            d = self.order[k]
            p = self.parent[d]
            if p < 0:
                continue
            tab[d] = tab[d] / tab[d].sum(1, keepdim=True).clamp_min(1e-30)
            ns = torch.zeros((B, self.sep_size[d]), dtype=torch.float32, device=dev).index_add_(1, self.map_self[d], tab[d])
            r = torch.where(sep[d] != 0, ns / sep[d], torch.zeros_like(ns))
            sep[d] = ns
            tab[p] = tab[p] * r[:, self.map_par[d]]
        for k in range(self.nc):
            d = self.order[k]
            if self.parent[d] < 0:
                tab[d] = tab[d] / tab[d].sum(1, keepdim=True).clamp_min(1e-30)
        for k in range(self.nc):                     # distribute
            d = self.order[k]
            p = self.parent[d]
            if p < 0:
                continue
            ns = torch.zeros((B, self.sep_size[d]), dtype=torch.float32, device=dev).index_add_(1, self.map_par[d], tab[p])
            r = torch.where(sep[d] != 0, ns / sep[d], torch.zeros_like(ns))
            sep[d] = ns
            tab[d] = tab[d] * r[:, self.map_self[d]]
        if not marginals:
            return tab
        out = []
        for i in range(len(self.card)):
            t = tab[self.home[i]]
            m = torch.zeros((B, self.card[i]), dtype=torch.float32, device=dev).index_add_(1, self.home_map[i], t)
            out.append(m / m.sum(1, keepdim=True))
        return out


def cmd_jt(args):
    out = Csv(args.csv)
    model = json.load(open(args.file))
    name = model["name"]
    cases = model["cases"]
    total_cells = sum(len(c["values"]) for c in model["cliques"])
    for dev, label in [(CPU, "torch-cpu"), (MPS, "torch-mps")]:
        if dev is None or label not in args.devices:
            continue
        jt = BatchedJT(model, dev)
        # correctness against the marginals UnBBayes printed
        exp = model["expected"]
        got = jt.run(cases[: len(exp)])
        worst = 0.0
        for b in range(len(exp)):
            for i in range(len(model["cards"])):
                worst = max(worst, float(np.max(np.abs(got[i][b].cpu().numpy() - np.array(exp[b][i])))))
        print(f"# {name} {label} batched JT vs UnBBayes on {len(exp)} cases: max |diff| = {worst:.3g}", flush=True)
        for B in args.batches:
            if B * total_cells > args.max_cells or (dev is CPU and B > args.cpu_max_batch):
                continue
            # cases beyond the exported ones repeat them (each case is still computed independently)
            batch = [cases[i % len(cases)] for i in range(B)]
            try:
                setup = timeit(lambda: jt.prepare(batch), dev, reps=5, min_warm=1)
                prepared = jt.prepare(batch)

                def f():
                    res = jt.run(batch, prepared=prepared)
                    torch.cat(res, dim=1).cpu()      # every marginal of every case back on the host
                    return res

                med, lo, hi = timeit(f, dev, reps=5, min_warm=2)
            except RuntimeError as e:              # device out of memory
                print(f"# {name} {label} B={B}: stopped: {str(e).splitlines()[0][:120]}", flush=True)
                break
            out.row(name, f"jt-batched-{label}", f"B={B}", 5, f"{med*1e3:.4f}", f"{lo*1e3:.4f}", f"{hi*1e3:.4f}", f"{med*1e6/B:.4f}", "us/case")
            out.row(name, f"jt-evidence-setup-{label}", f"B={B}", 5, f"{setup[0]*1e3:.4f}", f"{setup[1]*1e3:.4f}", f"{setup[2]*1e3:.4f}", f"{setup[0]*1e6/B:.4f}", "us/case")


# --------------------------------------------------------------------------- 3. batched likelihood weighting

def cmd_lw(args):
    out = Csv(args.csv)
    model = json.load(open(args.file))
    name = model["name"]
    card = model["cards"]
    topo = model["topo"]
    cpts = model["cpts"]
    case = model["cases"][0][:4]    # two findings, as in the Java LW benchmark
    ev = {case[k]: case[k + 1] for k in range(0, len(case), 2)}

    def make(dev, lib):
        tabs, strides = [], []
        for i in range(len(card)):
            vars_ = cpts[i]["vars"]
            st, s = [], 1
            for v in vars_:
                st.append(s)
                s *= card[v]
            strides.append(list(zip(vars_[1:], st[1:])))
            vals = np.array(cpts[i]["values"], dtype=np.float32).reshape(-1, card[i])   # rows = parent configs
            cum = np.cumsum(vals, axis=1)
            tabs.append((torch.from_numpy(vals).to(dev), torch.from_numpy(cum).to(dev)) if lib == "torch" else (vals, cum))
        return tabs, strides

    for lib, dev, label in [("numpy", None, "numpy"), ("torch", CPU, "torch-cpu"), ("torch", MPS, "torch-mps")]:
        if lib == "torch" and dev is None:
            continue
        tabs, strides = make(dev, lib)

        def lw(n, seed=0):
            if lib == "numpy":
                rng = np.random.default_rng(seed)
                st = np.zeros((len(card), n), dtype=np.int64)
                w = np.ones(n, dtype=np.float32)
                for i in topo:
                    base = np.zeros(n, dtype=np.int64)
                    for v, s in strides[i]:
                        base += st[v] * (s // card[i])
                    vals, cum = tabs[i]
                    if i in ev:
                        st[i] = ev[i]
                        w *= vals[base, ev[i]]
                    else:
                        u = rng.random(n, dtype=np.float32)
                        st[i] = np.minimum((cum[base] < u[:, None]).sum(1), card[i] - 1)
                return st, w
            g = torch.Generator(device=dev).manual_seed(seed)
            st = torch.zeros((len(card), n), dtype=torch.int64, device=dev)
            w = torch.ones(n, dtype=torch.float32, device=dev)
            for i in topo:
                base = torch.zeros(n, dtype=torch.int64, device=dev)
                for v, s in strides[i]:
                    base += st[v] * (s // card[i])
                vals, cum = tabs[i]
                if i in ev:
                    st[i] = ev[i]
                    w *= vals[base, ev[i]]
                else:
                    u = torch.rand(n, device=dev, generator=g)
                    st[i] = torch.clamp((cum[base] < u[:, None]).sum(1), max=card[i] - 1)
            return st, w

        # correctness: weighted marginals vs exact (UnBBayes) marginals for this evidence
        st, w = lw(200_000, 1)
        if lib == "torch":
            st, w = st.cpu().numpy(), w.cpu().numpy()
        exp = model["expectedLW"] if "expectedLW" in model else None
        if exp is not None:
            worst = 0.0
            for i in range(len(card)):
                est = np.bincount(st[i], weights=w, minlength=card[i]) / w.sum()
                worst = max(worst, float(np.max(np.abs(est - np.array(exp[i])))))
            print(f"# {name} {label} LW 2e5 samples max |estimate - exact| = {worst:.4f}", flush=True)
        for n in [10**4, 10**5, 10**6, 10**7]:
            def f(n=n):
                s, ww = lw(n)
                if lib == "torch":
                    # weighted counts for every node, brought back to the host
                    tot = [torch.zeros(card[i], device=dev).index_add_(0, s[i], ww) for i in range(len(card))]
                    torch.cat(tot).cpu()
                return s
            med, lo, hi = timeit(f, dev, reps=5, min_warm=1, min_sample_s=0.0)
            out.row(name, f"lw-vectorised-{label}", f"n={n}", 5, f"{med*1e3:.4f}", f"{lo*1e3:.4f}", f"{hi*1e3:.4f}", f"{med*1e6/n:.5f}", "us/sample")


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("cmd", choices=["kernel", "jt", "lw"])
    ap.add_argument("file", nargs="?")
    ap.add_argument("--csv")
    ap.add_argument("--max-cells", type=float, default=3e8)
    ap.add_argument("--batches", type=lambda x: [int(v) for v in x.split(",")],
                    default=[1, 16, 64, 256, 1024, 4096, 16384, 65536])
    ap.add_argument("--devices", default="torch-cpu,torch-mps")
    ap.add_argument("--cpu-max-batch", type=int, default=4096)
    ap.add_argument("--threads", type=int, default=0, help="PyTorch CPU threads (0 = PyTorch default)")
    args = ap.parse_args()
    if args.threads:
        torch.set_num_threads(args.threads)
    print(f"# python {platform.python_version()} torch {torch.__version__} numpy {np.__version__} mps={MPS is not None} "
          f"torch_cpu_threads={torch.get_num_threads()} {platform.platform()}", flush=True)
    {"kernel": cmd_kernel, "jt": cmd_jt, "lw": cmd_lw}[args.cmd](args)


if __name__ == "__main__":
    main()
