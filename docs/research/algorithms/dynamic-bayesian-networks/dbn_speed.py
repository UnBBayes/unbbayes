"""Reference numbers for the DBN Research Corner note (UnBBayes #289).

The vehicle-speed model of docs/wiki/dynamic-recursive-models-in-unbbayes-mebn.md, with one
observation per slice, as a two-slice template (2TBN):

    Speed(t-1) -> Speed(t) -> Radar(t)

It prints filtering, smoothing and prediction by the forward-backward recursions, checks them
against brute-force enumeration of the unrolled network, and then compares likelihood weighting
on the unrolled network with a particle filter (sequential importance resampling) as the
sequence grows. Standard library only; run with `python3 dbn_speed.py` (or `uv run dbn_speed.py`).
"""
import itertools
import math
import random

S = ["Static", "Low", "Mid", "High"]
R = ["Slow", "Fast"]

# P(Speed_0): the "else" branch of the wiki's LPD script (no previous step).
prior = [0.25, 0.25, 0.25, 0.25]
# P(Speed_t | Speed_{t-1}): rows = previous state, from the wiki's LPD script.
trans = [
    [0.9, 0.1, 0.0, 0.0],  # Static
    [0.1, 0.8, 0.1, 0.0],  # Low
    [0.0, 0.1, 0.8, 0.1],  # Mid
    [0.0, 0.0, 0.1, 0.9],  # High
]
# P(Radar_t = Fast | Speed_t); added for this note (the wiki model has no observation).
p_fast = [0.05, 0.2, 0.7, 0.9]


def obs(s, r):
    return p_fast[s] if r == 1 else 1.0 - p_fast[s]


def normalise(v):
    z = sum(v)
    return [x / z for x in v], z


def forward(evidence):
    """Filtering: alpha_t(s) = P(S_t = s | r_0..t). Returns the alphas and log P(r_0..T)."""
    alphas, loglik = [], 0.0
    belief = prior[:]
    for t, r in enumerate(evidence):
        if t > 0:  # predict: push the belief through the transition
            belief = [sum(belief[i] * trans[i][j] for i in range(4)) for j in range(4)]
        belief, z = normalise([belief[s] * obs(s, r) for s in range(4)])  # update
        loglik += math.log(z)
        alphas.append(belief)
    return alphas, loglik


def backward(evidence):
    """beta_t(s) = P(r_{t+1..T} | S_t = s), unnormalised."""
    T = len(evidence)
    betas = [[1.0] * 4 for _ in range(T)]
    for t in range(T - 2, -1, -1):
        r = evidence[t + 1]
        betas[t] = [sum(trans[i][j] * obs(j, r) * betas[t + 1][j] for j in range(4)) for i in range(4)]
    return betas


def smooth(evidence):
    alphas, _ = forward(evidence)
    betas = backward(evidence)
    return [normalise([a * b for a, b in zip(alphas[t], betas[t])])[0] for t in range(len(evidence))]


def predict(evidence, k):
    belief = forward(evidence)[0][-1]
    for _ in range(k):
        belief = [sum(belief[i] * trans[i][j] for i in range(4)) for j in range(4)]
    return belief


def enumerate_unrolled(evidence, horizon=0):
    """Brute force on the unrolled network: sum the joint over every speed sequence."""
    T = len(evidence) + horizon
    marg = [[0.0] * 4 for _ in range(T)]
    total = 0.0
    for seq in itertools.product(range(4), repeat=T):
        p = prior[seq[0]]
        for t in range(1, T):
            p *= trans[seq[t - 1]][seq[t]]
        for t, r in enumerate(evidence):
            p *= obs(seq[t], r)
        total += p
        for t in range(T):
            marg[t][seq[t]] += p
    return [[x / total for x in m] for m in marg], total


def sample(dist, rng):
    u, acc = rng.random(), 0.0
    for i, p in enumerate(dist):
        acc += p
        if u < acc:
            return i
    return len(dist) - 1


def likelihood_weighting(evidence, n, rng):
    """LW on the unrolled network: sample every Speed, weight by every Radar finding."""
    states, weights = [], []
    for _ in range(n):
        s, w = sample(prior, rng), 1.0
        w *= obs(s, evidence[0])
        for r in evidence[1:]:
            s = sample(trans[s], rng)
            w *= obs(s, r)
        states.append(s)
        weights.append(w)
    return states, weights


def particle_filter(evidence, n, rng):
    """Sequential importance resampling: propagate, weight, resample at every step."""
    parts = [sample(prior, rng) for _ in range(n)]
    ess_min = float(n)
    for t, r in enumerate(evidence):
        if t > 0:
            parts = [sample(trans[s], rng) for s in parts]
        w = [obs(s, r) for s in parts]
        ess_min = min(ess_min, ess(w))
        if t == len(evidence) - 1:
            return parts, w, ess_min  # estimate from the weighted particles, before resampling
        z = sum(w)
        parts = rng.choices(parts, weights=[x / z for x in w], k=n)


def ess(w):
    s = sum(w)
    return s * s / sum(x * x for x in w) if s > 0 else 0.0


def estimate(states, weights):
    m = [0.0] * 4
    for s, w in zip(states, weights):
        m[s] += w
    return normalise(m)[0]


def l1(p, q):
    return sum(abs(a - b) for a, b in zip(p, q))


def fmt(v):
    return "[" + ", ".join(f"{x:.4f}" for x in v) + "]"


if __name__ == "__main__":
    ev = [1, 1, 0]  # Radar: Fast, Fast, Slow
    print("States:", S, " evidence:", [R[r] for r in ev])
    alphas, ll = forward(ev)
    for t, a in enumerate(alphas):
        print(f"filter  P(S{t} | r0..{t}) = {fmt(a)}")
    for t, b in enumerate(smooth(ev)):
        print(f"smooth  P(S{t} | r0..2)  = {fmt(b)}")
    for k in (1, 2):
        print(f"predict P(S{2 + k} | r0..2)  = {fmt(predict(ev, k))}")
    print(f"log P(r0..2) = {ll:.6f}")
    marg, total = enumerate_unrolled(ev, horizon=2)
    err = max(max(abs(a - b) for a, b in zip(marg[t], s)) for t, s in enumerate(smooth(ev)))
    err = max(err, max(abs(a - b) for a, b in zip(marg[3], predict(ev, 1))),
              max(abs(a - b) for a, b in zip(marg[4], predict(ev, 2))))
    print(f"enumeration of the unrolled net: P(e) = {total:.6f}, max |diff| = {err:.1e}")

    print("\nLikelihood weighting on the unrolled net vs particle filter, N = 1000;")
    print("10 observation sequences per T, 10 sampler seeds each (100 runs); mean (sd) over runs")
    print(" T   LW ESS          LW L1 err        PF min ESS      PF L1 err")

    def mean_sd(xs):
        m = sum(xs) / len(xs)
        return m, (sum((x - m) ** 2 for x in xs) / (len(xs) - 1)) ** 0.5

    for T in (3, 10, 30, 100):
        lw_ess, lw_err, pf_ess, pf_err = [], [], [], []
        for k in range(10):
            gen = random.Random(1000 * T + k)  # a sequence drawn from the model itself
            s, seq = sample(prior, gen), []
            for t in range(T):
                if t > 0:
                    s = sample(trans[s], gen)
                seq.append(1 if gen.random() < p_fast[s] else 0)
            exact = forward(seq)[0][-1]
            for seed in range(10):
                rng = random.Random(10 * k + seed)
                st, w = likelihood_weighting(seq, 1000, rng)
                lw_ess.append(ess(w))
                lw_err.append(l1(estimate(st, w), exact))
                parts, pw, e = particle_filter(seq, 1000, rng)
                pf_ess.append(e)  # the smallest ESS over the run's steps
                pf_err.append(l1(estimate(parts, pw), exact))
        cells = [mean_sd(x) for x in (lw_ess, lw_err, pf_ess, pf_err)]
        print(f"{T:3d}   {cells[0][0]:6.1f} ({cells[0][1]:5.1f})  {cells[1][0]:.4f} ({cells[1][1]:.4f})"
              f"   {cells[2][0]:6.1f} ({cells[2][1]:5.1f})  {cells[3][0]:.4f} ({cells[3][1]:.4f})")
